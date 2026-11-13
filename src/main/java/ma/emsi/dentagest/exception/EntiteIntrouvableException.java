package ma.emsi.dentagest.exception;

/**
 * L'élément demandé n'existe pas ou plus en base (par exemple un compte
 * supprimé ou modifié depuis un autre poste).
 */
public class EntiteIntrouvableException extends MetierException {

    private static final long serialVersionUID = 1L;

    public EntiteIntrouvableException(String message) {
        super(message);
    }
}
