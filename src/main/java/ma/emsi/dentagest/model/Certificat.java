package ma.emsi.dentagest.model;

/**
 * Certificat médical (EF-22) : le contenu hérité est le motif, complété par
 * la durée de repos prescrite.
 */
public class Certificat extends DocumentMedical {

    private int dureeReposJours;

    @Override
    public String getTitre() {
        return "Certificat médical";
    }

    /** Durée de repos prescrite, en jours (0 si aucun repos). */
    public int getDureeReposJours() {
        return dureeReposJours;
    }

    public void setDureeReposJours(int dureeReposJours) {
        this.dureeReposJours = dureeReposJours;
    }
}
