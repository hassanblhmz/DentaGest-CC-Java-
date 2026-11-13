package ma.emsi.dentagest.exception;

/**
 * Le paiement est refusé (RG-06) : montant nul ou négatif, ou supérieur au
 * reste à payer de la facture.
 */
public class PaiementInvalideException extends MetierException {

    private static final long serialVersionUID = 1L;

    public PaiementInvalideException(String message) {
        super(message);
    }
}
