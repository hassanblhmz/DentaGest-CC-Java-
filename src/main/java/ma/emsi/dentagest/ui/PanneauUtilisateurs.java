package ma.emsi.dentagest.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;
import java.util.function.Predicate;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableCellRenderer;

import ma.emsi.dentagest.ContexteApplication;
import ma.emsi.dentagest.model.Profil;
import ma.emsi.dentagest.model.Utilisateur;
import ma.emsi.dentagest.service.FiltresUtilisateur;
import ma.emsi.dentagest.service.UtilisateurService;

/**
 * Écran de gestion des comptes, réservé à l'administrateur (EF-02) : liste
 * avec recherche, filtre et tri, création, modification, activation ou
 * désactivation et réinitialisation du mot de passe.
 *
 * <p>La liste est chargée depuis la base en tâche de fond. La recherche et
 * les filtres s'appliquent ensuite en mémoire, à chaque frappe, à l'aide de
 * prédicats combinés ; le tri se fait en cliquant sur l'en-tête d'une
 * colonne.</p>
 */
final class PanneauUtilisateurs extends JPanel {

    private static final long serialVersionUID = 1L;

    /** Première entrée de la liste des profils : ne filtre pas. */
    private static final String TOUS_LES_PROFILS = "Tous les profils";

    private final transient ContexteApplication contexte;
    /** Prévenu quand un compte change, pour que la fenêtre mette à jour le nom affiché dans le bandeau. */
    private final transient Runnable apresModification;

    /** Tous les comptes, tels que chargés depuis la base ; la table n'en montre que la partie filtrée. */
    private transient List<Utilisateur> tousLesComptes = List.of();

    private final ModeleTableUtilisateurs modele = new ModeleTableUtilisateurs();
    private final JTable table = new JTable(modele);
    private final JTextField champRecherche = new JTextField(18);
    private final JComboBox<Object> filtreProfil = new JComboBox<>();
    private final JCheckBox afficherDesactives = new JCheckBox("Afficher les comptes désactivés", true);
    private final JLabel compteur = Theme.texteDiscret(" ");

    private final JButton boutonNouveau = Theme.boutonPrincipal("Nouvel utilisateur");
    private final JButton boutonModifier = new JButton("Modifier");
    private final JButton boutonActivation = new JButton("Désactiver");
    private final JButton boutonMotDePasse = new JButton("Réinitialiser le mot de passe");
    private final JButton boutonActualiser = new JButton("Actualiser");

    PanneauUtilisateurs(ContexteApplication contexte, Runnable apresModification) {
        super(new BorderLayout(0, 14));
        this.contexte = contexte;
        this.apresModification = apresModification;

        setBackground(Theme.FOND);
        setBorder(BorderFactory.createEmptyBorder(24, 28, 20, 28));
        add(construireEntete(), BorderLayout.NORTH);
        add(construireTable(), BorderLayout.CENTER);
        add(construireActions(), BorderLayout.SOUTH);

        brancherEvenements();
        actualiserBoutons();
        charger(null);
    }

    // ------------------------------------------------------------------
    //  Construction de l'écran
    // ------------------------------------------------------------------

    private JPanel construireEntete() {
        DefaultComboBoxModel<Object> profils = new DefaultComboBoxModel<>();
        profils.addElement(TOUS_LES_PROFILS);
        for (Profil profil : Profil.values()) {
            profils.addElement(profil);
        }
        filtreProfil.setModel(profils);
        afficherDesactives.setOpaque(false);
        champRecherche.setToolTipText("Recherche dans le login, le nom, le prénom, le téléphone et la spécialité");

        JLabel etiquetteRecherche = new JLabel("Rechercher");
        etiquetteRecherche.setLabelFor(champRecherche);

        JPanel filtres = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        filtres.setOpaque(false);
        filtres.add(etiquetteRecherche);
        filtres.add(champRecherche);
        filtres.add(filtreProfil);
        filtres.add(afficherDesactives);

        JPanel entete = new JPanel(new BorderLayout(0, 14));
        entete.setOpaque(false);
        entete.add(Theme.titre("Utilisateurs"), BorderLayout.NORTH);
        entete.add(filtres, BorderLayout.WEST);
        entete.add(compteur, BorderLayout.EAST);
        return entete;
    }

