package ma.emsi.dentagest.dao.jdbc;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import ma.emsi.dentagest.dao.FactureDao;
import ma.emsi.dentagest.model.Consultation;
import ma.emsi.dentagest.model.Facture;
import ma.emsi.dentagest.model.ModePaiement;
import ma.emsi.dentagest.model.Paiement;
import ma.emsi.dentagest.model.StatutFacture;

/**
 * Implémentation JDBC de {@link FactureDao}. Comme pour les consultations,
 * une liste de factures se lit en deux requêtes : les factures, puis tous
 * leurs paiements en une fois.
 *
 * <p>Le patient d'une facture est lu sans ses informations médicales : la
 * facturation n'en a pas besoin.</p>
 */
public class FactureDaoJdbc extends DaoJdbc implements FactureDao {

    private static final String SELECT = "SELECT f.id, f.numero, f.date_facture, f.montant_total, f.statut, "
            + "c.id AS c_id, c.date_consultation, "
            + "p.id AS p_id, p.numero_dossier AS p_numero, p.nom AS p_nom, p.prenom AS p_prenom, p.cin AS p_cin, "
            + "p.date_naissance AS p_naissance, p.sexe AS p_sexe, p.telephone AS p_telephone, "
            + "NULL AS p_antecedents, NULL AS p_allergies, p.archive AS p_archive, "
            + Correspondances.COLONNES_DENTISTE
            + " FROM facture f JOIN consultation c ON c.id = f.consultation_id JOIN patient p ON p.id = c.patient_id "
            + "JOIN utilisateur d ON d.id = c.dentiste_id ";

    private static final String SQL_PAR_ID = SELECT + "WHERE f.id = ?";
    private static final String SQL_PAR_CONSULTATION = SELECT + "WHERE f.consultation_id = ?";
    private static final String SQL_TOUS = SELECT + "ORDER BY f.date_facture DESC, f.id DESC";
    private static final String SQL_ENTRE = SELECT + "WHERE f.date_facture BETWEEN ? AND ? "
            + "ORDER BY f.date_facture DESC, f.id DESC";
    private static final String SQL_NON_SOLDEES = SELECT + "WHERE f.statut <> 'SOLDEE' "
            + "ORDER BY f.date_facture, f.id";
    private static final String SQL_PATIENT = SELECT + "WHERE c.patient_id = ? ORDER BY f.date_facture DESC, f.id DESC";
    private static final String SQL_PAIEMENTS = "SELECT id, facture_id, date_paiement, montant, mode FROM paiement "
            + "WHERE facture_id IN (%s) ORDER BY date_paiement, id";
    private static final String SQL_CREER = "INSERT INTO facture (numero, consultation_id, date_facture, "
            + "montant_total, statut) VALUES (?, ?, ?, ?, ?)";
    private static final String SQL_STATUT = "UPDATE facture SET statut = ? WHERE id = ?";
    private static final String SQL_VERROU = "SELECT id FROM facture WHERE id = ? FOR UPDATE";

    @Override
    public Optional<Facture> trouverParId(Integer id) {
        if (id == null) {
            return Optional.empty();
        }
        return lireAvecPaiements("lecture d'une facture", SQL_PAR_ID, requete -> requete.setInt(1, id))
                .stream().findFirst();
    }

    @Override
    public Optional<Facture> trouverParConsultation(int consultationId) {
        return lireAvecPaiements("facture d'une consultation", SQL_PAR_CONSULTATION,
                requete -> requete.setInt(1, consultationId)).stream().findFirst();
    }

    @Override
    public List<Facture> trouverTous() {
        return lireAvecPaiements("liste des factures", SQL_TOUS, Parametres.aucun());
    }

    @Override
    public List<Facture> trouverEntre(LocalDate debut, LocalDate fin) {
        return lireAvecPaiements("factures de la période", SQL_ENTRE, requete -> {
            Correspondances.date(requete, 1, debut);
            Correspondances.date(requete, 2, fin);
        });
    }

    @Override
    public List<Facture> trouverNonSoldees() {
        return lireAvecPaiements("factures non soldées", SQL_NON_SOLDEES, Parametres.aucun());
    }

    @Override
    public List<Facture> trouverParPatient(int patientId) {
        return lireAvecPaiements("factures d'un patient", SQL_PATIENT, requete -> requete.setInt(1, patientId));
    }

    @Override
    public void creer(Facture facture) {
        int id = inserer("création d'une facture", SQL_CREER, requete -> {
            requete.setString(1, facture.getNumero());
            requete.setInt(2, facture.getConsultation().getId());
            Correspondances.date(requete, 3, facture.getDate());
            requete.setBigDecimal(4, facture.getMontantTotal());
            requete.setString(5, facture.getStatut().name());
        });
        facture.setId(id);
    }

    @Override
    public void modifierStatut(int id, StatutFacture statut) {
        int lignes = executer("mise à jour du statut d'une facture", SQL_STATUT, requete -> {
            requete.setString(1, statut.name());
            requete.setInt(2, id);
        });
        exigerUneLigne(lignes, "La facture");
    }

    @Override
    public void verrouiller(int id) {
        liste("verrouillage d'une facture", SQL_VERROU, requete -> requete.setInt(1, id), ligne -> ligne.getInt(1));
    }

    private List<Facture> lireAvecPaiements(String description, String sql, Parametres parametres) {
        List<Facture> factures = liste(description, sql, parametres, FactureDaoJdbc::lire);
        if (factures.isEmpty()) {
            return factures;
        }
        List<Integer> ids = factures.stream().map(Facture::getId).toList();
        Map<Integer, List<Paiement>> paiementsParFacture = liste("paiements des factures",
                String.format(SQL_PAIEMENTS, marques(ids.size())),
                requete -> entiers(requete, 1, ids),
                ligne -> Map.entry(ligne.getInt("facture_id"), lirePaiement(ligne)))
                .stream()
                .collect(Collectors.groupingBy(Map.Entry::getKey,
                        Collectors.mapping(Map.Entry::getValue, Collectors.toList())));

        for (Facture facture : factures) {
            StatutFacture statutEnBase = facture.getStatut();
            facture.setPaiements(paiementsParFacture.getOrDefault(facture.getId(), List.of()));
            // le statut est recalculé à partir des paiements ; on garde celui de la base s'ils concordent
            if (facture.calculerStatut() != statutEnBase) {
                facture.setStatut(facture.calculerStatut());
            }
        }
        return factures;
    }

    private static Facture lire(ResultSet ligne) throws SQLException {
        Facture facture = new Facture();
        facture.setId(ligne.getInt("id"));
        facture.setNumero(ligne.getString("numero"));
        facture.setDate(Correspondances.date(ligne, "date_facture"));
        facture.setMontantTotal(ligne.getBigDecimal("montant_total"));
        facture.setStatut(StatutFacture.valueOf(ligne.getString("statut")));

        Consultation consultation = new Consultation();
        consultation.setId(ligne.getInt("c_id"));
        consultation.setDate(Correspondances.dateHeure(ligne, "date_consultation"));
        consultation.setPatient(Correspondances.patient(ligne));
        consultation.setDentiste(Correspondances.dentiste(ligne));
        facture.setConsultation(consultation);
        return facture;
    }

    static Paiement lirePaiement(ResultSet ligne) throws SQLException {
        Paiement paiement = new Paiement(Correspondances.dateHeure(ligne, "date_paiement"),
                ligne.getBigDecimal("montant"), ModePaiement.valueOf(ligne.getString("mode")));
        paiement.setId(ligne.getInt("id"));
        return paiement;
    }
}
