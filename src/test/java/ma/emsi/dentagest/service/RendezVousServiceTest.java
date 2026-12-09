package ma.emsi.dentagest.service;

import static ma.emsi.dentagest.service.CabinetDeTest.LUNDI;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import ma.emsi.dentagest.exception.DroitInsuffisantException;
import ma.emsi.dentagest.exception.RendezVousChevauchementException;
import ma.emsi.dentagest.exception.ValidationException;
import ma.emsi.dentagest.model.Agenda;
import ma.emsi.dentagest.model.RendezVous;
import ma.emsi.dentagest.model.StatutRendezVous;

@DisplayName("Rendez-vous et agendas (M3, EF-09 à EF-13)")
class RendezVousServiceTest {

    private CabinetDeTest cabinet;

    @BeforeEach
    void preparer() {
        cabinet = new CabinetDeTest();
        cabinet.en(cabinet.secretaire);
    }

    private SaisieRendezVous saisie(LocalDateTime debut, int duree) {
        return new SaisieRendezVous(cabinet.fatima.getId(), cabinet.alami.getId(), debut, duree, "Contrôle");
    }

    @Test
    @DisplayName("EF-09 : la secrétaire planifie un rendez-vous, prévu et de 30 minutes par défaut")
    void planifier() throws Exception {
        RendezVous rdv = cabinet.rendezVous.planifier(saisie(LUNDI.atTime(10, 0), RendezVous.DUREE_PAR_DEFAUT_MINUTES));
        assertEquals(StatutRendezVous.PREVU, rdv.getStatut());
        assertEquals(30, rdv.getDureeMinutes());
        assertEquals(LUNDI.atTime(10, 30), rdv.getFin());
        assertEquals(1, cabinet.base.getVerrousAgenda(), "l'agenda est verrouillé avant le contrôle de chevauchement");
    }

    @Test
    @DisplayName("EF-11 / RG-02 : un créneau qui chevauche un rendez-vous du même dentiste est refusé avec un message explicite")
    void chevauchement() throws Exception {
        cabinet.rendezVous.planifier(saisie(LUNDI.atTime(10, 0), 30));
        RendezVousChevauchementException erreur = assertThrows(RendezVousChevauchementException.class,
                () -> cabinet.rendezVous.planifier(saisie(LUNDI.atTime(10, 15), 30)));
        assertTrue(erreur.getMessage().contains("de 10:00 à 10:30"), erreur.getMessage());
        assertTrue(erreur.getMessage().contains("Dr Youssef Alami"));

        // créneaux contigus et autre dentiste : acceptés
        assertDoesNotThrow(() -> cabinet.rendezVous.planifier(saisie(LUNDI.atTime(10, 30), 30)));
        assertDoesNotThrow(() -> cabinet.rendezVous.planifier(saisie(LUNDI.atTime(9, 30), 30)));
        assertDoesNotThrow(() -> cabinet.rendezVous.planifier(new SaisieRendezVous(cabinet.omar.getId(),
                cabinet.bennani.getId(), LUNDI.atTime(10, 15), 30, "Contrôle")));
    }

    @Test
    @DisplayName("RG-02 : un rendez-vous annulé libère son créneau")
    void annulationLibereLeCreneau() throws Exception {
        RendezVous rdv = cabinet.rendezVous.planifier(saisie(LUNDI.atTime(10, 0), 30));
        cabinet.rendezVous.annuler(rdv.getId());
        assertEquals(StatutRendezVous.ANNULE, cabinet.base.rendezVous().trouverParId(rdv.getId()).orElseThrow().getStatut());
        assertDoesNotThrow(() -> cabinet.rendezVous.planifier(saisie(LUNDI.atTime(10, 0), 30)));
    }

    @ParameterizedTest(name = "RG-03 : {0} pendant {1} min refusé ({2})")
    @CsvSource({
            "2026-11-16T07:30, 30, dans le passé",
            "2026-11-15T10:00, 30, dimanche",
            "2026-11-16T08:30, 30, avant l'ouverture",
            "2026-11-16T18:45, 30, fin après 19 h",
            "2026-11-21T12:45, 30, samedi après 13 h"})
    void horairesEtPasse(LocalDateTime debut, int duree, String cas) {
        assertThrows(ValidationException.class, () -> cabinet.rendezVous.planifier(saisie(debut, duree)), cas);
    }

