package ma.emsi.dentagest.dao.jdbc;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

import ma.emsi.dentagest.dao.PatientDao;
import ma.emsi.dentagest.model.Patient;
import ma.emsi.dentagest.model.Sexe;

/** Implémentation JDBC de {@link PatientDao} sur la table {@code patient}. */
public class PatientDaoJdbc extends DaoJdbc implements PatientDao {

    private static final String COLONNES = "id, numero_dossier, nom, prenom, cin, date_naissance, sexe, telephone, "
            + "adresse, antecedents, allergies, archive";

    private static final String SQL_PAR_ID = "SELECT " + COLONNES + " FROM patient WHERE id = ?";
    private static final String SQL_PAR_NUMERO = "SELECT " + COLONNES + " FROM patient WHERE numero_dossier = ?";
    private static final String SQL_PAR_CIN = "SELECT " + COLONNES + " FROM patient WHERE cin = ?";
    private static final String SQL_TOUS = "SELECT " + COLONNES + " FROM patient ORDER BY nom, prenom, id";
    private static final String SQL_ACTIFS =
            "SELECT " + COLONNES + " FROM patient WHERE archive = FALSE ORDER BY nom, prenom, id";
    private static final String SQL_CREER = "INSERT INTO patient (numero_dossier, nom, prenom, cin, date_naissance, "
            + "sexe, telephone, adresse, antecedents, allergies, archive) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
    // le numéro de dossier n'apparaît pas : il ne change jamais (RG-01)
    private static final String SQL_MODIFIER = "UPDATE patient SET nom = ?, prenom = ?, cin = ?, date_naissance = ?, "
            + "sexe = ?, telephone = ?, adresse = ?, antecedents = ?, allergies = ? WHERE id = ?";
    private static final String SQL_ARCHIVE = "UPDATE patient SET archive = ? WHERE id = ?";
    private static final String SQL_HISTORIQUE = "SELECT EXISTS (SELECT 1 FROM rendez_vous WHERE patient_id = ?) "
            + "OR EXISTS (SELECT 1 FROM consultation WHERE patient_id = ?)";
    private static final String SQL_SUPPRIMER = "DELETE FROM patient WHERE id = ?";

    @Override
    public Optional<Patient> trouverParId(Integer id) {
        if (id == null) {
            return Optional.empty();
        }
        return unique("lecture d'un patient", SQL_PAR_ID, requete -> requete.setInt(1, id), PatientDaoJdbc::lire);
    }

    @Override
    public Optional<Patient> trouverParNumeroDossier(String numeroDossier) {
        return unique("recherche d'un dossier", SQL_PAR_NUMERO, requete -> requete.setString(1, numeroDossier),
                PatientDaoJdbc::lire);
    }

    @Override
    public Optional<Patient> trouverParCin(String cin) {
        return unique("recherche d'un patient par CIN", SQL_PAR_CIN, requete -> requete.setString(1, cin),
                PatientDaoJdbc::lire);
    }

    @Override
    public List<Patient> trouverTous(boolean inclureArchives) {
        return liste("liste des patients", inclureArchives ? SQL_TOUS : SQL_ACTIFS, Parametres.aucun(),
                PatientDaoJdbc::lire);
    }

    @Override
    public void creer(Patient patient) {
        int id = inserer("création d'un patient", SQL_CREER, requete -> {
            requete.setString(1, patient.getNumeroDossier());
            renseigner(requete, 2, patient);
            requete.setBoolean(11, patient.isArchive());
        });
        patient.setId(id);
    }

    @Override
    public void modifier(Patient patient) {
        int lignes = executer("modification d'un patient", SQL_MODIFIER, requete -> {
            renseigner(requete, 1, patient);
            requete.setInt(10, patient.getId());
        });
        exigerUneLigne(lignes, "Le patient");
    }

    @Override
    public void definirArchive(int id, boolean archive) {
        int lignes = executer("archivage d'un patient", SQL_ARCHIVE, requete -> {
            requete.setBoolean(1, archive);
            requete.setInt(2, id);
        });
        exigerUneLigne(lignes, "Le patient");
    }

    @Override
    public boolean aUnHistorique(int id) {
        return existe("recherche de l'historique d'un patient", SQL_HISTORIQUE, requete -> {
            requete.setInt(1, id);
            requete.setInt(2, id);
        });
    }

    @Override
    public void supprimer(int id) {
        int lignes = executer("suppression d'un patient", SQL_SUPPRIMER, requete -> requete.setInt(1, id));
        exigerUneLigne(lignes, "Le patient");
    }

    /** Renseigne les neuf colonnes communes à l'insertion et à la modification, à partir de {@code debut}. */
    private static void renseigner(PreparedStatement requete, int debut, Patient patient) throws SQLException {
        requete.setString(debut, patient.getNom());
        requete.setString(debut + 1, patient.getPrenom());
        requete.setString(debut + 2, patient.getCin());
        Correspondances.date(requete, debut + 3, patient.getDateNaissance());
        requete.setString(debut + 4, patient.getSexe().getCode());
        requete.setString(debut + 5, patient.getTelephone());
        requete.setString(debut + 6, patient.getAdresse());
        requete.setString(debut + 7, patient.getAntecedents());
        requete.setString(debut + 8, patient.getAllergies());
    }

    private static Patient lire(ResultSet ligne) throws SQLException {
        Patient patient = new Patient();
        patient.setId(ligne.getInt("id"));
        patient.setNumeroDossier(ligne.getString("numero_dossier"));
        patient.setNom(ligne.getString("nom"));
        patient.setPrenom(ligne.getString("prenom"));
        patient.setCin(ligne.getString("cin"));
        patient.setDateNaissance(Correspondances.date(ligne, "date_naissance"));
        patient.setSexe(Sexe.depuisCode(ligne.getString("sexe")));
        patient.setTelephone(ligne.getString("telephone"));
        patient.setAdresse(ligne.getString("adresse"));
        patient.setAntecedents(ligne.getString("antecedents"));
        patient.setAllergies(ligne.getString("allergies"));
        patient.setArchive(ligne.getBoolean("archive"));
        return patient;
    }
}
