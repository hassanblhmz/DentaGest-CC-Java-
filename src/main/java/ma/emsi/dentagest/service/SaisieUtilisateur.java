package ma.emsi.dentagest.service;

import ma.emsi.dentagest.model.Dentiste;
import ma.emsi.dentagest.model.Profil;
import ma.emsi.dentagest.model.Utilisateur;

/**
 * Données saisies dans le formulaire d'un compte utilisateur. Cet objet
 * immuable (record) transporte la saisie brute de l'interface vers
 * {@link UtilisateurService}, qui la contrôle et la normalise.
 *
 * @param login      identifiant de connexion
 * @param profil     profil attribué au compte
 * @param nom        nom de famille
 * @param prenom     prénom
 * @param telephone  téléphone (facultatif)
 * @param specialite spécialité (facultative, pour un dentiste uniquement)
 */
public record SaisieUtilisateur(String login, Profil profil, String nom, String prenom,
                                String telephone, String specialite) {

    /** Reprend les données d'un compte existant, pour préremplir le formulaire de modification. */
    public static SaisieUtilisateur depuis(Utilisateur utilisateur) {
        String specialite = utilisateur instanceof Dentiste dentiste ? dentiste.getSpecialite() : null;
        return new SaisieUtilisateur(utilisateur.getLogin(), utilisateur.getProfil(), utilisateur.getNom(),
                utilisateur.getPrenom(), utilisateur.getTelephone(), specialite);
    }
}
