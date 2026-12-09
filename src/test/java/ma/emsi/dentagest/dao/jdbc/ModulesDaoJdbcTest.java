package ma.emsi.dentagest.dao.jdbc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import ma.emsi.dentagest.dao.GestionnaireTransactions;
import ma.emsi.dentagest.dao.SequenceDao;
import ma.emsi.dentagest.exception.ContrainteUniciteException;
import ma.emsi.dentagest.exception.MetierException;
import ma.emsi.dentagest.model.Acte;
import ma.emsi.dentagest.model.ActeRealise;
import ma.emsi.dentagest.model.Certificat;
import ma.emsi.dentagest.model.Consultation;
import ma.emsi.dentagest.model.DocumentMedical;
import ma.emsi.dentagest.model.EtatCaisse;
import ma.emsi.dentagest.model.Facture;
import ma.emsi.dentagest.model.ModePaiement;
import ma.emsi.dentagest.model.Ordonnance;
import ma.emsi.dentagest.model.Paiement;
import ma.emsi.dentagest.model.Patient;
import ma.emsi.dentagest.model.RendezVous;
import ma.emsi.dentagest.model.Sexe;
import ma.emsi.dentagest.model.StatutFacture;
import ma.emsi.dentagest.model.StatutRendezVous;

/**
 * Tests d'intégration des DAO JDBC des modules M2 à M6, sur une base MySQL
 * fraîchement chargée avec {@code sql/schema.sql} puis {@code sql/data.sql}.
 *
 * <pre>
 * mvn test -Ddentagest.test.bd=true
 * </pre>
 *
 * <p>Chaque test s'exécute dans une transaction annulée à la fin : la base
 * retrouve exactement son état de départ, compteurs de numérotation
 * compris.</p>
 */
@EnabledIfSystemProperty(named = "dentagest.test.bd", matches = "true")
@DisplayName("DAO JDBC des patients, rendez-vous, consultations, factures et documents (base MySQL réelle)")
class ModulesDaoJdbcTest {

    private final GestionnaireTransactions transactions = new GestionnaireTransactionsJdbc();
    private final PatientDaoJdbc patients = new PatientDaoJdbc();
    private final RendezVousDaoJdbc rendezVous = new RendezVousDaoJdbc();
    private final ActeDaoJdbc actes = new ActeDaoJdbc();
    private final ConsultationDaoJdbc consultations = new ConsultationDaoJdbc();
    private final FactureDaoJdbc factures = new FactureDaoJdbc();
    private final PaiementDaoJdbc paiements = new PaiementDaoJdbc();
    private final OrdonnanceDaoJdbc ordonnances = new OrdonnanceDaoJdbc(consultations);
    private final CertificatDaoJdbc certificats = new CertificatDaoJdbc(consultations);
    private final SequenceDaoJdbc sequences = new SequenceDaoJdbc();

    private static final LocalDate AUJOURDHUI = LocalDate.now();

    /** Exception levée à la fin du test pour annuler la transaction. */
    private static final class Annulation extends MetierException {
        private static final long serialVersionUID = 1L;

        Annulation() {
            super("annulation du test");
        }
    }

    /** Exécute le test dans une transaction, puis l'annule. */
    private void puisAnnuler(GestionnaireTransactions.Action test) {
        assertThrows(Annulation.class, () -> transactions.enTransactionSansResultat(() -> {
            test.executer();
            throw new Annulation();
        }));
    }

    private static Patient nouveauPatient(String nom, String cin) {
        Patient patient = new Patient();
        patient.setNumeroDossier("T-" + nom);
        patient.setNom(nom);
        patient.setPrenom("Test");
        patient.setCin(cin);
        patient.setDateNaissance(LocalDate.of(1990, 3, 25));
        patient.setSexe(Sexe.FEMININ);
        patient.setTelephone("0600000000");
        return patient;
    }

    // ------------------------------------------------------------------

    @Test
    @DisplayName("patients : lecture du jeu de test, création, modification, archivage, unicité de la CIN")
    void patients() {
        puisAnnuler(() -> {
            assertEquals(10, patients.trouverTous(true).size());
            assertEquals(9, patients.trouverTous(false).size(), "le patient n° 10 est archivé");
            Patient fatima = patients.trouverParNumeroDossier("P-000001").orElseThrow();
            assertEquals("Pénicilline", fatima.getAllergies());
            assertEquals(LocalDate.of(1985, 3, 14), fatima.getDateNaissance());
            assertTrue(patients.aUnHistorique(fatima.getId()));

            Patient cree = nouveauPatient("Zeroual", "ZZ99999");
            patients.creer(cree);
            assertNotNull(cree.getId());
            assertFalse(patients.aUnHistorique(cree.getId()));
            assertEquals(cree, patients.trouverParCin("ZZ99999").orElseThrow());

            cree.setAdresse("1 rue des Tests");
            cree.setAllergies("Latex");
            patients.modifier(cree);
            patients.definirArchive(cree.getId(), true);
            Patient relu = patients.trouverParId(cree.getId()).orElseThrow();
            assertEquals("1 rue des Tests", relu.getAdresse());
            assertEquals("Latex", relu.getAllergies());
            assertTrue(relu.isArchive());

            assertThrows(ContrainteUniciteException.class, () -> patients.creer(nouveauPatient("Doublon", "ZZ99999")));
        });
    }

