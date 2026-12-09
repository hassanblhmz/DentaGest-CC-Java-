package ma.emsi.dentagest.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import ma.emsi.dentagest.exception.DroitInsuffisantException;
import ma.emsi.dentagest.exception.ValidationException;
import ma.emsi.dentagest.model.Patient;
import ma.emsi.dentagest.model.Sexe;

@DisplayName("Dossiers patients (M2, EF-04 à EF-08)")
class PatientServiceTest {

    private CabinetDeTest cabinet;

    @BeforeEach
    void preparer() {
        cabinet = new CabinetDeTest();
        cabinet.en(cabinet.secretaire);
    }

    private static SaisiePatient saisie(String nom, String cin) {
        return new SaisiePatient(nom, "Salma", cin, LocalDate.of(1992, 7, 25), Sexe.FEMININ, "0663456789",
                "8 rue des Orangers", "Asthme", "Latex");
    }

    @Test
    @DisplayName("EF-04 / RG-01 : le numéro de dossier est attribué automatiquement, à la suite des existants")
    void numerotation() throws Exception {
        Patient premier = cabinet.patients.creer(saisie("Chraibi", "BJ345678"));
        Patient second = cabinet.patients.creer(saisie("Kettani", null));
        assertEquals("P-000003", premier.getNumeroDossier());
        assertEquals("P-000004", second.getNumeroDossier());
        assertEquals(2, cabinet.transactions.getNombreDeTransactions());
    }

    @Test
    @DisplayName("RG-01 : une modification ne change jamais le numéro de dossier")
    void numeroImmuable() throws Exception {
        Patient cree = cabinet.patients.creer(saisie("Chraibi", "BJ345678"));
        Patient modifie = cabinet.patients.modifier(cree.getId(), saisie("Chraibi-Alaoui", "BJ345678"));
        assertEquals(cree.getNumeroDossier(), modifie.getNumeroDossier());
        assertEquals("Chraibi-Alaoui", cabinet.base.patients().trouverParId(cree.getId()).orElseThrow().getNom());
    }

    @Test
    @DisplayName("la saisie est nettoyée : espaces retirés, CIN en majuscules, champs vides à null")
    void normalisation() throws Exception {
        Patient cree = cabinet.patients.creer(new SaisiePatient("  Chraibi ", " Salma", " bj 345678 ",
                LocalDate.of(1992, 7, 25), Sexe.FEMININ, "  ", "", null, null));
        assertEquals("Chraibi", cree.getNom());
        assertEquals("BJ345678", cree.getCin());
        assertNull(cree.getTelephone());
        assertNull(cree.getAdresse());
    }

    @Test
    @DisplayName("EF-06 : la secrétaire ne renseigne pas les données médicales et ne les efface pas en modifiant la fiche")
    void donneesMedicalesProtegees() throws Exception {
        Patient cree = cabinet.patients.creer(saisie("Chraibi", null));
        assertNull(cabinet.base.patients().trouverParId(cree.getId()).orElseThrow().getAllergies(),
                "les allergies saisies par la secrétaire sont ignorées");

        int idFatima = cabinet.fatima.getId();
        cabinet.patients.modifier(idFatima, new SaisiePatient("El Amrani", "Fatima Zahra", "BE123456",
                LocalDate.of(1985, 3, 14), Sexe.FEMININ, "0600000000", "Nouvelle adresse", null, null));
        Patient relu = cabinet.base.patients().trouverParId(idFatima).orElseThrow();
        assertEquals("Pénicilline", relu.getAllergies(), "les allergies existantes sont conservées");
        assertEquals("Diabète de type 2", relu.getAntecedents());
        assertEquals("Nouvelle adresse", relu.getAdresse());
    }

