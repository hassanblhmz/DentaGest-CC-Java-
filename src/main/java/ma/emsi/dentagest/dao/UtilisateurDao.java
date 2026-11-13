package ma.emsi.dentagest.dao;

import java.util.Optional;

import ma.emsi.dentagest.model.Utilisateur;

/**
 * Accès aux comptes utilisateurs. Il n'y a volontairement pas de
 * suppression : un compte qui ne doit plus servir est désactivé (EF-02).
 */
public interface UtilisateurDao extends Dao<Utilisateur, Integer> {

    /** Recherche un compte par son identifiant de connexion. */
    Optional<Utilisateur> trouverParLogin(String login);

    /**
     * Enregistre les modifications d'un compte : login, profil, nom, prénom,
     * téléphone, spécialité et état actif. L'empreinte du mot de passe n'est
     * pas touchée : elle ne change que par {@link #modifierMotDePasse}.
     */
    @Override
    void modifier(Utilisateur utilisateur);

    /** Remplace l'empreinte du mot de passe d'un compte. */
    void modifierMotDePasse(int id, String empreinte);

    /** Active ou désactive un compte. */
    void definirActif(int id, boolean actif);

    /**
     * Compte les administrateurs actifs. Appelée dans une transaction, la
     * méthode verrouille ces comptes jusqu'à la fin de la transaction : deux
     * postes ne peuvent pas désactiver en même temps les deux derniers
     * administrateurs.
     */
    int compterAdministrateursActifs();

    /** Vrai si l'utilisateur est le dentiste d'au moins un rendez-vous ou une consultation. */
    boolean aUneActiviteDeDentiste(int id);
}
