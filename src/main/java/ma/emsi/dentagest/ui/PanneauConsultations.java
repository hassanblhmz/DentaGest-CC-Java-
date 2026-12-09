package ma.emsi.dentagest.ui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;

import ma.emsi.dentagest.ContexteApplication;
import ma.emsi.dentagest.model.Consultation;
import ma.emsi.dentagest.model.NiveauAcces;
import ma.emsi.dentagest.model.RendezVous;
import ma.emsi.dentagest.model.StatutRendezVous;
import ma.emsi.dentagest.util.Formats;
import ma.emsi.dentagest.util.Textes;

/**
 * Écran des consultations (module M4), réservé au dentiste : liste des
 * consultations récentes, saisie d'une consultation et de ses actes, et
 * accès direct aux ordonnances et certificats (M6).
 *
 * <p>À droite, les rendez-vous du jour du dentiste : un double-clic ouvre
 * la consultation correspondante, patient et rendez-vous déjà choisis.</p>
 */
final class PanneauConsultations extends JPanel {

    private static final long serialVersionUID = 1L;

    /** Périodes proposées, en jours. */
    private static final String[] PERIODES = {"7 derniers jours", "30 derniers jours", "3 derniers mois",
            "12 derniers mois"};
    private static final int[] JOURS = {7, 30, 92, 365};

    private final transient ContexteApplication contexte;

    private transient List<Consultation> consultations = List.of();
    private final ModeleTable<Consultation> modele = new ModeleTable<>(List.of(
            ModeleTable.colonne("Date", String.class, consultation -> Formats.dateHeure(consultation.getDate())),
            ModeleTable.colonne("Patient", String.class, consultation -> consultation.getPatient().getNomComplet()),
            ModeleTable.colonne("N° dossier", String.class, consultation -> consultation.getPatient().getNumeroDossier()),
            ModeleTable.colonne("Dentiste", String.class, consultation -> consultation.getDentiste().getNomComplet()),
            ModeleTable.colonne("Actes", String.class, DialogueDossierPatient::resumeActes),
            ModeleTable.colonne("Montant", BigDecimal.class, Consultation::getMontantTotal)));
    private final JTable table = Ecrans.table(modele);
    private final JComboBox<String> listePeriodes = new JComboBox<>(PERIODES);
    private final JCheckBox seulementLesMiennes = new JCheckBox("Mes consultations seulement", true);
    private final JTextField champRecherche = new JTextField(16);
    private final JLabel compteur = Theme.texteDiscret(" ");

    private final DefaultListModel<RendezVous> rendezVousDuJour = new DefaultListModel<>();
    private final JList<RendezVous> listeDuJour = new JList<>(rendezVousDuJour);

    private final JButton boutonNouvelle = Theme.boutonPrincipal("Nouvelle consultation");
    private final JButton boutonModifier = new JButton("Modifier");
    private final JButton boutonDossier = new JButton("Dossier du patient");
    private final JButton boutonOrdonnance = new JButton("Rédiger une ordonnance");
    private final JButton boutonCertificat = new JButton("Établir un certificat");
    private final JButton boutonActualiser = new JButton("Actualiser");

