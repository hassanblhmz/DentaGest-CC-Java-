package ma.emsi.dentagest.service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Données saisies pour une consultation (EF-14, EF-15).
 *
 * @param patientId     patient examiné
 * @param rendezVousId  rendez-vous à l'origine de la consultation, ou {@code null} (urgence)
 * @param date          date et heure de la consultation
 * @param observations  observations du dentiste
 * @param actes         actes réalisés
 */
public record SaisieConsultation(Integer patientId, Integer rendezVousId, LocalDateTime date, String observations,
                                 List<LigneActe> actes) {

    public SaisieConsultation {
        actes = actes == null ? List.of() : List.copyOf(actes);
    }

    /**
     * Acte réalisé pendant la consultation.
     *
     * @param id   identifiant d'un acte déjà enregistré (il garde alors son prix, RG-04), ou {@code null}
     * @param code code de l'acte dans le catalogue
     * @param dent numéro de la dent (11 à 48), ou {@code null}
     */
    public record LigneActe(Integer id, String code, Integer dent) {
    }
}
