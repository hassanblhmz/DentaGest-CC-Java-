package ma.emsi.dentagest.ui;

import java.awt.BorderLayout;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import javax.swing.Box;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextField;

import ma.emsi.dentagest.ContexteApplication;
import ma.emsi.dentagest.model.Certificat;
import ma.emsi.dentagest.model.Consultation;
import ma.emsi.dentagest.model.DocumentMedical;
import ma.emsi.dentagest.model.NiveauAcces;
import ma.emsi.dentagest.model.Ordonnance;
import ma.emsi.dentagest.util.Formats;
import ma.emsi.dentagest.util.Textes;

/**
 * Écran des ordonnances et certificats (module M6) : le dentiste les rédige
 * (EF-21, EF-22) ; la secrétaire, qui a l'accès « impression », peut
 * seulement les imprimer et les exporter en PDF (EF-23).
 */
final class PanneauDocuments extends JPanel {

    private static final long serialVersionUID = 1L;

    private static final String TOUS = "Tous les documents";
    private static final String ORDONNANCES = "Ordonnances";
    private static final String CERTIFICATS = "Certificats";

    private final transient ContexteApplication contexte;
    private final boolean redaction;

    private transient List<DocumentMedical> documents = List.of();
    private final ModeleTable<DocumentMedical> modele = new ModeleTable<>(List.of(
            ModeleTable.colonne("Document", String.class, DocumentMedical::getTitre),
            ModeleTable.colonne("Date", String.class, document -> Formats.date(document.getDate())),
            ModeleTable.colonne("Patient", String.class, document -> document.getConsultation().getPatient().getNomComplet()),
            ModeleTable.colonne("N° dossier", String.class,
                    document -> document.getConsultation().getPatient().getNumeroDossier()),
            ModeleTable.colonne("Dentiste", String.class, document -> document.getConsultation().getDentiste().getNomComplet()),
            ModeleTable.colonne("Contenu", String.class, PanneauDocuments::resume)));
    private final JTable table = Ecrans.table(modele);
    private final JComboBox<String> filtreType = new JComboBox<>(new String[] {TOUS, ORDONNANCES, CERTIFICATS});
    private final JTextField champRecherche = new JTextField(16);
    private final JLabel compteur = Theme.texteDiscret(" ");

    private final JButton boutonOrdonnance = Theme.boutonPrincipal("Nouvelle ordonnance");
    private final JButton boutonCertificat = new JButton("Nouveau certificat");
    private final JButton boutonModifier = new JButton("Modifier");
    private final JButton boutonImprimer = new JButton("Imprimer");
    private final JButton boutonPdf = new JButton("Exporter en PDF");
    private final JButton boutonActualiser = new JButton("Actualiser");

    PanneauDocuments(ContexteApplication contexte, NiveauAcces niveau) {
        super(new BorderLayout());
        this.contexte = contexte;
        this.redaction = niveau.permetEcriture();

        JLabel etiquette = new JLabel("Patient");
        etiquette.setLabelFor(champRecherche);
        JPanel panneau = Ecrans.panneau();
        panneau.add(Ecrans.entete("Ordonnances et certificats", Ecrans.ligne(filtreType, etiquette, champRecherche),
                compteur), BorderLayout.NORTH);
        panneau.add(Ecrans.defilement(table), BorderLayout.CENTER);
        JPanel actions = Ecrans.ligne();
        if (redaction) {
            actions.add(boutonOrdonnance);
            actions.add(boutonCertificat);
            actions.add(boutonModifier);
            actions.add(Box.createHorizontalStrut(8));
        }
        actions.add(boutonImprimer);
        actions.add(boutonPdf);
        actions.add(Box.createHorizontalStrut(8));
        actions.add(boutonActualiser);
        panneau.add(actions, BorderLayout.SOUTH);
        add(panneau, BorderLayout.CENTER);
        Ecrans.largeurs(table, 120, 80, 140, 75, 130, 360);

        filtreType.addActionListener(e -> filtrer(null));
        Ecrans.surFrappe(champRecherche, () -> filtrer(null));
        table.getSelectionModel().addListSelectionListener(e -> actualiserBoutons());
        Ecrans.surDoubleClic(table, this::imprimer);
        boutonOrdonnance.addActionListener(e -> nouveau(true));
        boutonCertificat.addActionListener(e -> nouveau(false));
        boutonModifier.addActionListener(e -> modifier());
        boutonImprimer.addActionListener(e -> imprimer());
        boutonPdf.addActionListener(e -> exporter());
        boutonActualiser.addActionListener(e -> charger());

        actualiserBoutons();
        charger();
    }

    /** Nom de fichier proposé pour un document : « ordonnance-P-000006-2026-11-25.pdf ». */
    static String nomFichier(DocumentMedical document) {
        String type = document instanceof Certificat ? "certificat" : "ordonnance";
        return type + "-" + document.getConsultation().getPatient().getNumeroDossier() + "-" + document.getDate() + ".pdf";
    }

    private static String resume(DocumentMedical document) {
        String contenu = document.getContenu() == null ? "" : document.getContenu().replace('\n', ' ');
        if (document instanceof Certificat certificat) {
            return (certificat.getDureeReposJours() > 0 ? "Repos " + certificat.getDureeReposJours() + " j - " : "")
                    + contenu;
        }
        return contenu;
    }

