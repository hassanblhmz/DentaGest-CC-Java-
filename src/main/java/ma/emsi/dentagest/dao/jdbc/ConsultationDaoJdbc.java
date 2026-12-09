package ma.emsi.dentagest.dao.jdbc;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import ma.emsi.dentagest.dao.ConsultationDao;
import ma.emsi.dentagest.model.ActeRealise;
import ma.emsi.dentagest.model.Consultation;
import ma.emsi.dentagest.model.RendezVous;

/**
 * Implémentation JDBC de {@link ConsultationDao}.
 *
 * <p>Une liste de consultations se lit en deux requêtes : les consultations
 * (avec leur patient et leur dentiste), puis tous leurs actes en une fois
 * grâce à une clause {@code IN}. On évite ainsi une requête par
 * consultation.</p>
 *
 * <p>L'enregistrement d'une consultation et de ses actes touche deux tables :
 * le service l'appelle dans une transaction, pour que tout soit enregistré
 * ou rien.</p>
 */
public class ConsultationDaoJdbc extends DaoJdbc implements ConsultationDao {

    private static final String SELECT = "SELECT c.id, c.rendez_vous_id, c.date_consultation, c.observations, "
            + "r.date_heure AS r_date_heure, r.duree_minutes AS r_duree, r.motif AS r_motif, r.statut AS r_statut, "
            + Correspondances.COLONNES_PATIENT + ", " + Correspondances.COLONNES_DENTISTE
            + " FROM consultation c JOIN patient p ON p.id = c.patient_id JOIN utilisateur d ON d.id = c.dentiste_id "
            + "LEFT JOIN rendez_vous r ON r.id = c.rendez_vous_id ";

    private static final String SQL_PAR_ID = SELECT + "WHERE c.id = ?";
    private static final String SQL_TOUS = SELECT + "ORDER BY c.date_consultation DESC, c.id DESC";
    private static final String SQL_ENTRE = SELECT + "WHERE c.date_consultation >= ? AND c.date_consultation < ? "
            + "ORDER BY c.date_consultation DESC, c.id DESC";
    private static final String SQL_PATIENT = SELECT + "WHERE c.patient_id = ? "
            + "ORDER BY c.date_consultation DESC, c.id DESC";
    private static final String SQL_SANS_FACTURE = SELECT + "WHERE NOT EXISTS (SELECT 1 FROM facture f "
            + "WHERE f.consultation_id = c.id) AND EXISTS (SELECT 1 FROM acte_realise ar WHERE ar.consultation_id = c.id) "
            + "ORDER BY c.date_consultation, c.id";
    private static final String SQL_A_FACTURE = "SELECT EXISTS (SELECT 1 FROM facture WHERE consultation_id = ?)";

    private static final String SQL_ACTES = "SELECT ar.id, ar.consultation_id, ar.dent, ar.prix_applique, "
            + "a.code, a.libelle, a.tarif, a.actif FROM acte_realise ar JOIN acte a ON a.code = ar.acte_code "
            + "WHERE ar.consultation_id IN (%s) ORDER BY ar.id";

    private static final String SQL_CREER = "INSERT INTO consultation (patient_id, dentiste_id, rendez_vous_id, "
            + "date_consultation, observations) VALUES (?, ?, ?, ?, ?)";
    private static final String SQL_MODIFIER = "UPDATE consultation SET date_consultation = ?, observations = ? "
            + "WHERE id = ?";
    private static final String SQL_SUPPRIMER_ACTES = "DELETE FROM acte_realise WHERE consultation_id = ?";
    private static final String SQL_CREER_ACTE = "INSERT INTO acte_realise (consultation_id, acte_code, dent, "
            + "prix_applique) VALUES (?, ?, ?, ?)";

    @Override
    public Optional<Consultation> trouverParId(Integer id) {
        if (id == null) {
            return Optional.empty();
        }
        return lireAvecActes("lecture d'une consultation", SQL_PAR_ID, requete -> requete.setInt(1, id))
                .stream().findFirst();
    }

    @Override
    public List<Consultation> trouverTous() {
        return lireAvecActes("liste des consultations", SQL_TOUS, Parametres.aucun());
    }

    @Override
    public List<Consultation> trouverEntre(LocalDateTime debut, LocalDateTime fin) {
        return lireAvecActes("consultations de la période", SQL_ENTRE, requete -> {
            Correspondances.dateHeure(requete, 1, debut);
            Correspondances.dateHeure(requete, 2, fin);
        });
    }

    @Override
    public List<Consultation> trouverParPatient(int patientId) {
        return lireAvecActes("consultations d'un patient", SQL_PATIENT, requete -> requete.setInt(1, patientId));
    }

    @Override
    public List<Consultation> trouverSansFacture() {
        return lireAvecActes("consultations à facturer", SQL_SANS_FACTURE, Parametres.aucun());
    }

    @Override
    public boolean aUneFacture(int consultationId) {
        return existe("recherche de la facture d'une consultation", SQL_A_FACTURE,
                requete -> requete.setInt(1, consultationId));
    }

