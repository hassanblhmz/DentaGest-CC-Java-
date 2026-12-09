package ma.emsi.dentagest.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;
import java.awt.Point;
import java.awt.Toolkit;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

import javax.swing.BorderFactory;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JWindow;
import javax.swing.Timer;

/**
 * Petite fenêtre de notification affichée en bas à droite de la fenêtre
 * principale (alerte d'un rendez-vous imminent, EF-13). Elle ne prend pas
 * le focus, ne bloque pas le travail en cours et se ferme d'elle-même après
 * une minute, ou d'un clic.
 */
final class Notification extends JWindow {

    private static final long serialVersionUID = 1L;

    private static final int DUREE_AFFICHAGE_MS = 60_000;
    private static final int MARGE = 16;
    /** Décalage vertical entre deux notifications affichées en même temps. */
    private static int empilement;

    private Notification(JFrame proprietaire, String titre, String message) {
        super(proprietaire);
        setFocusableWindowState(false);

        JLabel etiquetteTitre = new JLabel(titre);
        etiquetteTitre.setFont(Theme.police(Font.BOLD, 13f));
        etiquetteTitre.setForeground(Color.WHITE);
        JLabel etiquetteMessage = new JLabel("<html>" + Dialogues.echapper(message).replace("\n", "<br>") + "</html>");
        etiquetteMessage.setForeground(Color.WHITE);
        JLabel fermer = new JLabel("Cliquer pour fermer");
        fermer.setFont(Theme.police(Font.PLAIN, 10f));
        fermer.setForeground(new Color(0xCFE8EE));

        JPanel contenu = new JPanel(new BorderLayout(0, 6));
        contenu.setBackground(Theme.PRIMAIRE);
        contenu.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(Theme.PRIMAIRE_APPUI),
                BorderFactory.createEmptyBorder(12, 16, 10, 16)));
        contenu.add(etiquetteTitre, BorderLayout.NORTH);
        contenu.add(etiquetteMessage, BorderLayout.CENTER);
        contenu.add(fermer, BorderLayout.SOUTH);
        setContentPane(contenu);
        pack();
        setSize(Math.max(getWidth(), 320), getHeight());

        contenu.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent evenement) {
                fermer();
            }
        });
        Timer minuterie = new Timer(DUREE_AFFICHAGE_MS, evenement -> fermer());
        minuterie.setRepeats(false);
        minuterie.start();
    }

    /** Affiche une notification ; doit être appelée sur le thread graphique. */
    static void afficher(JFrame proprietaire, String titre, String message) {
        Notification notification = new Notification(proprietaire, titre, message);
        Point origine = proprietaire.getLocationOnScreen();
        int x = origine.x + proprietaire.getWidth() - notification.getWidth() - MARGE;
        int y = origine.y + proprietaire.getHeight() - notification.getHeight() - MARGE - empilement;
        empilement += notification.getHeight() + 8;
        notification.setLocation(x, y);
        notification.setVisible(true);
        Toolkit.getDefaultToolkit().beep();
    }

    private void fermer() {
        if (isDisplayable()) {
            empilement = Math.max(0, empilement - getHeight() - 8);
            dispose();
        }
    }
}
