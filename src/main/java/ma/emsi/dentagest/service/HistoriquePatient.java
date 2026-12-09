package ma.emsi.dentagest.service;

import java.util.List;

import ma.emsi.dentagest.model.Consultation;
import ma.emsi.dentagest.model.Facture;
import ma.emsi.dentagest.model.Patient;
import ma.emsi.dentagest.model.RendezVous;

/**
 * Historique complet d'un patient (EF-07) : rendez-vous, consultations avec
 * leurs actes, et factures. Les parties auxquelles l'utilisateur n'a pas
 * droit sont vides et signalées par les indicateurs d'accès.
 *
 * @param accesMedical  vrai si les consultations (historique médical) sont visibles
 * @param accesFactures vrai si les factures sont visibles
 */
public record HistoriquePatient(Patient patient, List<RendezVous> rendezVous, List<Consultation> consultations,
                                List<Facture> factures, boolean accesMedical, boolean accesFactures) {
}
