package ma.emsi.dentagest.model;

import java.time.LocalDate;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.NavigableMap;
import java.util.Objects;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Agenda d'un dentiste sur une période (EF-10) : les rendez-vous rangés par
 * jour dans une {@code Map<LocalDate, List<RendezVous>>}.
 *
 * <p>La table est une {@link TreeMap} : les jours sont parcourus dans l'ordre
 * chronologique. Chaque jour de la période a une entrée, éventuellement vide,
 * et les rendez-vous d'un jour sont triés par heure de début.</p>
 */
public final class Agenda {

    /** Ordre d'affichage des rendez-vous d'une journée. */
    public static final Comparator<RendezVous> PAR_HEURE =
            Comparator.comparing(RendezVous::getDateHeure).thenComparing(RendezVous::getId,
                    Comparator.nullsLast(Comparator.naturalOrder()));

    private final Dentiste dentiste;
    private final LocalDate debut;
    private final LocalDate fin;
    private final NavigableMap<LocalDate, List<RendezVous>> parJour;

    private Agenda(Dentiste dentiste, LocalDate debut, LocalDate fin,
                   NavigableMap<LocalDate, List<RendezVous>> parJour) {
        this.dentiste = dentiste;
        this.debut = debut;
        this.fin = fin;
        this.parJour = Collections.unmodifiableNavigableMap(parJour);
    }

    /**
     * Construit l'agenda à partir d'une liste de rendez-vous. Ceux qui
     * tombent hors de la période sont ignorés.
     *
     * @param debut premier jour de la période (inclus)
     * @param fin   dernier jour de la période (inclus)
     */
    public static Agenda construire(Dentiste dentiste, LocalDate debut, LocalDate fin, List<RendezVous> rendezVous) {
        Objects.requireNonNull(debut, "debut");
        Objects.requireNonNull(fin, "fin");
        if (fin.isBefore(debut)) {
            throw new IllegalArgumentException("La fin de la période précède son début.");
        }
        // regroupement par jour, chaque liste triée par heure
        NavigableMap<LocalDate, List<RendezVous>> parJour = rendezVous.stream()
                .filter(rdv -> rdv.getDateHeure() != null)
                .filter(rdv -> !rdv.getDateHeure().toLocalDate().isBefore(debut)
                        && !rdv.getDateHeure().toLocalDate().isAfter(fin))
                .sorted(PAR_HEURE)
                .collect(Collectors.groupingBy(rdv -> rdv.getDateHeure().toLocalDate(), TreeMap::new,
                        Collectors.collectingAndThen(Collectors.toList(), Collections::unmodifiableList)));
        // un jour sans rendez-vous a quand même son entrée
        debut.datesUntil(fin.plusDays(1)).forEach(jour -> parJour.putIfAbsent(jour, List.of()));
        return new Agenda(dentiste, debut, fin, parJour);
    }

    public Dentiste getDentiste() {
        return dentiste;
    }

    public LocalDate getDebut() {
        return debut;
    }

    public LocalDate getFin() {
        return fin;
    }

    /** Rendez-vous par jour, dans l'ordre chronologique (lecture seule). */
    public NavigableMap<LocalDate, List<RendezVous>> getParJour() {
        return parJour;
    }

    /** Rendez-vous d'un jour, triés par heure ; liste vide hors période. */
    public List<RendezVous> du(LocalDate jour) {
        return parJour.getOrDefault(jour, List.of());
    }

    /** Nombre total de rendez-vous de la période. */
    public int nombre() {
        return parJour.values().stream().mapToInt(List::size).sum();
    }

    /** Nombre de rendez-vous qui occupent un créneau (les annulés sont exclus). */
    public long nombreActifs() {
        return parJour.values().stream()
                .flatMap(List::stream)
                .filter(rdv -> rdv.getStatut().occupeLeCreneau())
                .count();
    }
}
