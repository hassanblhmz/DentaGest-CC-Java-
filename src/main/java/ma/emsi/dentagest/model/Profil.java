package ma.emsi.dentagest.model;

/**
 * Profil d'un utilisateur. Il détermine les fonctions accessibles
 * (voir {@link Droits}) et correspond à la sous-classe d'{@link Utilisateur}
 * instanciée.
 */
public enum Profil {

    ADMINISTRATEUR("Administrateur"),
    DENTISTE("Dentiste"),
    SECRETAIRE("Secrétaire");

    private final String libelle;

    Profil(String libelle) {
        this.libelle = libelle;
    }

    /** Libellé affiché dans l'interface. */
    public String getLibelle() {
        return libelle;
    }

    @Override
    public String toString() {
        return libelle;
    }
}
