package ma.emsi.dentagest.ui;

import java.awt.Component;
import java.awt.Dimension;
import java.time.LocalDate;

import javax.swing.JLabel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;

import ma.emsi.dentagest.ContexteApplication;
import ma.emsi.dentagest.model.Certificat;
import ma.emsi.dentagest.model.Consultation;
import ma.emsi.dentagest.service.DocumentService;
import ma.emsi.dentagest.util.Formats;

/** Établissement ou modification d'un certificat médical : motif et durée de repos (EF-22). */
final class DialogueCertificat extends DialogueFormulaire<Certificat> {

    private static final long serialVersionUID = 1L;

    private final transient ContexteApplication contexte;
    private final transient Consultation consultation;
    private final transient Certificat existant;

    private final JTextField champDate = new JTextField(10);
    private final JTextArea champMotif = new JTextArea(4, 40);
    private final JSpinner champRepos = new JSpinner(new SpinnerNumberModel(0, 0, DocumentService.REPOS_MAXIMAL_JOURS, 1));

    DialogueCertificat(Component parent, ContexteApplication contexte, Consultation consultation, Certificat existant) {
        super(parent, existant == null ? "Nouveau certificat médical" : "Modifier le certificat",
                existant == null ? "Enregistrer le certificat" : "Enregistrer");
        this.contexte = contexte;
        this.existant = existant;
        this.consultation = existant == null ? consultation : existant.getConsultation();

        champMotif.setLineWrap(true);
        champMotif.setWrapStyleWord(true);
        JScrollPane defilement = new JScrollPane(champMotif);
        defilement.setPreferredSize(new Dimension(440, 90));

        formulaire.ajouter("patient", "Patient", false, new JLabel(DialogueChoixPatient.resume(this.consultation.getPatient())));
        formulaire.ajouter("consultation", "Consultation", false,
                new JLabel(Formats.dateHeure(this.consultation.getDate())));
        formulaire.ajouter("date", "Date", true, champDate);
        formulaire.ajouter("contenu", "Motif", true, defilement);
        formulaire.ajouter("duree", "Repos (jours)", true, champRepos);
        formulaire.ajouterAide("0 si aucun repos n'est prescrit. Le repos commence à la date du certificat.");

        if (existant != null) {
            champDate.setText(Formats.date(existant.getDate()));
            champMotif.setText(existant.getContenu());
            champRepos.setValue(existant.getDureeReposJours());
        } else {
            champDate.setText(Formats.date(LocalDate.now()));
        }
        terminerConstruction(true);
    }

    @Override
    protected TacheFond.Tache<Certificat> preparerEnregistrement() {
        String date = champDate.getText();
        String motif = champMotif.getText();
        int repos = (Integer) champRepos.getValue();
        int consultationId = consultation.getId();
        Integer id = existant == null ? null : existant.getId();
        return () -> {
            LocalDate jour = Formats.lireDate("date", "La date", date, true);
            return id == null ? contexte.documents().creerCertificat(consultationId, jour, motif, repos)
                    : contexte.documents().modifierCertificat(id, jour, motif, repos);
        };
    }
}
