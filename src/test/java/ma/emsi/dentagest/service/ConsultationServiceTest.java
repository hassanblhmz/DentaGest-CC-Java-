package ma.emsi.dentagest.service;

import static ma.emsi.dentagest.service.CabinetDeTest.LUNDI;
import static ma.emsi.dentagest.service.CabinetDeTest.ligne;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import ma.emsi.dentagest.exception.DroitInsuffisantException;
import ma.emsi.dentagest.exception.ValidationException;
import ma.emsi.dentagest.model.ActeRealise;
import ma.emsi.dentagest.model.Consultation;
import ma.emsi.dentagest.model.RendezVous;
import ma.emsi.dentagest.model.StatutRendezVous;
import ma.emsi.dentagest.service.SaisieConsultation.LigneActe;

@DisplayName("Consultations et actes (M4, EF-14 à EF-16)")
class ConsultationServiceTest {

    private CabinetDeTest cabinet;
    private RendezVous rdv;

    @BeforeEach
    void preparer() throws Exception {
        cabinet = new CabinetDeTest();
        rdv = cabinet.rdv(cabinet.fatima, cabinet.alami, LUNDI.atTime(9, 0), 30);
        cabinet.horloge.regler(LUNDI.atTime(9, 20));
        cabinet.en(cabinet.alami);
    }

    private SaisieConsultation saisie(Integer rendezVousId, LigneActe... actes) {
        return new SaisieConsultation(cabinet.fatima.getId(), rendezVousId, LocalDateTime.now(cabinet.horloge),
                "Carie occlusale sur la 26", List.of(actes));
    }

    @Test
    @DisplayName("EF-14 / EF-15 : consultation issue d'un rendez-vous, avec ses actes ; le rendez-vous passe « honoré »")
    void creerDepuisUnRendezVous() throws Exception {
        assertEquals(List.of(rdv.getId()), cabinet.consultations.rendezVousRattachables(cabinet.fatima.getId()).stream()
                .map(RendezVous::getId).toList());
        int transactionsAvant = cabinet.transactions.getNombreDeTransactions();
        Consultation consultation = cabinet.consultations.creer(saisie(rdv.getId(), ligne("CONS", null), ligne("OBT", 26)));
        assertEquals(cabinet.alami, consultation.getDentiste(), "enregistrée au nom du dentiste connecté");
        assertEquals(new BigDecimal("700.00"), consultation.getMontantTotal());
        assertEquals(26, consultation.getActes().get(1).getDent());
        assertEquals(StatutRendezVous.HONORE,
                cabinet.base.rendezVous().trouverParId(rdv.getId()).orElseThrow().getStatut());
        assertTrue(cabinet.consultations.rendezVousRattachables(cabinet.fatima.getId()).isEmpty());
        assertEquals(transactionsAvant + 1, cabinet.transactions.getNombreDeTransactions(),
                "consultation, actes et rendez-vous dans une seule transaction");
    }

    @Test
    @DisplayName("EF-14 : une urgence peut être reçue sans rendez-vous")
    void urgenceSansRendezVous() throws Exception {
        Consultation consultation = cabinet.consultations.creer(saisie(null, ligne("CONS", null)));
        assertEquals(null, consultation.getRendezVous());
        assertEquals(StatutRendezVous.PREVU, cabinet.base.rendezVous().trouverParId(rdv.getId()).orElseThrow().getStatut());
    }

    @ParameterizedTest(name = "EF-15 : la dent {0} est refusée")
    @ValueSource(ints = {10, 19, 50, 9, 55, 100})
    void dentInvalide(int dent) {
        assertThrows(ValidationException.class, () -> cabinet.consultations.creer(saisie(null, ligne("OBT", dent))));
    }

    @Test
    @DisplayName("un acte inconnu ou retiré du catalogue est refusé")
    void acteHorsCatalogue() throws Exception {
        assertThrows(ValidationException.class, () -> cabinet.consultations.creer(saisie(null, ligne("XYZ", null))));
        cabinet.en(cabinet.admin);
        cabinet.catalogue.definirActif("DET", false);
        cabinet.en(cabinet.alami);
        assertThrows(ValidationException.class, () -> cabinet.consultations.creer(saisie(null, ligne("DET", null))));
    }

    @Test
    @DisplayName("droits : seul un dentiste saisit une consultation")
    void reserveAuDentiste() {
        cabinet.en(cabinet.secretaire);
        assertThrows(DroitInsuffisantException.class, () -> cabinet.consultations.creer(saisie(null, ligne("CONS", null))));
        cabinet.en(cabinet.admin);
        assertThrows(DroitInsuffisantException.class,
                () -> cabinet.consultations.lister(LUNDI, LUNDI, false));
    }

