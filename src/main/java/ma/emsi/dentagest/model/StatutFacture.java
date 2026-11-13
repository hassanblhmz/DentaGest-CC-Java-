package ma.emsi.dentagest.model;

/** État de règlement d'une facture (EF-19, RG-06). */
public enum StatutFacture {

    IMPAYEE("Impayée"),
    PARTIELLE("Partiellement payée"),
    SOLDEE("Soldée");

    private final String libelle;

    StatutFacture(String libelle) {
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
