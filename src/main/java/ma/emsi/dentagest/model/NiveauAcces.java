package ma.emsi.dentagest.model;

/**
 * Niveau d'accès d'un profil à une fonctionnalité. Les valeurs reprennent
 * celles du tableau des droits du cahier des charges (section 4).
 */
public enum NiveauAcces {

    /** « — » : la fonction n'est pas proposée au profil. */
    AUCUN("Aucun accès"),

    /** « impression » : le profil peut seulement imprimer les documents existants. */
    IMPRESSION("Impression seulement"),

    /** « consultation » : lecture seule. */
    CONSULTATION("Consultation seulement"),

    /**
     * « son agenda », « son activité » : accès limité aux données de
     * l'utilisateur connecté (un dentiste ne gère que son propre agenda).
     */
    PERSONNEL("Limité à ses propres données"),

    /** « oui » : accès complet, en lecture et en écriture. */
    COMPLET("Accès complet");

    private final String libelle;

    NiveauAcces(String libelle) {
        this.libelle = libelle;
    }

    public String getLibelle() {
        return libelle;
    }

    /** Vrai si la fonction est accessible, quel que soit le niveau. */
    public boolean estAutorise() {
        return this != AUCUN;
    }

    /** Vrai si le profil peut créer ou modifier des données. */
    public boolean permetEcriture() {
        return this == COMPLET || this == PERSONNEL;
    }

    /** Vrai si l'accès est restreint aux données de l'utilisateur connecté. */
    public boolean estLimiteAuxDonneesPersonnelles() {
        return this == PERSONNEL;
    }

    @Override
    public String toString() {
        return libelle;
    }
}
