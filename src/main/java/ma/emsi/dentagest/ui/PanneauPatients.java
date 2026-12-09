package ma.emsi.dentagest.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;

import javax.swing.Box;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextField;

import ma.emsi.dentagest.ContexteApplication;
import ma.emsi.dentagest.model.NiveauAcces;
import ma.emsi.dentagest.model.Patient;
import ma.emsi.dentagest.model.Sexe;
import ma.emsi.dentagest.service.FiltresPatient;
import ma.emsi.dentagest.service.PatientService;
import ma.emsi.dentagest.util.Formats;

/**
 * Écran des patients (module M2) : liste avec recherche instantanée, filtre
 * et tri (EF-05), création et modification des fiches (EF-04), dossier
 * complet (EF-07), archivage (EF-08) et export CSV (EF-27).
 *
 * <p>L'administrateur, qui n'a qu'un accès en consultation, ne voit pas les
 * boutons de modification.</p>
 */
final class PanneauPatients extends JPanel {

    private static final long serialVersionUID = 1L;

    private static final String TOUS_LES_SEXES = "Tous";
    private static final String TRI_NOM = "Tri par nom";
    private static final String TRI_NUMERO = "Tri par n° de dossier";

    private final transient ContexteApplication contexte;
    private final boolean ecriture;

    private transient List<Patient> tousLesPatients = List.of();

    private final ModeleTable<Patient> modele = new ModeleTable<>(List.of(
            ModeleTable.colonne("N° dossier", String.class, Patient::getNumeroDossier),
            ModeleTable.colonne("Nom", String.class, Patient::getNom),
            ModeleTable.colonne("Prénom", String.class, Patient::getPrenom),
            ModeleTable.colonne("CIN", String.class, Patient::getCin),
            ModeleTable.colonne("Naissance", String.class, patient -> Formats.date(patient.getDateNaissance())),
            ModeleTable.colonne("Âge", Integer.class, patient -> patient.getAge(LocalDate.now())),
            ModeleTable.colonne("Sexe", String.class, patient -> patient.getSexe().getCode()),
            ModeleTable.colonne("Téléphone", String.class, Patient::getTelephone),
            ModeleTable.colonne("Dossier", String.class, patient -> patient.isArchive() ? "Archivé" : "Actif")));
    private final JTable table = Ecrans.table(modele);

    private final JTextField champRecherche = new JTextField(20);
    private final JComboBox<Object> filtreSexe = new JComboBox<>();
    private final JComboBox<String> listeTri = new JComboBox<>(new String[] {TRI_NOM, TRI_NUMERO});
    private final JCheckBox afficherArchives = new JCheckBox("Afficher les dossiers archivés");
    private final JLabel compteur = Theme.texteDiscret(" ");

    private final JButton boutonNouveau = Theme.boutonPrincipal("Nouveau patient");
    private final JButton boutonDossier = new JButton("Ouvrir le dossier");
    private final JButton boutonModifier = new JButton("Modifier");
    private final JButton boutonArchiver = new JButton("Archiver");
    private final JButton boutonSupprimer = new JButton("Supprimer");
    private final JButton boutonCsv = new JButton("Exporter en CSV");
    private final JButton boutonActualiser = new JButton("Actualiser");

    PanneauPatients(ContexteApplication contexte, NiveauAcces niveau) {
        super(new BorderLayout());
        this.contexte = contexte;
        this.ecriture = niveau.permetEcriture();

        JPanel panneau = Ecrans.panneau();
        panneau.add(construireEntete(), BorderLayout.NORTH);
        panneau.add(Ecrans.defilement(table), BorderLayout.CENTER);
        panneau.add(construireActions(), BorderLayout.SOUTH);
        add(panneau, BorderLayout.CENTER);
        Ecrans.largeurs(table, 80, 110, 110, 80, 80, 40, 40, 100, 70);
        table.setDefaultRenderer(String.class, new RenduPatient());

        brancherEvenements();
        actualiserBoutons();
        charger(null);
    }

    private JPanel construireEntete() {
        DefaultComboBoxModel<Object> sexes = new DefaultComboBoxModel<>();
        sexes.addElement(TOUS_LES_SEXES);
        for (Sexe sexe : Sexe.values()) {
            sexes.addElement(sexe);
        }
        filtreSexe.setModel(sexes);
        afficherArchives.setOpaque(false);
        champRecherche.setToolTipText("Nom, prénom, CIN, téléphone ou numéro de dossier");
        JLabel etiquette = new JLabel("Rechercher");
        etiquette.setLabelFor(champRecherche);
        return Ecrans.entete("Patients",
                Ecrans.ligne(etiquette, champRecherche, filtreSexe, listeTri, afficherArchives), compteur);
    }

