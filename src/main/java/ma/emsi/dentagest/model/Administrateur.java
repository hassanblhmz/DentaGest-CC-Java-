package ma.emsi.dentagest.model;

/**
 * Administrateur de l'application : gère les comptes, le catalogue des actes
 * et consulte le tableau de bord du cabinet.
 */
public class Administrateur extends Utilisateur {

    @Override
    public Profil getProfil() {
        return Profil.ADMINISTRATEUR;
    }
}
