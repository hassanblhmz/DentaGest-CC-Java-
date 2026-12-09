package ma.emsi.dentagest.dao.jdbc;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import ma.emsi.dentagest.dao.RendezVousDao;
import ma.emsi.dentagest.model.RendezVous;
import ma.emsi.dentagest.model.StatutRendezVous;

/**
 * Implémentation JDBC de {@link RendezVousDao}. Chaque rendez-vous est lu
 * avec son patient et son dentiste, par jointure.
 */
public class RendezVousDaoJdbc extends DaoJdbc implements RendezVousDao {

    private static final String SELECT = "SELECT r.id, r.date_heure, r.duree_minutes, r.motif, r.statut, "
            + Correspondances.COLONNES_PATIENT + ", " + Correspondances.COLONNES_DENTISTE
            + " FROM rendez_vous r JOIN patient p ON p.id = r.patient_id JOIN utilisateur d ON d.id = r.dentiste_id ";

    private static final String SQL_PAR_ID = SELECT + "WHERE r.id = ?";
    private static final String SQL_TOUS = SELECT + "ORDER BY r.date_heure, r.id";
    private static final String SQL_ENTRE = SELECT + "WHERE r.date_heure >= ? AND r.date_heure < ? "
            + "ORDER BY r.date_heure, r.id";
    private static final String SQL_DENTISTE_ENTRE = SELECT + "WHERE r.dentiste_id = ? AND r.date_heure >= ? "
            + "AND r.date_heure < ? ORDER BY r.date_heure, r.id";
    private static final String SQL_PATIENT = SELECT + "WHERE r.patient_id = ? ORDER BY r.date_heure DESC, r.id DESC";
    private static final String SQL_CREER = "INSERT INTO rendez_vous (patient_id, dentiste_id, date_heure, "
            + "duree_minutes, motif, statut) VALUES (?, ?, ?, ?, ?, ?)";
    private static final String SQL_MODIFIER = "UPDATE rendez_vous SET patient_id = ?, dentiste_id = ?, "
            + "date_heure = ?, duree_minutes = ?, motif = ?, statut = ? WHERE id = ?";
    private static final String SQL_VERROU = "SELECT id FROM utilisateur WHERE id = ? FOR UPDATE";
    private static final String SQL_A_CONSULTATION =
            "SELECT EXISTS (SELECT 1 FROM consultation WHERE rendez_vous_id = ?)";

    @Override
    public Optional<RendezVous> trouverParId(Integer id) {
        if (id == null) {
            return Optional.empty();
        }
        return unique("lecture d'un rendez-vous", SQL_PAR_ID, requete -> requete.setInt(1, id),
                RendezVousDaoJdbc::lire);
    }

    @Override
    public List<RendezVous> trouverTous() {
        return liste("liste des rendez-vous", SQL_TOUS, Parametres.aucun(), RendezVousDaoJdbc::lire);
    }

    @Override
    public List<RendezVous> trouverEntre(LocalDateTime debut, LocalDateTime fin) {
        return liste("rendez-vous de la période", SQL_ENTRE, requete -> {
            Correspondances.dateHeure(requete, 1, debut);
            Correspondances.dateHeure(requete, 2, fin);
        }, RendezVousDaoJdbc::lire);
    }

    @Override
    public List<RendezVous> trouverParDentisteEntre(int dentisteId, LocalDateTime debut, LocalDateTime fin) {
        return liste("agenda d'un dentiste", SQL_DENTISTE_ENTRE, requete -> {
            requete.setInt(1, dentisteId);
            Correspondances.dateHeure(requete, 2, debut);
            Correspondances.dateHeure(requete, 3, fin);
        }, RendezVousDaoJdbc::lire);
    }

    @Override
    public List<RendezVous> trouverParPatient(int patientId) {
        return liste("rendez-vous d'un patient", SQL_PATIENT, requete -> requete.setInt(1, patientId),
                RendezVousDaoJdbc::lire);
    }

    @Override
    public void creer(RendezVous rendezVous) {
        int id = inserer("création d'un rendez-vous", SQL_CREER, requete -> renseigner(requete, rendezVous));
        rendezVous.setId(id);
    }

    @Override
    public void modifier(RendezVous rendezVous) {
        int lignes = executer("modification d'un rendez-vous", SQL_MODIFIER, requete -> {
            renseigner(requete, rendezVous);
            requete.setInt(7, rendezVous.getId());
        });
        exigerUneLigne(lignes, "Le rendez-vous");
    }

    @Override
    public void verrouillerAgenda(int dentisteId) {
        liste("verrouillage de l'agenda", SQL_VERROU, requete -> requete.setInt(1, dentisteId),
                ligne -> ligne.getInt(1));
    }

    @Override
    public boolean aUneConsultation(int rendezVousId) {
        return existe("recherche de la consultation d'un rendez-vous", SQL_A_CONSULTATION,
                requete -> requete.setInt(1, rendezVousId));
    }

    private static void renseigner(PreparedStatement requete, RendezVous rendezVous) throws SQLException {
        requete.setInt(1, rendezVous.getPatient().getId());
        requete.setInt(2, rendezVous.getDentiste().getId());
        Correspondances.dateHeure(requete, 3, rendezVous.getDateHeure());
        requete.setInt(4, rendezVous.getDureeMinutes());
        requete.setString(5, rendezVous.getMotif());
        requete.setString(6, rendezVous.getStatut().name());
    }

    private static RendezVous lire(ResultSet ligne) throws SQLException {
        RendezVous rendezVous = new RendezVous();
        rendezVous.setId(ligne.getInt("id"));
        rendezVous.setDateHeure(Correspondances.dateHeure(ligne, "date_heure"));
        rendezVous.setDureeMinutes(ligne.getInt("duree_minutes"));
        rendezVous.setMotif(ligne.getString("motif"));
        rendezVous.setStatut(StatutRendezVous.valueOf(ligne.getString("statut")));
        rendezVous.setPatient(Correspondances.patient(ligne));
        rendezVous.setDentiste(Correspondances.dentiste(ligne));
        return rendezVous;
    }
}
