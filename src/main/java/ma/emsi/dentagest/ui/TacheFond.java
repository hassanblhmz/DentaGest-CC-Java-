package ma.emsi.dentagest.ui;

import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;

import javax.swing.SwingWorker;

/**
 * Exécute un traitement long (accès à la base, hachage d'un mot de passe…)
 * dans un thread de fond, pour ne pas figer l'interface, puis remet le
 * résultat au thread graphique.
 *
 * <p>Swing impose deux règles : ne jamais bloquer son thread (l'EDT) avec un
 * traitement long, et ne toucher aux composants que depuis ce thread.
 * {@link SwingWorker} répond aux deux : {@code doInBackground} s'exécute en
 * arrière-plan et {@code done} sur l'EDT.</p>
 *
 * <pre>{@code
 * TacheFond.lancer(
 *         () -> service.lister(),               // en arrière-plan
 *         liste -> modele.definir(liste),       // sur l'EDT, en cas de succès
 *         erreur -> Dialogues.erreur(this, erreur)); // sur l'EDT, en cas d'échec
 * }</pre>
 */
public final class TacheFond {

    /** Traitement de fond : il peut lever n'importe quelle exception. */
    @FunctionalInterface
    public interface Tache<T> {
        T executer() throws Exception;
    }

    private TacheFond() {
        // classe utilitaire : pas d'instance
    }

    /**
     * Lance le traitement en arrière-plan.
     *
     * @param tache  traitement exécuté hors de l'EDT ; il ne doit toucher à aucun composant Swing
     * @param succes appelé sur l'EDT avec le résultat
     * @param echec  appelé sur l'EDT avec l'exception levée par le traitement
     */
    public static <T> void lancer(Tache<T> tache, Consumer<? super T> succes, Consumer<? super Throwable> echec) {
        new SwingWorker<T, Void>() {
            @Override
            protected T doInBackground() throws Exception {
                return tache.executer();
            }

            @Override
            protected void done() {
                T resultat;
                try {
                    resultat = get();
                } catch (ExecutionException e) {
                    // l'exception du traitement est enveloppée : on transmet la cause d'origine
                    echec.accept(e.getCause() != null ? e.getCause() : e);
                    return;
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    echec.accept(e);
                    return;
                } catch (CancellationException e) {
                    return;
                }
                succes.accept(resultat);
            }
        }.execute();
    }
}
