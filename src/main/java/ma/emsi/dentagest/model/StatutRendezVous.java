package ma.emsi.dentagest.model;

/** Statut d'un rendez-vous (EF-12). */
public enum StatutRendezVous {

    PREVU("Prévu"),
    HONORE("Honoré"),
    ANNULE("Annulé"),
    ABSENT("Patient absent");

    private final String libelle;

    StatutRendezVous(String libelle) {
        this.libelle = libelle;
    }

    public String getLibelle() {
        return libelle;
    }

    /**
     * Vrai si le rendez-vous occupe réellement un créneau de l'agenda. Un
     * rendez-vous annulé libère son créneau.
     */
    public boolean occupeLeCreneau() {
        return this != ANNULE;
    }

    @Override
    public String toString() {
        return libelle;
    }
}
