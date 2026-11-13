package ma.emsi.dentagest.ui;

import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;

import javax.swing.JLabel;
import javax.swing.JPanel;

import ma.emsi.dentagest.model.Fonctionnalite;
import ma.emsi.dentagest.model.NiveauAcces;

/**
 * Écran d'attente d'un module qui n'est pas encore développé. Il rappelle le
 * niveau d'accès de l'utilisateur à la fonction, ce qui permet de vérifier
 * dès maintenant le menu et le tableau des droits.
 */
final class PanneauModuleAVenir extends JPanel {

    private static final long serialVersionUID = 1L;

    PanneauModuleAVenir(Fonctionnalite fonctionnalite, NiveauAcces niveau) {
        super(new GridBagLayout());
        setBackground(Theme.FOND);

        JPanel carte = new JPanel(new GridBagLayout());
        carte.setBackground(Theme.CARTE);
        carte.setBorder(Theme.bordureCarte(28));

        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.gridy = 0;
        c.anchor = GridBagConstraints.LINE_START;
        c.insets = new Insets(0, 0, 10, 0);
        carte.add(Theme.titre(fonctionnalite.getDescription()), c);

        c.gridy++;
        c.insets = new Insets(0, 0, 14, 0);
        carte.add(Theme.texteDiscret("Ce module n'est pas encore disponible dans cette version."), c);

        c.gridy++;
        c.insets = new Insets(0, 0, 0, 0);
        JLabel acces = new JLabel("Votre niveau d'accès : " + niveau.getLibelle().toLowerCase(java.util.Locale.FRENCH));
        acces.setForeground(Theme.TEXTE);
        carte.add(acces, c);

        add(carte, new GridBagConstraints());
    }
}
