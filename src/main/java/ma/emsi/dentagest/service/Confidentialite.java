package ma.emsi.dentagest.service;

import ma.emsi.dentagest.model.Consultation;
import ma.emsi.dentagest.model.Fonctionnalite;
import ma.emsi.dentagest.model.Patient;
import ma.emsi.dentagest.model.Utilisateur;

/**
 * Confidentialité des données médicales. Les antécédents, les allergies et
 * les observations des consultations font partie de l'historique médical,
 * réservé au dentiste (tableau des droits, section 4). Pour les autres
 * profils, les services les retirent des objets avant de les transmettre à
 * l'interface : la règle est donc appliquée côté service, et pas seulement
 * par l'affichage.
 */
final class Confidentialite {

    private Confidentialite() {
        // classe utilitaire : pas d'instance
    }

    /** Vrai si l'utilisateur peut lire les données médicales des patients. */
    static boolean peutVoirDonneesMedicales(Utilisateur utilisateur) {
        return utilisateur != null && utilisateur.peutAcceder(Fonctionnalite.HISTORIQUE_MEDICAL);
    }

    /** Vrai si l'utilisateur peut renseigner les antécédents et les allergies. */
    static boolean peutModifierDonneesMedicales(Utilisateur utilisateur) {
        return utilisateur != null && utilisateur.niveau(Fonctionnalite.HISTORIQUE_MEDICAL).permetEcriture();
    }

    /** Retire les données médicales du patient si l'utilisateur n'a pas le droit de les voir. */
    static Patient proteger(Patient patient, Utilisateur utilisateur) {
        if (patient != null && !peutVoirDonneesMedicales(utilisateur)) {
            patient.setAntecedents(null);
            patient.setAllergies(null);
        }
        return patient;
    }

    /** Retire les observations et les données médicales du patient d'une consultation. */
    static Consultation proteger(Consultation consultation, Utilisateur utilisateur) {
        if (consultation != null && !peutVoirDonneesMedicales(utilisateur)) {
            consultation.setObservations(null);
            proteger(consultation.getPatient(), utilisateur);
        }
        return consultation;
    }
}