    private void charger() {
        boutonActualiser.setEnabled(false);
        TacheFond.lancer(() -> contexte.documents().listerRecents(), liste -> {
            boutonActualiser.setEnabled(true);
            documents = liste;
            filtrer(null);
        }, erreur -> {
            boutonActualiser.setEnabled(true);
            Dialogues.erreur(this, erreur);
        });
    }

    private void filtrer(DocumentMedical aSelectionner) {
        String type = (String) filtreType.getSelectedItem();
        String recherche = champRecherche.getText();
        List<DocumentMedical> affiches = documents.stream()
                .filter(d -> TOUS.equals(type) || (ORDONNANCES.equals(type) ? d instanceof Ordonnance : d instanceof Certificat))
                .filter(d -> Textes.estVide(recherche)
                        || Textes.contient(d.getConsultation().getPatient().getNomComplet(), recherche)
                        || Textes.contient(d.getConsultation().getPatient().getNumeroDossier(), recherche))
                .toList();
        modele.definir(affiches);
        compteur.setText(affiches.size() + " document(s)");
        if (aSelectionner != null) {
            int ligne = modele.ligneDe(d -> d.getClass() == aSelectionner.getClass() && d.getId().equals(aSelectionner.getId()));
            if (ligne >= 0) {
                int vue = table.convertRowIndexToView(ligne);
                table.setRowSelectionInterval(vue, vue);
            }
        }
        actualiserBoutons();
    }

    private void actualiserBoutons() {
        DocumentMedical document = Ecrans.selection(table, modele);
        boutonImprimer.setEnabled(document != null);
        boutonPdf.setEnabled(document != null);
        boutonModifier.setEnabled(document != null
                && contexte.session().estUtilisateurConnecte(document.getConsultation().getDentiste().getId()));
    }

    private void imprimer() {
        DocumentMedical document = Ecrans.selection(table, modele);
        if (document != null) {
            Fichiers.produireEtImprimer(this, nomFichier(document), () -> contexte.documents().pdf(document));
        }
    }

    private void exporter() {
        DocumentMedical document = Ecrans.selection(table, modele);
        if (document != null) {
            Fichiers.produireEtEnregistrer(this, nomFichier(document), "pdf", () -> contexte.documents().pdf(document));
        }
    }

    /** Le dentiste choisit d'abord l'une de ses consultations des 30 derniers jours. */
    private void nouveau(boolean ordonnance) {
        LocalDate au = LocalDate.now();
        TacheFond.lancer(() -> contexte.consultations().lister(au.minusDays(30), au, true), consultations -> {
            if (consultations.isEmpty()) {
                Dialogues.information(this, "Vous n'avez enregistré aucune consultation ces 30 derniers jours. "
                        + "Un document est toujours rattaché à une consultation.");
                return;
            }
            JComboBox<Consultation> choix = new JComboBox<>(consultations.toArray(Consultation[]::new));
            choix.setRenderer(new javax.swing.DefaultListCellRenderer() {
                private static final long serialVersionUID = 1L;

                @Override
                public java.awt.Component getListCellRendererComponent(javax.swing.JList<?> liste, Object valeur,
                                                                       int index, boolean selectionne, boolean focus) {
                    Consultation c = (Consultation) valeur;
                    String texte = c == null ? "" : Formats.dateHeure(c.getDate()) + "  ·  " + c.getPatient().getNomComplet()
                            + " (" + c.getPatient().getNumeroDossier() + ")";
                    return super.getListCellRendererComponent(liste, texte, index, selectionne, focus);
                }
            });
            int reponse = JOptionPane.showConfirmDialog(this, new Object[] {"Consultation concernée :", choix},
                    ordonnance ? "Nouvelle ordonnance" : "Nouveau certificat", JOptionPane.OK_CANCEL_OPTION,
                    JOptionPane.PLAIN_MESSAGE);
            if (reponse != JOptionPane.OK_OPTION || choix.getSelectedItem() == null) {
                return;
            }
            Consultation consultation = (Consultation) choix.getSelectedItem();
            Optional<? extends DocumentMedical> cree = ordonnance
                    ? new DialogueOrdonnance(this, contexte, consultation, null).afficher()
                    : new DialogueCertificat(this, contexte, consultation, null).afficher();
            cree.ifPresent(this::apresEnregistrement);
        }, erreur -> Dialogues.erreur(this, erreur));
    }

    private void modifier() {
        DocumentMedical document = Ecrans.selection(table, modele);
        Optional<? extends DocumentMedical> modifie = Optional.empty();
        if (document instanceof Ordonnance ordonnance) {
            modifie = new DialogueOrdonnance(this, contexte, null, ordonnance).afficher();
        } else if (document instanceof Certificat certificat) {
            modifie = new DialogueCertificat(this, contexte, null, certificat).afficher();
        }
        modifie.ifPresent(this::apresEnregistrement);
    }

    private void apresEnregistrement(DocumentMedical document) {
        TacheFond.lancer(() -> contexte.documents().listerRecents(), liste -> {
            documents = liste;
            filtrer(document);
            if (Dialogues.confirmer(this, document.getTitre() + " enregistré(e). Voulez-vous l'imprimer maintenant ?")) {
                imprimer();
            }
        }, erreur -> Dialogues.erreur(this, erreur));
    }
}
