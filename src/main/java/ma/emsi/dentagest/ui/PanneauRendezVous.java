package ma.emsi.dentagest.ui;

import java.awt.BorderLayout;
import java.awt.Font;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JToggleButton;
import javax.swing.Timer;

import ma.emsi.dentagest.ContexteApplication;
import ma.emsi.dentagest.model.Agenda;
import ma.emsi.dentagest.model.Dentiste;
import ma.emsi.dentagest.model.NiveauAcces;
import ma.emsi.dentagest.model.RendezVous;
import ma.emsi.dentagest.model.StatutRendezVous;
import ma.emsi.dentagest.util.Formats;

/**
 * Écran des rendez-vous (module M3) : agenda d'un dentiste par jour ou par
 * semaine (EF-10), planification, déplacement et annulation (EF-09), suivi
 * du statut (EF-12).
 *
 * <p>La secrétaire choisit le dentiste dont elle gère l'agenda ; le dentiste
 * ne voit que le sien ; l'administrateur consulte sans modifier.</p>
 */
final class PanneauRendezVous extends JPanel {

    private static final long serialVersionUID = 1L;

    private final transient ContexteApplication contexte;
    private final boolean ecriture;

    private final VueAgenda vue;
    private final JComboBox<Dentiste> listeDentistes = new JComboBox<>();
    private final JToggleButton boutonJour = new JToggleButton("Jour");
    private final JToggleButton boutonSemaine = new JToggleButton("Semaine", true);
    private final JLabel periode = new JLabel(" ");
    private final JLabel detail = new JLabel(" ");

    private final JButton boutonNouveau = Theme.boutonPrincipal("Nouveau rendez-vous");
    private final JButton boutonDeplacer = new JButton("Déplacer");
    private final JButton boutonAnnuler = new JButton("Annuler le rendez-vous");
    private final JButton boutonHonore = new JButton("Patient venu");
    private final JButton boutonAbsent = new JButton("Patient absent");
    private final JButton boutonActualiser = new JButton("Actualiser");

    private final Timer horloge = new Timer(60_000, e -> repaint());
    private transient List<Dentiste> dentistes = List.of();
    private LocalDate reference = LocalDate.now();

    PanneauRendezVous(ContexteApplication contexte, NiveauAcces niveau) {
        super(new BorderLayout());
        this.contexte = contexte;
        this.ecriture = niveau.permetEcriture();
        this.vue = new VueAgenda(contexte.rendezVous().getHoraires());

        JPanel panneau = Ecrans.panneau();
        panneau.add(construireEntete(), BorderLayout.NORTH);
        panneau.add(construireAgenda(), BorderLayout.CENTER);
        panneau.add(construireBas(), BorderLayout.SOUTH);
        add(panneau, BorderLayout.CENTER);

        brancherEvenements();
        actualiserBoutons();
        chargerDentistes();

        // l'agenda se redessine chaque minute : le trait de l'heure actuelle avance
        horloge.start();
    }

    /** La minuterie s'arrête quand l'écran est retiré (déconnexion). */
    @Override
    public void removeNotify() {
        horloge.stop();
        super.removeNotify();
    }

    private JPanel construireEntete() {
        ButtonGroup vues = new ButtonGroup();
        vues.add(boutonJour);
        vues.add(boutonSemaine);
        JButton precedent = new JButton("◀");
        JButton suivant = new JButton("▶");
        JButton aujourdhui = new JButton("Aujourd'hui");
        precedent.setToolTipText("Période précédente");
        suivant.setToolTipText("Période suivante");
        precedent.addActionListener(e -> deplacerPeriode(-1));
        suivant.addActionListener(e -> deplacerPeriode(1));
        aujourdhui.addActionListener(e -> {
            reference = LocalDate.now();
            chargerAgenda();
        });
        periode.setFont(Theme.police(Font.BOLD, 14f));
        periode.setForeground(Theme.TEXTE);

        JLabel etiquette = new JLabel("Dentiste");
        etiquette.setLabelFor(listeDentistes);
        JPanel filtres = Ecrans.ligne(etiquette, listeDentistes, Box.createHorizontalStrut(10), boutonJour,
                boutonSemaine, Box.createHorizontalStrut(10), precedent, aujourdhui, suivant,
                Box.createHorizontalStrut(12), periode);
        listeDentistes.setRenderer(RenduDentiste.INSTANCE);
        return Ecrans.entete("Rendez-vous et agendas", filtres, null);
    }

