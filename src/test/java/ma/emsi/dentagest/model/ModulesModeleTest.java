package ma.emsi.dentagest.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@DisplayName("Modèle des modules M3 et M5 : agenda, horaires, état de caisse")
class ModulesModeleTest {

    private static final LocalDate LUNDI = LocalDate.of(2026, 11, 16);

    private static RendezVous rdv(int id, LocalDateTime debut, StatutRendezVous statut) {
        RendezVous rdv = new RendezVous();
        rdv.setId(id);
        rdv.setDateHeure(debut);
        rdv.setStatut(statut);
        return rdv;
    }

    @Test
    @DisplayName("l'agenda range les rendez-vous par jour, triés par heure, et ignore ceux hors période")
    void agenda() {
        Agenda agenda = Agenda.construire(new Dentiste(), LUNDI, LUNDI.plusDays(2), List.of(
                rdv(1, LUNDI.atTime(15, 0), StatutRendezVous.PREVU),
                rdv(2, LUNDI.atTime(9, 0), StatutRendezVous.ANNULE),
                rdv(3, LUNDI.plusDays(2).atTime(10, 0), StatutRendezVous.PREVU),
                rdv(4, LUNDI.plusDays(5).atTime(10, 0), StatutRendezVous.PREVU)));
        assertEquals(List.of(LUNDI, LUNDI.plusDays(1), LUNDI.plusDays(2)), List.copyOf(agenda.getParJour().keySet()));
        assertEquals(List.of(2, 1), agenda.du(LUNDI).stream().map(RendezVous::getId).toList());
        assertTrue(agenda.du(LUNDI.plusDays(1)).isEmpty());
        assertEquals(3, agenda.nombre());
        assertEquals(2, agenda.nombreActifs(), "l'annulé n'occupe pas de créneau");
        assertThrows(UnsupportedOperationException.class, () -> agenda.getParJour().put(LUNDI, List.of()));
        assertThrows(IllegalArgumentException.class, () -> Agenda.construire(null, LUNDI, LUNDI.minusDays(1), List.of()));
    }

    @ParameterizedTest(name = "{0} {1} pendant {2} min : ouvert = {3}")
    @CsvSource({
            "2026-11-16, 09:00, 30, true",
            "2026-11-16, 18:30, 30, true",
            "2026-11-16, 18:45, 30, false",
            "2026-11-16, 08:45, 30, false",
            "2026-11-21, 12:30, 30, true",
            "2026-11-21, 12:45, 30, false",
            "2026-11-22, 10:00, 30, false"})
    void horaires(LocalDate jour, LocalTime heure, int duree, boolean attendu) {
        assertEquals(attendu, HorairesCabinet.parDefaut().contient(jour.atTime(heure), duree));
    }

    @Test
    @DisplayName("horaires : dimanche fermé, grille de l'agenda de 9 h à 19 h")
    void joursOuverts() {
        HorairesCabinet horaires = HorairesCabinet.parDefaut();
        assertFalse(horaires.estOuvert(LocalDate.of(2026, 11, 22)));
        assertTrue(horaires.estOuvert(LocalDate.of(2026, 11, 21)));
        assertEquals(LocalTime.of(9, 0), horaires.premiereOuverture());
        assertEquals(LocalTime.of(19, 0), horaires.derniereFermeture());
    }

    @Test
    @DisplayName("état de caisse : total par mode (tous présents), total général, paiements triés")
    void etatCaisse() {
        Paiement tard = new Paiement(LUNDI.atTime(17, 0), new BigDecimal("150.00"), ModePaiement.ESPECES);
        Paiement tot = new Paiement(LUNDI.atTime(9, 0), new BigDecimal("200.00"), ModePaiement.ESPECES);
        Paiement carte = new Paiement(LUNDI.atTime(11, 0), new BigDecimal("300.00"), ModePaiement.CARTE);
        EtatCaisse etat = EtatCaisse.calculer(LUNDI, List.of(tard, tot, carte));
        assertEquals(new BigDecimal("350.00"), etat.parMode().get(ModePaiement.ESPECES));
        assertEquals(BigDecimal.ZERO, etat.parMode().get(ModePaiement.CHEQUE));
        assertEquals(new BigDecimal("650.00"), etat.total());
        assertEquals(List.of(tot, carte, tard), etat.paiements());
        assertEquals(List.of(ModePaiement.values()), List.copyOf(etat.parMode().keySet()));
    }
}
