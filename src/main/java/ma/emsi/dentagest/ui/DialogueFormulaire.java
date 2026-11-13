package ma.emsi.dentagest.ui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.FlowLayout;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.util.Optional;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

import ma.emsi.dentagest.exception.MetierException;
import ma.emsi.dentagest.exception.ValidationException;

/**
 * Base des boîtes de dialogue de saisie : un {@link Formulaire}, un bouton
 * de validation et un bouton « Annuler ».
 *
 * <p>La classe applique le patron « méthode gabarit » : elle gère tout le
 * déroulement commun (enregistrement en tâche de fond, boutons désactivés
 * pendant le traitement, affichage des erreurs dans le formulaire,
 * fermeture en cas de succès) et laisse à chaque sous-classe le soin de
 * décrire ses champs et son enregistrement, dans
 * {@link #preparerEnregistrement()}.</p>
 *
 * @param <T> type du résultat produit par l'enregistrement
 */
abstract class DialogueFormulaire<T> extends JDialog {

    private static final long serialVersionUID = 1L;

    protected final Formulaire formulaire = new Formulaire();

    private final JButton boutonValider;
    private final JButton boutonAnnuler = new JButton("Annuler");
    private transient T resultat;

    protected DialogueFormulaire(Component parent, String titre, String libelleValider) {
        super(fenetreDe(parent), titre, ModalityType.APPLICATION_MODAL);
        this.boutonValider = Theme.boutonPrincipal(libelleValider);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        boutonValider.addActionListener(evenement -> valider());
        boutonAnnuler.addActionListener(evenement -> dispose());
        // Entrée valide, Échap annule
        getRootPane().setDefaultButton(boutonValider);
        getRootPane().registerKeyboardAction(evenement -> dispose(),
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);
    }

    private static Window fenetreDe(Component parent) {
        if (parent == null) {
            return null;
        }
        return parent instanceof Window fenetre ? fenetre : SwingUtilities.getWindowAncestor(parent);
    }

    /**
     * À appeler à la fin du constructeur de la sous-classe, une fois les
     * champs ajoutés au formulaire : met en page et dimensionne la boîte.
     *
     * @param avecLegende affiche la légende « * champ obligatoire »
     */
    protected final void terminerConstruction(boolean avecLegende) {
        formulaire.terminer(avecLegende);

        JPanel boutons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        boutons.add(boutonAnnuler);
        boutons.add(boutonValider);

        JPanel contenu = new JPanel(new BorderLayout(0, 12));
        contenu.setBorder(BorderFactory.createEmptyBorder(18, 20, 16, 20));
        contenu.add(formulaire, BorderLayout.CENTER);
        contenu.add(boutons, BorderLayout.SOUTH);
        setContentPane(contenu);

        pack();
        setResizable(false);
        setLocationRelativeTo(getOwner());
    }

    /**
     * Lit les champs et retourne le traitement d'enregistrement. La méthode
     * est appelée dans le thread graphique ; le traitement retourné est
     * ensuite exécuté en arrière-plan et ne doit donc plus toucher aux
     * composants.
     */
    protected abstract TacheFond.Tache<T> preparerEnregistrement();

    /**
     * Nom du champ à mettre en évidence pour une erreur métier. Par défaut,
     * celui que porte une {@link ValidationException}.
     */
    protected String champEnErreur(MetierException erreur) {
        return erreur instanceof ValidationException validation ? validation.getChamp() : null;
    }

    /**
     * Affiche la boîte de dialogue et attend sa fermeture.
     *
     * @return le résultat de l'enregistrement, ou vide si l'utilisateur a annulé
     */
    final Optional<T> afficher() {
        setVisible(true); // bloquant : la boîte est modale
        return Optional.ofNullable(resultat);
    }

    private void valider() {
        formulaire.effacerErreur();
        TacheFond.Tache<T> enregistrement = preparerEnregistrement();
        occuper(true);
        TacheFond.lancer(enregistrement,
                valeur -> {
                    resultat = valeur;
                    dispose();
                },
                erreur -> {
                    occuper(false);
                    if (erreur instanceof MetierException metier) {
                        // erreur de saisie ou règle de gestion : on reste dans le formulaire pour corriger
                        formulaire.signaler(champEnErreur(metier), metier.getMessage());
                    } else {
                        Dialogues.erreur(this, erreur);
                    }
                });
    }

    /** Pendant l'enregistrement, les boutons sont désactivés pour éviter une double validation. */
    private void occuper(boolean occupe) {
        boutonValider.setEnabled(!occupe);
        boutonAnnuler.setEnabled(!occupe);
        setCursor(occupe ? Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR) : Cursor.getDefaultCursor());
    }
}
