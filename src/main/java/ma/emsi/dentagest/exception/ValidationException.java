package ma.emsi.dentagest.exception;

/**
 * Une donnée saisie est absente ou incorrecte. L'exception peut désigner le
 * champ en cause pour que le formulaire le mette en évidence.
 */
public class ValidationException extends MetierException {

    private static final long serialVersionUID = 1L;

    private final String champ;

    public ValidationException(String message) {
        this(null, message);
    }

    /**
     * @param champ   nom du champ en erreur (par exemple « login »), ou {@code null}
     * @param message message destiné à l'utilisateur
     */
    public ValidationException(String champ, String message) {
        super(message);
        this.champ = champ;
    }

    /** Nom du champ en erreur, ou {@code null} si l'erreur ne concerne pas un champ précis. */
    public String getChamp() {
        return champ;
    }
}
