package ma.emsi.dentagest.dao.jdbc;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import ma.emsi.dentagest.dao.ConsultationDao;
import ma.emsi.dentagest.dao.OrdonnanceDao;
import ma.emsi.dentagest.model.Ordonnance;

/** Implémentation JDBC de {@link OrdonnanceDao} sur la table {@code ordonnance}. */
public class OrdonnanceDaoJdbc extends DaoJdbc implements OrdonnanceDao {

    private static final String SELECT = "SELECT o.id, o.consultation_id, o.date_ordonnance, o.contenu "
            + "FROM ordonnance o JOIN consultation c ON c.id = o.consultation_id ";
    private static final String SQL_PAR_ID = SELECT + "WHERE o.id = ?";
    private static final String SQL_TOUS = SELECT + "ORDER BY o.date_ordonnance DESC, o.id DESC";
    private static final String SQL_PATIENT = SELECT + "WHERE c.patient_id = ? ORDER BY o.date_ordonnance DESC, o.id DESC";
    private static final String SQL_RECENTES = SQL_TOUS + " LIMIT ?";
    private static final String SQL_CREER = "INSERT INTO ordonnance (consultation_id, date_ordonnance, contenu) "
            + "VALUES (?, ?, ?)";
    private static final String SQL_MODIFIER = "UPDATE ordonnance SET date_ordonnance = ?, contenu = ? WHERE id = ?";

    private final ConsultationDao consultations;

    public OrdonnanceDaoJdbc(ConsultationDao consultations) {
        this.consultations = Objects.requireNonNull(consultations, "consultations");
    }

    @Override
    public Optional<Ordonnance> trouverParId(Integer id) {
        if (id == null) {
            return Optional.empty();
        }
        return DocumentsJdbc.completer(liste("lecture d'une ordonnance", SQL_PAR_ID, requete -> requete.setInt(1, id),
                OrdonnanceDaoJdbc::lire), consultations).stream().findFirst();
    }

    @Override
    public List<Ordonnance> trouverTous() {
        return DocumentsJdbc.completer(liste("liste des ordonnances", SQL_TOUS, Parametres.aucun(),
                OrdonnanceDaoJdbc::lire), consultations);
    }

    @Override
    public List<Ordonnance> trouverParPatient(int patientId) {
        return DocumentsJdbc.completer(liste("ordonnances d'un patient", SQL_PATIENT,
                requete -> requete.setInt(1, patientId), OrdonnanceDaoJdbc::lire), consultations);
    }

    @Override
    public List<Ordonnance> trouverRecentes(int nombreMax) {
        return DocumentsJdbc.completer(liste("ordonnances récentes", SQL_RECENTES,
                requete -> requete.setInt(1, nombreMax), OrdonnanceDaoJdbc::lire), consultations);
    }

    @Override
    public void creer(Ordonnance ordonnance) {
        int id = inserer("création d'une ordonnance", SQL_CREER, requete -> {
            requete.setInt(1, ordonnance.getConsultation().getId());
            Correspondances.date(requete, 2, ordonnance.getDate());
            requete.setString(3, ordonnance.getContenu());
        });
        ordonnance.setId(id);
    }

    @Override
    public void modifier(Ordonnance ordonnance) {
        int lignes = executer("modification d'une ordonnance", SQL_MODIFIER, requete -> {
            Correspondances.date(requete, 1, ordonnance.getDate());
            requete.setString(2, ordonnance.getContenu());
            requete.setInt(3, ordonnance.getId());
        });
        exigerUneLigne(lignes, "L'ordonnance");
    }

    private static Ordonnance lire(ResultSet ligne) throws SQLException {
        Ordonnance ordonnance = new Ordonnance();
        ordonnance.setId(ligne.getInt("id"));
        ordonnance.setConsultation(DocumentsJdbc.reference(ligne.getInt("consultation_id")));
        ordonnance.setDate(Correspondances.date(ligne, "date_ordonnance"));
        ordonnance.setContenu(ligne.getString("contenu"));
        return ordonnance;
    }
}
