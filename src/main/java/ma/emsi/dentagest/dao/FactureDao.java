package ma.emsi.dentagest.dao;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import ma.emsi.dentagest.model.Facture;
import ma.emsi.dentagest.model.StatutFacture;

/**
 * Accès aux factures (module M5). Une facture est lue avec ses paiements et
 * une version allégée de sa consultation (date, patient, dentiste) ; le
 * détail des actes se lit par le {@link ConsultationDao}.
 */
public interface FactureDao extends Dao<Facture, Integer> {

    /** Facture d'une consultation, s'il y en a une. */
    Optional<Facture> trouverParConsultation(int consultationId);

    /** Factures datées de l'intervalle {@code [debut, fin]}, de la plus récente à la plus ancienne. */
    List<Facture> trouverEntre(LocalDate debut, LocalDate fin);

    /** Factures impayées ou partiellement payées (EF-19), de la plus ancienne à la plus récente. */
    List<Facture> trouverNonSoldees();

    /** Factures d'un patient, de la plus récente à la plus ancienne. */
    List<Facture> trouverParPatient(int patientId);

    /**
     * Verrouille la facture jusqu'à la fin de la transaction en cours : deux
     * paiements simultanés ne peuvent pas dépasser ensemble le reste à payer (RG-06).
     */
    void verrouiller(int id);

    /** Met à jour le statut de règlement. */
    void modifierStatut(int id, StatutFacture statut);

    /** Une facture ne se modifie pas : seul son statut évolue, par {@link #modifierStatut}. */
    @Override
    default void modifier(Facture facture) {
        modifierStatut(facture.getId(), facture.getStatut());
    }
}