    @Test
    @DisplayName("contrôles : durée entre 10 et 240 minutes, motif obligatoire, patient archivé refusé")
    void controles() throws Exception {
        assertEquals("duree", assertThrows(ValidationException.class,
                () -> cabinet.rendezVous.planifier(saisie(LUNDI.atTime(10, 0), 5))).getChamp());
        assertEquals("motif", assertThrows(ValidationException.class, () -> cabinet.rendezVous.planifier(
                new SaisieRendezVous(cabinet.fatima.getId(), cabinet.alami.getId(), LUNDI.atTime(10, 0), 30, " ")))
                .getChamp());
        cabinet.patients.definirArchive(cabinet.fatima.getId(), true);
        assertThrows(ValidationException.class, () -> cabinet.rendezVous.planifier(saisie(LUNDI.atTime(10, 0), 30)));
    }

    @Test
    @DisplayName("droits : le dentiste ne gère et ne consulte que son agenda, l'administrateur ne planifie pas")
    void droits() throws Exception {
        cabinet.en(cabinet.bennani);
        assertThrows(DroitInsuffisantException.class, () -> cabinet.rendezVous.planifier(saisie(LUNDI.atTime(10, 0), 30)));
        assertThrows(DroitInsuffisantException.class,
                () -> cabinet.rendezVous.agenda(cabinet.alami.getId(), LUNDI, LUNDI));
        assertEquals(List.of(cabinet.bennani), cabinet.rendezVous.listerDentistes());
        assertDoesNotThrow(() -> cabinet.rendezVous.planifier(new SaisieRendezVous(cabinet.omar.getId(),
                cabinet.bennani.getId(), LUNDI.atTime(11, 0), 30, "Contrôle")));

        cabinet.en(cabinet.admin);
        assertThrows(DroitInsuffisantException.class, () -> cabinet.rendezVous.planifier(saisie(LUNDI.atTime(10, 0), 30)));
        assertEquals(2, cabinet.rendezVous.listerDentistes().size());
        assertEquals(1, cabinet.rendezVous.agenda(cabinet.bennani.getId(), LUNDI, LUNDI).nombre());
    }

    @Test
    @DisplayName("EF-09 : déplacer un rendez-vous ; il ne se chevauche pas lui-même")
    void deplacer() throws Exception {
        RendezVous rdv = cabinet.rendezVous.planifier(saisie(LUNDI.atTime(10, 0), 30));
        RendezVous deplace = cabinet.rendezVous.deplacer(rdv.getId(), saisie(LUNDI.atTime(10, 15), 45));
        assertEquals(LUNDI.atTime(10, 15), deplace.getDateHeure());
        assertEquals(45, cabinet.base.rendezVous().trouverParId(rdv.getId()).orElseThrow().getDureeMinutes());

        cabinet.rendezVous.planifier(saisie(LUNDI.atTime(14, 0), 30));
        assertThrows(RendezVousChevauchementException.class,
                () -> cabinet.rendezVous.deplacer(rdv.getId(), saisie(LUNDI.atTime(13, 45), 30)));
    }

    @Test
    @DisplayName("EF-12 : statut prévu, honoré, absent, annulé, avec ses règles")
    void statuts() throws Exception {
        RendezVous rdv = cabinet.rendezVous.planifier(saisie(LUNDI.atTime(10, 0), 30));
        int id = rdv.getId();
        assertThrows(ValidationException.class, () -> cabinet.rendezVous.changerStatut(id, StatutRendezVous.HONORE),
                "pas encore eu lieu");

        cabinet.horloge.regler(LUNDI.atTime(10, 5));
        assertEquals(StatutRendezVous.ABSENT, cabinet.rendezVous.changerStatut(id, StatutRendezVous.ABSENT).getStatut());
        assertThrows(ValidationException.class, () -> cabinet.rendezVous.annuler(id), "seul un prévu s'annule");
        assertThrows(ValidationException.class, () -> cabinet.rendezVous.deplacer(id, saisie(LUNDI.atTime(15, 0), 30)));
        assertEquals(StatutRendezVous.HONORE, cabinet.rendezVous.changerStatut(id, StatutRendezVous.HONORE).getStatut(),
                "correction possible entre honoré et absent");

        RendezVous autre = cabinet.rendezVous.planifier(saisie(LUNDI.atTime(16, 0), 30));
        cabinet.rendezVous.annuler(autre.getId());
        assertThrows(ValidationException.class,
                () -> cabinet.rendezVous.changerStatut(autre.getId(), StatutRendezVous.PREVU), "un annulé est définitif");
    }

