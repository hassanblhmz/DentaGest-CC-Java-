package ma.emsi.dentagest.dao;

import ma.emsi.dentagest.exception.MetierException;

/**
 * Exécute un traitement dans une transaction : soit toutes les écritures
 * faites par les DAO pendant le traitement sont validées (commit), soit
 * aucune (rollback).
 *
 * <p>Les services reçoivent cette interface et lui passent leur traitement
 * sous forme de lambda. L'implémentation JDBC se trouve dans
 * {@code dao.jdbc} ; les tests unitaires utilisent une implémentation qui
 * exécute directement le traitement, sans base.</p>
 */
public interface GestionnaireTransactions {

    /** Traitement transactionnel qui retourne un résultat. */
    @FunctionalInterface
    interface Travail<T> {
        T executer() throws MetierException;
    }

    /** Traitement transactionnel sans résultat. */
    @FunctionalInterface
    interface Action {
        void executer() throws MetierException;
    }

    /**
     * Exécute le traitement dans une transaction et retourne son résultat.
     * La transaction est validée si le traitement se termine normalement et
     * annulée s'il lève une exception, qui est alors propagée à l'appelant.
     */
    <T> T enTransaction(Travail<T> travail) throws MetierException;

    /** Variante de {@link #enTransaction(Travail)} pour un traitement sans résultat. */
    default void enTransactionSansResultat(Action action) throws MetierException {
        enTransaction(() -> {
            action.executer();
            return null;
        });
    }
}
