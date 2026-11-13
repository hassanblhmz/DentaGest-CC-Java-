package ma.emsi.dentagest.exception;

/**
 * Exception métier : une règle de gestion ou un contrôle de saisie n'est pas
 * respecté. C'est une exception contrôlée (checked) : la couche service la
 * déclare et l'interface doit la traiter en affichant son message, rédigé
 * pour l'utilisateur.
 *
 * <p>Les sous-classes précisent la nature de l'erreur
 * ({@link ValidationException}, {@link AuthentificationException},
 * {@link RendezVousChevauchementException}…).</p>
 */
public class MetierException extends Exception {

    private static final long serialVersionUID = 1L;

    public MetierException(String message) {
        super(message);
    }

    public MetierException(String message, Throwable cause) {
        super(message, cause);
    }
}
