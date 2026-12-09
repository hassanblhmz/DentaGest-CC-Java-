package ma.emsi.dentagest.ui;

import java.awt.Component;
import java.awt.Dimension;
import java.time.LocalDate;

import javax.swing.JLabel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;

import ma.emsi.dentagest.ContexteApplication;
import ma.emsi.dentagest.model.Consultation;
import ma.emsi.dentagest.model.Ordonnance;
import ma.emsi.dentagest.util.Formats;

/** Rédaction ou modification d'une ordonnance liée à une consultation (EF-21). */
final class DialogueOrdonnance extends DialogueFormulaire<Ordonnance> {

    private static final long serialVersionUID = 1L;

    private final transient ContexteApplication contexte;
    private final transient Consultation consultation;
    private final transient Ordonnance existante;

    private final JTextField champDate = new JTextField(10);
    private final JTextArea champPrescription = new JTextArea(10, 46);

    /**
     * @param consultation consultation de l'ordonnance (création)
     * @param existante    ordonnance à modifier, ou {@code null}
     */
    DialogueOrdonnance(Component parent, ContexteApplication contexte, Consultation consultation,
                       Ordonnance existante) {
        super(parent, existante == null ? "Nouvelle ordonnance" : "Modifier l'ordonnance",
                existante == null ? "Enregistrer l'ordonnance" : "Enregistrer");
        this.contexte = contexte;
        this.existante = existante;
        this.consultation = existante == null ? consultation : existante.getConsultation();

        champPrescription.setLineWrap(true);
        champPrescription.setWrapStyleWord(true);
        JScrollPane defilement = new JScrollPane(champPrescription);
        defilement.setPreferredSize(new Dimension(520, 200));

        formulaire.ajouter("patient", "Patient", false, new JLabel(DialogueChoixPatient.resume(this.consultation.getPatient())));
        formulaire.ajouter("consultation", "Consultation", false,
                new JLabel(Formats.dateHeure(this.consultation.getDate())));
        formulaire.ajouter("date", "Date", true, champDate);
        formulaire.ajouter("contenu", "Prescription", true, defilement);
        formulaire.ajouterAide("Une ligne par médicament : nom, dosage, posologie et durée.");

        if (existante != null) {
            champDate.setText(Formats.date(existante.getDate()));
            champPrescription.setText(existante.getContenu());
        } else {
            champDate.setText(Formats.date(LocalDate.now()));
        }
        terminerConstruction(true);
    }

    @Override
    protected TacheFond.Tache<Ordonnance> preparerEnregistrement() {
        String date = champDate.getText();
        String prescription = champPrescription.getText();
        int consultationId = consultation.getId();
        Integer id = existante == null ? null : existante.getId();
        return () -> {
            LocalDate jour = Formats.lireDate("date", "La date", date, true);
            return id == null ? contexte.documents().creerOrdonnance(consultationId, jour, prescription)
                    : contexte.documents().modifierOrdonnance(id, jour, prescription);
        };
    }
}
