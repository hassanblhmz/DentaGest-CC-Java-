package ma.emsi.dentagest.exception;

/**
 * Erreur technique d'accès à la base de données (serveur arrêté, requête en
 * échec…). Elle enveloppe la {@link java.sql.SQLException} d'origine.
 *
 * <p>C'est une exception non contrôlée (unchecked) : contrairement à une
 * {@link MetierException}, l'utilisateur ne peut pas la corriger en modifiant
 * sa saisie. Elle remonte jusqu'à l'interface, qui affiche un message
 * compréhensible sans interrompre l'application.</p>
 */
public class DaoException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public DaoException(String message, Throwable cause) {
        super(message, cause);
    }

    public DaoException(String message) {
        super(message);
    }
}
