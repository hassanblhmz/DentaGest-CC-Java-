package ma.emsi.dentagest.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.GridLayout;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextField;

import ma.emsi.dentagest.ContexteApplication;
import ma.emsi.dentagest.model.Consultation;
import ma.emsi.dentagest.model.EtatCaisse;
import ma.emsi.dentagest.model.Facture;
import ma.emsi.dentagest.model.ModePaiement;
import ma.emsi.dentagest.model.NiveauAcces;
import ma.emsi.dentagest.model.Paiement;
import ma.emsi.dentagest.model.StatutFacture;
import ma.emsi.dentagest.service.FacturationService;
import ma.emsi.dentagest.util.Formats;
import ma.emsi.dentagest.util.Textes;

/**
 * Écran de facturation et de caisse (module M5), en trois onglets :
 * <ul>
 *   <li><b>Factures</b> : liste avec le filtre des factures non soldées
 *       (EF-19), enregistrement des paiements (EF-18), PDF (EF-23) et CSV (EF-27) ;</li>
 *   <li><b>À facturer</b> : consultations sans facture, et génération de la
 *       facture (EF-17) ;</li>
 *   <li><b>Caisse</b> : état de caisse d'une journée par mode de paiement (EF-20).</li>
 * </ul>
 * La secrétaire facture et encaisse ; l'administrateur et le dentiste consultent.
 */
final class PanneauFacturation extends JPanel {

    private static final long serialVersionUID = 1L;

    private static final String NON_SOLDEES = "Impayées et partielles";
    private static final String CE_MOIS = "Ce mois-ci";
    private static final String TROIS_MOIS = "3 derniers mois";
    private static final String DOUZE_MOIS = "12 derniers mois";

    private final transient ContexteApplication contexte;
    private final boolean encaissement;

    // --- onglet Factures
    private transient List<Facture> factures = List.of();
    private final ModeleTable<Facture> modeleFactures = new ModeleTable<>(List.of(
            ModeleTable.colonne("Numéro", String.class, Facture::getNumero),
            ModeleTable.colonne("Date", String.class, facture -> Formats.date(facture.getDate())),
            ModeleTable.colonne("Patient", String.class, facture -> facture.getConsultation().getPatient().getNomComplet()),
            ModeleTable.colonne("Dentiste", String.class, facture -> facture.getConsultation().getDentiste().getNomComplet()),
            ModeleTable.colonne("Montant", BigDecimal.class, Facture::getMontantTotal),
            ModeleTable.colonne("Payé", BigDecimal.class, Facture::getMontantPaye),
            ModeleTable.colonne("Reste", BigDecimal.class, Facture::getResteAPayer),
            ModeleTable.colonne("Statut", String.class, facture -> facture.getStatut().getLibelle())));
    private final JTable tableFactures = Ecrans.table(modeleFactures);
    private final JComboBox<String> filtrePeriode = new JComboBox<>(new String[] {NON_SOLDEES, CE_MOIS, TROIS_MOIS,
            DOUZE_MOIS});
    private final JTextField rechercheFactures = new JTextField(14);
    private final JLabel resumeFactures = Theme.texteDiscret(" ");
    private final JButton boutonPaiement = Theme.boutonPrincipal("Enregistrer un paiement");
    private final JButton boutonDetail = new JButton("Détail");
    private final JButton boutonImprimer = new JButton("Imprimer");
    private final JButton boutonPdf = new JButton("Exporter en PDF");
    private final JButton boutonCsv = new JButton("Exporter en CSV");

    // --- onglet À facturer
    private final ModeleTable<Consultation> modeleAFacturer = new ModeleTable<>(List.of(
            ModeleTable.colonne("Date", String.class, consultation -> Formats.dateHeure(consultation.getDate())),
            ModeleTable.colonne("Patient", String.class, consultation -> consultation.getPatient().getNomComplet()),
            ModeleTable.colonne("N° dossier", String.class, consultation -> consultation.getPatient().getNumeroDossier()),
            ModeleTable.colonne("Dentiste", String.class, consultation -> consultation.getDentiste().getNomComplet()),
            ModeleTable.colonne("Actes", String.class, DialogueDossierPatient::resumeActes),
            ModeleTable.colonne("Montant", BigDecimal.class, Consultation::getMontantTotal)));
    private final JTable tableAFacturer = Ecrans.table(modeleAFacturer);
    private final JButton boutonFacturer = Theme.boutonPrincipal("Générer la facture");
    private final JLabel resumeAFacturer = Theme.texteDiscret(" ");

