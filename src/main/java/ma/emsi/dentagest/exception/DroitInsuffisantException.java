package ma.emsi.dentagest.exception;

/**
 * L'utilisateur connecté n'a pas le droit d'effectuer l'opération demandée
 * (tableau des droits, section 4 du cahier des charges), ou aucune session
 * n'est ouverte.
 */
public class DroitInsuffisantException extends MetierException {

    private static final long serialVersionUID = 1L;

    public DroitInsuffisantException(String message) {
        super(message);
    }
}
