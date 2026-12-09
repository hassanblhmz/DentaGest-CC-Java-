package ma.emsi.dentagest.ui;

import java.awt.BorderLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;

import ma.emsi.dentagest.ContexteApplication;
import ma.emsi.dentagest.model.Fonctionnalite;
import ma.emsi.dentagest.model.NiveauAcces;
import ma.emsi.dentagest.model.RendezVous;
import ma.emsi.dentagest.model.Utilisateur;
import ma.emsi.dentagest.util.Formats;

/**
 * Écran d'accueil : message de bienvenue, liste des rendez-vous du jour
 * (EF-13, pour les profils qui ont accès aux rendez-vous) et rappel des
 * fonctions auxquelles le profil de l'utilisateur donne accès.
 */
final class PanneauAccueil extends JPanel {

    private static final long serialVersionUID = 1L;

    private static final DateTimeFormatter FORMAT_DATE =
            DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.FRENCH);

    PanneauAccueil(ContexteApplication contexte, Utilisateur utilisateur) {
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

        add(entete, BorderLayout.NORTH);

        JPanel droits = new JPanel(new BorderLayout());
        droits.setOpaque(false);
        // placée au nord : la carte garde sa hauteur naturelle au lieu de s'étirer
        droits.add(construireCarteDroits(utilisateur), BorderLayout.NORTH);

        if (utilisateur.peutAcceder(Fonctionnalite.RENDEZ_VOUS)) {
            JPanel centre = new JPanel(new BorderLayout(18, 0));
            centre.setOpaque(false);
            centre.add(construireRendezVousDuJour(contexte, utilisateur), BorderLayout.CENTER);
            centre.add(droits, BorderLayout.EAST);
            add(centre, BorderLayout.CENTER);
        } else {
            add(droits, BorderLayout.CENTER);
        }
    }

    /** Rendez-vous du jour, chargés en tâche de fond à l'ouverture de l'application (EF-13). */
    private static JPanel construireRendezVousDuJour(ContexteApplication contexte, Utilisateur utilisateur) {
        boolean tousLesDentistes = !utilisateur.niveau(Fonctionnalite.RENDEZ_VOUS).estLimiteAuxDonneesPersonnelles();
        ModeleTable<RendezVous> modele = new ModeleTable<>(List.of(
                ModeleTable.colonne("Heure", String.class, rdv -> Formats.heure(rdv.getDateHeure())),
                ModeleTable.colonne("Patient", String.class, rdv -> rdv.getPatient().getNomComplet()),
                ModeleTable.colonne("Téléphone", String.class, rdv -> rdv.getPatient().getTelephone()),
                ModeleTable.colonne("Dentiste", String.class, rdv -> rdv.getDentiste().getNomComplet()),
                ModeleTable.colonne("Motif", String.class, RendezVous::getMotif),
                ModeleTable.colonne("Statut", String.class, rdv -> rdv.getStatut().getLibelle())));
        JTable table = Ecrans.table(modele);
        Ecrans.largeurs(table, 62, 150, 100, 140, 200, 90);
        table.getColumnModel().getColumn(0).setMinWidth(56);
        if (!tousLesDentistes) {
            table.removeColumn(table.getColumnModel().getColumn(3));
        }

        JLabel titre = new JLabel("Rendez-vous du jour");
        titre.setFont(Theme.police(Font.BOLD, 14f));
        titre.setForeground(Theme.TEXTE);
        JLabel resume = Theme.texteDiscret("Chargement…");
        JPanel entete = new JPanel(new BorderLayout());
        entete.setOpaque(false);
        entete.add(titre, BorderLayout.WEST);
        entete.add(resume, BorderLayout.EAST);

        JPanel carte = new JPanel(new BorderLayout(0, 10));
        carte.setBackground(Theme.CARTE);
        carte.setBorder(Theme.bordureCarte(18));
        carte.add(entete, BorderLayout.NORTH);
        carte.add(Ecrans.defilement(table), BorderLayout.CENTER);

        TacheFond.lancer(() -> contexte.rendezVous().duJour(LocalDate.now()), rendezVous -> {
            modele.definir(rendezVous);
            long actifs = rendezVous.stream().filter(rdv -> rdv.getStatut().occupeLeCreneau()).count();
            resume.setText(actifs == 0 ? "Aucun rendez-vous aujourd'hui"
                    : actifs + " rendez-vous" + (tousLesDentistes ? " au cabinet" : " dans votre agenda"));
        }, erreur -> {
            resume.setText(" ");
            Dialogues.erreur(carte, erreur);
        });
        return carte;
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
