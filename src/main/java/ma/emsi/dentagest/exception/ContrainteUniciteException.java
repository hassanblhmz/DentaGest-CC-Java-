package ma.emsi.dentagest.exception;

/**
 * La base a refusé un enregistrement parce qu'une valeur censée être unique
 * existe déjà (login, CIN, numéro de facture…). Le service la transforme en
 * {@link ValidationException} avec un message adapté au champ concerné.
 */
public class ContrainteUniciteException extends DaoException {

    private static final long serialVersionUID = 1L;

    public ContrainteUniciteException(String message, Throwable cause) {
        super(message, cause);
    }
}