    @Test
    @DisplayName("compteurs : numérotation verrouillée, création d'un compteur absent")
    void sequences() {
        puisAnnuler(() -> {
            assertEquals(11, sequences.prochaineValeur(SequenceDao.PATIENT));
            assertEquals(12, sequences.prochaineValeur(SequenceDao.PATIENT));
            assertEquals(1, sequences.prochaineValeur("FACTURE_1999"));
            assertEquals(2, sequences.prochaineValeur("FACTURE_1999"));
        });
    }

    @Test
    @DisplayName("rendez-vous : agenda du jour, création, modification, lien avec la consultation")
    void rendezVous() {
        puisAnnuler(() -> {
            List<RendezVous> duJour = rendezVous.trouverEntre(AUJOURDHUI.atStartOfDay(),
                    AUJOURDHUI.plusDays(1).atStartOfDay());
            assertEquals(6, duJour.size());
            List<RendezVous> alami = rendezVous.trouverParDentisteEntre(2, AUJOURDHUI.atStartOfDay(),
                    AUJOURDHUI.plusDays(1).atStartOfDay());
            assertEquals(3, alami.size());
            assertEquals("Chraibi", alami.get(0).getPatient().getNom());
            assertEquals("Alami", alami.get(0).getDentiste().getNom());

            RendezVous nouveau = new RendezVous();
            nouveau.setPatient(patients.trouverParId(1).orElseThrow());
            nouveau.setDentiste(alami.get(0).getDentiste());
            nouveau.setDateHeure(AUJOURDHUI.plusDays(10).atTime(15, 0));
            nouveau.setMotif("Contrôle");
            rendezVous.verrouillerAgenda(2);
            rendezVous.creer(nouveau);
            nouveau.setStatut(StatutRendezVous.ANNULE);
            nouveau.setDureeMinutes(45);
            rendezVous.modifier(nouveau);
            RendezVous relu = rendezVous.trouverParId(nouveau.getId()).orElseThrow();
            assertEquals(StatutRendezVous.ANNULE, relu.getStatut());
            assertEquals(45, relu.getDureeMinutes());

            assertTrue(rendezVous.aUneConsultation(1));
            assertFalse(rendezVous.aUneConsultation(nouveau.getId()));
            assertEquals(4, rendezVous.trouverParPatient(1).size(), "3 rendez-vous du jeu de test + le nouveau");
        });
    }

    @Test
    @DisplayName("consultations : actes lus en une requête, prix figés, remplacement des actes, consultations à facturer")
    void consultations() {
        puisAnnuler(() -> {
            Consultation premiere = consultations.trouverParId(1).orElseThrow();
            assertEquals(3, premiere.getActes().size());
            assertEquals(new BigDecimal("1200.00"), premiere.getMontantTotal());
            assertEquals(1, premiere.getRendezVous().getId());
            assertNull(consultations.trouverParId(7).orElseThrow().getRendezVous(), "urgence sans rendez-vous");

            Consultation couronne = consultations.trouverParId(6).orElseThrow();
            assertEquals(new BigDecimal("2300.00"), couronne.getActes().get(0).getPrixApplique(),
                    "RG-04 : le prix appliqué reste celui du jour de l'acte");
            assertEquals(new BigDecimal("2500.00"), couronne.getActes().get(0).getActe().getTarif());

            assertTrue(consultations.trouverSansFacture().isEmpty(), "toutes les consultations du jeu sont facturées");

            Acte detartrage = actes.trouverParId("DET").orElseThrow();
            Consultation nouvelle = new Consultation();
            nouvelle.setPatient(patients.trouverParId(9).orElseThrow());
            nouvelle.setDentiste(premiere.getDentiste());
            nouvelle.setDate(LocalDateTime.now().withNano(0));
            nouvelle.setObservations("Test");
            nouvelle.ajouterActe(new ActeRealise(detartrage, null));
            nouvelle.ajouterActe(new ActeRealise(actes.trouverParId("OBT").orElseThrow(), 36));
            consultations.creer(nouvelle);
            assertNotNull(nouvelle.getActes().get(1).getId());

            Consultation relue = consultations.trouverParId(nouvelle.getId()).orElseThrow();
            assertEquals(new BigDecimal("900.00"), relue.getMontantTotal());
            assertEquals(36, relue.getActes().get(1).getDent());
            assertEquals(1, consultations.trouverSansFacture().size());
            assertFalse(consultations.aUneFacture(nouvelle.getId()));

            relue.retirerActe(relue.getActes().get(0));
            relue.setObservations("Modifiée");
            consultations.modifier(relue);
            Consultation modifiee = consultations.trouverParId(nouvelle.getId()).orElseThrow();
            assertEquals(1, modifiee.getActes().size());
            assertEquals("Modifiée", modifiee.getObservations());

            assertEquals(8, consultations.trouverEntre(AUJOURDHUI.minusDays(60).atStartOfDay(),
                    AUJOURDHUI.atStartOfDay()).size());
        });
    }

