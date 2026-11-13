package ma.emsi.dentagest.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Consultation d'un patient par un dentiste (EF-14), avec les actes réalisés.
 * Le rendez-vous associé est facultatif : une urgence peut être reçue sans
 * rendez-vous.
 */
public class Consultation extends Entite {

    private Patient patient;
    private Dentiste dentiste;
    private RendezVous rendezVous;
    private LocalDateTime date;
    private String observations;
    private final List<ActeRealise> actes = new ArrayList<>();

    public Patient getPatient() {
        return patient;
    }

    public void setPatient(Patient patient) {
        this.patient = patient;
    }

    public Dentiste getDentiste() {
        return dentiste;
    }

    public void setDentiste(Dentiste dentiste) {
        this.dentiste = dentiste;
    }

    /** Rendez-vous à l'origine de la consultation, ou {@code null}. */
    public RendezVous getRendezVous() {
        return rendezVous;
    }

    public void setRendezVous(RendezVous rendezVous) {
        this.rendezVous = rendezVous;
    }

    public LocalDateTime getDate() {
        return date;
    }

    public void setDate(LocalDateTime date) {
        this.date = date;
    }

    public String getObservations() {
        return observations;
    }

    public void setObservations(String observations) {
        this.observations = observations;
    }

    /** Actes réalisés, en lecture seule : on passe par {@link #ajouterActe}. */
    public List<ActeRealise> getActes() {
        return Collections.unmodifiableList(actes);
    }

    /** Ajoute un acte à la consultation et le rattache à celle-ci. */
    public void ajouterActe(ActeRealise acteRealise) {
        Objects.requireNonNull(acteRealise, "acteRealise");
        acteRealise.setConsultation(this);
        actes.add(acteRealise);
    }

    public void retirerActe(ActeRealise acteRealise) {
        // Comparaison par référence : un acte pas encore enregistré n'a pas d'identifiant.
        actes.removeIf(acte -> acte == acteRealise);
    }

    /** Remplace la liste des actes (utilisé par le DAO au chargement). */
    public void setActes(List<ActeRealise> nouveauxActes) {
        actes.clear();
        if (nouveauxActes != null) {
            nouveauxActes.forEach(this::ajouterActe);
        }
    }

    /**
     * Montant de la consultation : somme des prix appliqués de ses actes.
     * C'est ce montant qui devient celui de la facture (RG-05).
     */
    public BigDecimal getMontantTotal() {
        return actes.stream()
                .map(ActeRealise::getPrixApplique)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
