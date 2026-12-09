package ma.emsi.dentagest.model;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;

/**
 * Horaires d'ouverture du cabinet (RG-03 : un rendez-vous ne peut pas être
 * fixé en dehors de ces horaires).
 *
 * <p>Par défaut le cabinet est ouvert du lundi au vendredi de 9 h à 19 h et
 * le samedi de 9 h à 13 h ; il est fermé le dimanche. Les horaires sont
 * rangés dans une {@code EnumMap<DayOfWeek, Plage>} : un jour absent de la
 * table est un jour de fermeture.</p>
 */
public final class HorairesCabinet {

    /** Plage d'ouverture d'une journée. */
    public record Plage(LocalTime ouverture, LocalTime fermeture) {
        public Plage {
            if (!ouverture.isBefore(fermeture)) {
                throw new IllegalArgumentException("L'ouverture doit précéder la fermeture.");
            }
        }
    }

    private static final HorairesCabinet PAR_DEFAUT = construireParDefaut();

    private final Map<DayOfWeek, Plage> plages;

    public HorairesCabinet(Map<DayOfWeek, Plage> plages) {
        EnumMap<DayOfWeek, Plage> copie = new EnumMap<>(DayOfWeek.class);
        copie.putAll(plages);
        this.plages = Collections.unmodifiableMap(copie);
    }

    private static HorairesCabinet construireParDefaut() {
        Map<DayOfWeek, Plage> plages = new EnumMap<>(DayOfWeek.class);
        Plage semaine = new Plage(LocalTime.of(9, 0), LocalTime.of(19, 0));
        for (DayOfWeek jour : new DayOfWeek[] {DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY,
                DayOfWeek.THURSDAY, DayOfWeek.FRIDAY}) {
            plages.put(jour, semaine);
        }
        plages.put(DayOfWeek.SATURDAY, new Plage(LocalTime.of(9, 0), LocalTime.of(13, 0)));
        return new HorairesCabinet(plages);
    }

    /** Horaires utilisés par l'application. */
    public static HorairesCabinet parDefaut() {
        return PAR_DEFAUT;
    }

    /** Plage d'ouverture du jour, ou vide si le cabinet est fermé ce jour-là. */
    public Optional<Plage> plage(LocalDate jour) {
        return Optional.ofNullable(plages.get(jour.getDayOfWeek()));
    }

    public boolean estOuvert(LocalDate jour) {
        return plages.containsKey(jour.getDayOfWeek());
    }

    /**
     * Vrai si un créneau commençant à {@code debut} et durant
     * {@code dureeMinutes} tient entièrement dans les horaires du jour.
     */
    public boolean contient(LocalDateTime debut, int dureeMinutes) {
        Optional<Plage> plage = plage(debut.toLocalDate());
        if (plage.isEmpty()) {
            return false;
        }
        LocalDateTime fin = debut.plusMinutes(dureeMinutes);
        LocalDateTime ouverture = debut.toLocalDate().atTime(plage.get().ouverture());
        LocalDateTime fermeture = debut.toLocalDate().atTime(plage.get().fermeture());
        return !debut.isBefore(ouverture) && !fin.isAfter(fermeture);
    }

    /** Heure d'ouverture la plus matinale de la semaine (début de la grille de l'agenda). */
    public LocalTime premiereOuverture() {
        return plages.values().stream().map(Plage::ouverture).min(LocalTime::compareTo).orElse(LocalTime.of(8, 0));
    }

    /** Heure de fermeture la plus tardive de la semaine (fin de la grille de l'agenda). */
    public LocalTime derniereFermeture() {
        return plages.values().stream().map(Plage::fermeture).max(LocalTime::compareTo).orElse(LocalTime.of(19, 0));
    }

    /** Description lisible, reprise dans les messages d'erreur. */
    public String description() {
        return "du lundi au vendredi de 9 h à 19 h et le samedi de 9 h à 13 h";
    }
}
