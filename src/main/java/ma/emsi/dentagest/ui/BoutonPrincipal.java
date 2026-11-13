package ma.emsi.dentagest.ui;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;

import javax.swing.BorderFactory;
import javax.swing.JButton;

/**
 * Bouton de l'action principale, dessiné aux couleurs de l'application. Le
 * dessin est fait ici plutôt que par le thème du système, pour un rendu
 * identique sous Windows et Linux.
 */
final class BoutonPrincipal extends JButton {

    private static final long serialVersionUID = 1L;

    private static final int ARRONDI = 8;

    BoutonPrincipal(String texte) {
        super(texte);
        setContentAreaFilled(false);
        setBorderPainted(false);
        setFocusPainted(false);
        setOpaque(false);
        setRolloverEnabled(true);
        setForeground(Color.WHITE);
        setFont(Theme.police(Font.BOLD, 13f));
        setBorder(BorderFactory.createEmptyBorder(8, 20, 8, 20));
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            Theme.lisser(g);
            int largeur = getWidth();
            int hauteur = getHeight();

            // fond : la couleur suit l'état du bouton
            g.setColor(couleurDeFond());
            g.fillRoundRect(0, 0, largeur, hauteur, ARRONDI, ARRONDI);

            // contour intérieur quand le bouton a le focus clavier
            if (isFocusOwner()) {
                g.setColor(new Color(255, 255, 255, 170));
                g.drawRoundRect(2, 2, largeur - 5, hauteur - 5, ARRONDI - 2, ARRONDI - 2);
            }

            // texte centré
            g.setFont(getFont());
            g.setColor(getForeground());
            FontMetrics metriques = g.getFontMetrics();
            int x = (largeur - metriques.stringWidth(getText())) / 2;
            int y = (hauteur - metriques.getHeight()) / 2 + metriques.getAscent();
            g.drawString(getText(), x, y);
        } finally {
            g.dispose();
        }
    }

    private Color couleurDeFond() {
        if (!isEnabled()) {
            return Theme.DESACTIVE;
        }
        if (getModel().isPressed()) {
            return Theme.PRIMAIRE_APPUI;
        }
        return getModel().isRollover() ? Theme.PRIMAIRE_SURVOL : Theme.PRIMAIRE;
    }
}
