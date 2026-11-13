package ma.emsi.dentagest.exception;

import java.time.format.DateTimeFormatter;

import ma.emsi.dentagest.model.RendezVous;

/**
 * Le rendez-vous demandé chevauche un autre rendez-vous du même dentiste
 * (EF-11, RG-02). Le message précise le créneau déjà occupé.
 */
public class RendezVousChevauchementException extends MetierException {

    private static final long serialVersionUID = 1L;

    private static final DateTimeFormatter JOUR = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter HEURE = DateTimeFormatter.ofPattern("HH:mm");

    private final transient RendezVous rendezVousExistant;

    public RendezVousChevauchementException(RendezVous rendezVousExistant) {
        super(construireMessage(rendezVousExistant));
        this.rendezVousExistant = rendezVousExistant;
    }

    private static String construireMessage(RendezVous existant) {
        if (existant == null || existant.getDateHeure() == null) {
            return "Ce créneau chevauche un autre rendez-vous du même dentiste.";
        }
        String dentiste = existant.getDentiste() == null ? "Ce dentiste" : existant.getDentiste().getNomComplet();
        return dentiste + " a déjà un rendez-vous le " + existant.getDateHeure().format(JOUR)
                + " de " + existant.getDateHeure().format(HEURE)
                + " à " + existant.getFin().format(HEURE)
                + ". Choisissez un autre créneau.";
    }

    /** Rendez-vous déjà présent dans l'agenda et en conflit avec la demande. */
    public RendezVous getRendezVousExistant() {
        return rendezVousExistant;
    }
}
