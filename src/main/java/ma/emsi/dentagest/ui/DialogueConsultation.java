package ma.emsi.dentagest.ui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;

import ma.emsi.dentagest.ContexteApplication;
import ma.emsi.dentagest.exception.ValidationException;
import ma.emsi.dentagest.model.Acte;
import ma.emsi.dentagest.model.ActeRealise;
import ma.emsi.dentagest.model.Consultation;
import ma.emsi.dentagest.model.Patient;
import ma.emsi.dentagest.model.RendezVous;
import ma.emsi.dentagest.service.SaisieConsultation;
import ma.emsi.dentagest.service.SaisieConsultation.LigneActe;
import ma.emsi.dentagest.util.Formats;
import ma.emsi.dentagest.util.Textes;

/**
 * Saisie d'une consultation (EF-14) et de ses actes (EF-15) par le
 * dentiste. Les allergies et antécédents du patient s'affichent en tête dès
 * qu'il est choisi. Les actes sont choisis dans le catalogue, avec la dent
 * concernée en numérotation internationale ; le prix est celui du catalogue
 * au moment de l'ajout (RG-04).
 */
final class DialogueConsultation extends DialogueFormulaire<Consultation> {

    private static final long serialVersionUID = 1L;

    private static final String SANS_RENDEZ_VOUS = "Sans rendez-vous (urgence)";

    /** Acte en cours de saisie : un acte déjà enregistré garde son identifiant et son prix. */
    private record Ligne(Integer id, Acte acte, Integer dent, BigDecimal prix) {
    }

    private final transient ContexteApplication contexte;
    private final transient Consultation existant;
    private final boolean actesModifiables;
    private transient Patient patient;

    private final JTextField champPatient = new JTextField(28);
    private final JButton boutonChoisir = new JButton("Choisir…");
    private final BandeauAlerteMedicale alertes = new BandeauAlerteMedicale();
    private final JComboBox<Object> listeRendezVous = new JComboBox<>();
    private final JTextField champDate = new JTextField(10);
    private final JTextField champHeure = new JTextField(6);
    private final JTextArea champObservations = new JTextArea(4, 30);

    private final transient List<Ligne> lignes = new ArrayList<>();
    private final ModeleTable<Ligne> modeleActes = new ModeleTable<>(List.of(
            ModeleTable.colonne("Code", String.class, ligne -> ligne.acte().getCode()),
            ModeleTable.colonne("Acte", String.class, ligne -> ligne.acte().getLibelle()),
            ModeleTable.colonne("Dent", Integer.class, Ligne::dent),
            ModeleTable.colonne("Prix", BigDecimal.class, Ligne::prix)));
    private final JTable tableActes = Ecrans.table(modeleActes);
    private final JComboBox<Acte> listeActes = new JComboBox<>();
    private final JTextField champDent = new JTextField(3);
    private final JButton boutonAjouter = new JButton("Ajouter");
    private final JButton boutonRetirer = new JButton("Retirer");
    private final JLabel total = new JLabel();

    /**
     * @param existant   consultation à modifier, ou {@code null} pour une nouvelle consultation
     * @param patientInitial patient présélectionné en création (depuis un rendez-vous), ou {@code null}
     * @param rendezVousInitial rendez-vous présélectionné en création, ou {@code null}
     * @param facturee   vrai si la consultation existante est déjà facturée : ses actes sont figés
     */
    DialogueConsultation(Component parent, ContexteApplication contexte, Consultation existant, Patient patientInitial,
                         RendezVous rendezVousInitial, boolean facturee) {
        super(parent, existant == null ? "Nouvelle consultation" : "Modifier la consultation",
                existant == null ? "Enregistrer la consultation" : "Enregistrer");
        this.contexte = contexte;
        this.existant = existant;
        this.actesModifiables = !facturee;

        champPatient.setEditable(false);
        champPatient.setFocusable(false);
        JPanel choixPatient = new JPanel(new BorderLayout(6, 0));
        choixPatient.setOpaque(false);
        choixPatient.add(champPatient, BorderLayout.CENTER);
        choixPatient.add(boutonChoisir, BorderLayout.EAST);
        boutonChoisir.addActionListener(e -> DialogueChoixPatient.choisir(this, contexte)
                .ifPresent(choisi -> definirPatient(choisi, null)));

        champObservations.setLineWrap(true);
        champObservations.setWrapStyleWord(true);

        formulaire.ajouter("patient", "Patient", true, choixPatient);
        formulaire.ajouter("alertes", " ", false, alertes);
        formulaire.ajouter("rendezVous", "Rendez-vous", false, listeRendezVous);
        formulaire.ajouter("date", "Date", true, Ecrans.ligne(champDate, new JLabel("à"), champHeure));
        formulaire.ajouter("observations", "Observations", false, new JScrollPane(champObservations));
        formulaire.ajouter("actes", "Actes réalisés", false, construireActes());

        if (existant != null) {
            definirPatient(existant.getPatient(), null);
            boutonChoisir.setEnabled(false);
            listeRendezVous.setModel(new DefaultComboBoxModel<>(new Object[] {
                    existant.getRendezVous() == null ? SANS_RENDEZ_VOUS : libelle(existant.getRendezVous())}));
            listeRendezVous.setEnabled(false);
            champDate.setText(Formats.date(existant.getDate()));
            champHeure.setText(Formats.heure(existant.getDate()));
            champObservations.setText(existant.getObservations());
            for (ActeRealise acte : existant.getActes()) {
                lignes.add(new Ligne(acte.getId(), acte.getActe(), acte.getDent(), acte.getPrixApplique()));
            }
            if (facturee) {
                formulaire.ajouterAide("Consultation facturée : les actes ne peuvent plus être modifiés.");
            }
        } else {
            LocalDateTime maintenant = LocalDateTime.now();
            champDate.setText(Formats.date(maintenant));
            champHeure.setText(Formats.heure(maintenant));
            listeRendezVous.setModel(new DefaultComboBoxModel<>(new Object[] {SANS_RENDEZ_VOUS}));
            if (patientInitial != null) {
                definirPatient(patientInitial, rendezVousInitial);
            }
        }
        actualiserActes();
        chargerCatalogue();
        terminerConstruction(true);
    }

