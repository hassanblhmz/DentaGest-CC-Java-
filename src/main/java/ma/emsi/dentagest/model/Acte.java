package ma.emsi.dentagest.model;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Acte du catalogue du cabinet (EF-16) : détartrage, extraction, obturation…
 * Il est identifié par son code, et non par un numéro technique.
 */
public class Acte {

    private String code;
    private String libelle;
    private BigDecimal tarif;
    private boolean actif = true;

    public Acte() {
    }

    public Acte(String code, String libelle, BigDecimal tarif) {
        this.code = code;
        this.libelle = libelle;
        this.tarif = tarif;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getLibelle() {
        return libelle;
    }

    public void setLibelle(String libelle) {
        this.libelle = libelle;
    }

    /** Tarif actuel du catalogue, en dirhams. */
    public BigDecimal getTarif() {
        return tarif;
    }

    public void setTarif(BigDecimal tarif) {
        this.tarif = tarif;
    }

    /** Un acte retiré du catalogue est désactivé, jamais supprimé. */
    public boolean isActif() {
        return actif;
    }

    public void setActif(boolean actif) {
        this.actif = actif;
    }

    @Override
    public boolean equals(Object objet) {
        if (this == objet) {
            return true;
        }
        if (!(objet instanceof Acte autre)) {
            return false;
        }
        return code != null && code.equals(autre.code);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(code);
    }

    @Override
    public String toString() {
        return code + " - " + libelle;
    }
}
