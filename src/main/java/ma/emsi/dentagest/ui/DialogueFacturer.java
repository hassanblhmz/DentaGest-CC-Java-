package ma.emsi.dentagest.ui;

import java.awt.Component;
import java.awt.Font;
import java.math.BigDecimal;

import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JTextField;

import ma.emsi.dentagest.ContexteApplication;
import ma.emsi.dentagest.exception.MetierException;
import ma.emsi.dentagest.exception.PaiementInvalideException;
import ma.emsi.dentagest.model.ActeRealise;
import ma.emsi.dentagest.model.Consultation;
import ma.emsi.dentagest.model.Facture;
import ma.emsi.dentagest.model.ModePaiement;
import ma.emsi.dentagest.util.Formats;

/**
 * Génération de la facture d'une consultation (EF-17), avec un premier
 * paiement facultatif enregistré dans la même transaction.
 */
final class DialogueFacturer extends DialogueFormulaire<Facture> {

    private static final long serialVersionUID = 1L;

    private final transient ContexteApplication contexte;
    private final transient Consultation consultation;

    private final JCheckBox payerMaintenant = new JCheckBox("Le patient règle maintenant");
    private final JTextField champMontant = new JTextField(10);
    private final JComboBox<ModePaiement> listeModes = new JComboBox<>(ModePaiement.values());

    DialogueFacturer(Component parent, ContexteApplication contexte, Consultation consultation) {
        super(parent, "Générer la facture", "Générer la facture");
        this.contexte = contexte;
        this.consultation = consultation;

        formulaire.ajouter("patient", "Patient", false, new JLabel(DialogueChoixPatient.resume(consultation.getPatient())));
        formulaire.ajouter("consultation", "Consultation", false, new JLabel(Formats.dateHeure(consultation.getDate())
                + "  ·  " + consultation.getDentiste().getNomComplet()));
        StringBuilder actes = new StringBuilder("<html>");
        for (ActeRealise acte : consultation.getActes()) {
            actes.append(Dialogues.echapper(acte.getActe().getLibelle()))
                    .append(acte.getDent() == null ? "" : " (dent " + acte.getDent() + ")")
                    .append(" : ").append(Formats.montant(acte.getPrixApplique())).append("<br>");
        }
        formulaire.ajouter("actes", "Actes", false, new JLabel(actes.append("</html>").toString()));
        JLabel total = new JLabel(Formats.montant(consultation.getMontantTotal()));
        total.setFont(total.getFont().deriveFont(Font.BOLD, 14f));
        formulaire.ajouter("total", "Montant (RG-05)", false, total);
        payerMaintenant.setOpaque(false);
        formulaire.ajouter("payer", " ", false, payerMaintenant);
        formulaire.ajouter("montant", "Montant reçu (DH)", false, champMontant);
        formulaire.ajouter("mode", "Mode de paiement", false, listeModes);

        champMontant.setText(Formats.nombre(consultation.getMontantTotal()).replace(" ", ""));
        payerMaintenant.addActionListener(e -> actualiser());
        actualiser();
        terminerConstruction(false);
    }

    private void actualiser() {
        champMontant.setEnabled(payerMaintenant.isSelected());
        listeModes.setEnabled(payerMaintenant.isSelected());
    }

    @Override
    protected TacheFond.Tache<Facture> preparerEnregistrement() {
        boolean paiement = payerMaintenant.isSelected();
        String montant = champMontant.getText();
        ModePaiement mode = (ModePaiement) listeModes.getSelectedItem();
        int id = consultation.getId();
        return () -> {
            BigDecimal initial = paiement ? Formats.lireMontant("montant", "Le montant", montant) : null;
            return contexte.facturation().facturer(id, initial, mode);
        };
    }

    @Override
    protected String champEnErreur(MetierException erreur) {
        return erreur instanceof PaiementInvalideException ? "montant" : super.champEnErreur(erreur);
    }
}
