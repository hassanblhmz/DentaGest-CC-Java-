package ma.emsi.dentagest.model;

/**
 * Personne physique connue du cabinet : un patient ou un utilisateur de
 * l'application. Classe abstraite, racine de la hiérarchie
 * {@code Personne → Patient} et {@code Personne → Utilisateur → Dentiste,
 * Secretaire, Administrateur}.
 */
public abstract class Personne extends Entite {

    private String nom;
    private String prenom;
    private String telephone;

    public String getNom() {
        return nom;
    }

    public void setNom(String nom) {
        this.nom = nom;
    }

    public String getPrenom() {
        return prenom;
    }

    public void setPrenom(String prenom) {
        this.prenom = prenom;
    }

    public String getTelephone() {
        return telephone;
    }

    public void setTelephone(String telephone) {
        this.telephone = telephone;
    }

    /**
     * Nom affiché dans l'interface et sur les documents. Les sous-classes
     * peuvent le redéfinir (un dentiste est précédé de « Dr »).
     */
    public String getNomComplet() {
        String p = prenom == null ? "" : prenom.trim();
        String n = nom == null ? "" : nom.trim();
        return (p + " " + n).trim();
    }

    @Override
    public String toString() {
        return getNomComplet();
    }
}
