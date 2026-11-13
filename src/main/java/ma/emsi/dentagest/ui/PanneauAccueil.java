package ma.emsi.dentagest.ui;

import java.awt.BorderLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;

import ma.emsi.dentagest.model.Fonctionnalite;
import ma.emsi.dentagest.model.NiveauAcces;
import ma.emsi.dentagest.model.Utilisateur;

/**
 * Écran d'accueil : message de bienvenue et rappel des fonctions auxquelles
 * le profil de l'utilisateur donne accès.
 */
final class PanneauAccueil extends JPanel {

    private static final long serialVersionUID = 1L;

    private static final DateTimeFormatter FORMAT_DATE =
            DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.FRENCH);

    PanneauAccueil(Utilisateur utilisateur) {
        super(new BorderLayout());
        setBackground(Theme.FOND);
        setBorder(BorderFactory.createEmptyBorder(24, 28, 24, 28));

        JLabel bienvenue = Theme.titre("Bonjour, " + utilisateur.getNomComplet());
        String date = LocalDate.now().format(FORMAT_DATE);
        JLabel sousTitre = Theme.texteDiscret(majusculeInitiale(date) + "  ·  profil "
                + utilisateur.getProfil().getLibelle());

        JPanel entete = new JPanel();
        entete.setLayout(new BoxLayout(entete, BoxLayout.Y_AXIS));
        entete.setOpaque(false);
        entete.add(bienvenue);
        entete.add(Box.createVerticalStrut(4));
        entete.add(sousTitre);
        entete.add(Box.createVerticalStrut(20));

        JPanel haut = new JPanel(new BorderLayout());
        haut.setOpaque(false);
        haut.add(entete, BorderLayout.NORTH);
        haut.add(construireCarteDroits(utilisateur), BorderLayout.CENTER);

        // placé au nord : la carte garde sa hauteur naturelle au lieu de s'étirer
        add(haut, BorderLayout.NORTH);
    }

    /** Tableau des droits du profil : une ligne par fonction du cahier des charges. */
    private static JPanel construireCarteDroits(Utilisateur utilisateur) {
        JPanel carte = new JPanel(new GridBagLayout());
        carte.setBackground(Theme.CARTE);
        carte.setBorder(Theme.bordureCarte(18));

        GridBagConstraints c = new GridBagConstraints();
        c.anchor = GridBagConstraints.LINE_START;
        c.gridy = 0;
        c.gridx = 0;
        c.gridwidth = 2;
        c.insets = new Insets(0, 0, 12, 0);
        JLabel titre = new JLabel("Vos droits d'accès");
        titre.setFont(Theme.police(Font.BOLD, 14f));
        titre.setForeground(Theme.TEXTE);
        carte.add(titre, c);

        c.gridwidth = 1;
        for (Fonctionnalite fonctionnalite : Fonctionnalite.values()) {
            NiveauAcces niveau = utilisateur.niveau(fonctionnalite);
            c.gridy++;

            c.gridx = 0;
            c.weightx = 0;
            c.insets = new Insets(4, 0, 4, 40);
            JLabel libelle = new JLabel(fonctionnalite.getDescription());
            libelle.setForeground(niveau.estAutorise() ? Theme.TEXTE : Theme.TEXTE_DISCRET);
            carte.add(libelle, c);

            c.gridx = 1;
            c.weightx = 1;
            c.insets = new Insets(4, 0, 4, 0);
            JLabel acces = new JLabel(niveau.getLibelle());
            acces.setFont(Theme.police(niveau.estAutorise() ? Font.BOLD : Font.PLAIN, 12f));
            acces.setForeground(couleur(niveau));
            carte.add(acces, c);
        }
        return carte;
    }

    private static java.awt.Color couleur(NiveauAcces niveau) {
        return switch (niveau) {
            case AUCUN -> Theme.TEXTE_DISCRET;
            case COMPLET, PERSONNEL -> Theme.SUCCES;
            case CONSULTATION, IMPRESSION -> Theme.PRIMAIRE;
        };
    }

    private static String majusculeInitiale(String texte) {
        return texte.isEmpty() ? texte : texte.substring(0, 1).toUpperCase(Locale.FRENCH) + texte.substring(1);
    }
}
