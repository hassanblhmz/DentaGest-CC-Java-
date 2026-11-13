package ma.emsi.dentagest.dao.jdbc;

import java.sql.SQLException;

import ma.emsi.dentagest.exception.ContrainteUniciteException;
import ma.emsi.dentagest.exception.DaoException;

/**
 * Traduit une {@link SQLException} en {@link DaoException} portant un message
 * compréhensible par l'utilisateur : serveur arrêté, mauvais mot de passe,
 * base non créée, valeur en double…
 */
final class ErreursSql {

    /** Code d'erreur MySQL : valeur en double sur une clé unique. */
    private static final int MYSQL_DOUBLON = 1062;
    /** Code d'erreur MySQL : accès refusé pour l'utilisateur. */
    private static final int MYSQL_ACCES_REFUSE = 1045;
    /** Code d'erreur MySQL : base de données inconnue. */
    private static final int MYSQL_BASE_INCONNUE = 1049;
    /** Code d'erreur MySQL : table inconnue. */
    private static final int MYSQL_TABLE_INCONNUE = 1146;

    private ErreursSql() {
        // classe utilitaire : pas d'instance
    }

    /**
     * @param operation description courte de l'opération en cours, pour le journal
     * @param erreur    erreur JDBC d'origine, conservée comme cause
     */
    static DaoException traduire(String operation, SQLException erreur) {
        int code = erreur.getErrorCode();
        String etat = erreur.getSQLState() == null ? "" : erreur.getSQLState();

        if (code == MYSQL_DOUBLON) {
            return new ContrainteUniciteException("Cette valeur existe déjà (" + operation + ").", erreur);
        }
        if (code == MYSQL_ACCES_REFUSE || etat.startsWith("28")) {
            return new DaoException("La base de données refuse la connexion : vérifiez l'utilisateur et le mot de "
                    + "passe indiqués dans db.properties.", erreur);
        }
        if (code == MYSQL_BASE_INCONNUE || code == MYSQL_TABLE_INCONNUE) {
            return new DaoException("La base « dentagest » est absente ou incomplète : exécutez le script "
                    + "sql/schema.sql.", erreur);
        }
        if (etat.startsWith("08")) {
            // classe SQLSTATE 08 : erreur de connexion
            return new DaoException("Impossible de joindre la base de données : vérifiez que le serveur MySQL "
                    + "est démarré et que l'adresse indiquée dans db.properties est correcte.", erreur);
        }
        return new DaoException("Erreur d'accès à la base de données (" + operation + ").", erreur);
    }
}
