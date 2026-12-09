package ma.emsi.dentagest.ui;

import java.awt.Component;
import java.awt.Font;
import java.math.BigDecimal;

import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JTextField;

import ma.emsi.dentagest.ContexteApplication;
import ma.emsi.dentagest.exception.MetierException;
import ma.emsi.dentagest.exception.PaiementInvalideException;
import ma.emsi.dentagest.model.Facture;
import ma.emsi.dentagest.model.ModePaiement;
import ma.emsi.dentagest.util.Formats;

/**
 * Enregistrement d'un paiement sur une facture (EF-18). Le montant proposé
 * est le reste à payer ; un montant nul, négatif ou supérieur au reste est
 * refusé (RG-06).
 */
final class DialoguePaiement extends DialogueFormulaire<Facture> {

    private static final long serialVersionUID = 1L;

    private final transient ContexteApplication contexte;
    private final transient Facture facture;

    private final JTextField champMontant = new JTextField(10);
    private final JComboBox<ModePaiement> listeModes = new JComboBox<>(ModePaiement.values());

    DialoguePaiement(Component parent, ContexteApplication contexte, Facture facture) {
        super(parent, "Paiement de la facture " + facture.getNumero(), "Enregistrer le paiement");
        this.contexte = contexte;
        this.facture = facture;

        formulaire.ajouter("patient", "Patient", false, new JLabel(facture.getConsultation().getPatient().getNomComplet()));
        formulaire.ajouter("total", "Montant de la facture", false, new JLabel(Formats.montant(facture.getMontantTotal())));
        formulaire.ajouter("paye", "Déjà payé", false, new JLabel(Formats.montant(facture.getMontantPaye())));
        JLabel reste = new JLabel(Formats.montant(facture.getResteAPayer()));
        reste.setFont(reste.getFont().deriveFont(Font.BOLD));
        reste.setForeground(Theme.ERREUR);
        formulaire.ajouter("reste", "Reste à payer", false, reste);
        formulaire.ajouter("montant", "Montant reçu (DH)", true, champMontant);
        formulaire.ajouter("mode", "Mode de paiement", true, listeModes);
        champMontant.setText(Formats.nombre(facture.getResteAPayer()).replace(" ", ""));
        champMontant.selectAll();
        terminerConstruction(true);
    }

    @Override
    protected TacheFond.Tache<Facture> preparerEnregistrement() {
        String montant = champMontant.getText();
        ModePaiement mode = (ModePaiement) listeModes.getSelectedItem();
        int id = facture.getId();
        return () -> contexte.facturation().enregistrerPaiement(id,
                Formats.lireMontant("montant", "Le montant", montant), mode);
    }

    @Override
    protected String champEnErreur(MetierException erreur) {
        return erreur instanceof PaiementInvalideException ? "montant" : super.champEnErreur(erreur);
    }
}