    // --- onglet Caisse
    private LocalDate jourCaisse = LocalDate.now();
    private final JLabel titreCaisse = new JLabel();
    private final JPanel cartesCaisse = new JPanel(new GridLayout(1, 0, 12, 0));
    private final ModeleTable<Paiement> modeleCaisse = new ModeleTable<>(List.of(
            ModeleTable.colonne("Heure", String.class, paiement -> Formats.heure(paiement.getDate())),
            ModeleTable.colonne("Facture", String.class, paiement -> paiement.getFacture().getNumero()),
            ModeleTable.colonne("Patient", String.class,
                    paiement -> paiement.getFacture().getConsultation().getPatient().getNomComplet()),
            ModeleTable.colonne("Mode", String.class, paiement -> paiement.getMode().getLibelle()),
            ModeleTable.colonne("Montant", BigDecimal.class, Paiement::getMontant)));
    private final JTable tableCaisse = Ecrans.table(modeleCaisse);

    private final JTabbedPane onglets = new JTabbedPane();

    PanneauFacturation(ContexteApplication contexte, NiveauAcces niveau) {
        super(new BorderLayout());
        this.contexte = contexte;
        this.encaissement = niveau.permetEcriture();

        onglets.addTab("Factures", ongletFactures());
        onglets.addTab("À facturer", ongletAFacturer());
        onglets.addTab("Caisse du jour", ongletCaisse());
        onglets.addChangeListener(e -> chargerOngletCourant());

        JPanel panneau = Ecrans.panneau();
        panneau.add(Theme.titre("Facturation et caisse"), BorderLayout.NORTH);
        panneau.add(onglets, BorderLayout.CENTER);
        add(panneau, BorderLayout.CENTER);
        chargerFactures(null);
    }

    private void chargerOngletCourant() {
        switch (onglets.getSelectedIndex()) {
            case 0 -> chargerFactures(idFactureSelectionnee());
            case 1 -> chargerAFacturer();
            default -> chargerCaisse();
        }
    }

    // ------------------------------------------------------------------
    //  Onglet Factures (EF-18, EF-19, EF-23, EF-27)
    // ------------------------------------------------------------------

    private JPanel ongletFactures() {
        JLabel etiquette = new JLabel("Rechercher");
        etiquette.setLabelFor(rechercheFactures);
        rechercheFactures.setToolTipText("Numéro de facture, patient ou numéro de dossier");
        JButton actualiser = new JButton("Actualiser");
        JPanel actions = Ecrans.ligne();
        if (encaissement) {
            actions.add(boutonPaiement);
            actions.add(Box.createHorizontalStrut(8));
        }
        actions.add(boutonDetail);
        actions.add(boutonImprimer);
        actions.add(boutonPdf);
        actions.add(Box.createHorizontalStrut(8));
        actions.add(boutonCsv);
        actions.add(actualiser);

        JPanel onglet = onglet();
        onglet.add(bandeau(Ecrans.ligne(filtrePeriode, etiquette, rechercheFactures), resumeFactures), BorderLayout.NORTH);
        onglet.add(Ecrans.defilement(tableFactures), BorderLayout.CENTER);
        onglet.add(actions, BorderLayout.SOUTH);
        Ecrans.largeurs(tableFactures, 110, 80, 150, 130, 100, 100, 100, 130);
        tableFactures.setDefaultRenderer(String.class, new RenduStatut());

        filtrePeriode.addActionListener(e -> chargerFactures(null));
        Ecrans.surFrappe(rechercheFactures, () -> filtrerFactures(null));
        tableFactures.getSelectionModel().addListSelectionListener(e -> actualiserBoutonsFactures());
        Ecrans.surDoubleClic(tableFactures, this::detail);
        boutonPaiement.addActionListener(e -> payer());
        boutonDetail.addActionListener(e -> detail());
        boutonImprimer.addActionListener(e -> {
            Facture facture = factureSelectionnee();
            if (facture != null) {
                Fichiers.produireEtImprimer(this, "facture-" + facture.getNumero() + ".pdf",
                        () -> contexte.facturation().pdfFacture(facture.getId()));
            }
        });
        boutonPdf.addActionListener(e -> {
            Facture facture = factureSelectionnee();
            if (facture != null) {
                Fichiers.produireEtEnregistrer(this, "facture-" + facture.getNumero() + ".pdf", "pdf",
                        () -> contexte.facturation().pdfFacture(facture.getId()));
            }
        });
        boutonCsv.addActionListener(e -> {
            List<Facture> affichees = modeleFactures.elements();
            Fichiers.produireEtEnregistrer(this, "factures-" + LocalDate.now() + ".csv", "csv",
                    () -> contexte.facturation().csv(affichees));
        });
        actualiser.addActionListener(e -> chargerFactures(idFactureSelectionnee()));
        actualiserBoutonsFactures();
        return onglet;
    }

