package ma.emsi.dentagest.dao;

import java.time.LocalDateTime;
import java.util.List;

import ma.emsi.dentagest.model.RendezVous;

/**
 * Accès aux rendez-vous (module M3). Il n'y a pas de suppression : un
 * rendez-vous annulé garde le statut {@code ANNULE} et reste dans
 * l'historique du patient.
 */
public interface RendezVousDao extends Dao<RendezVous, Integer> {

    /**
     * Rendez-vous commençant dans l'intervalle {@code [debut, fin[}, tous
     * dentistes confondus, triés par date.
     */
    List<RendezVous> trouverEntre(LocalDateTime debut, LocalDateTime fin);

    /** Rendez-vous d'un dentiste commençant dans l'intervalle {@code [debut, fin[}, triés par date. */
    List<RendezVous> trouverParDentisteEntre(int dentisteId, LocalDateTime debut, LocalDateTime fin);

    /** Rendez-vous d'un patient, du plus récent au plus ancien. */
    List<RendezVous> trouverParPatient(int patientId);

    /**
     * Verrouille l'agenda d'un dentiste jusqu'à la fin de la transaction en
     * cours. Le service l'appelle avant de vérifier les chevauchements : deux
     * postes ne peuvent pas réserver en même temps le même créneau (RG-02).
     */
    void verrouillerAgenda(int dentisteId);

    /** Vrai si une consultation a déjà été enregistrée pour ce rendez-vous. */
    boolean aUneConsultation(int rendezVousId);
}
