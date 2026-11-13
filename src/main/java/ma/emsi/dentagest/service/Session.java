package ma.emsi.dentagest.service;

import ma.emsi.dentagest.exception.DroitInsuffisantException;
import ma.emsi.dentagest.model.Fonctionnalite;
import ma.emsi.dentagest.model.NiveauAcces;
import ma.emsi.dentagest.model.Utilisateur;

/**
 * Session de travail : mémorise l'utilisateur connecté et contrôle ses
 * droits. Une seule instance est partagée par tous les services, qui
 * l'interrogent avant chaque opération : les droits sont donc vérifiés dans
 * la couche service, même si l'interface masque déjà les fonctions
 * interdites.
 *
 * <p>Le champ est {@code volatile} car la session est lue par les tâches de
 * fond de l'interface, qui s'exécutent dans d'autres threads.</p>
 */
public final class Session {

    private volatile Utilisateur utilisateur;

    /** Ouvre la session pour l'utilisateur qui vient de s'authentifier. */
    void ouvrir(Utilisateur utilisateurConnecte) {
        this.utilisateur = utilisateurConnecte;
    }

    /** Ferme la session (déconnexion). */
    void fermer() {
        this.utilisateur = null;
    }

    public boolean estOuverte() {
        return utilisateur != null;
    }

    /** Utilisateur connecté, ou {@code null} si personne n'est connecté. */
    public Utilisateur getUtilisateur() {
        return utilisateur;
    }

    /** Vrai si l'utilisateur donné est celui qui est connecté. */
    public boolean estUtilisateurConnecte(Integer idUtilisateur) {
        Utilisateur courant = utilisateur;
        return courant != null && courant.getId() != null && courant.getId().equals(idUtilisateur);
    }

    /**
     * Retourne l'utilisateur connecté.
     *
     * @throws DroitInsuffisantException si personne n'est connecté
     */
    public Utilisateur exigerConnexion() throws DroitInsuffisantException {
        Utilisateur courant = utilisateur;
        if (courant == null) {
            throw new DroitInsuffisantException("Vous devez être connecté pour effectuer cette opération.");
        }
        return courant;
    }

    /**
     * Vérifie que l'utilisateur connecté a accès à la fonctionnalité, à
     * n'importe quel niveau, et retourne ce niveau.
     *
     * @throws DroitInsuffisantException si la fonctionnalité lui est interdite
     */
    public NiveauAcces exigerAcces(Fonctionnalite fonctionnalite) throws DroitInsuffisantException {
        NiveauAcces niveau = exigerConnexion().niveau(fonctionnalite);
        if (!niveau.estAutorise()) {
            throw new DroitInsuffisantException("Votre profil ne donne pas accès à la fonction « "
                    + fonctionnalite.getDescription() + " ».");
        }
        return niveau;
    }

    /**
     * Vérifie que l'utilisateur connecté peut créer ou modifier des données
     * pour la fonctionnalité, et retourne son niveau d'accès (complet, ou
     * limité à ses propres données).
     *
     * @throws DroitInsuffisantException s'il n'a qu'un accès en lecture, ou aucun accès
     */
    public NiveauAcces exigerEcriture(Fonctionnalite fonctionnalite) throws DroitInsuffisantException {
        NiveauAcces niveau = exigerAcces(fonctionnalite);
        if (!niveau.permetEcriture()) {
            throw new DroitInsuffisantException("Votre profil ne permet pas de modifier les données de la fonction « "
                    + fonctionnalite.getDescription() + " ».");
        }
        return niveau;
    }
}
