package ma.emsi.dentagest.dao;

import java.time.LocalDateTime;
import java.util.List;

import ma.emsi.dentagest.model.Paiement;

/**
 * Accès aux paiements (module M5). Un paiement n'est ni modifié ni supprimé :
 * la caisse doit rester fidèle à ce qui a été encaissé.
 */
public interface PaiementDao {

    /** Enregistre un paiement ; sa facture doit être renseignée. */
    void creer(Paiement paiement);

    /** Paiements d'une facture, dans l'ordre chronologique. */
    List<Paiement> trouverParFacture(int factureId);

    /**
     * Paiements encaissés dans l'intervalle {@code [debut, fin[}, avec le
     * numéro de leur facture et le nom du patient (état de caisse, EF-20).
     */
    List<Paiement> trouverEntre(LocalDateTime debut, LocalDateTime fin);
}