    private JScrollPane construireAgenda() {
        JScrollPane defilement = Ecrans.defilement(vue);
        defilement.setColumnHeaderView(vue.enTete());
        defilement.getVerticalScrollBar().setUnitIncrement(16);
        // le défilement s'ouvre sur l'heure d'ouverture
        javax.swing.SwingUtilities.invokeLater(() -> defilement.getViewport().setViewPosition(
                new java.awt.Point(0, VueAgenda.HAUTEUR_HEURE - 6)));
        return defilement;
    }

    private JPanel construireBas() {
        detail.setForeground(Theme.TEXTE);
        detail.setBorder(BorderFactory.createEmptyBorder(0, 2, 8, 0));
        JPanel actions = Ecrans.ligne();
        if (ecriture) {
            actions.add(boutonNouveau);
            actions.add(Box.createHorizontalStrut(8));
            actions.add(boutonDeplacer);
            actions.add(boutonAnnuler);
            actions.add(boutonHonore);
            actions.add(boutonAbsent);
            actions.add(Box.createHorizontalStrut(8));
        }
        actions.add(boutonActualiser);
        JPanel ligneDetail = new JPanel(new BorderLayout());
        ligneDetail.setOpaque(false);
        ligneDetail.add(detail, BorderLayout.CENTER);
        ligneDetail.add(VueAgenda.legende(), BorderLayout.EAST);
        JPanel bas = new JPanel(new BorderLayout());
        bas.setOpaque(false);
        bas.add(ligneDetail, BorderLayout.NORTH);
        bas.add(actions, BorderLayout.CENTER);
        return bas;
    }

    private void brancherEvenements() {
        listeDentistes.addActionListener(e -> chargerAgenda());
        boutonJour.addActionListener(e -> chargerAgenda());
        boutonSemaine.addActionListener(e -> chargerAgenda());
        vue.surSelection(rdv -> actualiserBoutons());
        vue.surOuverture(rdv -> {
            if (ecriture && rdv.getStatut() == StatutRendezVous.PREVU) {
                deplacer();
            }
        });
        vue.surCreneau(creneau -> {
            if (ecriture) {
                planifier(creneau);
            }
        });
        boutonNouveau.addActionListener(e -> planifier(null));
        boutonDeplacer.addActionListener(e -> deplacer());
        boutonAnnuler.addActionListener(e -> annuler());
        boutonHonore.addActionListener(e -> changerStatut(StatutRendezVous.HONORE));
        boutonAbsent.addActionListener(e -> changerStatut(StatutRendezVous.ABSENT));
        boutonActualiser.addActionListener(e -> chargerAgenda());
    }

    // ------------------------------------------------------------------
    //  Chargement
    // ------------------------------------------------------------------

    private void chargerDentistes() {
        TacheFond.lancer(() -> contexte.rendezVous().listerDentistes(), liste -> {
            dentistes = liste;
            listeDentistes.removeAllItems();
            liste.forEach(listeDentistes::addItem);
            listeDentistes.setEnabled(liste.size() > 1);
            if (liste.isEmpty()) {
                periode.setText("Aucun dentiste actif.");
            }
        }, erreur -> Dialogues.erreur(this, erreur));
    }

    /** Jours affichés : la journée de référence, ou sa semaine du lundi au samedi. */
    private List<LocalDate> joursAffiches() {
        if (boutonJour.isSelected()) {
            return List.of(reference);
        }
        LocalDate lundi = reference.with(DayOfWeek.MONDAY);
        return lundi.datesUntil(lundi.plusDays(6)).toList();
    }

    private void deplacerPeriode(int sens) {
        reference = reference.plusDays((long) sens * (boutonJour.isSelected() ? 1 : 7));
        chargerAgenda();
    }

    private void chargerAgenda() {
        Dentiste dentiste = (Dentiste) listeDentistes.getSelectedItem();
        List<LocalDate> jours = joursAffiches();
        LocalDate debut = jours.get(0);
        LocalDate fin = jours.get(jours.size() - 1);
        periode.setText(jours.size() == 1 ? Formats.dateLongue(debut)
                : "Semaine du " + Formats.date(debut) + " au " + Formats.date(fin));
        if (dentiste == null) {
            vue.afficher(jours, null);
            return;
        }
        boutonActualiser.setEnabled(false);
        int id = dentiste.getId();
        TacheFond.lancer(() -> contexte.rendezVous().agenda(id, debut, fin),
                agenda -> {
                    boutonActualiser.setEnabled(true);
                    vue.afficher(jours, agenda);
                    actualiserBoutons();
                    resumer(agenda);
                },
                erreur -> {
                    boutonActualiser.setEnabled(true);
                    Dialogues.erreur(this, erreur);
                });
    }

