package ma.emsi.dentagest.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Paiement reçu pour une facture (EF-18). Une facture peut être réglée en
 * plusieurs paiements. RG-06 : le montant est strictement positif et ne
 * dépasse pas le reste à payer ; ce contrôle est fait par la couche service.
 */
public class Paiement extends Entite {

    private Facture facture;
    private LocalDateTime date;
    private BigDecimal montant;
    private ModePaiement mode;

    public Paiement() {
    }

    public Paiement(LocalDateTime date, BigDecimal montant, ModePaiement mode) {
        this.date = date;
        this.montant = montant;
        this.mode = mode;
    }

    public Facture getFacture() {
        return facture;
    }

    public void setFacture(Facture facture) {
        this.facture = facture;
    }

    public LocalDateTime getDate() {
        return date;
    }

    public void setDate(LocalDateTime date) {
        this.date = date;
    }

    public BigDecimal getMontant() {
        return montant;
    }

    public void setMontant(BigDecimal montant) {
        this.montant = montant;
    }

    public ModePaiement getMode() {
        return mode;
    }

    public void setMode(ModePaiement mode) {
        this.mode = mode;
    }
}