    @Test
    @DisplayName("EF-06 : le dentiste renseigne et voit les antécédents et allergies ; la secrétaire ne les voit pas")
    void visibiliteDesDonneesMedicales() throws Exception {
        cabinet.en(cabinet.alami);
        assertTrue(cabinet.patients.peutModifierDonneesMedicales());
        Patient cree = cabinet.patients.creer(saisie("Chraibi", null));
        assertEquals("Latex", cabinet.patients.trouver(cree.getId()).getAllergies());

        cabinet.en(cabinet.secretaire);
        assertFalse(cabinet.patients.peutModifierDonneesMedicales());
        assertNull(cabinet.patients.trouver(cree.getId()).getAllergies());
        assertTrue(cabinet.patients.lister(false).stream().allMatch(p -> p.getAllergies() == null));
    }

    @Test
    @DisplayName("droits : l'administrateur consulte la liste mais ne crée ni ne modifie de dossier")
    void administrateurEnLecture() throws Exception {
        cabinet.en(cabinet.admin);
        assertEquals(2, cabinet.patients.lister(false).size());
        assertThrows(DroitInsuffisantException.class, () -> cabinet.patients.creer(saisie("Chraibi", null)));
        assertThrows(DroitInsuffisantException.class, () -> cabinet.patients.definirArchive(cabinet.omar.getId(), true));
    }

    @ParameterizedTest(name = "CIN refusée : « {0} »")
    @ValueSource(strings = {"123456", "ABC12345", "B-12345", "BE12345678"})
    void cinMalFormee(String cin) {
        ValidationException erreur = assertThrows(ValidationException.class,
                () -> cabinet.patients.creer(saisie("Chraibi", cin)));
        assertEquals("cin", erreur.getChamp());
    }

    @Test
    @DisplayName("la CIN est unique : un second patient avec la même CIN est refusé")
    void cinUnique() {
        ValidationException erreur = assertThrows(ValidationException.class,
                () -> cabinet.patients.creer(saisie("Doublon", "be123456")));
        assertEquals("cin", erreur.getChamp());
    }

    @Test
    @DisplayName("contrôles : nom obligatoire, naissance ni future ni absente, sexe obligatoire, téléphone valide")
    void controles() {
        assertEquals("nom", assertThrows(ValidationException.class, () -> cabinet.patients.creer(
                new SaisiePatient(" ", "Salma", null, LocalDate.of(1990, 1, 1), Sexe.FEMININ, null, null, null, null)))
                .getChamp());
        assertEquals("dateNaissance", assertThrows(ValidationException.class, () -> cabinet.patients.creer(
                new SaisiePatient("A", "B", null, LocalDate.of(2030, 1, 1), Sexe.FEMININ, null, null, null, null)))
                .getChamp());
        assertEquals("dateNaissance", assertThrows(ValidationException.class, () -> cabinet.patients.creer(
                new SaisiePatient("A", "B", null, null, Sexe.FEMININ, null, null, null, null))).getChamp());
        assertEquals("sexe", assertThrows(ValidationException.class, () -> cabinet.patients.creer(
                new SaisiePatient("A", "B", null, LocalDate.of(1990, 1, 1), null, null, null, null, null))).getChamp());
        assertEquals("telephone", assertThrows(ValidationException.class, () -> cabinet.patients.creer(
                new SaisiePatient("A", "B", null, LocalDate.of(1990, 1, 1), Sexe.MASCULIN, "06-12", null, null, null)))
                .getChamp());
    }

    @Test
    @DisplayName("EF-08 / RG-07 : un patient avec un historique ne peut pas être supprimé, il est archivé")
    void archivagePlutotQueSuppression() throws Exception {
        cabinet.rdv(cabinet.fatima, cabinet.alami, CabinetDeTest.LUNDI.atTime(10, 0), 30);
        int id = cabinet.fatima.getId();
        assertTrue(cabinet.patients.aUnHistorique(id));
        ValidationException erreur = assertThrows(ValidationException.class, () -> cabinet.patients.supprimer(id));
        assertTrue(erreur.getMessage().contains("Archivez"));

        cabinet.patients.definirArchive(id, true);
        assertEquals(1, cabinet.patients.lister(false).size(), "un dossier archivé n'apparaît plus dans la liste");
        assertEquals(2, cabinet.patients.lister(true).size());

        // sans historique, une fiche créée par erreur peut être supprimée
        Patient erreurDeSaisie = cabinet.patients.creer(saisie("Erreur", null));
        cabinet.patients.supprimer(erreurDeSaisie.getId());
        assertTrue(cabinet.base.patients().trouverParId(erreurDeSaisie.getId()).isEmpty());
    }

