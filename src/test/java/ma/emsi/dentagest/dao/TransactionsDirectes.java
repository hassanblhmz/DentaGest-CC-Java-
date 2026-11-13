package ma.emsi.dentagest.dao;

import ma.emsi.dentagest.exception.MetierException;

/**
 * Gestionnaire de transactions pour les tests unitaires : il exécute
 * directement le traitement, sans base de données, et compte les appels.
 */
public class TransactionsDirectes implements GestionnaireTransactions {

    private int nombreDeTransactions;

    @Override
    public <T> T enTransaction(Travail<T> travail) throws MetierException {
        nombreDeTransactions++;
        return travail.executer();
    }

    public int getNombreDeTransactions() {
        return nombreDeTransactions;
    }
}
