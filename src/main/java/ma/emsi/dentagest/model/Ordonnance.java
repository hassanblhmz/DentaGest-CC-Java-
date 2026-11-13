package ma.emsi.dentagest.model;

/** Ordonnance rédigée à l'issue d'une consultation (EF-21). */
public class Ordonnance extends DocumentMedical {

    @Override
    public String getTitre() {
        return "Ordonnance";
    }
}