    PanneauConsultations(ContexteApplication contexte, NiveauAcces niveau) {
        super(new BorderLayout());
        this.contexte = contexte;

        seulementLesMiennes.setOpaque(false);
        JLabel etiquette = new JLabel("Patient");
        etiquette.setLabelFor(champRecherche);
        JPanel panneau = Ecrans.panneau();
        panneau.add(Ecrans.entete("Consultations et actes",
                Ecrans.ligne(listePeriodes, seulementLesMiennes, etiquette, champRecherche), compteur),
                BorderLayout.NORTH);
        JPanel centre = new JPanel(new BorderLayout(14, 0));
        centre.setOpaque(false);
        centre.add(Ecrans.defilement(table), BorderLayout.CENTER);
        centre.add(construireDuJour(), BorderLayout.EAST);
        panneau.add(centre, BorderLayout.CENTER);
        JPanel actions = Ecrans.ligne();
        if (niveau.permetEcriture()) {
            actions.add(boutonNouvelle);
            actions.add(Box.createHorizontalStrut(8));
            actions.add(boutonModifier);
        }
        actions.add(boutonDossier);
        actions.add(Box.createHorizontalStrut(8));
        if (contexte.documents().peutRediger()) {
            actions.add(boutonOrdonnance);
            actions.add(boutonCertificat);
            actions.add(Box.createHorizontalStrut(8));
        }
        actions.add(boutonActualiser);
        panneau.add(actions, BorderLayout.SOUTH);
        add(panneau, BorderLayout.CENTER);
        Ecrans.largeurs(table, 110, 140, 75, 120, 170, 90);

        listePeriodes.setSelectedIndex(1);
        listePeriodes.addActionListener(e -> charger(null));
        seulementLesMiennes.addActionListener(e -> filtrer(null));
        Ecrans.surFrappe(champRecherche, () -> filtrer(null));
        table.getSelectionModel().addListSelectionListener(e -> actualiserBoutons());
        Ecrans.surDoubleClic(table, this::modifier);
        boutonNouvelle.addActionListener(e -> nouvelle(null));
        boutonModifier.addActionListener(e -> modifier());
        boutonDossier.addActionListener(e -> {
            Consultation consultation = Ecrans.selection(table, modele);
            if (consultation != null) {
                DialogueDossierPatient.ouvrir(this, contexte, consultation.getPatient().getId());
            }
        });
        boutonOrdonnance.addActionListener(e -> rediger(true));
        boutonCertificat.addActionListener(e -> rediger(false));
        boutonActualiser.addActionListener(e -> charger(idSelectionne()));

        actualiserBoutons();
        charger(null);
    }

    private JPanel construireDuJour() {
        listeDuJour.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        listeDuJour.setCellRenderer(new javax.swing.DefaultListCellRenderer() {
            private static final long serialVersionUID = 1L;

            @Override
            public Component getListCellRendererComponent(JList<?> liste, Object valeur, int index,
                                                          boolean selectionne, boolean focus) {
                RendezVous rdv = (RendezVous) valeur;
                String texte = "<html><b>" + Formats.heure(rdv.getDateHeure()) + "</b>  "
                        + Dialogues.echapper(rdv.getPatient().getNomComplet()) + "<br><font color='#5B6B73'>"
                        + Dialogues.echapper(rdv.getMotif()) + " · " + rdv.getStatut().getLibelle() + "</font></html>";
                super.getListCellRendererComponent(liste, texte, index, selectionne, focus);
                setBorder(BorderFactory.createEmptyBorder(5, 8, 5, 8));
                return this;
            }
        });
        Ecrans.surDoubleClicListe(listeDuJour, () -> {
            RendezVous rdv = listeDuJour.getSelectedValue();
            if (rdv != null && rdv.getStatut() != StatutRendezVous.ANNULE && rdv.getStatut() != StatutRendezVous.ABSENT) {
                nouvelle(rdv);
            }
        });
        JLabel titre = new JLabel("Mes rendez-vous du jour");
        titre.setFont(Theme.police(Font.BOLD, 13f));
        JLabel aide = Theme.texteDiscret("Double-clic : commencer la consultation");
        aide.setFont(Theme.police(Font.PLAIN, 11f));
        JPanel haut = new JPanel(new BorderLayout());
        haut.setOpaque(false);
        haut.add(titre, BorderLayout.NORTH);
        haut.add(aide, BorderLayout.SOUTH);

        JPanel panneau = new JPanel(new BorderLayout(0, 6));
        panneau.setOpaque(false);
        panneau.setPreferredSize(new Dimension(240, 0));
        panneau.add(haut, BorderLayout.NORTH);
        panneau.add(Ecrans.defilement(listeDuJour), BorderLayout.CENTER);
        return panneau;
    }

    // ------------------------------------------------------------------

