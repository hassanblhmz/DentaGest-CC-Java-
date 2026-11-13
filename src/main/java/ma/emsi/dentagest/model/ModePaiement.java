package ma.emsi.dentagest.model;

/** Mode de règlement d'un paiement (EF-18). */
public enum ModePaiement {

    ESPECES("Espèces"),
    CHEQUE("Chèque"),
    CARTE("Carte bancaire");

    private final String libelle;

    ModePaiement(String libelle) {
        this.libelle = libelle;
    }

    public String getLibelle() {
        return libelle;
    }

    @Override
    public String toString() {
        return libelle;
    }
}
