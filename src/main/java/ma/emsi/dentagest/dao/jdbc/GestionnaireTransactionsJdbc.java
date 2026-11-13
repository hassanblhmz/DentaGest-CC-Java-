package ma.emsi.dentagest.dao.jdbc;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.logging.Level;
import java.util.logging.Logger;

import ma.emsi.dentagest.dao.GestionnaireTransactions;
import ma.emsi.dentagest.exception.MetierException;
import ma.emsi.dentagest.util.ConnexionBD;

/**
 * Transactions JDBC. Pendant un traitement transactionnel, une seule
 * connexion (auto-commit désactivé) est associée au thread courant ; tous
 * les DAO appelés par ce thread l'utilisent (voir {@link DaoJdbc}), ce qui
 * place leurs requêtes dans la même transaction.
 *
 * <p>La connexion est rangée dans un {@link ThreadLocal} : chaque thread
 * (par exemple chaque tâche de fond de l'interface) a sa propre transaction,
 * sans interférence avec les autres.</p>
 */
public final class GestionnaireTransactionsJdbc implements GestionnaireTransactions {

    private static final Logger JOURNAL = Logger.getLogger(GestionnaireTransactionsJdbc.class.getName());

    private static final ThreadLocal<Connection> CONNEXION_COURANTE = new ThreadLocal<>();

    /** Connexion de la transaction en cours pour ce thread, ou {@code null} hors transaction. */
    static Connection connexionCourante() {
        return CONNEXION_COURANTE.get();
    }

    @Override
    public <T> T enTransaction(Travail<T> travail) throws MetierException {
        if (CONNEXION_COURANTE.get() != null) {
            // Déjà dans une transaction : le traitement s'y joint, c'est elle qui validera ou annulera.
            return travail.executer();
        }
        Connection connexion = ouvrirConnexionTransactionnelle();
        CONNEXION_COURANTE.set(connexion);
        try {
            T resultat = travail.executer();
            connexion.commit();
            return resultat;
        } catch (SQLException e) {
            // échec de la validation elle-même
            annuler(connexion, e);
            throw ErreursSql.traduire("validation de la transaction", e);
        } catch (MetierException | RuntimeException | Error e) {
            annuler(connexion, e);
            throw e;
        } finally {
            CONNEXION_COURANTE.remove();
            fermer(connexion);
        }
    }

    private static Connection ouvrirConnexionTransactionnelle() {
        Connection connexion = null;
        try {
            connexion = ConnexionBD.ouvrir();
            connexion.setAutoCommit(false);
            return connexion;
        } catch (SQLException e) {
            fermer(connexion);
            throw ErreursSql.traduire("ouverture de la transaction", e);
        }
    }

    /** Annule la transaction ; un échec de l'annulation est rattaché à l'erreur d'origine. */
    private static void annuler(Connection connexion, Throwable origine) {
        try {
            connexion.rollback();
        } catch (SQLException e) {
            origine.addSuppressed(e);
        }
    }

    private static void fermer(Connection connexion) {
        if (connexion == null) {
            return;
        }
        try {
            connexion.close();
        } catch (SQLException e) {
            JOURNAL.log(Level.WARNING, "Fermeture de la connexion impossible", e);
        }
    }
}
