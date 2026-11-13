package ma.emsi.dentagest.exception;

/**
 * La connexion est refusée : identifiant ou mot de passe incorrect, compte
 * désactivé, ou saisie bloquée après trop d'échecs (voir
 * {@link CompteBloqueException}).
 */
public class AuthentificationException extends MetierException {

    private static final long serialVersionUID = 1L;

    public AuthentificationException(String message) {
        super(message);
    }
}
