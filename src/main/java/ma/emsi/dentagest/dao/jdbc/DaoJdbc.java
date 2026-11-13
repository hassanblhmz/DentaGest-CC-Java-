package ma.emsi.dentagest.dao.jdbc;

import java.sql.Connection;
import java.sql.SQLException;

import ma.emsi.dentagest.exception.DaoException;
import ma.emsi.dentagest.util.ConnexionBD;

/**
 * Classe de base des DAO JDBC. Elle fournit la connexion à utiliser et
 * convertit les {@link SQLException} en {@link DaoException}.
 *
 * <p>Si le thread courant est dans une transaction (ouverte par
 * {@link GestionnaireTransactionsJdbc}), la requête utilise la connexion de
 * cette transaction, sans la fermer. Sinon, une connexion est ouverte pour
 * la requête puis refermée aussitôt (mode auto-commit).</p>
 */
abstract class DaoJdbc {

    /** Requête à exécuter sur une connexion fournie par la classe de base. */
    @FunctionalInterface
    protected interface OperationSql<T> {
        T executer(Connection connexion) throws SQLException;
    }

    /**
     * Exécute une opération JDBC sur la bonne connexion.
     *
     * @param description description courte de l'opération, reprise dans le message d'erreur
     */
    protected <T> T avecConnexion(String description, OperationSql<T> operation) {
        Connection transaction = GestionnaireTransactionsJdbc.connexionCourante();
        try {
            if (transaction != null) {
                return operation.executer(transaction);
            }
            try (Connection connexion = ConnexionBD.ouvrir()) {
                return operation.executer(connexion);
            }
        } catch (SQLException e) {
            throw ErreursSql.traduire(description, e);
        }
    }
}