    private void chargerFactures(Integer idASelectionner) {
        String periode = (String) filtrePeriode.getSelectedItem();
        LocalDate aujourdhui = LocalDate.now();
        TacheFond.lancer(() -> switch (periode) {
            case CE_MOIS -> contexte.facturation().lister(aujourdhui.withDayOfMonth(1), aujourdhui);
            case TROIS_MOIS -> contexte.facturation().lister(aujourdhui.minusMonths(3), aujourdhui);
            case DOUZE_MOIS -> contexte.facturation().lister(aujourdhui.minusMonths(12), aujourdhui);
            default -> contexte.facturation().listerNonSoldees();
        }, liste -> {
            factures = liste;
            filtrerFactures(idASelectionner);
        }, erreur -> Dialogues.erreur(this, erreur));
    }

    private void filtrerFactures(Integer idASelectionner) {
        Integer idVoulu = idASelectionner != null ? idASelectionner : idFactureSelectionnee();
        String recherche = rechercheFactures.getText();
        List<Facture> affichees = factures.stream()
                .filter(f -> Textes.estVide(recherche) || Textes.contient(f.getNumero(), recherche)
                        || Textes.contient(f.getConsultation().getPatient().getNomComplet(), recherche)
                        || Textes.contient(f.getConsultation().getPatient().getNumeroDossier(), recherche))
                .toList();
        modeleFactures.definir(affichees);
        BigDecimal facture = affichees.stream().map(Facture::getMontantTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        resumeFactures.setText(affichees.size() + " facture(s)  ·  facturé " + Formats.montant(facture)
                + "  ·  reste dû " + Formats.montant(FacturationService.totalRestantDu(affichees)));
        Ecrans.selectionner(tableFactures, modeleFactures, Facture::getId, idVoulu);
        actualiserBoutonsFactures();
    }

    private Facture factureSelectionnee() {
        return Ecrans.selection(tableFactures, modeleFactures);
    }

    private Integer idFactureSelectionnee() {
        Facture facture = factureSelectionnee();
        return facture == null ? null : facture.getId();
    }

    private void actualiserBoutonsFactures() {
        Facture facture = factureSelectionnee();
        boutonPaiement.setEnabled(facture != null && !facture.estSoldee());
        boutonDetail.setEnabled(facture != null);
        boutonImprimer.setEnabled(facture != null);
        boutonPdf.setEnabled(facture != null);
    }

    private void payer() {
        Facture facture = factureSelectionnee();
        if (facture == null) {
            return;
        }
        new DialoguePaiement(this, contexte, facture).afficher().ifPresent(payee -> {
            Dialogues.information(this, "Paiement enregistré. Facture " + payee.getNumero() + " : "
                    + payee.getStatut().getLibelle().toLowerCase()
                    + (payee.estSoldee() ? "." : ", reste " + Formats.montant(payee.getResteAPayer()) + "."));
            chargerFactures(payee.getId());
        });
    }

    private void detail() {
        Facture facture = factureSelectionnee();
        if (facture != null) {
            DialogueDetailFacture.ouvrir(this, contexte, facture.getId());
        }
    }

    // ------------------------------------------------------------------
    //  Onglet À facturer (EF-17)
    // ------------------------------------------------------------------

    private JPanel ongletAFacturer() {
        JButton actualiser = new JButton("Actualiser");
        JPanel actions = Ecrans.ligne();
        if (encaissement) {
            actions.add(boutonFacturer);
            actions.add(Box.createHorizontalStrut(8));
        }
        actions.add(actualiser);
        JPanel onglet = onglet();
        onglet.add(bandeau(Ecrans.ligne(Theme.texteDiscret("Consultations avec des actes et sans facture")),
                resumeAFacturer), BorderLayout.NORTH);
        onglet.add(Ecrans.defilement(tableAFacturer), BorderLayout.CENTER);
        onglet.add(actions, BorderLayout.SOUTH);
        Ecrans.largeurs(tableAFacturer, 110, 150, 80, 130, 200, 100);

        tableAFacturer.getSelectionModel().addListSelectionListener(
                e -> boutonFacturer.setEnabled(tableAFacturer.getSelectedRow() >= 0));
        if (encaissement) {
            Ecrans.surDoubleClic(tableAFacturer, this::facturer);
        }
        boutonFacturer.setEnabled(false);
        boutonFacturer.addActionListener(e -> facturer());
        actualiser.addActionListener(e -> chargerAFacturer());
        return onglet;
    }

    private void chargerAFacturer() {
        TacheFond.lancer(() -> contexte.facturation().aFacturer(), consultations -> {
            modeleAFacturer.definir(consultations);
            BigDecimal total = consultations.stream().map(Consultation::getMontantTotal)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            resumeAFacturer.setText(consultations.size() + " consultation(s)  ·  " + Formats.montant(total));
            boutonFacturer.setEnabled(false);
        }, erreur -> Dialogues.erreur(this, erreur));
    }

    private void facturer() {
        Consultation consultation = Ecrans.selection(tableAFacturer, modeleAFacturer);
        if (consultation == null) {
            return;
        }
        new DialogueFacturer(this, contexte, consultation).afficher().ifPresent(facture -> {
            chargerAFacturer();
            if (Dialogues.confirmer(this, "La facture " + facture.getNumero() + " a été générée ("
                    + Formats.montant(facture.getMontantTotal()) + ", " + facture.getStatut().getLibelle().toLowerCase()
                    + "). Voulez-vous l'imprimer ?")) {
                Fichiers.produireEtImprimer(this, "facture-" + facture.getNumero() + ".pdf",
                        () -> contexte.facturation().pdfFacture(facture.getId()));
            }
        });
    }

    // ------------------------------------------------------------------
    //  Onglet Caisse (EF-20)
    // ------------------------------------------------------------------

    private JPanel ongletCaisse() {
        JButton precedent = new JButton("◀");
        JButton suivant = new JButton("▶");
        JButton aujourdhui = new JButton("Aujourd'hui");
        precedent.addActionListener(e -> {
            jourCaisse = jourCaisse.minusDays(1);
            chargerCaisse();
        });
        suivant.addActionListener(e -> {
            jourCaisse = jourCaisse.plusDays(1);
            chargerCaisse();
        });
        aujourdhui.addActionListener(e -> {
            jourCaisse = LocalDate.now();
            chargerCaisse();
        });
        titreCaisse.setFont(Theme.police(Font.BOLD, 14f));
        JButton imprimer = new JButton("Imprimer l'état de caisse");
        JButton pdf = new JButton("Exporter en PDF");
        imprimer.addActionListener(e -> {
            LocalDate jour = jourCaisse;
            Fichiers.produireEtImprimer(this, "caisse-" + jour + ".pdf", () -> contexte.facturation().pdfEtatDeCaisse(jour));
        });
        pdf.addActionListener(e -> {
            LocalDate jour = jourCaisse;
            Fichiers.produireEtEnregistrer(this, "caisse-" + jour + ".pdf", "pdf",
                    () -> contexte.facturation().pdfEtatDeCaisse(jour));
        });

        cartesCaisse.setOpaque(false);
        JPanel haut = new JPanel(new BorderLayout(0, 12));
        haut.setOpaque(false);
        haut.add(Ecrans.ligne(precedent, aujourdhui, suivant, Box.createHorizontalStrut(10), titreCaisse),
                BorderLayout.NORTH);
        haut.add(cartesCaisse, BorderLayout.CENTER);

        JPanel onglet = onglet();
        onglet.add(haut, BorderLayout.NORTH);
        onglet.add(Ecrans.defilement(tableCaisse), BorderLayout.CENTER);
        onglet.add(Ecrans.ligne(imprimer, pdf), BorderLayout.SOUTH);
        Ecrans.largeurs(tableCaisse, 60, 120, 200, 120, 110);
        return onglet;
    }

    private void chargerCaisse() {
        LocalDate jour = jourCaisse;
        titreCaisse.setText(Formats.dateLongue(jour));
        TacheFond.lancer(() -> contexte.facturation().etatDeCaisse(jour), this::afficherCaisse,
                erreur -> Dialogues.erreur(this, erreur));
    }

    private void afficherCaisse(EtatCaisse etat) {
        cartesCaisse.removeAll();
        for (Map.Entry<ModePaiement, BigDecimal> total : etat.parMode().entrySet()) {
            cartesCaisse.add(carte(total.getKey().getLibelle(), total.getValue(), Theme.TEXTE));
        }
        cartesCaisse.add(carte("Total encaissé (" + etat.nombre() + " paiement(s))", etat.total(), Theme.PRIMAIRE));
        cartesCaisse.revalidate();
        cartesCaisse.repaint();
        modeleCaisse.definir(etat.paiements());
    }

    static JPanel carte(String libelle, BigDecimal montant, Color couleur) {
        return carte(libelle, Formats.montant(montant), couleur);
    }

    /** Carte d'indicateur : un libellé discret et une valeur en grand. */
    static JPanel carte(String libelle, String valeur, Color couleur) {
        JPanel carte = new JPanel(new BorderLayout(0, 4));
        carte.setBackground(Theme.CARTE);
        carte.setBorder(Theme.bordureCarte(12));
        JLabel etiquette = Theme.texteDiscret(libelle);
        carte.add(etiquette, BorderLayout.NORTH);
        carte.add(Ecrans.etiquette(valeur, couleur, 18f), BorderLayout.CENTER);
        return carte;
    }

    // ------------------------------------------------------------------

    private static JPanel onglet() {
        JPanel onglet = new JPanel(new BorderLayout(0, 10));
        onglet.setBackground(Theme.FOND);
        onglet.setBorder(BorderFactory.createEmptyBorder(12, 4, 4, 4));
        return onglet;
    }

    private static JPanel bandeau(JComponent gauche, JComponent droite) {
        JPanel bandeau = new JPanel(new BorderLayout());
        bandeau.setOpaque(false);
        bandeau.add(gauche, BorderLayout.WEST);
        bandeau.add(droite, BorderLayout.EAST);
        return bandeau;
    }

    /** Colore la colonne « Statut » : rouge impayée, orange partielle, vert soldée. */
    private final class RenduStatut extends Ecrans.RenduTexte {

        private static final long serialVersionUID = 1L;

        @Override
        public Component getTableCellRendererComponent(JTable table, Object valeur, boolean selectionnee,
                                                       boolean focus, int ligne, int colonne) {
            super.getTableCellRendererComponent(table, valeur, selectionnee, focus, ligne, colonne);
            boolean colonneStatut = table.convertColumnIndexToModel(colonne) == 7;
            setFont(getFont().deriveFont(colonneStatut ? Font.BOLD : Font.PLAIN));
            if (colonneStatut && !selectionnee) {
                StatutFacture statut = modeleFactures.elementA(table.convertRowIndexToModel(ligne)).getStatut();
                setForeground(switch (statut) {
                    case IMPAYEE -> Theme.ERREUR;
                    case PARTIELLE -> new Color(0xB54708);
                    case SOLDEE -> Theme.SUCCES;
                });
            }
            return this;
        }
    }
}