    private void charger(Integer idASelectionner) {
        LocalDate au = LocalDate.now();
        LocalDate du = au.minusDays(JOURS[Math.max(0, listePeriodes.getSelectedIndex())] - 1L);
        boutonActualiser.setEnabled(false);
        TacheFond.lancer(() -> contexte.consultations().lister(du, au, false), liste -> {
            boutonActualiser.setEnabled(true);
            consultations = liste;
            filtrer(idASelectionner);
        }, erreur -> {
            boutonActualiser.setEnabled(true);
            Dialogues.erreur(this, erreur);
        });
        TacheFond.lancer(() -> contexte.rendezVous().duJour(au), liste -> {
            rendezVousDuJour.clear();
            liste.forEach(rendezVousDuJour::addElement);
        }, erreur -> Dialogues.erreur(this, erreur));
    }

    private void filtrer(Integer idASelectionner) {
        Integer idVoulu = idASelectionner != null ? idASelectionner : idSelectionne();
        String recherche = champRecherche.getText();
        boolean miennes = seulementLesMiennes.isSelected();
        List<Consultation> affichees = consultations.stream()
                .filter(c -> !miennes || contexte.session().estUtilisateurConnecte(c.getDentiste().getId()))
                .filter(c -> Textes.estVide(recherche) || Textes.contient(c.getPatient().getNomComplet(), recherche)
                        || Textes.contient(c.getPatient().getNumeroDossier(), recherche))
                .toList();
        modele.definir(affichees);
        BigDecimal total = affichees.stream().map(Consultation::getMontantTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        compteur.setText(affichees.size() + " consultation(s)  ·  " + Formats.montant(total) + " d'actes");
        Ecrans.selectionner(table, modele, Consultation::getId, idVoulu);
        actualiserBoutons();
    }

    private Integer idSelectionne() {
        Consultation consultation = Ecrans.selection(table, modele);
        return consultation == null ? null : consultation.getId();
    }

    private void actualiserBoutons() {
        Consultation consultation = Ecrans.selection(table, modele);
        boolean mienne = consultation != null && contexte.session().estUtilisateurConnecte(consultation.getDentiste().getId());
        boutonModifier.setEnabled(mienne);
        boutonDossier.setEnabled(consultation != null);
        boutonOrdonnance.setEnabled(mienne);
        boutonCertificat.setEnabled(mienne);
    }

    private void nouvelle(RendezVous depuis) {
        new DialogueConsultation(this, contexte, null, depuis == null ? null : depuis.getPatient(), depuis, false)
                .afficher().ifPresent(cree -> charger(cree.getId()));
    }

    private void modifier() {
        Consultation consultation = Ecrans.selection(table, modele);
        if (consultation == null || !contexte.session().estUtilisateurConnecte(consultation.getDentiste().getId())) {
            return;
        }
        int id = consultation.getId();
        TacheFond.lancer(() -> contexte.consultations().estFacturee(id),
                facturee -> new DialogueConsultation(this, contexte, consultation, null, null, facturee).afficher()
                        .ifPresent(modifiee -> charger(modifiee.getId())),
                erreur -> Dialogues.erreur(this, erreur));
    }

    private void rediger(boolean ordonnance) {
        Consultation consultation = Ecrans.selection(table, modele);
        if (consultation == null) {
            return;
        }
        java.util.Optional<? extends ma.emsi.dentagest.model.DocumentMedical> document = ordonnance
                ? new DialogueOrdonnance(this, contexte, consultation, null).afficher()
                : new DialogueCertificat(this, contexte, consultation, null).afficher();
        document.ifPresent(cree -> {
            if (Dialogues.confirmer(this, (ordonnance ? "L'ordonnance a été enregistrée." : "Le certificat a été enregistré.")
                    + " Voulez-vous l'imprimer maintenant ?")) {
                Fichiers.produireEtImprimer(this, PanneauDocuments.nomFichier(cree),
                        () -> contexte.documents().pdf(cree));
            }
        });
    }
}
