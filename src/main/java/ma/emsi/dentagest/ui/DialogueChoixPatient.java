package ma.emsi.dentagest.ui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

import ma.emsi.dentagest.ContexteApplication;
import ma.emsi.dentagest.model.Patient;
import ma.emsi.dentagest.service.FiltresPatient;
import ma.emsi.dentagest.service.PatientService;
import ma.emsi.dentagest.util.Formats;

/**
 * Boîte de choix d'un patient : liste des dossiers actifs avec recherche
 * instantanée par nom, CIN, téléphone ou numéro de dossier. Utilisée pour
 * planifier un rendez-vous et saisir une consultation.
 */
final class DialogueChoixPatient extends JDialog {

    private static final long serialVersionUID = 1L;

    private transient List<Patient> patients = List.of();
    private final ModeleTable<Patient> modele = new ModeleTable<>(List.of(
            ModeleTable.colonne("N° dossier", String.class, Patient::getNumeroDossier),
            ModeleTable.colonne("Nom", String.class, Patient::getNom),
            ModeleTable.colonne("Prénom", String.class, Patient::getPrenom),
            ModeleTable.colonne("CIN", String.class, Patient::getCin),
            ModeleTable.colonne("Naissance", String.class, patient -> Formats.date(patient.getDateNaissance())),
            ModeleTable.colonne("Téléphone", String.class, Patient::getTelephone)));
    private final JTable table = Ecrans.table(modele);
    private final JTextField recherche = new JTextField(24);
    private final JButton boutonChoisir = Theme.boutonPrincipal("Choisir");
    private transient Patient choisi;

    private DialogueChoixPatient(Component parent, ContexteApplication contexte) {
        super(parent instanceof Window fenetre ? fenetre : SwingUtilities.getWindowAncestor(parent),
                "Choisir un patient", ModalityType.APPLICATION_MODAL);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        JLabel etiquette = new JLabel("Rechercher");
        etiquette.setLabelFor(recherche);
        recherche.setToolTipText("Nom, prénom, CIN, téléphone ou numéro de dossier");
        JButton annuler = new JButton("Annuler");
        JPanel boutons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        boutons.add(annuler);
        boutons.add(boutonChoisir);

        JPanel contenu = new JPanel(new BorderLayout(0, 10));
        contenu.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));
        contenu.add(Ecrans.ligne(etiquette, recherche), BorderLayout.NORTH);
        contenu.add(Ecrans.defilement(table), BorderLayout.CENTER);
        contenu.add(boutons, BorderLayout.SOUTH);
        setContentPane(contenu);
        Ecrans.largeurs(table, 80, 110, 110, 80, 80, 100);

        Ecrans.surFrappe(recherche, this::filtrer);
        Ecrans.surDoubleClic(table, this::choisir);
        table.getSelectionModel().addListSelectionListener(e -> boutonChoisir.setEnabled(table.getSelectedRow() >= 0));
        boutonChoisir.setEnabled(false);
        boutonChoisir.addActionListener(e -> choisir());
        annuler.addActionListener(e -> dispose());
        getRootPane().setDefaultButton(boutonChoisir);
        getRootPane().registerKeyboardAction(e -> dispose(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);

        setSize(new Dimension(640, 420));
        setLocationRelativeTo(getOwner());

        TacheFond.lancer(() -> contexte.patients().lister(false),
                liste -> {
                    patients = liste;
                    filtrer();
                },
                erreur -> Dialogues.erreur(this, erreur));
    }

    /** Affiche la boîte et retourne le patient choisi, ou vide si l'utilisateur a annulé. */
    static Optional<Patient> choisir(Component parent, ContexteApplication contexte) {
        DialogueChoixPatient dialogue = new DialogueChoixPatient(parent, contexte);
        dialogue.setVisible(true);
        return Optional.ofNullable(dialogue.choisi);
    }

    private void filtrer() {
        modele.definir(PatientService.filtrer(patients, FiltresPatient.contient(recherche.getText()),
                FiltresPatient.PAR_NOM));
        if (modele.getRowCount() > 0) {
            table.setRowSelectionInterval(0, 0);
        }
    }

    private void choisir() {
        Patient selectionne = Ecrans.selection(table, modele);
        if (selectionne != null) {
            choisi = selectionne;
            dispose();
        }
    }

    /** Résumé d'un patient pour un champ de formulaire : nom, numéro de dossier et âge. */
    static String resume(Patient patient) {
        if (patient == null) {
            return "";
        }
        return patient.getNomComplet() + "  ·  " + patient.getNumeroDossier()
                + (patient.getDateNaissance() == null ? "" : "  ·  " + patient.getAge(LocalDate.now()) + " ans");
    }
}
