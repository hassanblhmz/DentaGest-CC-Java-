package ma.emsi.dentagest.ui;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.logging.Level;
import java.util.logging.Logger;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JTextArea;
import javax.swing.UIManager;
import javax.swing.border.Border;

/**
 * Charte graphique de l'application : couleurs, polices et fabriques de
 * composants. Tous les écrans s'y réfèrent pour garder une présentation
 * homogène.
 */
public final class Theme {

    private static final Logger JOURNAL = Logger.getLogger(Theme.class.getName());

    public static final Color PRIMAIRE = new Color(0x0E7490);
    public static final Color PRIMAIRE_SURVOL = new Color(0x0B5E75);
    public static final Color PRIMAIRE_APPUI = new Color(0x094B5E);
    public static final Color DESACTIVE = new Color(0x9FB0B7);

    public static final Color MENU_FOND = new Color(0x0F2A33);
    public static final Color MENU_SURVOL = new Color(0x1B3F4B);
    public static final Color MENU_TEXTE = new Color(0xD6E4E9);

    public static final Color FOND = new Color(0xF3F6F8);
    public static final Color CARTE = Color.WHITE;
    public static final Color BORDURE = new Color(0xD3DCE1);
    public static final Color TEXTE = new Color(0x1C2B31);
    public static final Color TEXTE_DISCRET = new Color(0x5B6B73);
    public static final Color ERREUR = new Color(0xB42318);
    public static final Color SUCCES = new Color(0x18794E);

    private static Image icone;

    private Theme() {
        // classe utilitaire : pas d'instance
    }

    /**
     * Installe l'apparence native du système (Windows, GTK sous Linux). En
     * cas d'échec, Swing garde son apparence par défaut : l'application
     * reste utilisable.
     */
    public static void installer() {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (ReflectiveOperationException | javax.swing.UnsupportedLookAndFeelException e) {
            JOURNAL.log(Level.WARNING, "Apparence du système indisponible, apparence par défaut conservée", e);
        }
    }

    /** Police de base de l'interface, dans le style et la taille demandés. */
    public static Font police(int style, float taille) {
        Font base = UIManager.getFont("Label.font");
        if (base == null) {
            base = new Font(Font.SANS_SERIF, Font.PLAIN, 12);
        }
        return base.deriveFont(style, taille);
    }

    /** Titre d'écran. */
    public static JLabel titre(String texte) {
        JLabel label = new JLabel(texte);
        label.setFont(police(Font.BOLD, 20f));
        label.setForeground(TEXTE);
        return label;
    }

    /** Texte secondaire, plus discret. */
    public static JLabel texteDiscret(String texte) {
        JLabel label = new JLabel(texte);
        label.setForeground(TEXTE_DISCRET);
        return label;
    }

    /** Bouton de l'action principale d'un écran (couleur de la charte). */
    public static JButton boutonPrincipal(String texte) {
        return new BoutonPrincipal(texte);
    }

    /** Bordure d'un bloc « carte » : filet gris et marge intérieure. */
    public static Border bordureCarte(int marge) {
        return BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDURE),
                BorderFactory.createEmptyBorder(marge, marge, marge, marge));
    }

    /**
     * Zone de message sur plusieurs lignes avec retour à la ligne
     * automatique. Sa taille est fixée à l'avance : l'affichage d'un message
     * ne déplace pas les autres composants.
     */
    public static JTextArea zoneMessage(int lignes, int colonnes) {
        JTextArea zone = new JTextArea(lignes, colonnes);
        zone.setEditable(false);
        zone.setFocusable(false);
        zone.setOpaque(false);
        zone.setLineWrap(true);
        zone.setWrapStyleWord(true);
        zone.setFont(police(Font.PLAIN, 12f));
        zone.setForeground(ERREUR);
        zone.setBorder(null);
        return zone;
    }

    /** Active le lissage des formes et du texte pour un dessin personnalisé. */
    public static void lisser(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    }

    /** Icône des fenêtres : un carré arrondi aux couleurs de l'application, marqué « D ». */
    public static synchronized Image icone() {
        if (icone == null) {
            int taille = 64;
            BufferedImage image = new BufferedImage(taille, taille, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = image.createGraphics();
            lisser(g);
            g.setColor(PRIMAIRE);
            g.fillRoundRect(2, 2, taille - 4, taille - 4, 18, 18);
            g.setColor(Color.WHITE);
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 40));
            int largeurLettre = g.getFontMetrics().stringWidth("D");
            int ligneDeBase = (taille - g.getFontMetrics().getHeight()) / 2 + g.getFontMetrics().getAscent();
            g.drawString("D", (taille - largeurLettre) / 2, ligneDeBase);
            g.dispose();
            icone = image;
        }
        return icone;
    }
}
