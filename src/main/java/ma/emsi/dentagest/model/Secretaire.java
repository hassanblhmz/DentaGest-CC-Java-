package ma.emsi.dentagest.model;

/**
 * Secrétaire du cabinet : gère les patients, les rendez-vous, la facturation
 * et la caisse.
 */
public class Secretaire extends Utilisateur {

    @Override
    public Profil getProfil() {
        return Profil.SECRETAIRE;
    }
}