    private JPanel construireActes() {
        tableActes.setAutoCreateRowSorter(false);
        Ecrans.largeurs(tableActes, 60, 230, 50, 100);
        JScrollPane defilement = Ecrans.defilement(tableActes);
        defilement.setPreferredSize(new Dimension(460, 130));

        champDent.setToolTipText("Numéro de la dent (11 à 48), facultatif");
        boutonAjouter.addActionListener(e -> ajouterActe());
        boutonRetirer.addActionListener(e -> retirerActe());
        champDent.addActionListener(e -> ajouterActe());
        tableActes.getSelectionModel().addListSelectionListener(e -> actualiserBoutonsActes());
        listeActes.setPrototypeDisplayValue(new Acte("XXXX", "Dévitalisation (traitement endo)", BigDecimal.ZERO));
        listeActes.setRenderer(new javax.swing.DefaultListCellRenderer() {
            private static final long serialVersionUID = 1L;

            @Override
            public Component getListCellRendererComponent(javax.swing.JList<?> liste, Object valeur, int index,
                                                          boolean selectionne, boolean focus) {
                Object texte = valeur instanceof Acte acte
                        ? acte.getLibelle() + "  ·  " + Formats.montant(acte.getTarif()) : valeur;
                return super.getListCellRendererComponent(liste, texte, index, selectionne, focus);
            }
        });

        JPanel saisie = Ecrans.ligne(listeActes, new JLabel("Dent"), champDent, boutonAjouter, boutonRetirer);
        saisie.setBorder(javax.swing.BorderFactory.createEmptyBorder(0, -8, 6, 0));
        total.setFont(Theme.police(Font.BOLD, 13f));
        JPanel bas = new JPanel(new BorderLayout());
        bas.setOpaque(false);
        bas.add(total, BorderLayout.EAST);

        JPanel panneau = new JPanel(new BorderLayout(0, 4));
        panneau.setOpaque(false);
        if (actesModifiables) {
            panneau.add(saisie, BorderLayout.NORTH);
        }
        panneau.add(defilement, BorderLayout.CENTER);
        panneau.add(bas, BorderLayout.SOUTH);
        return panneau;
    }

    private void chargerCatalogue() {
        TacheFond.lancer(() -> contexte.catalogue().actesProposes(), actes -> {
            listeActes.setModel(new DefaultComboBoxModel<>(actes.toArray(Acte[]::new)));
            actualiserBoutonsActes();
        }, erreur -> Dialogues.erreur(this, erreur));
    }

