package ma.emsi.dentagest;

import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;
import java.util.logging.Logger;

import javax.swing.SwingUtilities;

import ma.emsi.dentagest.ui.Dialogues;
import ma.emsi.dentagest.ui.FenetreConnexion;
import ma.emsi.dentagest.ui.Theme;

/**
 * Point d'entrée de DentaGest : prépare l'environnement graphique puis ouvre
 * la fenêtre de connexion.
 */
public final class App {

    private static final Logger JOURNAL = Logger.getLogger(App.class.getName());

    /** Évite d'empiler les boîtes de dialogue si plusieurs erreurs surviennent en rafale. */
    private static final AtomicBoolean ERREUR_AFFICHEE = new AtomicBoolean();

    private App() {
        // classe de lancement : pas d'instance
    }

    public static void main(String[] args) {
        // Interface en français, quelle que soit la langue du système (boutons Oui / Non, dates…).
        Locale.setDefault(Locale.FRANCE);
        // Une erreur imprévue ne doit pas interrompre l'application : on la journalise et on prévient l'utilisateur.
        Thread.setDefaultUncaughtExceptionHandler((thread, erreur) -> signalerErreurImprevue(erreur));

        // Toute l'interface Swing est construite et manipulée dans son thread dédié (EDT).
        SwingUtilities.invokeLater(() -> {
            Theme.installer();
            ContexteApplication contexte = new ContexteApplication();
            new FenetreConnexion(contexte).setVisible(true);
        });
    }

    private static void signalerErreurImprevue(Throwable erreur) {
        JOURNAL.log(Level.SEVERE, "Erreur imprévue", erreur);
        if (ERREUR_AFFICHEE.compareAndSet(false, true)) {
            SwingUtilities.invokeLater(() -> {
                try {
                    Dialogues.erreur(null, erreur);
                } finally {
                    ERREUR_AFFICHEE.set(false);
                }
            });
        }
    }
}
