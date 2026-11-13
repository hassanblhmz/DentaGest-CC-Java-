package ma.emsi.dentagest.model;

/**
 * Fonctions de l'application soumises aux droits d'accès. Chaque constante
 * correspond à une ligne du tableau « Acteurs et droits d'accès » du cahier
 * des charges (section 4).
 */
public enum Fonctionnalite {

    UTILISATEURS("Utilisateurs", "Gérer les utilisateurs"),
    PATIENTS("Patients", "Gérer les patients (fiche administrative)"),
    HISTORIQUE_MEDICAL("Historique médical", "Consulter l'historique médical"),
    RENDEZ_VOUS("Rendez-vous", "Gérer les rendez-vous et les agendas"),
    CONSULTATIONS("Consultations", "Saisir les consultations et les actes"),
    DOCUMENTS("Documents", "Ordonnances et certificats"),
    FACTURATION("Facturation", "Facturation, paiements, caisse"),
    CATALOGUE_ACTES("Catalogue des actes", "Catalogue des actes et des tarifs"),
    TABLEAU_DE_BORD("Tableau de bord", "Tableau de bord");

    private final String libelle;
    private final String description;

    Fonctionnalite(String libelle, String description) {
        this.libelle = libelle;
        this.description = description;
    }

    /** Libellé court, utilisé dans le menu. */
    public String getLibelle() {
        return libelle;
    }

    /** Intitulé complet de la fonction, tel qu'il figure au cahier des charges. */
    public String getDescription() {
        return description;
    }

    @Override
    public String toString() {
        return libelle;
    }
}
