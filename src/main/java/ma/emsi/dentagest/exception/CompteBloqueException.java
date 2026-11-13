package ma.emsi.dentagest.exception;

/**
 * La saisie des identifiants est temporairement bloquée après trois échecs
 * consécutifs (EF-01). L'exception transporte la durée restante pour que
 * l'écran de connexion puisse afficher un compte à rebours.
 */
public class CompteBloqueException extends AuthentificationException {

    private static final long serialVersionUID = 1L;

    private final long secondesRestantes;

    public CompteBloqueException(long secondesRestantes) {
        super("Trop de tentatives infructueuses. Réessayez dans " + secondesRestantes
                + (secondesRestantes > 1 ? " secondes." : " seconde."));
        this.secondesRestantes = secondesRestantes;
    }

    /** Nombre de secondes avant la fin du blocage. */
    public long getSecondesRestantes() {
        return secondesRestantes;
    }
}