    private JPanel construireActions() {
        JPanel actions = Ecrans.ligne();
        if (ecriture) {
            actions.add(boutonNouveau);
            actions.add(Box.createHorizontalStrut(8));
        }
        actions.add(boutonDossier);
        if (ecriture) {
            actions.add(boutonModifier);
            actions.add(boutonArchiver);
            actions.add(boutonSupprimer);
        }
        actions.add(Box.createHorizontalStrut(8));
        actions.add(boutonCsv);
        actions.add(boutonActualiser);
        return actions;
    }

    private void brancherEvenements() {
        Ecrans.surFrappe(champRecherche, () -> appliquerFiltres(null));
        filtreSexe.addActionListener(e -> appliquerFiltres(null));
        listeTri.addActionListener(e -> appliquerFiltres(null));
        // les archives ne sont pas chargées par défaut : on recharge depuis la base
        afficherArchives.addActionListener(e -> charger(idSelectionne()));
        table.getSelectionModel().addListSelectionListener(e -> actualiserBoutons());
        Ecrans.surDoubleClic(table, this::ouvrirDossier);

        boutonNouveau.addActionListener(e -> creer());
        boutonDossier.addActionListener(e -> ouvrirDossier());
        boutonModifier.addActionListener(e -> modifier());
        boutonArchiver.addActionListener(e -> basculerArchive());
        boutonSupprimer.addActionListener(e -> supprimer());
        boutonCsv.addActionListener(e -> exporterCsv());
        boutonActualiser.addActionListener(e -> charger(idSelectionne()));
    }

    // ------------------------------------------------------------------
    //  Chargement et filtres
    // ------------------------------------------------------------------

    private void charger(Integer idASelectionner) {
        boutonActualiser.setEnabled(false);
        boolean archives = afficherArchives.isSelected();
        TacheFond.lancer(() -> contexte.patients().lister(archives),
                patients -> {
                    boutonActualiser.setEnabled(true);
                    tousLesPatients = patients;
                    appliquerFiltres(idASelectionner);
                },
                erreur -> {
                    boutonActualiser.setEnabled(true);
                    Dialogues.erreur(this, erreur);
                });
    }

    /** Recherche, filtre par sexe et tri, appliqués en mémoire à chaque frappe (EF-05). */
    private void appliquerFiltres(Integer idASelectionner) {
        Integer idVoulu = idASelectionner != null ? idASelectionner : idSelectionne();
        Predicate<Patient> filtre = FiltresPatient.contient(champRecherche.getText());
        if (filtreSexe.getSelectedItem() instanceof Sexe sexe) {
            filtre = filtre.and(FiltresPatient.deSexe(sexe));
        }
        Comparator<Patient> tri = TRI_NUMERO.equals(listeTri.getSelectedItem())
                ? FiltresPatient.PAR_NUMERO : FiltresPatient.PAR_NOM;
        // le tri choisi remplace un éventuel tri par en-tête de colonne
        table.getRowSorter().setSortKeys(null);
        List<Patient> affiches = PatientService.filtrer(tousLesPatients, filtre, tri);
        modele.definir(affiches);
        long archives = tousLesPatients.stream().filter(Patient::isArchive).count();
        compteur.setText(affiches.size() + " affiché(s) sur " + tousLesPatients.size() + " patient(s)"
                + (archives > 0 ? ", dont " + archives + " archivé(s)" : ""));
        Ecrans.selectionner(table, modele, Patient::getId, idVoulu);
        actualiserBoutons();
    }

    private Patient selection() {
        return Ecrans.selection(table, modele);
    }

    private Integer idSelectionne() {
        Patient patient = selection();
        return patient == null ? null : patient.getId();
    }

    private void actualiserBoutons() {
        Patient patient = selection();
        boolean uneSelection = patient != null;
        boutonDossier.setEnabled(uneSelection);
        boutonModifier.setEnabled(uneSelection);
        boutonArchiver.setEnabled(uneSelection);
        boutonSupprimer.setEnabled(uneSelection);
        boutonArchiver.setText(uneSelection && patient.isArchive() ? "Réactiver" : "Archiver");
    }

