package ma.emsi.dentagest.dao.jdbc;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import ma.emsi.dentagest.dao.CertificatDao;
import ma.emsi.dentagest.dao.ConsultationDao;
import ma.emsi.dentagest.model.Certificat;

/** Implémentation JDBC de {@link CertificatDao} sur la table {@code certificat}. */
public class CertificatDaoJdbc extends DaoJdbc implements CertificatDao {

    private static final String SELECT = "SELECT ce.id, ce.consultation_id, ce.date_certificat, ce.contenu, "
            + "ce.duree_repos_jours FROM certificat ce JOIN consultation c ON c.id = ce.consultation_id ";
    private static final String SQL_PAR_ID = SELECT + "WHERE ce.id = ?";
    private static final String SQL_TOUS = SELECT + "ORDER BY ce.date_certificat DESC, ce.id DESC";
    private static final String SQL_PATIENT = SELECT + "WHERE c.patient_id = ? "
            + "ORDER BY ce.date_certificat DESC, ce.id DESC";
    private static final String SQL_RECENTS = SQL_TOUS + " LIMIT ?";
    private static final String SQL_CREER = "INSERT INTO certificat (consultation_id, date_certificat, contenu, "
            + "duree_repos_jours) VALUES (?, ?, ?, ?)";
    private static final String SQL_MODIFIER = "UPDATE certificat SET date_certificat = ?, contenu = ?, "
            + "duree_repos_jours = ? WHERE id = ?";

    private final ConsultationDao consultations;

    public CertificatDaoJdbc(ConsultationDao consultations) {
        this.consultations = Objects.requireNonNull(consultations, "consultations");
    }

    @Override
    public Optional<Certificat> trouverParId(Integer id) {
        if (id == null) {
            return Optional.empty();
        }
        return DocumentsJdbc.completer(liste("lecture d'un certificat", SQL_PAR_ID, requete -> requete.setInt(1, id),
                CertificatDaoJdbc::lire), consultations).stream().findFirst();
    }

    @Override
    public List<Certificat> trouverTous() {
        return DocumentsJdbc.completer(liste("liste des certificats", SQL_TOUS, Parametres.aucun(),
                CertificatDaoJdbc::lire), consultations);
    }

    @Override
    public List<Certificat> trouverParPatient(int patientId) {
        return DocumentsJdbc.completer(liste("certificats d'un patient", SQL_PATIENT,
                requete -> requete.setInt(1, patientId), CertificatDaoJdbc::lire), consultations);
    }

    @Override
    public List<Certificat> trouverRecents(int nombreMax) {
        return DocumentsJdbc.completer(liste("certificats récents", SQL_RECENTS,
                requete -> requete.setInt(1, nombreMax), CertificatDaoJdbc::lire), consultations);
    }

    @Override
    public void creer(Certificat certificat) {
        int id = inserer("création d'un certificat", SQL_CREER, requete -> {
            requete.setInt(1, certificat.getConsultation().getId());
            Correspondances.date(requete, 2, certificat.getDate());
            requete.setString(3, certificat.getContenu());
            requete.setInt(4, certificat.getDureeReposJours());
        });
        certificat.setId(id);
    }

    @Override
    public void modifier(Certificat certificat) {
        int lignes = executer("modification d'un certificat", SQL_MODIFIER, requete -> {
            Correspondances.date(requete, 1, certificat.getDate());
            requete.setString(2, certificat.getContenu());
            requete.setInt(3, certificat.getDureeReposJours());
            requete.setInt(4, certificat.getId());
        });
        exigerUneLigne(lignes, "Le certificat");
    }

    private static Certificat lire(ResultSet ligne) throws SQLException {
        Certificat certificat = new Certificat();
        certificat.setId(ligne.getInt("id"));
        certificat.setConsultation(DocumentsJdbc.reference(ligne.getInt("consultation_id")));
        certificat.setDate(Correspondances.date(ligne, "date_certificat"));
        certificat.setContenu(ligne.getString("contenu"));
        certificat.setDureeReposJours(ligne.getInt("duree_repos_jours"));
        return certificat;
    }
}
