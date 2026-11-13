package ma.emsi.dentagest.ui;

import java.awt.Component;
import java.util.logging.Level;
import java.util.logging.Logger;

import javax.swing.JOptionPane;

import ma.emsi.dentagest.exception.DaoException;
import ma.emsi.dentagest.exception.MetierException;

/**
 * Boîtes de dialogue standard : erreurs, informations et confirmations. Les
 * erreurs sont présentées avec un message compréhensible, sans détail
 * technique, et n'interrompent jamais l'application.
 */
public final class Dialogues {

    private static final Logger JOURNAL = Logger.getLogger(Dialogues.class.getName());

    /** Largeur du texte des boîtes de dialogue, pour un retour à la ligne automatique. */
    private static final int LARGEUR_TEXTE = 330;

    private Dialogues() {
        // classe utilitaire : pas d'instance
    }

    /**
     * Affiche l'erreur de façon adaptée à sa nature :
     * <ul>
     *   <li>erreur métier : le message de la règle non respectée ;</li>
     *   <li>erreur d'accès à la base : un message d'aide, le détail technique va dans le journal ;</li>
     *   <li>erreur imprévue : un message générique, le détail va dans le journal.</li>
     * </ul>
     */
    public static void erreur(Component parent, Throwable erreur) {
        if (erreur instanceof MetierException) {
            JOptionPane.showMessageDialog(parent, miseEnForme(erreur.getMessage()),
                    "Opération impossible", JOptionPane.WARNING_MESSAGE);
        } else if (erreur instanceof DaoException) {
            JOURNAL.log(Level.SEVERE, "Erreur d'accès à la base de données", erreur);
            JOptionPane.showMessageDialog(parent, miseEnForme(erreur.getMessage()),
                    "Base de données", JOptionPane.ERROR_MESSAGE);
        } else {
            JOURNAL.log(Level.SEVERE, "Erreur imprévue", erreur);
            JOptionPane.showMessageDialog(parent,
                    miseEnForme("Une erreur inattendue s'est produite. L'opération n'a pas été effectuée ; "
                            + "vous pouvez continuer à utiliser l'application."),
                    "Erreur", JOptionPane.ERROR_MESSAGE);
        }
    }

    /** Affiche un message d'information. */
    public static void information(Component parent, String message) {
        JOptionPane.showMessageDialog(parent, miseEnForme(message), "DentaGest", JOptionPane.INFORMATION_MESSAGE);
    }

    /**
     * Demande une confirmation avant une action sensible.
     *
     * @return {@code true} si l'utilisateur a répondu « Oui »
     */
    public static boolean confirmer(Component parent, String question) {
        int reponse = JOptionPane.showConfirmDialog(parent, miseEnForme(question), "Confirmation",
                JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
        return reponse == JOptionPane.YES_OPTION;
    }

    /** Met le message en HTML à largeur fixe pour que les longues phrases passent à la ligne. */
    private static String miseEnForme(String message) {
        String texte = message == null || message.isBlank() ? "Erreur inconnue." : message;
        return "<html><body style='width: " + LARGEUR_TEXTE + "px'>" + echapper(texte).replace("\n", "<br>")
                + "</body></html>";
    }

    /** Neutralise les caractères spéciaux HTML : un message ne doit pas être interprété comme du balisage. */
    static String echapper(String texte) {
        return texte.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