    // ------------------------------------------------------------------
    //  Actions
    // ------------------------------------------------------------------

    private void creer() {
        new DialoguePatient(this, contexte, null).afficher().ifPresent(cree -> {
            Dialogues.information(this, "Le dossier " + cree.getNumeroDossier() + " a été créé pour "
                    + cree.getNomComplet() + ".");
            charger(cree.getId());
        });
    }

    private void modifier() {
        Patient patient = selection();
        if (patient == null) {
            return;
        }
        // on relit la fiche : la liste ne contient pas forcément les données les plus récentes
        TacheFond.lancer(() -> contexte.patients().trouver(patient.getId()),
                fiche -> new DialoguePatient(this, contexte, fiche).afficher()
                        .ifPresent(modifie -> charger(modifie.getId())),
                erreur -> Dialogues.erreur(this, erreur));
    }

    private void ouvrirDossier() {
        Patient patient = selection();
        if (patient != null) {
            DialogueDossierPatient.ouvrir(this, contexte, patient.getId());
        }
    }

    private void basculerArchive() {
        Patient patient = selection();
        if (patient == null) {
            return;
        }
        boolean archiver = !patient.isArchive();
        String question = archiver
                ? "Archiver le dossier de " + patient.getNomComplet() + " ? Il n'apparaîtra plus dans les listes de "
                        + "choix, mais son historique est conservé."
                : "Réactiver le dossier de " + patient.getNomComplet() + " ?";
        if (!Dialogues.confirmer(this, question)) {
            return;
        }
        int id = patient.getId();
        TacheFond.lancer(() -> {
            contexte.patients().definirArchive(id, archiver);
            return id;
        }, this::charger, erreur -> Dialogues.erreur(this, erreur));
    }

    /** RG-07 : la suppression n'aboutit que pour un dossier sans historique ; sinon on propose l'archivage. */
    private void supprimer() {
        Patient patient = selection();
        if (patient == null) {
            return;
        }
        int id = patient.getId();
        TacheFond.lancer(() -> contexte.patients().aUnHistorique(id), historique -> {
            if (historique) {
                if (!patient.isArchive() && Dialogues.confirmer(this, patient.getNomComplet() + " a déjà des "
                        + "rendez-vous ou des consultations : son dossier ne peut pas être supprimé (RG-07).\n\n"
                        + "Voulez-vous l'archiver à la place ?")) {
                    TacheFond.lancer(() -> {
                        contexte.patients().definirArchive(id, true);
                        return id;
                    }, this::charger, erreur -> Dialogues.erreur(this, erreur));
                } else if (patient.isArchive()) {
                    Dialogues.information(this, "Ce dossier a un historique : il reste archivé et ne peut pas "
                            + "être supprimé (RG-07).");
                }
                return;
            }
            if (Dialogues.confirmer(this, "Supprimer définitivement le dossier " + patient.getNumeroDossier()
                    + " de " + patient.getNomComplet() + " ? Ce dossier n'a aucun historique.")) {
                TacheFond.lancer(() -> {
                    contexte.patients().supprimer(id);
                    return null;
                }, rien -> charger(null), erreur -> Dialogues.erreur(this, erreur));
            }
        }, erreur -> Dialogues.erreur(this, erreur));
    }

    /** Exporte la liste telle qu'elle est affichée (filtres et tri compris). */
    private void exporterCsv() {
        List<Patient> affiches = modele.elements();
        Fichiers.produireEtEnregistrer(this, "patients-" + LocalDate.now() + ".csv", "csv",
                () -> contexte.patients().csv(affiches));
    }

    /** Affiche en gris les dossiers archivés. */
    private final class RenduPatient extends Ecrans.RenduTexte {

        private static final long serialVersionUID = 1L;

        @Override
        public Component getTableCellRendererComponent(JTable tableau, Object valeur, boolean selectionnee,
                                                       boolean focus, int ligne, int colonne) {
            super.getTableCellRendererComponent(tableau, valeur, selectionnee, focus, ligne, colonne);
            Patient patient = modele.elementA(tableau.convertRowIndexToModel(ligne));
            setFont(getFont().deriveFont(colonne == 0 ? Font.BOLD : Font.PLAIN));
            if (!selectionnee) {
                Color couleur = patient.isArchive() ? Theme.TEXTE_DISCRET : Theme.TEXTE;
                setForeground(couleur);
            }
            return this;
        }
    }
}
