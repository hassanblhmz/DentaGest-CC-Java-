package ma.emsi.dentagest.model;

import java.time.LocalDateTime;

/**
 * Compte permettant de se connecter à l'application. Classe abstraite : un
 * utilisateur est toujours un {@link Administrateur}, un {@link Dentiste} ou
 * une {@link Secretaire}, et chaque sous-classe indique son {@link Profil}.
 *
 * <p>RG-08 : l'objet ne contient jamais le mot de passe en clair, seulement
 * son empreinte BCrypt.</p>
 */
public abstract class Utilisateur extends Personne {

    private String login;
    private String empreinteMotDePasse;
    private boolean actif = true;
    private LocalDateTime dateCreation;

    /** Profil de l'utilisateur, fixé par la sous-classe. */
    public abstract Profil getProfil();

    /**
     * Fabrique : crée l'instance de la sous-classe correspondant au profil.
     * Utilisée par le DAO pour reconstruire un utilisateur lu en base et par
     * le service lors de la création d'un compte.
     */
    public static Utilisateur creer(Profil profil) {
        if (profil == null) {
            throw new IllegalArgumentException("Le profil est obligatoire.");
        }
        return switch (profil) {
            case ADMINISTRATEUR -> new Administrateur();
            case DENTISTE -> new Dentiste();
            case SECRETAIRE -> new Secretaire();
        };
    }

    /** Niveau d'accès de cet utilisateur à une fonctionnalité. */
    public NiveauAcces niveau(Fonctionnalite fonctionnalite) {
        return Droits.niveau(getProfil(), fonctionnalite);
    }

    /** Vrai si la fonctionnalité est proposée à cet utilisateur. */
    public boolean peutAcceder(Fonctionnalite fonctionnalite) {
        return niveau(fonctionnalite).estAutorise();
    }

    public String getLogin() {
        return login;
    }

    public void setLogin(String login) {
        this.login = login;
    }

    public String getEmpreinteMotDePasse() {
        return empreinteMotDePasse;
    }

    public void setEmpreinteMotDePasse(String empreinteMotDePasse) {
        this.empreinteMotDePasse = empreinteMotDePasse;
    }

    public boolean isActif() {
        return actif;
    }

    public void setActif(boolean actif) {
        this.actif = actif;
    }

    public LocalDateTime getDateCreation() {
        return dateCreation;
    }

    public void setDateCreation(LocalDateTime dateCreation) {
        this.dateCreation = dateCreation;
    }

    /**
     * Tous les utilisateurs sont stockés dans la même table : un dentiste et
     * un administrateur ne peuvent pas porter le même identifiant. On compare
     * donc au niveau de {@code Utilisateur}, pas de la sous-classe.
     */
    @Override
    protected final Class<?> typeEntite() {
        return Utilisateur.class;
    }

    @Override
    public String toString() {
        return getNomComplet() + " (" + getProfil().getLibelle() + ")";
    }
}
