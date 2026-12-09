package ma.emsi.dentagest.dao.jdbc;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalDateTime;

import ma.emsi.dentagest.model.Dentiste;
import ma.emsi.dentagest.model.Patient;
import ma.emsi.dentagest.model.Sexe;

/**
 * Conversions partagées entre les DAO JDBC : lecture du patient et du
 * dentiste joints à une requête, et passage des dates et des valeurs
 * facultatives en paramètre.
 *
 * <p>Les requêtes qui joignent un patient nomment ses colonnes avec le
 * préfixe {@code p_} ({@link #COLONNES_PATIENT}) et celles du dentiste avec
 * le préfixe {@code d_} ({@link #COLONNES_DENTISTE}).</p>
 */
final class Correspondances {

    /** Colonnes du patient joint (alias {@code p} de la table {@code patient}). */
    static final String COLONNES_PATIENT = "p.id AS p_id, p.numero_dossier AS p_numero, p.nom AS p_nom, "
            + "p.prenom AS p_prenom, p.cin AS p_cin, p.date_naissance AS p_naissance, p.sexe AS p_sexe, "
            + "p.telephone AS p_telephone, p.antecedents AS p_antecedents, p.allergies AS p_allergies, "
            + "p.archive AS p_archive";

    /** Colonnes du dentiste joint (alias {@code d} de la table {@code utilisateur}). */
    static final String COLONNES_DENTISTE = "d.id AS d_id, d.nom AS d_nom, d.prenom AS d_prenom, "
            + "d.specialite AS d_specialite, d.telephone AS d_telephone";

    private Correspondances() {
        // classe utilitaire : pas d'instance
    }

    /** Patient joint à la ligne courante (colonnes {@code p_…}). */
    static Patient patient(ResultSet ligne) throws SQLException {
        Patient patient = new Patient();
        patient.setId(ligne.getInt("p_id"));
        patient.setNumeroDossier(ligne.getString("p_numero"));
        patient.setNom(ligne.getString("p_nom"));
        patient.setPrenom(ligne.getString("p_prenom"));
        patient.setCin(ligne.getString("p_cin"));
        patient.setDateNaissance(date(ligne, "p_naissance"));
        patient.setSexe(Sexe.depuisCode(ligne.getString("p_sexe")));
        patient.setTelephone(ligne.getString("p_telephone"));
        patient.setAntecedents(ligne.getString("p_antecedents"));
        patient.setAllergies(ligne.getString("p_allergies"));
        patient.setArchive(ligne.getBoolean("p_archive"));
        return patient;
    }

    /** Dentiste joint à la ligne courante (colonnes {@code d_…}). */
    static Dentiste dentiste(ResultSet ligne) throws SQLException {
        Dentiste dentiste = new Dentiste();
        dentiste.setId(ligne.getInt("d_id"));
        dentiste.setNom(ligne.getString("d_nom"));
        dentiste.setPrenom(ligne.getString("d_prenom"));
        dentiste.setSpecialite(ligne.getString("d_specialite"));
        dentiste.setTelephone(ligne.getString("d_telephone"));
        return dentiste;
    }

    /*
     * Les dates passent par getObject / setObject avec les types java.time :
     * le pilote les échange telles quelles avec les colonnes DATE et DATETIME,
     * sans conversion de fuseau horaire.
     */

    static LocalDate date(ResultSet ligne, String colonne) throws SQLException {
        return ligne.getObject(colonne, LocalDate.class);
    }

    static LocalDateTime dateHeure(ResultSet ligne, String colonne) throws SQLException {
        return ligne.getObject(colonne, LocalDateTime.class);
    }

    /** Entier éventuellement NULL. */
    static Integer entierOuNull(ResultSet ligne, String colonne) throws SQLException {
        int valeur = ligne.getInt(colonne);
        return ligne.wasNull() ? null : valeur;
    }

    static void date(PreparedStatement requete, int position, LocalDate valeur) throws SQLException {
        if (valeur == null) {
            requete.setNull(position, Types.DATE);
        } else {
            requete.setObject(position, valeur);
        }
    }

    static void dateHeure(PreparedStatement requete, int position, LocalDateTime valeur) throws SQLException {
        if (valeur == null) {
            requete.setNull(position, Types.TIMESTAMP);
        } else {
            requete.setObject(position, valeur);
        }
    }

    static void entierOuNull(PreparedStatement requete, int position, Integer valeur) throws SQLException {
        if (valeur == null) {
            requete.setNull(position, Types.INTEGER);
        } else {
            requete.setInt(position, valeur);
        }
    }
}