    private void resumer(Agenda agenda) {
        if (vue.getSelection() == null) {
            detail.setText(agenda.nombreActifs() + " rendez-vous sur la période. Double-cliquez sur un créneau libre "
                    + (ecriture ? "pour planifier un rendez-vous." : "pour le voir."));
        }
    }

    // ------------------------------------------------------------------
    //  Actions
    // ------------------------------------------------------------------

    private void actualiserBoutons() {
        RendezVous rdv = vue.getSelection();
        boolean prevu = rdv != null && rdv.getStatut() == StatutRendezVous.PREVU;
        boolean commence = rdv != null && !rdv.getDateHeure().isAfter(LocalDateTime.now());
        boutonNouveau.setEnabled(!dentistes.isEmpty());
        boutonDeplacer.setEnabled(prevu);
        boutonAnnuler.setEnabled(prevu);
        boutonHonore.setEnabled(rdv != null && commence && rdv.getStatut() != StatutRendezVous.ANNULE
                && rdv.getStatut() != StatutRendezVous.HONORE);
        boutonAbsent.setEnabled(rdv != null && commence && rdv.getStatut() == StatutRendezVous.PREVU);
        if (rdv != null) {
            detail.setText("<html><b>" + Formats.dateLongue(rdv.getDateHeure().toLocalDate()) + ", "
                    + Formats.heure(rdv.getDateHeure()) + " - " + Formats.heure(rdv.getFin()) + "</b>  ·  "
                    + Dialogues.echapper(rdv.getPatient().getNomComplet()) + " (" + rdv.getPatient().getNumeroDossier()
                    + (rdv.getPatient().getTelephone() == null ? "" : ", " + rdv.getPatient().getTelephone())
                    + ")  ·  " + Dialogues.echapper(rdv.getMotif()) + "  ·  <i>" + rdv.getStatut().getLibelle()
                    + "</i></html>");
        }
    }

    private void planifier(LocalDateTime creneau) {
        if (dentistes.isEmpty()) {
            return;
        }
        Dentiste dentiste = (Dentiste) listeDentistes.getSelectedItem();
        new DialogueRendezVous(this, contexte, null, dentistes, dentiste, creneau).afficher().ifPresent(this::apres);
    }

    private void deplacer() {
        RendezVous rdv = vue.getSelection();
        if (rdv == null) {
            return;
        }
        new DialogueRendezVous(this, contexte, rdv, dentistes, rdv.getDentiste(), null).afficher().ifPresent(this::apres);
    }

    private void annuler() {
        RendezVous rdv = vue.getSelection();
        if (rdv == null || !Dialogues.confirmer(this, "Annuler le rendez-vous de " + rdv.getPatient().getNomComplet()
                + " du " + Formats.dateHeure(rdv.getDateHeure()) + " ? Le créneau sera libéré.")) {
            return;
        }
        int id = rdv.getId();
        TacheFond.lancer(() -> contexte.rendezVous().changerStatut(id, StatutRendezVous.ANNULE), this::apres,
                erreur -> Dialogues.erreur(this, erreur));
    }

    private void changerStatut(StatutRendezVous statut) {
        RendezVous rdv = vue.getSelection();
        if (rdv == null) {
            return;
        }
        int id = rdv.getId();
        TacheFond.lancer(() -> contexte.rendezVous().changerStatut(id, statut), this::apres,
                erreur -> Dialogues.erreur(this, erreur));
    }

    /** Après une écriture : l'agenda est rechargé sur le jour du rendez-vous, qui reste sélectionné. */
    private void apres(RendezVous rdv) {
        Dentiste dentiste = (Dentiste) listeDentistes.getSelectedItem();
        if (dentiste == null || !dentiste.equals(rdv.getDentiste())) {
            listeDentistes.setSelectedItem(rdv.getDentiste()); // déclenche le rechargement
        }
        reference = rdv.getDateHeure().toLocalDate();
        vue.selectionner(rdv);
        chargerAgenda();
    }
}
