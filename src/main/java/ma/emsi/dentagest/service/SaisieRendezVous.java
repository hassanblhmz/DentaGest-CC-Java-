package ma.emsi.dentagest.service;

import java.time.LocalDateTime;

/**
 * Données saisies pour planifier ou déplacer un rendez-vous (EF-09).
 *
 * @param patientId    patient concerné
 * @param dentisteId   dentiste dont l'agenda est réservé
 * @param dateHeure    date et heure de début
 * @param dureeMinutes durée ; 30 minutes par défaut (RG-02)
 * @param motif        motif du rendez-vous
 */
public record SaisieRendezVous(Integer patientId, Integer dentisteId, LocalDateTime dateHeure, int dureeMinutes,
                               String motif) {
}
