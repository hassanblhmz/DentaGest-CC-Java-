package ma.emsi.dentagest.ui;

import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.HashMap;
import java.util.Map;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.border.Border;

/**
 * Panneau de formulaire : une ligne « libellé + champ » par donnée, les
 * champs obligatoires marqués d'un astérisque rouge, et une zone de message
 * en bas pour signaler les erreurs de saisie.
 *
 * <p>Chaque champ est enregistré sous un nom. Quand un service refuse la
 * saisie avec une {@code ValidationException} portant ce nom,
 * {@link #signaler(String, String)} encadre le champ en rouge, lui donne le
 * focus et affiche le message.</p>
 */
final class Formulaire extends JPanel {

    private static final long serialVersionUID = 1L;

    private static final String ASTERISQUE = " <font color='#B42318'>*</font>";

    private final Map<String, JComponent> champs = new HashMap<>();
    private final Map<JComponent, Border> borduresNormales = new HashMap<>();
    private final JTextArea message = Theme.zoneMessage(2, 30);
    private int ligne;

    Formulaire() {
        super(new GridBagLayout());
        setOpaque(false);
    }

    /**
     * Ajoute une ligne au formulaire.
     *
     * @param nom         nom du champ, celui que portent les erreurs de validation
     * @param libelle     texte affiché devant le champ
     * @param obligatoire ajoute l'astérisque des champs obligatoires
     * @return le champ, pour enchaîner
     */
    <C extends JComponent> C ajouter(String nom, String libelle, boolean obligatoire, C champ) {
        JLabel etiquette = new JLabel("<html>" + Dialogues.echapper(libelle) + (obligatoire ? ASTERISQUE : "")
                + "</html>");
        etiquette.setLabelFor(champ);

        GridBagConstraints c = new GridBagConstraints();
        c.gridy = ligne;
        c.gridx = 0;
        c.anchor = GridBagConstraints.LINE_START;
        c.insets = new Insets(5, 0, 5, 12);
        add(etiquette, c);

        // Bordure extérieure d'un pixel, invisible en temps normal et rouge en cas d'erreur :
        // comme elle a toujours la même épaisseur, signaler une erreur ne déplace rien.
        Border normale = BorderFactory.createCompoundBorder(
                BorderFactory.createEmptyBorder(1, 1, 1, 1), champ.getBorder());
        champ.setBorder(normale);
        borduresNormales.put(champ, normale);
        champs.put(nom, champ);

        c.gridx = 1;
        c.weightx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.insets = new Insets(5, 0, 5, 0);
        add(champ, c);
        ligne++;
        return champ;
    }

    /** Ajoute, sous le dernier champ, une ligne d'aide en texte discret. */
    void ajouterAide(String texte) {
        JLabel aide = Theme.texteDiscret(texte);
        aide.setFont(Theme.police(java.awt.Font.PLAIN, 11f));
        GridBagConstraints c = new GridBagConstraints();
        c.gridy = ligne++;
        c.gridx = 1;
        c.anchor = GridBagConstraints.LINE_START;
        c.insets = new Insets(0, 2, 6, 0);
        add(aide, c);
    }

    /** Termine le formulaire : légende des champs obligatoires et zone de message. */
    void terminer(boolean avecLegende) {
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.gridwidth = 2;
        c.anchor = GridBagConstraints.LINE_START;
        c.fill = GridBagConstraints.HORIZONTAL;
        if (avecLegende) {
            JLabel legende = new JLabel("<html><font color='#B42318'>*</font> champ obligatoire</html>");
            legende.setForeground(Theme.TEXTE_DISCRET);
            legende.setFont(Theme.police(java.awt.Font.PLAIN, 11f));
            c.gridy = ligne++;
            c.insets = new Insets(6, 0, 0, 0);
            add(legende, c);
        }
        c.gridy = ligne++;
        c.insets = new Insets(8, 0, 0, 0);
        add(message, c);
    }

    /**
     * Signale une erreur de saisie.
     *
     * @param nomChamp champ à mettre en évidence, ou {@code null} si l'erreur est générale
     */
    void signaler(String nomChamp, String texte) {
        effacerErreur();
        message.setText(texte);
        JComponent champ = nomChamp == null ? null : champs.get(nomChamp);
        if (champ != null) {
            Border normale = borduresNormales.get(champ);
            Border interieure = normale instanceof javax.swing.border.CompoundBorder composee
                    ? composee.getInsideBorder() : normale;
            champ.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(Theme.ERREUR, 1), interieure));
            champ.requestFocusInWindow();
        }
    }

    /** Retire le message et l'encadrement rouge. */
    void effacerErreur() {
        message.setText("");
        borduresNormales.forEach(JComponent::setBorder);
    }
}
