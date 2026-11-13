package ma.emsi.dentagest.ui;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;

import javax.swing.BorderFactory;
import javax.swing.JToggleButton;

/**
 * Entrée du menu latéral : un bouton à deux états (sélectionné ou non),
 * dessiné aux couleurs de l'application.
 */
final class BoutonNavigation extends JToggleButton {

    private static final long serialVersionUID = 1L;

    private static final int HAUTEUR = 40;
    private static final int MARGE_GAUCHE = 20;
    private static final int LARGEUR_REPERE = 4;

    BoutonNavigation(String texte) {
        super(texte);
        setContentAreaFilled(false);
        setBorderPainted(false);
        setFocusPainted(false);
        setOpaque(false);
        setRolloverEnabled(true);
        setFont(Theme.police(Font.PLAIN, 13f));
        setBorder(BorderFactory.createEmptyBorder(0, MARGE_GAUCHE, 0, 12));
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(super.getPreferredSize().width + MARGE_GAUCHE, HAUTEUR);
    }

    @Override
    public Dimension getMaximumSize() {
        // occupe toute la largeur du menu, mais garde sa hauteur
        return new Dimension(Integer.MAX_VALUE, HAUTEUR);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            Theme.lisser(g);
            int largeur = getWidth();
            int hauteur = getHeight();

            if (isSelected()) {
                g.setColor(Theme.MENU_SURVOL);
                g.fillRect(0, 0, largeur, hauteur);
                // repère vertical à gauche de l'entrée sélectionnée
                g.setColor(Theme.PRIMAIRE);
                g.fillRect(0, 0, LARGEUR_REPERE, hauteur);
            } else if (getModel().isRollover()) {
                g.setColor(Theme.MENU_SURVOL);
                g.fillRect(0, 0, largeur, hauteur);
            }
            if (isFocusOwner()) {
                g.setColor(new Color(255, 255, 255, 90));
                g.drawRect(LARGEUR_REPERE + 2, 3, largeur - LARGEUR_REPERE - 6, hauteur - 7);
            }

            g.setFont(isSelected() ? getFont().deriveFont(Font.BOLD) : getFont());
            g.setColor(isSelected() ? Color.WHITE : Theme.MENU_TEXTE);
            FontMetrics metriques = g.getFontMetrics();
            int y = (hauteur - metriques.getHeight()) / 2 + metriques.getAscent();
            g.drawString(getText(), MARGE_GAUCHE, y);
        } finally {
            g.dispose();
        }
    }
}
