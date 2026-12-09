package ma.emsi.dentagest.dao;

import java.time.LocalDateTime;
import java.util.List;

import ma.emsi.dentagest.model.Consultation;

/**
 * Accès aux consultations et à leurs actes réalisés (module M4). Une
 * consultation est toujours lue avec ses actes, son patient et son dentiste.
 */
public interface ConsultationDao extends Dao<Consultation, Integer> {

    /** Consultations de l'intervalle {@code [debut, fin[}, de la plus récente à la plus ancienne. */
    List<Consultation> trouverEntre(LocalDateTime debut, LocalDateTime fin);

    /** Consultations d'un patient, de la plus récente à la plus ancienne. */
    List<Consultation> trouverParPatient(int patientId);

    /** Consultations ayant au moins un acte et pas encore de facture (à facturer). */
    List<Consultation> trouverSansFacture();

    /** Vrai si une facture a été émise pour cette consultation. */
    boolean aUneFacture(int consultationId);

    /**
     * Enregistre les observations et remplace la liste des actes réalisés.
     * Les actes conservent le prix appliqué porté par l'objet (RG-04).
     */
    @Override
    void modifier(Consultation consultation);
}