    private JScrollPane construireTable() {
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setAutoCreateRowSorter(true); // tri par clic sur l'en-tête d'une colonne
        table.setRowHeight(26);
        table.setFillsViewportHeight(true);
        table.setShowVerticalLines(false);
        table.setGridColor(Theme.BORDURE);
        table.getTableHeader().setReorderingAllowed(false);
        table.setDefaultRenderer(String.class, new RenduLigne());

        JScrollPane defilement = new JScrollPane(table);
        defilement.setBorder(BorderFactory.createLineBorder(Theme.BORDURE));
        defilement.getViewport().setBackground(Theme.CARTE);
        return defilement;
    }

    private JPanel construireActions() {
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        actions.setOpaque(false);
        actions.add(boutonNouveau);
        actions.add(Box.createHorizontalStrut(8));
        actions.add(boutonModifier);
        actions.add(boutonActivation);
        actions.add(boutonMotDePasse);
        actions.add(Box.createHorizontalStrut(8));
        actions.add(boutonActualiser);
        return actions;
    }

    private void brancherEvenements() {
        // la recherche s'applique à chaque frappe
        champRecherche.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent evenement) {
                appliquerFiltres(null);
            }

            @Override
            public void removeUpdate(DocumentEvent evenement) {
                appliquerFiltres(null);
            }