    @Override
    public void creer(Consultation consultation) {
        avecConnexion("création d'une consultation", connexion -> {
            try (PreparedStatement requete = connexion.prepareStatement(SQL_CREER, Statement.RETURN_GENERATED_KEYS)) {
                requete.setInt(1, consultation.getPatient().getId());
                requete.setInt(2, consultation.getDentiste().getId());
                Correspondances.entierOuNull(requete, 3,
                        consultation.getRendezVous() == null ? null : consultation.getRendezVous().getId());
                Correspondances.dateHeure(requete, 4, consultation.getDate());
                requete.setString(5, consultation.getObservations());
                requete.executeUpdate();
                try (ResultSet cles = requete.getGeneratedKeys()) {
                    if (!cles.next()) {
                        throw new SQLException("Aucun identifiant généré pour la consultation.");
                    }
                    consultation.setId(cles.getInt(1));
                }
            }
            insererActes(connexion, consultation);
            return null;
        });
    }

    @Override
    public void modifier(Consultation consultation) {
        avecConnexion("modification d'une consultation", connexion -> {
            try (PreparedStatement requete = connexion.prepareStatement(SQL_MODIFIER)) {
                Correspondances.dateHeure(requete, 1, consultation.getDate());
                requete.setString(2, consultation.getObservations());
                requete.setInt(3, consultation.getId());
                exigerUneLigne(requete.executeUpdate(), "La consultation");
            }
            // les actes sont remplacés ; chacun garde son prix appliqué (RG-04)
            try (PreparedStatement requete = connexion.prepareStatement(SQL_SUPPRIMER_ACTES)) {
                requete.setInt(1, consultation.getId());
                requete.executeUpdate();
            }
            insererActes(connexion, consultation);
            return null;
        });
    }

    /** Insère les actes de la consultation en un seul lot (batch). */
    private static void insererActes(Connection connexion, Consultation consultation) throws SQLException {
        if (consultation.getActes().isEmpty()) {
            return;
        }
        try (PreparedStatement requete = connexion.prepareStatement(SQL_CREER_ACTE, Statement.RETURN_GENERATED_KEYS)) {
            for (ActeRealise acte : consultation.getActes()) {
                requete.setInt(1, consultation.getId());
                requete.setString(2, acte.getActe().getCode());
                Correspondances.entierOuNull(requete, 3, acte.getDent());
                requete.setBigDecimal(4, acte.getPrixApplique());
                requete.addBatch();
            }
            requete.executeBatch();
            try (ResultSet cles = requete.getGeneratedKeys()) {
                for (ActeRealise acte : consultation.getActes()) {
                    if (cles.next()) {
                        acte.setId(cles.getInt(1));
                    }
                }
            }
        }
    }

    /** Lit les consultations, puis leurs actes en une seule requête supplémentaire. */
    private List<Consultation> lireAvecActes(String description, String sql, Parametres parametres) {
        List<Consultation> consultations = liste(description, sql, parametres, ConsultationDaoJdbc::lire);
        if (consultations.isEmpty()) {
            return consultations;
        }
        Map<Integer, Consultation> parId = consultations.stream()
                .collect(Collectors.toMap(Consultation::getId, Function.identity()));
        List<Integer> ids = new ArrayList<>(parId.keySet());

        // regroupement des actes par consultation (Collectors.groupingBy)
        Map<Integer, List<ActeRealise>> actesParConsultation = liste("actes des consultations",
                String.format(SQL_ACTES, marques(ids.size())),
                requete -> entiers(requete, 1, ids),
                ligne -> Map.entry(ligne.getInt("consultation_id"), lireActe(ligne)))
                .stream()
                .collect(Collectors.groupingBy(Map.Entry::getKey,
                        Collectors.mapping(Map.Entry::getValue, Collectors.toList())));

        actesParConsultation.forEach((id, actes) -> parId.get(id).setActes(actes));
        return consultations;
    }

    private static Consultation lire(ResultSet ligne) throws SQLException {
        Consultation consultation = new Consultation();
        consultation.setId(ligne.getInt("id"));
        consultation.setDate(Correspondances.dateHeure(ligne, "date_consultation"));
        consultation.setObservations(ligne.getString("observations"));
        consultation.setPatient(Correspondances.patient(ligne));
        consultation.setDentiste(Correspondances.dentiste(ligne));

        Integer rendezVousId = Correspondances.entierOuNull(ligne, "rendez_vous_id");
        if (rendezVousId != null) {
            RendezVous rendezVous = new RendezVous();
            rendezVous.setId(rendezVousId);
            rendezVous.setDateHeure(Correspondances.dateHeure(ligne, "r_date_heure"));
            rendezVous.setDureeMinutes(ligne.getInt("r_duree"));
            rendezVous.setMotif(ligne.getString("r_motif"));
            rendezVous.setStatut(ma.emsi.dentagest.model.StatutRendezVous.valueOf(ligne.getString("r_statut")));
            rendezVous.setPatient(consultation.getPatient());
            rendezVous.setDentiste(consultation.getDentiste());
            consultation.setRendezVous(rendezVous);
        }
        return consultation;
    }

    private static ActeRealise lireActe(ResultSet ligne) throws SQLException {
        ActeRealise acte = new ActeRealise();
        acte.setId(ligne.getInt("id"));
        acte.setActe(ActeDaoJdbc.lire(ligne));
        acte.setDent(Correspondances.entierOuNull(ligne, "dent"));
        acte.setPrixApplique(ligne.getBigDecimal("prix_applique"));
        return acte;
    }
}