    @Test
    @DisplayName("EF-12 : un rendez-vous suivi d'une consultation reste honoré")
    void honoreAvecConsultation() throws Exception {
        RendezVous rdv = cabinet.rendezVous.planifier(saisie(LUNDI.atTime(9, 0), 30));
        cabinet.horloge.regler(LUNDI.atTime(9, 5));
        cabinet.consultation(cabinet.alami, cabinet.fatima, rdv.getId(), CabinetDeTest.ligne("CONS", null));
        assertThrows(ValidationException.class,
                () -> cabinet.rendezVous.changerStatut(rdv.getId(), StatutRendezVous.ABSENT));
    }

    @Test
    @DisplayName("EF-10 : agenda de la semaine rangé par jour dans une Map<LocalDate, List<RendezVous>>")
    void agendaDeLaSemaine() throws Exception {
        cabinet.rendezVous.planifier(saisie(LUNDI.plusDays(2).atTime(11, 0), 30));
        cabinet.rendezVous.planifier(saisie(LUNDI.atTime(15, 0), 30));
        cabinet.rendezVous.planifier(saisie(LUNDI.atTime(9, 0), 30));
        Agenda semaine = cabinet.rendezVous.agenda(cabinet.alami.getId(), LUNDI, LUNDI.plusDays(5));
        assertEquals(6, semaine.getParJour().size(), "chaque jour a son entrée, même vide");
        assertEquals(3, semaine.nombre());
        assertEquals(List.of(9, 15), semaine.du(LUNDI).stream().map(r -> r.getDateHeure().getHour()).toList(),
                "les rendez-vous d'un jour sont triés par heure");
        assertTrue(semaine.du(LUNDI.plusDays(1)).isEmpty());
        assertEquals(1, semaine.du(LUNDI.plusDays(2)).size());
        assertSame(semaine.getParJour().firstKey(), semaine.getParJour().navigableKeySet().first());
    }

    @Test
    @DisplayName("EF-13 : rendez-vous du jour, et alerte unique 15 minutes avant chaque rendez-vous")
    void alerteQuinzeMinutesAvant() throws Exception {
        cabinet.rendezVous.planifier(saisie(LUNDI.atTime(9, 0), 30));
        cabinet.rendezVous.planifier(saisie(LUNDI.atTime(11, 0), 30));
        cabinet.rendezVous.planifier(new SaisieRendezVous(cabinet.omar.getId(), cabinet.bennani.getId(),
                LUNDI.atTime(9, 10), 30, "Contrôle"));
        assertEquals(3, cabinet.rendezVous.duJour(LUNDI).size());

        List<RendezVous> alertes = new ArrayList<>();
        SurveillanceRendezVous surveillance = new SurveillanceRendezVous(cabinet.rendezVous, alertes::add,
                Duration.ofSeconds(30));
        cabinet.horloge.regler(LUNDI.atTime(8, 40));
        assertTrue(surveillance.verifier().isEmpty(), "aucun rendez-vous dans les 15 minutes");
        cabinet.horloge.regler(LUNDI.atTime(8, 50));
        assertEquals(1, surveillance.verifier().size(), "seul 9 h 00 commence dans moins de 15 minutes");
        cabinet.horloge.regler(LUNDI.atTime(8, 56));
        assertEquals(1, surveillance.verifier().size(), "9 h 10 entre à son tour dans la fenêtre de 15 minutes");
        cabinet.horloge.regler(LUNDI.atTime(8, 58));
        assertTrue(surveillance.verifier().isEmpty(), "chaque rendez-vous n'est signalé qu'une fois");
        assertEquals(2, alertes.size());
        surveillance.close();

        // le dentiste ne voit que ses rendez-vous du jour et n'est alerté que pour les siens
        cabinet.en(cabinet.bennani);
        assertEquals(1, cabinet.rendezVous.duJour(LUNDI).size());
        assertEquals(1, cabinet.rendezVous.prochains(Duration.ofMinutes(15)).size());
    }

    @Test
    @DisplayName("confidentialité : la secrétaire reçoit les rendez-vous sans les allergies du patient")
    void confidentialite() throws Exception {
        cabinet.rendezVous.planifier(saisie(LUNDI.atTime(9, 0), 30));
        assertTrue(cabinet.rendezVous.duJour(LUNDI).stream().allMatch(r -> r.getPatient().getAllergies() == null));
        cabinet.en(cabinet.alami);
        assertEquals("Pénicilline", cabinet.rendezVous.duJour(LUNDI).get(0).getPatient().getAllergies());
    }
}
