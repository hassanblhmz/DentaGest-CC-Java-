package ma.emsi.dentagest.ui;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;

import ma.emsi.dentagest.ContexteApplication;
import ma.emsi.dentagest.model.Fonctionnalite;
import ma.emsi.dentagest.model.NiveauAcces;
import ma.emsi.dentagest.model.Utilisateur;

/**
 * Fenêtre principale : un bandeau avec l'utilisateur connecté, un menu
 * latéral et la zone de travail.
 *
 * <p>Le menu est construit à partir du tableau des droits : une entrée
 * n'apparaît que si le profil de l'utilisateur a accès à la fonctionnalité
 * (section 4 du cahier des charges). Les écrans sont créés à la demande, la
 * première fois qu'on les ouvre.</p>
 */
public final class FenetrePrincipale extends JFrame {

    private static final long serialVersionUID = 1L;

    private static final String ECRAN_ACCUEIL = "ACCUEIL";

    /**
     * Fonctionnalités proposées dans le menu, dans l'ordre d'affichage.
     * L'historique médical n'y figure pas : ce n'est pas un écran mais une
     * partie du dossier patient, réservée au dentiste.
     */
    private static final List<Fonctionnalite> MENU = List.of(
            Fonctionnalite.PATIENTS,
            Fonctionnalite.RENDEZ_VOUS,
            Fonctionnalite.CONSULTATIONS,
            Fonctionnalite.DOCUMENTS,
            Fonctionnalite.FACTURATION,
            Fonctionnalite.CATALOGUE_ACTES,
            Fonctionnalite.TABLEAU_DE_BORD,
            Fonctionnalite.UTILISATEURS);

    private final transient ContexteApplication contexte;
    private final transient Utilisateur utilisateur;

    private final CardLayout pile = new CardLayout();
    private final JPanel zoneDeTravail = new JPanel(pile);
    private final Set<String> ecransCrees = new HashSet<>();
    private final JLabel etiquetteUtilisateur = new JLabel();

    public FenetrePrincipale(ContexteApplication contexte, Utilisateur utilisateur) {
        super("DentaGest");
        this.contexte = contexte;
        this.utilisateur = utilisateur;

        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setIconImage(Theme.icone());
        setLayout(new BorderLayout());
        add(construireBandeau(), BorderLayout.NORTH);
        add(construireMenu(), BorderLayout.WEST);
        zoneDeTravail.setBackground(Theme.FOND);
        add(zoneDeTravail, BorderLayout.CENTER);

        setMinimumSize(new Dimension(940, 600));
        setSize(1120, 700);
        setLocationRelativeTo(null);
    }

    // ------------------------------------------------------------------
    //  Bandeau supérieur
    // ------------------------------------------------------------------

    private JComponent construireBandeau() {
        JLabel nomApplication = new JLabel("DentaGest");
        nomApplication.setFont(Theme.police(Font.BOLD, 18f));
        nomApplication.setForeground(Color.WHITE);

        etiquetteUtilisateur.setForeground(Color.WHITE);
        actualiserEtiquetteUtilisateur();

        JButton boutonMotDePasse = new JButton("Changer de mot de passe");
        boutonMotDePasse.addActionListener(evenement -> changerMotDePasse());
        JButton boutonDeconnexion = new JButton("Se déconnecter");
        boutonDeconnexion.addActionListener(evenement -> seDeconnecter());

        JPanel droite = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        droite.setOpaque(false);
        droite.add(etiquetteUtilisateur);
        droite.add(Box.createHorizontalStrut(6));
        droite.add(boutonMotDePasse);
        droite.add(boutonDeconnexion);

        JPanel bandeau = new JPanel(new BorderLayout());
        bandeau.setBackground(Theme.PRIMAIRE);
        bandeau.setBorder(BorderFactory.createEmptyBorder(10, 20, 10, 12));
        bandeau.add(nomApplication, BorderLayout.WEST);
        bandeau.add(droite, BorderLayout.EAST);
        return bandeau;
    }

