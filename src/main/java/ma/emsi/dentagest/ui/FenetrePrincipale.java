package ma.emsi.dentagest.ui;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.time.Duration;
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
import javax.swing.SwingUtilities;

import ma.emsi.dentagest.ContexteApplication;
import ma.emsi.dentagest.model.Fonctionnalite;
import ma.emsi.dentagest.model.NiveauAcces;
import ma.emsi.dentagest.model.RendezVous;
import ma.emsi.dentagest.model.Utilisateur;
import ma.emsi.dentagest.service.SurveillanceRendezVous;
import ma.emsi.dentagest.util.Formats;

/**
 * Fenêtre principale : un bandeau avec l'utilisateur connecté, un menu
 * latéral et la zone de travail.
 *
 * <p>Le menu est construit à partir du tableau des droits : une entrée
 * n'apparaît que si le profil de l'utilisateur a accès à la fonctionnalité
 * (section 4 du cahier des charges). Les écrans sont créés à la demande, la
 * première fois qu'on les ouvre.</p>
 *
 * <p>Pour les profils qui ont accès aux rendez-vous, une surveillance en
 * tâche de fond signale chaque rendez-vous 15 minutes avant son début
 * (EF-13), par une notification qui n'interrompt pas le travail en cours.</p>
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
    /** Alerte des rendez-vous imminents ; {@code null} si le profil n'a pas accès aux rendez-vous. */
    private transient SurveillanceRendezVous surveillance;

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

        setMinimumSize(new Dimension(1100, 680));
        setSize(1280, 780);
        setLocationRelativeTo(null);

        // l'alerte concerne ceux qui gèrent les rendez-vous : la secrétaire, et le dentiste pour son agenda
        if (utilisateur.niveau(Fonctionnalite.RENDEZ_VOUS).permetEcriture()) {
            surveillance = new SurveillanceRendezVous(contexte.rendezVous(),
                    // appelé depuis le thread de surveillance : on repasse sur le thread graphique
                    rdv -> SwingUtilities.invokeLater(() -> alerter(rdv)), Duration.ofSeconds(30));
            addWindowListener(new WindowAdapter() {
                @Override
                public void windowOpened(WindowEvent evenement) {
                    surveillance.demarrer();
                }
            });
        }
    }

    /** Notification d'un rendez-vous qui commence dans moins de 15 minutes (EF-13). */
    private void alerter(RendezVous rdv) {
        if (!isDisplayable()) {
            return;
        }
        long minutes = Math.max(0, Duration.between(java.time.LocalDateTime.now(), rdv.getDateHeure()).toMinutes());
        Notification.afficher(this, "Rendez-vous " + (minutes == 0 ? "maintenant" : "dans " + minutes + " min"),
                Formats.heure(rdv.getDateHeure()) + "  ·  " + rdv.getPatient().getNomComplet() + " ("
                        + rdv.getPatient().getNumeroDossier() + ")\n" + rdv.getMotif() + "  ·  "
                        + rdv.getDentiste().getNomComplet());
    }

    /** La surveillance des rendez-vous s'arrête avec la fenêtre (déconnexion ou fermeture). */
    @Override
    public void dispose() {
        if (surveillance != null) {
            surveillance.close();
        }
        super.dispose();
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

        Supplier<JComponent> fabriqueAccueil = () -> new PanneauAccueil(contexte, utilisateurConnecte());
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

    /** Associe à chaque fonctionnalité son écran, adapté au niveau d'accès de l'utilisateur. */
    private JComponent creerEcran(Fonctionnalite fonctionnalite, NiveauAcces niveau) {
        return switch (fonctionnalite) {
            case UTILISATEURS -> new PanneauUtilisateurs(contexte, this::actualiserEtiquetteUtilisateur);
            case PATIENTS -> new PanneauPatients(contexte, niveau);
            case RENDEZ_VOUS -> new PanneauRendezVous(contexte, niveau);
            case CONSULTATIONS -> new PanneauConsultations(contexte, niveau);
            case DOCUMENTS -> new PanneauDocuments(contexte, niveau);
            case FACTURATION -> new PanneauFacturation(contexte, niveau);
            case CATALOGUE_ACTES -> new PanneauCatalogue(contexte, niveau);
            case TABLEAU_DE_BORD -> new PanneauTableauDeBord(contexte, niveau);
            // l'historique médical se consulte dans le dossier patient, ce n'est pas un écran du menu
            case HISTORIQUE_MEDICAL -> new PanneauAccueil(contexte, utilisateurConnecte());
        };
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