    @Test
    @DisplayName("factures et paiements : statuts, non soldées, caisse du jour, création")
    void facturesEtPaiements() {
        puisAnnuler(() -> {
            List<Facture> nonSoldees = factures.trouverNonSoldees();
            assertEquals(List.of(3, 5, 6), nonSoldees.stream().map(Facture::getId).toList());
            Facture troisieme = factures.trouverParId(3).orElseThrow();
            assertEquals(2, troisieme.getPaiements().size());
            assertEquals(new BigDecimal("200.00"), troisieme.getResteAPayer());
            assertEquals(StatutFacture.PARTIELLE, troisieme.getStatut());
            assertNull(troisieme.getConsultation().getPatient().getAllergies(),
                    "la facturation ne lit pas les données médicales");

            EtatCaisse caisse = EtatCaisse.calculer(AUJOURDHUI,
                    paiements.trouverEntre(AUJOURDHUI.atStartOfDay(), AUJOURDHUI.plusDays(1).atStartOfDay()));
            assertEquals(new BigDecimal("200.00"), caisse.total());
            assertEquals(new BigDecimal("200.00"), caisse.parMode().get(ModePaiement.CARTE));
            assertEquals(BigDecimal.ZERO, caisse.parMode().get(ModePaiement.ESPECES));
            assertEquals("Chraibi", caisse.paiements().get(0).getFacture().getConsultation().getPatient().getNom());

            // nouvelle consultation, facturée puis réglée en deux fois
            Consultation consultation = new Consultation();
            consultation.setPatient(patients.trouverParId(9).orElseThrow());
            consultation.setDentiste(consultations.trouverParId(1).orElseThrow().getDentiste());
            consultation.setDate(LocalDateTime.now().withNano(0));
            consultation.ajouterActe(new ActeRealise(actes.trouverParId("CONS").orElseThrow(), null));
            consultations.creer(consultation);

            Facture facture = new Facture();
            facture.setNumero("FAC-TEST-0001");
            facture.setConsultation(consultation);
            facture.setDate(AUJOURDHUI);
            facture.setMontantTotal(consultation.getMontantTotal());
            factures.creer(facture);
            assertTrue(consultations.aUneFacture(consultation.getId()));
            assertEquals(facture, factures.trouverParConsultation(consultation.getId()).orElseThrow());

            factures.verrouiller(facture.getId());
            Paiement acompte = new Paiement(LocalDateTime.now().withNano(0), new BigDecimal("50.00"), ModePaiement.ESPECES);
            facture.ajouterPaiement(acompte);
            paiements.creer(acompte);
            factures.modifierStatut(facture.getId(), facture.getStatut());

            Facture relue = factures.trouverParId(facture.getId()).orElseThrow();
            assertEquals(StatutFacture.PARTIELLE, relue.getStatut());
            assertEquals(new BigDecimal("150.00"), relue.getResteAPayer());
            assertEquals(1, paiements.trouverParFacture(facture.getId()).size());
            assertEquals(4, factures.trouverNonSoldees().size());
            assertEquals(1, factures.trouverParPatient(9).size(), "aucune facture auparavant pour ce patient");

            Facture doublon = new Facture();
            doublon.setNumero("FAC-TEST-0002");
            doublon.setConsultation(consultation);
            doublon.setDate(AUJOURDHUI);
            assertThrows(ContrainteUniciteException.class, () -> factures.creer(doublon),
                    "une seule facture par consultation");
        });
    }

    @Test
    @DisplayName("documents : ordonnances et certificats lus avec leur consultation complète")
    void documents() {
        puisAnnuler(() -> {
            List<Ordonnance> karim = ordonnances.trouverParPatient(6);
            assertEquals(1, karim.size());
            assertEquals("Bennis", karim.get(0).getConsultation().getPatient().getNom());
            assertEquals(2, karim.get(0).getConsultation().getActes().size());
            assertEquals(2, ordonnances.trouverRecentes(10).size());

            Certificat certificat = certificats.trouverParPatient(6).get(0);
            assertEquals(2, certificat.getDureeReposJours());
            assertEquals("Chirurgie buccale", certificat.getConsultation().getDentiste().getSpecialite());

            Certificat nouveau = new Certificat();
            nouveau.setConsultation(consultations.trouverParId(7).orElseThrow());
            nouveau.setDate(AUJOURDHUI);
            nouveau.setContenu("Soins dentaires");
            nouveau.setDureeReposJours(1);
            certificats.creer(nouveau);
            nouveau.setDureeReposJours(3);
            certificats.modifier(nouveau);
            DocumentMedical relu = certificats.trouverParId(nouveau.getId()).orElseThrow();
            assertEquals(3, ((Certificat) relu).getDureeReposJours());
            assertEquals("Sqalli", relu.getConsultation().getPatient().getNom());
        });
    }
}