    private void actualiserEtiquetteUtilisateur() {
        Utilisateur connecte = utilisateurConnecte();
        etiquetteUtilisateur.setText(connecte.getNomComplet() + "  ·  " + connecte.getProfil().getLibelle());
        setTitle("DentaGest - " + connecte.getNomComplet());
    }

    /** L'utilisateur de la session ; l'administrateur peut avoir modifié sa propre fiche entre-temps. */
    private Utilisateur utilisateurConnecte() {
        Utilisateur enSession = contexte.session().getUtilisateur();
        return enSession != null ? enSession : utilisateur;
    }

    // ------------------------------------------------------------------
    //  Menu latéral et écrans
    // ------------------------------------------------------------------

    private JComponent construireMenu() {
        JPanel menu = new JPanel();
        menu.setLayout(new BoxLayout(menu, BoxLayout.Y_AXIS));
        menu.setBackground(Theme.MENU_FOND);
        menu.setBorder(BorderFactory.createEmptyBorder(12, 0, 12, 0));
        menu.setPreferredSize(new Dimension(210, 0));

        ButtonGroup groupe = new ButtonGroup();

        Supplier<JComponent> fabriqueAccueil = () -> new PanneauAccueil(utilisateurConnecte());
        BoutonNavigation accueil = ajouterEntree(menu, groupe, "Accueil", ECRAN_ACCUEIL, fabriqueAccueil);
        for (Fonctionnalite fonctionnalite : MENU) {
            NiveauAcces niveau = utilisateur.niveau(fonctionnalite);
            if (niveau.estAutorise()) {
                ajouterEntree(menu, groupe, fonctionnalite.getLibelle(), fonctionnalite.name(),
                        () -> creerEcran(fonctionnalite, niveau));
            }
        }
        menu.add(Box.createVerticalGlue());

        // l'application s'ouvre sur l'accueil
        accueil.setSelected(true);
        afficherEcran(ECRAN_ACCUEIL, fabriqueAccueil);
        return menu;
    }

    private BoutonNavigation ajouterEntree(JPanel menu, ButtonGroup groupe, String libelle, String cle,
                                           Supplier<JComponent> fabrique) {
        BoutonNavigation bouton = new BoutonNavigation(libelle);
        bouton.setAlignmentX(LEFT_ALIGNMENT);
        bouton.addActionListener(evenement -> afficherEcran(cle, fabrique));
        groupe.add(bouton);
        menu.add(bouton);
        return bouton;
    }

    /** Affiche un écran, en le créant s'il ne l'a pas encore été. */
    private void afficherEcran(String cle, Supplier<JComponent> fabrique) {
        if (ecransCrees.add(cle)) {
            zoneDeTravail.add(fabrique.get(), cle);
        }
        pile.show(zoneDeTravail, cle);
    }

    /** Associe à chaque fonctionnalité son écran. Les modules à venir affichent un écran d'attente. */
    private JComponent creerEcran(Fonctionnalite fonctionnalite, NiveauAcces niveau) {
        if (fonctionnalite == Fonctionnalite.UTILISATEURS) {
            return new PanneauUtilisateurs(contexte, this::actualiserEtiquetteUtilisateur);
        }
        return new PanneauModuleAVenir(fonctionnalite, niveau);
    }

    // ------------------------------------------------------------------
    //  Actions du bandeau (EF-03)
    // ------------------------------------------------------------------

    private void changerMotDePasse() {
        boolean change = DialogueMotDePasse.pourChangement(this, contexte).afficher().isPresent();
        if (change) {
            Dialogues.information(this, "Votre mot de passe a été modifié.");
        }
    }

    private void seDeconnecter() {
        if (!Dialogues.confirmer(this, "Voulez-vous vous déconnecter ?")) {
            return;
        }
        contexte.authentification().deconnecter();
        dispose();
        new FenetreConnexion(contexte).setVisible(true);
    }
}