    /** Choisit le patient, affiche ses alertes médicales et charge ses rendez-vous rattachables. */
    private void definirPatient(Patient choisi, RendezVous rendezVousInitial) {
        this.patient = choisi;
        champPatient.setText(DialogueChoixPatient.resume(choisi));
        alertes.afficher(choisi);
        if (existant == null) {
            int id = choisi.getId();
            TacheFond.lancer(() -> contexte.consultations().rendezVousRattachables(id), rendezVous -> {
                DefaultComboBoxModel<Object> modele = new DefaultComboBoxModel<>();
                modele.addElement(SANS_RENDEZ_VOUS);
                rendezVous.forEach(modele::addElement);
                listeRendezVous.setModel(modele);
                listeRendezVous.setRenderer(new javax.swing.DefaultListCellRenderer() {
                    private static final long serialVersionUID = 1L;

                    @Override
                    public Component getListCellRendererComponent(javax.swing.JList<?> liste, Object valeur, int index,
                                                                  boolean selectionne, boolean focus) {
                        return super.getListCellRendererComponent(liste,
                                valeur instanceof RendezVous rdv ? libelle(rdv) : valeur, index, selectionne, focus);
                    }
                });
                // le rendez-vous d'aujourd'hui, ou celui demandé, est proposé d'office
                rendezVous.stream()
                        .filter(rdv -> rendezVousInitial != null ? rdv.getId().equals(rendezVousInitial.getId())
                                : rdv.getDateHeure().toLocalDate().equals(LocalDate.now()))
                        .findFirst()
                        .ifPresent(listeRendezVous::setSelectedItem);
            }, erreur -> Dialogues.erreur(this, erreur));
        }
        pack();
    }

    private static String libelle(RendezVous rdv) {
        return Formats.dateHeure(rdv.getDateHeure()) + " - " + rdv.getMotif() + " (" + rdv.getStatut().getLibelle() + ")";
    }

    // ------------------------------------------------------------------
    //  Actes
    // ------------------------------------------------------------------

    private void ajouterActe() {
        Acte acte = (Acte) listeActes.getSelectedItem();
        if (acte == null) {
            return;
        }
        Integer dent = null;
        String saisie = Textes.nettoyer(champDent.getText());
        if (saisie != null) {
            try {
                dent = Integer.valueOf(saisie);
            } catch (NumberFormatException e) {
                formulaire.signaler("actes", "Le numéro de dent doit être un nombre de 11 à 48.");
                return;
            }
            if (!ActeRealise.estDentValide(dent)) {
                formulaire.signaler("actes", "La dent " + dent + " n'existe pas. Numérotation internationale : "
                        + "11 à 18, 21 à 28, 31 à 38, 41 à 48.");
                return;
            }
        }
        formulaire.effacerErreur();
        lignes.add(new Ligne(null, acte, dent, acte.getTarif()));
        champDent.setText("");
        actualiserActes();
        tableActes.setRowSelectionInterval(lignes.size() - 1, lignes.size() - 1);
    }

    private void retirerActe() {
        int ligne = tableActes.getSelectedRow();
        if (ligne >= 0) {
            lignes.remove(ligne);
            actualiserActes();
        }
    }

    private void actualiserActes() {
        modeleActes.definir(lignes);
        BigDecimal somme = lignes.stream().map(Ligne::prix).reduce(BigDecimal.ZERO, BigDecimal::add);
        total.setText("Total : " + Formats.montant(somme));
        actualiserBoutonsActes();
    }

    private void actualiserBoutonsActes() {
        boutonAjouter.setEnabled(actesModifiables && listeActes.getItemCount() > 0);
        boutonRetirer.setEnabled(actesModifiables && tableActes.getSelectedRow() >= 0);
        listeActes.setEnabled(actesModifiables);
        champDent.setEnabled(actesModifiables);
    }

    // ------------------------------------------------------------------

    @Override
    protected TacheFond.Tache<Consultation> preparerEnregistrement() {
        Integer patientId = patient == null ? null : patient.getId();
        Integer rendezVousId = listeRendezVous.getSelectedItem() instanceof RendezVous rdv ? rdv.getId() : null;
        String date = champDate.getText();
        String heure = champHeure.getText();
        String observations = champObservations.getText();
        List<LigneActe> actes = lignes.stream()
                .map(ligne -> new LigneActe(ligne.id(), ligne.acte().getCode(), ligne.dent()))
                .toList();
        Integer id = existant == null ? null : existant.getId();
        boolean sansActe = actes.isEmpty();

        return () -> {
            if (patientId == null) {
                throw new ValidationException("patient", "Choisissez le patient.");
            }
            LocalDate jour = Formats.lireDate("date", "La date", date, true);
            LocalTime debut = Formats.lireHeure("date", heure);
            SaisieConsultation saisie = new SaisieConsultation(patientId, rendezVousId, jour.atTime(debut),
                    observations, actes);
            if (sansActe && Textes.estVide(observations)) {
                throw new ValidationException("actes", "Ajoutez au moins un acte ou une observation.");
            }
            return id == null ? contexte.consultations().creer(saisie) : contexte.consultations().modifier(id, saisie);
        };
    }
}
