package ma.emsi.dentagest.ui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

import ma.emsi.dentagest.ContexteApplication;
import ma.emsi.dentagest.model.Consultation;
import ma.emsi.dentagest.model.Facture;
import ma.emsi.dentagest.model.Patient;
import ma.emsi.dentagest.model.RendezVous;
import ma.emsi.dentagest.service.HistoriquePatient;
import ma.emsi.dentagest.util.Formats;

/**
 * Dossier complet d'un patient (EF-07) : fiche administrative, alertes
 * médicales en tête (EF-06), puis l'historique des rendez-vous, des
 * consultations avec leurs actes et des factures. Les onglets auxquels
 * l'utilisateur n'a pas droit ne sont pas affichés.
 */
final class DialogueDossierPatient extends JDialog {

    private static final long serialVersionUID = 1L;

    private final JPanel fiche = new JPanel(new GridLayout(0, 4, 16, 6));
    private final BandeauAlerteMedicale alertes = new BandeauAlerteMedicale();
    private final JTabbedPane onglets = new JTabbedPane();
    private final JLabel titre = Theme.titre("Dossier patient");

    private DialogueDossierPatient(Component parent, ContexteApplication contexte, int patientId) {
        super(parent instanceof Window fenetre ? fenetre : SwingUtilities.getWindowAncestor(parent),
                "Dossier patient", ModalityType.APPLICATION_MODAL);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        fiche.setOpaque(false);
        JPanel haut = new JPanel();
        haut.setLayout(new javax.swing.BoxLayout(haut, javax.swing.BoxLayout.Y_AXIS));
        haut.setOpaque(false);
        titre.setAlignmentX(LEFT_ALIGNMENT);
        fiche.setAlignmentX(LEFT_ALIGNMENT);
        alertes.setAlignmentX(LEFT_ALIGNMENT);
        haut.add(titre);
        haut.add(javax.swing.Box.createVerticalStrut(10));
        haut.add(fiche);
        haut.add(javax.swing.Box.createVerticalStrut(10));
        haut.add(alertes);

        JButton fermer = new JButton("Fermer");
        fermer.addActionListener(e -> dispose());
        JPanel bas = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        bas.setOpaque(false);
        bas.add(fermer);

        JPanel contenu = new JPanel(new BorderLayout(0, 12));
        contenu.setBackground(Theme.FOND);
        contenu.setBorder(BorderFactory.createEmptyBorder(18, 20, 14, 20));
        contenu.add(haut, BorderLayout.NORTH);
        contenu.add(onglets, BorderLayout.CENTER);
        contenu.add(bas, BorderLayout.SOUTH);
        setContentPane(contenu);
        getRootPane().registerKeyboardAction(e -> dispose(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);

        setSize(new Dimension(880, 600));
        setLocationRelativeTo(getOwner());

        TacheFond.lancer(() -> contexte.patients().historique(patientId), this::afficher, erreur -> {
            Dialogues.erreur(this, erreur);
            dispose();
        });
    }

    /** Ouvre le dossier du patient. */
    static void ouvrir(Component parent, ContexteApplication contexte, int patientId) {
        new DialogueDossierPatient(parent, contexte, patientId).setVisible(true);
    }

    private void afficher(HistoriquePatient historique) {
        Patient patient = historique.patient();
        titre.setText(patient.getNomComplet() + (patient.isArchive() ? "  (dossier archivé)" : ""));
        setTitle("Dossier " + patient.getNumeroDossier() + " - " + patient.getNomComplet());

        info("N° de dossier", patient.getNumeroDossier());
        info("Naissance", Formats.date(patient.getDateNaissance()) + "  (" + patient.getAge(LocalDate.now()) + " ans)");
        info("Sexe", patient.getSexe().getLibelle());
        info("CIN", patient.getCin());
        info("Téléphone", patient.getTelephone());
        info("Adresse", patient.getAdresse());
        alertes.afficher(patient);

        onglets.addTab("Rendez-vous (" + historique.rendezVous().size() + ")", ongletRendezVous(historique.rendezVous()));
        if (historique.accesMedical()) {
            onglets.addTab("Consultations et actes (" + historique.consultations().size() + ")",
                    ongletConsultations(historique.consultations()));
        }
        if (historique.accesFactures()) {
            onglets.addTab("Factures (" + historique.factures().size() + ")", ongletFactures(historique.factures()));
        }
        revalidate();
        repaint();
    }

    private void info(String libelle, String valeur) {
        JPanel bloc = new JPanel(new BorderLayout());
        bloc.setOpaque(false);
        JLabel etiquette = Theme.texteDiscret(libelle);
        etiquette.setFont(Theme.police(Font.PLAIN, 11f));
        JLabel texte = new JLabel(valeur == null || valeur.isBlank() ? "-" : valeur);
        texte.setFont(Theme.police(Font.BOLD, 12f));
        bloc.add(etiquette, BorderLayout.NORTH);
        bloc.add(texte, BorderLayout.CENTER);
        fiche.add(bloc);
    }

    private static JComponent ongletRendezVous(List<RendezVous> rendezVous) {
        ModeleTable<RendezVous> modele = new ModeleTable<>(List.of(
                ModeleTable.colonne("Date", String.class, rdv -> Formats.date(rdv.getDateHeure())),
                ModeleTable.colonne("Heure", String.class, rdv -> Formats.heure(rdv.getDateHeure())),
                ModeleTable.colonne("Durée", String.class, rdv -> rdv.getDureeMinutes() + " min"),
                ModeleTable.colonne("Dentiste", String.class, rdv -> rdv.getDentiste().getNomComplet()),
                ModeleTable.colonne("Motif", String.class, RendezVous::getMotif),
                ModeleTable.colonne("Statut", String.class, rdv -> rdv.getStatut().getLibelle())));
        modele.definir(rendezVous);
        JTable table = Ecrans.table(modele);
        table.setAutoCreateRowSorter(false);
        Ecrans.largeurs(table, 80, 50, 60, 140, 260, 100);
        return Ecrans.defilement(table);
    }

    private static JComponent ongletConsultations(List<Consultation> consultations) {
        ModeleTable<Consultation> modele = new ModeleTable<>(List.of(
                ModeleTable.colonne("Date", String.class, consultation -> Formats.dateHeure(consultation.getDate())),
                ModeleTable.colonne("Dentiste", String.class, consultation -> consultation.getDentiste().getNomComplet()),
                ModeleTable.colonne("Actes", String.class, DialogueDossierPatient::resumeActes),
                ModeleTable.colonne("Montant", BigDecimal.class, Consultation::getMontantTotal),
                ModeleTable.colonne("Observations", String.class, Consultation::getObservations)));
        modele.definir(consultations);
        JTable table = Ecrans.table(modele);
        table.setAutoCreateRowSorter(false);
        Ecrans.largeurs(table, 110, 130, 220, 90, 320);
        // l'observation complète s'affiche au survol
        table.addMouseMotionListener(new java.awt.event.MouseMotionAdapter() {
            @Override
            public void mouseMoved(java.awt.event.MouseEvent evenement) {
                int ligne = table.rowAtPoint(evenement.getPoint());
                table.setToolTipText(ligne < 0 ? null : bulle(modele.elementA(ligne)));
            }
        });
        return Ecrans.defilement(table);
    }

    private static JComponent ongletFactures(List<Facture> factures) {
        ModeleTable<Facture> modele = new ModeleTable<>(List.of(
                ModeleTable.colonne("Numéro", String.class, Facture::getNumero),
                ModeleTable.colonne("Date", String.class, facture -> Formats.date(facture.getDate())),
                ModeleTable.colonne("Montant", BigDecimal.class, Facture::getMontantTotal),
                ModeleTable.colonne("Payé", BigDecimal.class, Facture::getMontantPaye),
                ModeleTable.colonne("Reste", BigDecimal.class, Facture::getResteAPayer),
                ModeleTable.colonne("Statut", String.class, facture -> facture.getStatut().getLibelle())));
        modele.definir(factures);
        JTable table = Ecrans.table(modele);
        table.setAutoCreateRowSorter(false);
        return Ecrans.defilement(table);
    }

    /** « DET, OBT (26), RX (46) » : codes des actes avec la dent concernée. */
    static String resumeActes(Consultation consultation) {
        return consultation.getActes().stream()
                .map(acte -> acte.getActe().getCode() + (acte.getDent() == null ? "" : " (" + acte.getDent() + ")"))
                .collect(Collectors.joining(", "));
    }

    private static String bulle(Consultation consultation) {
        StringBuilder html = new StringBuilder("<html><body style='width:320px'>");
        consultation.getActes().forEach(acte -> html.append(Dialogues.echapper(acte.getActe().getLibelle()))
                .append(acte.getDent() == null ? "" : " - dent " + acte.getDent())
                .append(" : ").append(Formats.montant(acte.getPrixApplique())).append("<br>"));
        if (consultation.getObservations() != null) {
            html.append("<br><i>").append(Dialogues.echapper(consultation.getObservations())).append("</i>");
        }
        return html.append("</body></html>").toString();
    }
}
