package ma.emsi.dentagest.model;

import java.time.LocalDate;
import java.time.Period;

/**
 * Patient du cabinet : fiche administrative et informations médicales
 * affichées en tête de dossier (antécédents, allergies).
 *
 * <p>RG-01 : le numéro de dossier est attribué une seule fois à la création
 * et ne change plus. RG-07 : un patient ayant un historique n'est jamais
 * supprimé, il est archivé.</p>
 */
public class Patient extends Personne {

    private String numeroDossier;
    private String cin;
    private LocalDate dateNaissance;
    private Sexe sexe;
    private String adresse;
    private String antecedents;
    private String allergies;
    private boolean archive;

    public String getNumeroDossier() {
        return numeroDossier;
    }

    /**
     * Attribue le numéro de dossier. RG-01 : une fois attribué, le numéro ne
     * peut plus être remplacé par un autre.
     */
    public void setNumeroDossier(String numeroDossier) {
        if (this.numeroDossier != null && !this.numeroDossier.equals(numeroDossier)) {
            throw new IllegalStateException("Le numéro de dossier d'un patient ne peut pas être modifié (RG-01).");
        }
        this.numeroDossier = numeroDossier;
    }

    public String getCin() {
        return cin;
    }

    public void setCin(String cin) {
        this.cin = cin;
    }

    public LocalDate getDateNaissance() {
        return dateNaissance;
    }

    public void setDateNaissance(LocalDate dateNaissance) {
        this.dateNaissance = dateNaissance;
    }

    public Sexe getSexe() {
        return sexe;
    }

    public void setSexe(Sexe sexe) {
        this.sexe = sexe;
    }

    public String getAdresse() {
        return adresse;
    }

    public void setAdresse(String adresse) {
        this.adresse = adresse;
    }

    public String getAntecedents() {
        return antecedents;
    }

    public void setAntecedents(String antecedents) {
        this.antecedents = antecedents;
    }

    public String getAllergies() {
        return allergies;
    }

    public void setAllergies(String allergies) {
        this.allergies = allergies;
    }

    public boolean isArchive() {
        return archive;
    }

    public void setArchive(boolean archive) {
        this.archive = archive;
    }

    /** Âge du patient, en années révolues, à la date donnée. */
    public int getAge(LocalDate aLaDate) {
        if (dateNaissance == null || aLaDate == null || aLaDate.isBefore(dateNaissance)) {
            return 0;
        }
        return Period.between(dateNaissance, aLaDate).getYears();
    }

    /** Vrai si des antécédents ou des allergies doivent être signalés en tête du dossier. */
    public boolean aDesAlertesMedicales() {
        return estRenseigne(antecedents) || estRenseigne(allergies);
    }

    private static boolean estRenseigne(String texte) {
        return texte != null && !texte.isBlank();
    }

    @Override
    public String toString() {
        return numeroDossier == null ? getNomComplet() : getNomComplet() + " (" + numeroDossier + ")";
    }
}
