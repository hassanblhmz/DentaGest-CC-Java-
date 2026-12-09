package ma.emsi.dentagest.ui;

import java.awt.Component;
import java.math.BigDecimal;

import javax.swing.JTextField;

import ma.emsi.dentagest.ContexteApplication;
import ma.emsi.dentagest.model.Acte;
import ma.emsi.dentagest.util.Formats;

/**
 * Ajout ou modification d'un acte du catalogue (EF-16). Le code ne change
 * plus une fois l'acte créé. Un changement de tarif ne s'applique qu'aux
 * actes réalisés ensuite (RG-04).
 */
final class DialogueActe extends DialogueFormulaire<Acte> {

    private static final long serialVersionUID = 1L;

    private final transient ContexteApplication contexte;
    private final transient Acte existant;

    private final JTextField champCode = new JTextField(10);
    private final JTextField champLibelle = new JTextField(28);
    private final JTextField champTarif = new JTextField(10);

    DialogueActe(Component parent, ContexteApplication contexte, Acte existant) {
        super(parent, existant == null ? "Nouvel acte" : "Modifier l'acte " + existant.getCode(),
                existant == null ? "Ajouter au catalogue" : "Enregistrer");
        this.contexte = contexte;
        this.existant = existant;

        formulaire.ajouter("code", "Code", true, champCode);
        formulaire.ajouter("libelle", "Libellé", true, champLibelle);
        formulaire.ajouter("tarif", "Tarif (DH)", true, champTarif);
        if (existant != null) {
            champCode.setText(existant.getCode());
            champCode.setEditable(false);
            champLibelle.setText(existant.getLibelle());
            champTarif.setText(Formats.nombre(existant.getTarif()).replace(" ", ""));
            formulaire.ajouterAide("Le nouveau tarif ne modifie pas les factures existantes (RG-04).");
        }
        terminerConstruction(true);
    }

    @Override
    protected TacheFond.Tache<Acte> preparerEnregistrement() {
        String code = champCode.getText();
        String libelle = champLibelle.getText();
        String tarif = champTarif.getText();
        boolean creation = existant == null;
        return () -> {
            BigDecimal montant = Formats.lireMontant("tarif", "Le tarif", tarif);
            return creation ? contexte.catalogue().creer(code, libelle, montant)
                    : contexte.catalogue().modifier(code, libelle, montant);
        };
    }
}
