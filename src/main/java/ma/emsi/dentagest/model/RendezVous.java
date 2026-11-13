package ma.emsi.dentagest.model;

import java.time.LocalDateTime;

/**
 * Rendez-vous d'un patient avec un dentiste.
 *
 * <p>RG-02 : la durée par défaut est de 30 minutes et un dentiste ne peut pas
 * avoir deux rendez-vous qui se chevauchent ; le test de chevauchement est
 * fourni par {@link #chevauche(RendezVous)}.</p>
 */
public class RendezVous extends Entite {

    /** Durée par défaut d'un rendez-vous, en minutes (RG-02). */
    public static final int DUREE_PAR_DEFAUT_MINUTES = 30;

    private Patient patient;
    private Dentiste dentiste;
    private LocalDateTime dateHeure;
    private int dureeMinutes = DUREE_PAR_DEFAUT_MINUTES;
    private String motif;
    private StatutRendezVous statut = StatutRendezVous.PREVU;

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

    /** Date et heure de début. */
    public LocalDateTime getDateHeure() {
        return dateHeure;
    }

    public void setDateHeure(LocalDateTime dateHeure) {
        this.dateHeure = dateHeure;
    }

    public int getDureeMinutes() {
        return dureeMinutes;
    }

    public void setDureeMinutes(int dureeMinutes) {
        this.dureeMinutes = dureeMinutes;
    }

    public String getMotif() {
        return motif;
    }

    public void setMotif(String motif) {
        this.motif = motif;
    }

    public StatutRendezVous getStatut() {
        return statut;
    }

    public void setStatut(StatutRendezVous statut) {
        this.statut = statut;
    }

    /** Date et heure de fin : début + durée. */
    public LocalDateTime getFin() {
        return dateHeure == null ? null : dateHeure.plusMinutes(dureeMinutes);
    }

    /**
     * Indique si ce rendez-vous et un autre se chevauchent (RG-02).
     *
     * <p>Il y a chevauchement quand les deux rendez-vous concernent le même
     * dentiste, occupent tous deux leur créneau (aucun n'est annulé) et que
     * leurs plages horaires ont une intersection. Deux rendez-vous qui se
     * suivent exactement (l'un finit quand l'autre commence) ne se
     * chevauchent pas.</p>
     */
    public boolean chevauche(RendezVous autre) {
        if (autre == null || autre == this || dateHeure == null || autre.dateHeure == null) {
            return false;
        }
        if (dentiste == null || !dentiste.equals(autre.dentiste)) {
            return false;
        }
        if (!statut.occupeLeCreneau() || !autre.statut.occupeLeCreneau()) {
            return false;
        }
        return dateHeure.isBefore(autre.getFin()) && autre.dateHeure.isBefore(getFin());
    }

    @Override
    public String toString() {
        return "Rendez-vous du " + dateHeure + " (" + statut.getLibelle() + ")";
    }
}
