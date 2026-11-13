package ma.emsi.dentagest.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Facture d'une consultation (EF-17) et ses paiements.
 *
 * <p>RG-05 : le montant total est la somme des prix des actes de la
 * consultation. RG-06 : la facture est soldée quand le reste à payer est
 * nul.</p>
 */
public class Facture extends Entite {

    private String numero;
    private Consultation consultation;
    private LocalDate date;
    private BigDecimal montantTotal = BigDecimal.ZERO;
    private StatutFacture statut = StatutFacture.IMPAYEE;
    private final List<Paiement> paiements = new ArrayList<>();

    public String getNumero() {
        return numero;
    }

    public void setNumero(String numero) {
        this.numero = numero;
    }

    public Consultation getConsultation() {
        return consultation;
    }

    public void setConsultation(Consultation consultation) {
        this.consultation = consultation;
    }

    public LocalDate getDate() {
        return date;
    }

    public void setDate(LocalDate date) {
        this.date = date;
    }

    public BigDecimal getMontantTotal() {
        return montantTotal;
    }

    public void setMontantTotal(BigDecimal montantTotal) {
        this.montantTotal = montantTotal == null ? BigDecimal.ZERO : montantTotal;
    }

    public StatutFacture getStatut() {
        return statut;
    }

    public void setStatut(StatutFacture statut) {
        this.statut = statut;
    }

    /** Paiements reçus, en lecture seule : on passe par {@link #ajouterPaiement}. */
    public List<Paiement> getPaiements() {
        return Collections.unmodifiableList(paiements);
    }

    /** Ajoute un paiement, le rattache à la facture et met le statut à jour. */
    public void ajouterPaiement(Paiement paiement) {
        Objects.requireNonNull(paiement, "paiement");
        paiement.setFacture(this);
        paiements.add(paiement);
        statut = calculerStatut();
    }

    /** Remplace la liste des paiements (utilisé par le DAO au chargement). */
    public void setPaiements(List<Paiement> nouveauxPaiements) {
        paiements.clear();
        if (nouveauxPaiements != null) {
            nouveauxPaiements.forEach(paiement -> {
                paiement.setFacture(this);
                paiements.add(paiement);
            });
        }
        statut = calculerStatut();
    }

    /** Total déjà encaissé pour cette facture. */
    public BigDecimal getMontantPaye() {
        return paiements.stream()
                .map(Paiement::getMontant)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Reste à payer : montant total moins les paiements reçus (EF-18). */
    public BigDecimal getResteAPayer() {
        return montantTotal.subtract(getMontantPaye());
    }

    /** Vrai quand le reste à payer est nul (RG-06). */
    public boolean estSoldee() {
        return getResteAPayer().signum() <= 0;
    }

    /**
     * Déduit le statut des paiements : impayée sans aucun encaissement,
     * soldée quand il ne reste rien à payer, partielle entre les deux.
     */
    public StatutFacture calculerStatut() {
        if (estSoldee()) {
            return StatutFacture.SOLDEE;
        }
        return getMontantPaye().signum() > 0 ? StatutFacture.PARTIELLE : StatutFacture.IMPAYEE;
    }

    @Override
    public String toString() {
        return "Facture " + numero;
    }
}
