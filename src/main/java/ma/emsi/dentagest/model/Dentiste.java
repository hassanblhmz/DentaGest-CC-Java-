package ma.emsi.dentagest.model;

/**
 * Dentiste du cabinet : possède un agenda, réalise les consultations et
 * rédige les ordonnances et certificats.
 */
public class Dentiste extends Utilisateur {

    private String specialite;

    @Override
    public Profil getProfil() {
        return Profil.DENTISTE;
    }

    public String getSpecialite() {
        return specialite;
    }

    public void setSpecialite(String specialite) {
        this.specialite = specialite;
    }

    /** Un dentiste est désigné par son titre : « Dr Prénom Nom ». */
    @Override
    public String getNomComplet() {
        return ("Dr " + super.getNomComplet()).trim();
    }
}
