package ma.emsi.dentagest.service;

import java.time.LocalDate;

import ma.emsi.dentagest.model.Patient;
import ma.emsi.dentagest.model.Sexe;

/**
 * Données saisies dans la fiche d'un patient (EF-04, EF-06), transmises par
 * l'interface à {@link PatientService} qui les contrôle.
 *
 * @param antecedents antécédents médicaux ; pris en compte seulement si l'utilisateur peut les renseigner
 * @param allergies   allergies ; même règle que les antécédents
 */
public record SaisiePatient(String nom, String prenom, String cin, LocalDate dateNaissance, Sexe sexe,
                            String telephone, String adresse, String antecedents, String allergies) {

    /** Reprend les données d'un patient, pour préremplir le formulaire de modification. */
    public static SaisiePatient depuis(Patient patient) {
        return new SaisiePatient(patient.getNom(), patient.getPrenom(), patient.getCin(), patient.getDateNaissance(),
                patient.getSexe(), patient.getTelephone(), patient.getAdresse(), patient.getAntecedents(),
                patient.getAllergies());
    }
}