    @Test
    @DisplayName("le rendez-vous rattaché doit être celui du patient, dans l'agenda du dentiste, ni annulé ni déjà utilisé")
    void rendezVousRattache() throws Exception {
        cabinet.en(cabinet.bennani);
        assertThrows(ValidationException.class, () -> cabinet.consultations.creer(saisie(rdv.getId(), ligne("CONS", null))),
                "rendez-vous d'un autre dentiste");
        cabinet.en(cabinet.alami);
        assertThrows(ValidationException.class, () -> cabinet.consultations.creer(new SaisieConsultation(
                cabinet.omar.getId(), rdv.getId(), LocalDateTime.now(cabinet.horloge), null, List.of(ligne("CONS", null)))),
                "rendez-vous d'un autre patient");
        cabinet.consultations.creer(saisie(rdv.getId(), ligne("CONS", null)));
        assertThrows(ValidationException.class, () -> cabinet.consultations.creer(saisie(rdv.getId(), ligne("CONS", null))),
                "rendez-vous déjà utilisé");
    }

    @Test
    @DisplayName("une consultation ne peut pas être datée dans le futur")
    void pasDansLeFutur() {
        assertThrows(ValidationException.class, () -> cabinet.consultations.creer(new SaisieConsultation(
                cabinet.fatima.getId(), null, LocalDateTime.now(cabinet.horloge).plusHours(2), null, List.of())));
    }

    @Test
    @DisplayName("RG-04 : un changement de tarif ne modifie pas les actes déjà réalisés ; un acte ajouté prend le nouveau tarif")
    void prixFige() throws Exception {
        Consultation consultation = cabinet.consultations.creer(saisie(null, ligne("OBT", 26)));
        cabinet.en(cabinet.admin);
        cabinet.catalogue.modifier("OBT", "Obturation composite", new BigDecimal("650.00"));
        cabinet.en(cabinet.alami);

        Consultation relue = cabinet.consultations.trouver(consultation.getId());
        assertEquals(new BigDecimal("500.00"), relue.getActes().get(0).getPrixApplique());

        ActeRealise existant = relue.getActes().get(0);
        Consultation modifiee = cabinet.consultations.modifier(consultation.getId(), saisie(null,
                new LigneActe(existant.getId(), "OBT", 26), ligne("OBT", 27)));
        assertEquals(List.of(new BigDecimal("500.00"), new BigDecimal("650.00")),
                modifiee.getActes().stream().map(ActeRealise::getPrixApplique).toList());
        assertEquals(new BigDecimal("1150.00"), modifiee.getMontantTotal());
    }

    @Test
    @DisplayName("RG-05 : une consultation facturée garde ses actes ; ses observations restent modifiables")
    void consultationFactureeFigee() throws Exception {
        Consultation consultation = cabinet.consultations.creer(saisie(null, ligne("CONS", null)));
        cabinet.en(cabinet.secretaire);
        cabinet.facturation.facturer(consultation.getId(), null, null);
        cabinet.en(cabinet.alami);
        assertTrue(cabinet.consultations.estFacturee(consultation.getId()));

        int idActe = cabinet.consultations.trouver(consultation.getId()).getActes().get(0).getId();
        assertThrows(ValidationException.class, () -> cabinet.consultations.modifier(consultation.getId(),
                saisie(null, new LigneActe(idActe, "CONS", null), ligne("RX", 46))));
        assertDoesNotThrow(() -> cabinet.consultations.modifier(consultation.getId(), new SaisieConsultation(
                cabinet.fatima.getId(), null, LocalDateTime.now(cabinet.horloge), "Observation complétée",
                List.of(new LigneActe(idActe, "CONS", null)))));
        assertEquals("Observation complétée", cabinet.consultations.trouver(consultation.getId()).getObservations());
    }

    @Test
    @DisplayName("un dentiste ne modifie pas la consultation d'un confrère")
    void consultationDUnConfrere() throws Exception {
        Consultation consultation = cabinet.consultations.creer(saisie(null, ligne("CONS", null)));
        cabinet.en(cabinet.bennani);
        assertThrows(DroitInsuffisantException.class,
                () -> cabinet.consultations.modifier(consultation.getId(), saisie(null, ligne("CONS", null))));
        assertEquals(1, cabinet.consultations.lister(LUNDI, LUNDI, false).size());
        assertTrue(cabinet.consultations.lister(LUNDI, LUNDI, true).isEmpty());
    }
}
