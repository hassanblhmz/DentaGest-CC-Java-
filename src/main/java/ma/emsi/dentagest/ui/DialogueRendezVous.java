package ma.emsi.dentagest.ui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;

import ma.emsi.dentagest.ContexteApplication;
import ma.emsi.dentagest.exception.MetierException;
import ma.emsi.dentagest.exception.RendezVousChevauchementException;
import ma.emsi.dentagest.model.Dentiste;
import ma.emsi.dentagest.model.Patient;
import ma.emsi.dentagest.model.RendezVous;
import ma.emsi.dentagest.service.RendezVousService;
import ma.emsi.dentagest.service.SaisieRendezVous;
import ma.emsi.dentagest.util.Formats;

/**
 * Planification ou déplacement d'un rendez-vous (EF-09). Un créneau qui
 * chevauche un autre rendez-vous du dentiste est refusé avec un message qui
 * indique le rendez-vous en conflit (EF-11).
 */
final class DialogueRendezVous extends DialogueFormulaire<RendezVous> {

    private static final long serialVersionUID = 1L;

    private final transient ContexteApplication contexte;
    private final transient RendezVous existant;
    private transient Patient patient;

    private final JTextField champPatient = new JTextField(26);
    private final JButton boutonChoisir = new JButton("Choisir…");
    private final JComboBox<Dentiste> listeDentistes;
    private final JTextField champDate = new JTextField(10);
    private final JTextField champHeure = new JTextField(6);
    private final JSpinner champDuree = new JSpinner(new SpinnerNumberModel(RendezVous.DUREE_PAR_DEFAUT_MINUTES,
            RendezVousService.DUREE_MINIMALE, RendezVousService.DUREE_MAXIMALE, 5));
    private final JTextField champMotif = new JTextField(26);

    /**
     * @param existant rendez-vous à déplacer, ou {@code null} pour en planifier un
     * @param dentistes dentistes proposés
     * @param dentiste  dentiste présélectionné en création
     * @param creneau   date et heure proposées en création, ou {@code null}
     */
    DialogueRendezVous(Component parent, ContexteApplication contexte, RendezVous existant, List<Dentiste> dentistes,
                       Dentiste dentiste, LocalDateTime creneau) {
        super(parent, existant == null ? "Nouveau rendez-vous" : "Déplacer le rendez-vous",
                existant == null ? "Planifier" : "Enregistrer");
        this.contexte = contexte;
        this.existant = existant;
        this.listeDentistes = new JComboBox<>(dentistes.toArray(Dentiste[]::new));
        listeDentistes.setRenderer(RenduDentiste.INSTANCE);

        champPatient.setEditable(false);
        champPatient.setFocusable(false);
        JPanel choixPatient = new JPanel(new BorderLayout(6, 0));
        choixPatient.setOpaque(false);
        choixPatient.add(champPatient, BorderLayout.CENTER);
        choixPatient.add(boutonChoisir, BorderLayout.EAST);
        boutonChoisir.addActionListener(e -> DialogueChoixPatient.choisir(this, contexte).ifPresent(this::definirPatient));

        formulaire.ajouter("patient", "Patient", true, choixPatient);
        formulaire.ajouter("dentiste", "Dentiste", true, listeDentistes);
        formulaire.ajouter("date", "Date", true, champDate);
        formulaire.ajouterAide("Format jj/mm/aaaa");
        formulaire.ajouter("heure", "Heure", true, champHeure);
        formulaire.ajouterAide("Format hh:mm. Cabinet ouvert " + contexte.rendezVous().getHoraires().description() + ".");
        formulaire.ajouter("duree", "Durée (minutes)", true, champDuree);
        formulaire.ajouter("motif", "Motif", true, champMotif);

        if (existant != null) {
            definirPatient(existant.getPatient());
            boutonChoisir.setEnabled(false); // un rendez-vous déplacé garde son patient
            listeDentistes.setSelectedItem(existant.getDentiste());
            champDate.setText(Formats.date(existant.getDateHeure()));
            champHeure.setText(Formats.heure(existant.getDateHeure()));
            champDuree.setValue(existant.getDureeMinutes());
            champMotif.setText(existant.getMotif());
        } else {
            if (dentiste != null) {
                listeDentistes.setSelectedItem(dentiste);
            }
            LocalDateTime propose = creneau != null ? creneau : LocalDateTime.now().plusHours(1).withMinute(0);
            champDate.setText(Formats.date(propose));
            champHeure.setText(Formats.heure(propose));
        }
        listeDentistes.setEnabled(dentistes.size() > 1);
        terminerConstruction(true);
    }

    private void definirPatient(Patient choisi) {
        this.patient = choisi;
        champPatient.setText(DialogueChoixPatient.resume(choisi));
    }

    @Override
    protected TacheFond.Tache<RendezVous> preparerEnregistrement() {
        Integer patientId = patient == null ? null : patient.getId();
        Dentiste dentiste = (Dentiste) listeDentistes.getSelectedItem();
        Integer dentisteId = dentiste == null ? null : dentiste.getId();
        String date = champDate.getText();
        String heure = champHeure.getText();
        int duree = (Integer) champDuree.getValue();
        String motif = champMotif.getText();
        Integer id = existant == null ? null : existant.getId();

        return () -> {
            LocalDate jour = Formats.lireDate("date", "La date", date, true);
            LocalTime debut = Formats.lireHeure("heure", heure);
            SaisieRendezVous saisie = new SaisieRendezVous(patientId, dentisteId, jour.atTime(debut), duree, motif);
            return id == null ? contexte.rendezVous().planifier(saisie) : contexte.rendezVous().deplacer(id, saisie);
        };
    }

    /** Un chevauchement (EF-11) concerne l'heure choisie. */
    @Override
    protected String champEnErreur(MetierException erreur) {
        if (erreur instanceof RendezVousChevauchementException) {
            return "heure";
        }
        return super.champEnErreur(erreur);
    }
}
