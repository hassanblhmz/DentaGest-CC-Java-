package ma.emsi.dentagest.service;

import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

import ma.emsi.dentagest.model.RendezVous;

/**
 * Alerte des rendez-vous à venir (EF-13) : un thread de fond vérifie
 * régulièrement les rendez-vous qui commencent dans les 15 prochaines
 * minutes et signale chacun d'eux une seule fois.
 *
 * <p>La vérification tourne dans un {@link ScheduledExecutorService} à un
 * seul thread « démon » : elle ne bloque jamais l'interface et ne retient
 * pas l'application à sa fermeture. Les rendez-vous déjà signalés sont
 * mémorisés dans un ensemble concurrent, lu et modifié depuis ce thread.</p>
 *
 * <p>Le traitement de l'alerte est appelé depuis le thread de fond : s'il
 * touche à l'interface Swing, il doit repasser par
 * {@code SwingUtilities.invokeLater}.</p>
 */
public final class SurveillanceRendezVous implements AutoCloseable {

    /** L'alerte est donnée 15 minutes avant le rendez-vous (EF-13). */
    public static final Duration DELAI_ALERTE = Duration.ofMinutes(15);

    private static final Logger JOURNAL = Logger.getLogger(SurveillanceRendezVous.class.getName());

    private final RendezVousService rendezVous;
    private final Consumer<RendezVous> alerte;
    private final Duration periode;
    private final Set<Integer> dejaSignales = ConcurrentHashMap.newKeySet();
    private final ScheduledExecutorService planificateur = Executors.newSingleThreadScheduledExecutor(tache -> {
        Thread thread = new Thread(tache, "alerte-rendez-vous");
        thread.setDaemon(true);
        return thread;
    });

    /**
     * @param alerte  traitement appelé pour chaque rendez-vous imminent
     * @param periode intervalle entre deux vérifications
     */
    public SurveillanceRendezVous(RendezVousService rendezVous, Consumer<RendezVous> alerte, Duration periode) {
        this.rendezVous = Objects.requireNonNull(rendezVous, "rendezVous");
        this.alerte = Objects.requireNonNull(alerte, "alerte");
        this.periode = Objects.requireNonNull(periode, "periode");
    }

    /** Lance les vérifications : la première immédiatement, puis à intervalle régulier. */
    public void demarrer() {
        planificateur.scheduleWithFixedDelay(this::verifier, 0, periode.toMillis(), TimeUnit.MILLISECONDS);
    }

    /**
     * Une vérification : signale les rendez-vous imminents qui ne l'ont pas
     * encore été. Une erreur (base injoignable…) est journalisée sans
     * arrêter la surveillance : la vérification suivante réessaiera.
     *
     * @return les rendez-vous signalés lors de cette vérification
     */
    List<RendezVous> verifier() {
        try {
            List<RendezVous> nouveaux = rendezVous.prochains(DELAI_ALERTE).stream()
                    .filter(rdv -> dejaSignales.add(rdv.getId())) // add retourne faux s'il était déjà signalé
                    .toList();
            nouveaux.forEach(alerte);
            return nouveaux;
        } catch (Exception e) {
            JOURNAL.log(Level.WARNING, "Vérification des rendez-vous à venir impossible", e);
            return List.of();
        }
    }

    /** Arrête la surveillance (à la déconnexion). */
    @Override
    public void close() {
        planificateur.shutdownNow();
    }
}