            @Override
            public void changedUpdate(DocumentEvent evenement) {
                appliquerFiltres(null);
            }
        });
        filtreProfil.addActionListener(evenement -> appliquerFiltres(null));
        afficherDesactives.addActionListener(evenement -> appliquerFiltres(null));

        table.getSelectionModel().addListSelectionListener(evenement -> actualiserBoutons());
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent evenement) {
                // double-clic sur une ligne : modification
                if (evenement.getClickCount() == 2 && selection() != null) {
                    modifier();
                }
            }
        });

        boutonNouveau.addActionListener(evenement -> creer());
        boutonModifier.addActionListener(evenement -> modifier());
        boutonActivation.addActionListener(evenement -> basculerActivation());
        boutonMotDePasse.addActionListener(evenement -> reinitialiserMotDePasse());
        boutonActualiser.addActionListener(evenement -> charger(idSelectionne()));
    }

    // ------------------------------------------------------------------
    //  Chargement, filtres et sélection
    // ------------------------------------------------------------------

    /**
     * Recharge la liste depuis la base, en arrière-plan.
     *
     * @param idASelectionner compte à sélectionner une fois la liste affichée, ou {@code null}
     */
    private void charger(Integer idASelectionner) {
        boutonActualiser.setEnabled(false);
        TacheFond.lancer(
                () -> contexte.utilisateurs().lister(),
                comptes -> {
                    boutonActualiser.setEnabled(true);
                    tousLesComptes = comptes;
                    appliquerFiltres(idASelectionner);
                },
                erreur -> {
                    boutonActualiser.setEnabled(true);
                    Dialogues.erreur(this, erreur);
                });
    }

    /**
     * Applique à la liste chargée le texte recherché, le profil choisi et
     * l'option « comptes désactivés », puis rétablit la sélection.
     *
     * @param idASelectionner compte à sélectionner ; {@code null} conserve la sélection actuelle
     */
    private void appliquerFiltres(Integer idASelectionner) {
        Integer idVoulu = idASelectionner != null ? idASelectionner : idSelectionne();

        Predicate<Utilisateur> filtre = FiltresUtilisateur.contient(champRecherche.getText());
        if (filtreProfil.getSelectedItem() instanceof Profil profil) {
            filtre = filtre.and(FiltresUtilisateur.deProfil(profil));
        }
        if (!afficherDesactives.isSelected()) {
            filtre = filtre.and(FiltresUtilisateur.actifsSeulement());
        }
        List<Utilisateur> affiches = UtilisateurService.filtrer(tousLesComptes, filtre, FiltresUtilisateur.PAR_NOM);
        modele.definir(affiches);

        long actifs = tousLesComptes.stream().filter(Utilisateur::isActif).count();
        compteur.setText(affiches.size() + " affiché(s) sur " + tousLesComptes.size()
                + " compte(s), dont " + actifs + " actif(s)");

        selectionner(idVoulu);
        actualiserBoutons();
    }

    private void selectionner(Integer idUtilisateur) {
        int ligneModele = idUtilisateur == null ? -1 : modele.ligneDe(idUtilisateur);
        if (ligneModele >= 0) {
            // la table peut être triée : l'indice affiché diffère de l'indice du modèle
            int ligneVue = table.convertRowIndexToView(ligneModele);
            table.setRowSelectionInterval(ligneVue, ligneVue);
            table.scrollRectToVisible(table.getCellRect(ligneVue, 0, true));
        } else {
            table.clearSelection();
        }
    }

    /** Compte sélectionné dans la table, ou {@code null}. */
    private Utilisateur selection() {
        int ligneVue = table.getSelectedRow();
        return ligneVue < 0 ? null : modele.utilisateurA(table.convertRowIndexToModel(ligneVue));
    }

    private Integer idSelectionne() {
        Utilisateur selectionne = selection();
        return selectionne == null ? null : selectionne.getId();
    }

    /** Les actions sur un compte ne sont proposées que si une ligne est sélectionnée. */
    private void actualiserBoutons() {
        Utilisateur selectionne = selection();
        boolean uneSelection = selectionne != null;
        boutonModifier.setEnabled(uneSelection);
        boutonMotDePasse.setEnabled(uneSelection);
        boutonActivation.setEnabled(uneSelection);
        boutonActivation.setText(uneSelection && !selectionne.isActif() ? "Réactiver" : "Désactiver");
    }

    // ------------------------------------------------------------------
    //  Actions
    // ------------------------------------------------------------------

    private void creer() {
        new DialogueUtilisateur(this, contexte, null).afficher()
                .ifPresent(cree -> apresChangement(cree.getId()));
    }

    private void modifier() {
        Utilisateur selectionne = selection();
        if (selectionne == null) {
            return;
        }
        new DialogueUtilisateur(this, contexte, selectionne).afficher()
                .ifPresent(modifie -> apresChangement(modifie.getId()));
    }

    private void reinitialiserMotDePasse() {
        Utilisateur selectionne = selection();
        if (selectionne == null) {
            return;
        }
        boolean change = DialogueMotDePasse.pourReinitialisation(this, contexte, selectionne).afficher().isPresent();
        if (change) {
            Dialogues.information(this, "Le mot de passe de " + selectionne.getNomComplet()
                    + " a été réinitialisé. Communiquez-lui le nouveau mot de passe.");
        }
    }

    private void basculerActivation() {
        Utilisateur selectionne = selection();
        if (selectionne == null) {
            return;
        }
        boolean activer = !selectionne.isActif();
        String question = activer
                ? "Réactiver le compte de " + selectionne.getNomComplet() + " (" + selectionne.getLogin() + ") ?"
                : "Désactiver le compte de " + selectionne.getNomComplet() + " (" + selectionne.getLogin()
                        + ") ? Cette personne ne pourra plus se connecter.";
        if (!Dialogues.confirmer(this, question)) {
            return;
        }
        int id = selectionne.getId();
        boutonActivation.setEnabled(false);
        TacheFond.lancer(
                () -> {
                    contexte.utilisateurs().definirActif(id, activer);
                    return id;
                },
                this::apresChangement,
                erreur -> {
                    actualiserBoutons();
                    Dialogues.erreur(this, erreur);
                });
    }

    /** Après une écriture, on relit la base : la liste affichée reflète toujours l'état réel. */
    private void apresChangement(Integer idUtilisateur) {
        charger(idUtilisateur);
        apresModification.run();
    }

    // ------------------------------------------------------------------
    //  Affichage des lignes
    // ------------------------------------------------------------------

    /** Affiche en gris les comptes désactivés et colore la colonne « État ». */
    private final class RenduLigne extends DefaultTableCellRenderer {

        private static final long serialVersionUID = 1L;

        @Override
        public Component getTableCellRendererComponent(JTable tableau, Object valeur, boolean selectionnee,
                                                       boolean focus, int ligne, int colonne) {
            super.getTableCellRendererComponent(tableau, valeur, selectionnee, focus, ligne, colonne);
            setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 8));

            Utilisateur utilisateur = modele.utilisateurA(tableau.convertRowIndexToModel(ligne));
            boolean colonneEtat = tableau.convertColumnIndexToModel(colonne) == ModeleTableUtilisateurs.COLONNE_ETAT;
            setFont(getFont().deriveFont(colonneEtat ? Font.BOLD : Font.PLAIN));
            if (!selectionnee) {
                setForeground(couleur(utilisateur, colonneEtat));
            }
            return this;
        }

        private Color couleur(Utilisateur utilisateur, boolean colonneEtat) {
            if (!utilisateur.isActif()) {
                return colonneEtat ? Theme.ERREUR : Theme.TEXTE_DISCRET;
            }
            return colonneEtat ? Theme.SUCCES : Theme.TEXTE;
        }
    }
}
