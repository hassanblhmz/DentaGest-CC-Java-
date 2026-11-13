package ma.emsi.dentagest.model;

import java.math.BigDecimal;

/**
 * Acte du catalogue réalisé au cours d'une consultation (EF-15), avec la dent
 * concernée et le prix appliqué.
 *
 * <p>RG-04 : le prix est copié depuis le catalogue au moment où l'acte est
 * réalisé. Une modification ultérieure du tarif ne change donc ni cet objet
 * ni les factures existantes.</p>
 */
public class ActeRealise extends Entite {

    private Consultation consultation;
    private Acte acte;
    private Integer dent;
    private BigDecimal prixApplique;

    public ActeRealise() {
    }

    /**
     * Crée un acte réalisé en figeant le tarif actuel du catalogue (RG-04).
     *
     * @param acte acte du catalogue
     * @param dent numéro de la dent (11 à 48), ou {@code null} si l'acte ne
     *             concerne pas une dent précise (détartrage, panoramique…)
     */
    public ActeRealise(Acte acte, Integer dent) {
        this.acte = acte;
        this.dent = dent;
        this.prixApplique = acte.getTarif();
    }

    /**
     * Vérifie un numéro de dent selon la numérotation internationale (FDI) :
     * le chiffre des dizaines est le quadrant (1 à 4) et celui des unités la
     * position de la dent (1 à 8). Les numéros valides vont donc de 11 à 18,
     * 21 à 28, 31 à 38 et 41 à 48.
     */
    public static boolean estDentValide(int numero) {
        int quadrant = numero / 10;
        int position = numero % 10;
        return quadrant >= 1 && quadrant <= 4 && position >= 1 && position <= 8;
    }

    public Consultation getConsultation() {
        return consultation;
    }

    public void setConsultation(Consultation consultation) {
        this.consultation = consultation;
    }

    public Acte getActe() {
        return acte;
    }

    public void setActe(Acte acte) {
        this.acte = acte;
    }

    /** Numéro de la dent, ou {@code null} si l'acte ne concerne pas une dent précise. */
    public Integer getDent() {
        return dent;
    }

    public void setDent(Integer dent) {
        this.dent = dent;
    }

    /** Prix figé au moment de la réalisation (RG-04). */
    public BigDecimal getPrixApplique() {
        return prixApplique;
    }

    public void setPrixApplique(BigDecimal prixApplique) {
        this.prixApplique = prixApplique;
    }
}