    @Test
    @DisplayName("EF-07 : l'historique montre les consultations au dentiste seulement, les factures à la secrétaire")
    void historique() throws Exception {
        var rdv = cabinet.rdv(cabinet.fatima, cabinet.alami, CabinetDeTest.LUNDI.atTime(9, 0), 30);
        cabinet.horloge.regler(CabinetDeTest.LUNDI.atTime(9, 10));
        var consultation = cabinet.consultation(cabinet.alami, cabinet.fatima, rdv.getId(), CabinetDeTest.ligne("CONS", null));
        cabinet.facturation.facturer(consultation.getId(), null, null);

        HistoriquePatient vuParLaSecretaire = cabinet.patients.historique(cabinet.fatima.getId());
        assertEquals(1, vuParLaSecretaire.rendezVous().size());
        assertFalse(vuParLaSecretaire.accesMedical());
        assertTrue(vuParLaSecretaire.consultations().isEmpty());
        assertEquals(1, vuParLaSecretaire.factures().size());

        cabinet.en(cabinet.alami);
        HistoriquePatient vuParLeDentiste = cabinet.patients.historique(cabinet.fatima.getId());
        assertTrue(vuParLeDentiste.accesMedical());
        assertEquals(1, vuParLeDentiste.consultations().size());
        assertEquals("Pénicilline", vuParLeDentiste.patient().getAllergies());
    }

    @Test
    @DisplayName("EF-05 : recherche par nom, CIN, téléphone ou numéro de dossier, filtre et tri")
    void rechercheEtFiltres() throws Exception {
        List<Patient> tous = cabinet.patients.lister(true);
        assertEquals(1, PatientService.filtrer(tous, FiltresPatient.contient("amrani fatima"), FiltresPatient.PAR_NOM).size());
        assertEquals(1, PatientService.filtrer(tous, FiltresPatient.contient("bk234"), FiltresPatient.PAR_NOM).size());
        assertEquals(1, PatientService.filtrer(tous, FiltresPatient.contient("P-000002"), FiltresPatient.PAR_NOM).size());
        assertEquals(2, PatientService.filtrer(tous, FiltresPatient.contient("066 123"), FiltresPatient.PAR_NOM).size());
        List<Patient> hommes = PatientService.filtrer(tous, FiltresPatient.deSexe(Sexe.MASCULIN), FiltresPatient.PAR_NOM);
        assertEquals(List.of("Berrada"), hommes.stream().map(Patient::getNom).toList());
        assertEquals("Berrada", PatientService.filtrer(tous, FiltresPatient.tous(), FiltresPatient.PAR_NOM).get(0).getNom());
        assertEquals("El Amrani", PatientService.filtrer(tous, FiltresPatient.tous(), FiltresPatient.PAR_NUMERO).get(0).getNom());
    }

    @Test
    @DisplayName("EF-27 : l'export CSV des patients ne contient aucune donnée médicale")
    void exportCsv() throws Exception {
        String csv = new String(cabinet.patients.csv(cabinet.base.patients().trouverTous(true)), StandardCharsets.UTF_8);
        assertTrue(csv.startsWith("﻿N° dossier;Nom;Prénom"));
        assertTrue(csv.contains("P-000001;El Amrani;Fatima Zahra;BE123456;14/03/1985"));
        assertFalse(csv.contains("Pénicilline"));
    }
}
