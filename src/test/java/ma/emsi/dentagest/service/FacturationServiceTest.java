package ma.emsi.dentagest.service;

import static ma.emsi.dentagest.service.CabinetDeTest.LUNDI;
import static ma.emsi.dentagest.service.CabinetDeTest.ligne;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import ma.emsi.dentagest.exception.DroitInsuffisantException;
import ma.emsi.dentagest.exception.PaiementInvalideException;
import ma.emsi.dentagest.exception.ValidationException;
import ma.emsi.dentagest.model.Consultation;
import ma.emsi.dentagest.model.EtatCaisse;
import ma.emsi.dentagest.model.Facture;
import ma.emsi.dentagest.model.ModePaiement;
import ma.emsi.dentagest.model.StatutFacture;

@DisplayName("Facturation et caisse (M5, EF-17 à EF-20)")
class FacturationServiceTest {

    private CabinetDeTest cabinet;
    private Consultation consultation;

    @BeforeEach
    void preparer() throws Exception {
        cabinet = new CabinetDeTest();
        cabinet.horloge.regler(LUNDI.atTime(9, 30));
        consultation = cabinet.consultation(cabinet.alami, cabinet.fatima, null, ligne("CONS", null), ligne("OBT", 26));
        cabinet.en(cabinet.secretaire);
    }

    @Test
    @DisplayName("EF-17 / RG-05 : la facture reprend la somme des actes et reçoit le numéro suivant de l'année")
    void facturer() throws Exception {
        Facture facture = cabinet.facturation.facturer(consultation.getId(), null, null);
        assertEquals("FAC-2026-0001", facture.getNumero());
        assertEquals(new BigDecimal("700.00"), facture.getMontantTotal());
        assertEquals(StatutFacture.IMPAYEE, facture.getStatut());
        assertEquals(LUNDI, facture.getDate());

        Consultation autre = cabinet.consultation(cabinet.bennani, cabinet.omar, null, ligne("DET", null));
        assertEquals("FAC-2026-0002", cabinet.facturation.facturer(autre.getId(), null, null).getNumero());
        assertTrue(cabinet.facturation.aFacturer().isEmpty());
    }

    @Test
    @DisplayName("une consultation n'est facturée qu'une fois, et seulement si elle a des actes")
    void uneSeuleFacture() throws Exception {
        cabinet.facturation.facturer(consultation.getId(), null, null);
        assertThrows(ValidationException.class, () -> cabinet.facturation.facturer(consultation.getId(), null, null));
        Consultation sansActe = cabinet.consultation(cabinet.alami, cabinet.omar, null);
        assertThrows(ValidationException.class, () -> cabinet.facturation.facturer(sansActe.getId(), null, null));
    }

    @Test
    @DisplayName("fiabilité : la facture et son premier paiement sont enregistrés dans la même transaction")
    void factureEtPaiementEnUneTransaction() throws Exception {
        int avant = cabinet.transactions.getNombreDeTransactions();
        Facture facture = cabinet.facturation.facturer(consultation.getId(), new BigDecimal("300.00"), ModePaiement.ESPECES);
        assertEquals(avant + 1, cabinet.transactions.getNombreDeTransactions());
        assertEquals(StatutFacture.PARTIELLE, facture.getStatut());
        Facture relue = cabinet.base.factures().trouverParId(facture.getId()).orElseThrow();
        assertEquals(StatutFacture.PARTIELLE, relue.getStatut(), "le statut est enregistré");
        assertEquals(new BigDecimal("400.00"), relue.getResteAPayer());
    }

    @Test
    @DisplayName("EF-18 / RG-06 : paiements successifs jusqu'au solde, reste à payer à jour")
    void paiementsSuccessifs() throws Exception {
        Facture facture = cabinet.facturation.facturer(consultation.getId(), null, null);
        Facture apresPremier = cabinet.facturation.enregistrerPaiement(facture.getId(), new BigDecimal("200"), ModePaiement.CARTE);
        assertEquals(new BigDecimal("500.00"), apresPremier.getResteAPayer());
        assertEquals(StatutFacture.PARTIELLE, apresPremier.getStatut());

        Facture solde = cabinet.facturation.enregistrerPaiement(facture.getId(), new BigDecimal("500.00"), ModePaiement.CHEQUE);
        assertEquals(StatutFacture.SOLDEE, solde.getStatut());
        assertEquals(0, solde.getResteAPayer().signum());
        assertEquals(StatutFacture.SOLDEE, cabinet.base.factures().trouverParId(facture.getId()).orElseThrow().getStatut());
        assertThrows(PaiementInvalideException.class, () -> cabinet.facturation.enregistrerPaiement(facture.getId(),
                new BigDecimal("1"), ModePaiement.ESPECES), "facture déjà soldée");
    }

    @ParameterizedTest(name = "RG-06 : un paiement de {0} DH est refusé")
    @ValueSource(strings = {"0", "-50", "700.01", "1000"})
    void paiementRefuse(String montant) throws Exception {
        Facture facture = cabinet.facturation.facturer(consultation.getId(), null, null);
        assertThrows(PaiementInvalideException.class, () -> cabinet.facturation.enregistrerPaiement(facture.getId(),
                new BigDecimal(montant), ModePaiement.ESPECES));
        assertTrue(cabinet.base.paiements().trouverParFacture(facture.getId()).isEmpty());
    }

    @Test
    @DisplayName("droits : l'administrateur et le dentiste consultent les factures sans pouvoir encaisser")
    void droits() throws Exception {
        Facture facture = cabinet.facturation.facturer(consultation.getId(), null, null);
        for (var utilisateur : List.of(cabinet.admin, cabinet.alami)) {
            cabinet.en(utilisateur);
            assertEquals(1, cabinet.facturation.listerNonSoldees().size());
            assertThrows(DroitInsuffisantException.class, () -> cabinet.facturation.enregistrerPaiement(facture.getId(),
                    BigDecimal.TEN, ModePaiement.ESPECES));
            assertThrows(DroitInsuffisantException.class, () -> cabinet.facturation.facturer(consultation.getId(), null, null));
        }
    }

    @Test
    @DisplayName("EF-19 : liste des factures impayées ou partiellement payées et total restant dû")
    void nonSoldees() throws Exception {
        Facture premiere = cabinet.facturation.facturer(consultation.getId(), null, null);
        Consultation autre = cabinet.consultation(cabinet.bennani, cabinet.omar, null, ligne("DET", null));
        Facture seconde = cabinet.facturation.facturer(autre.getId(), new BigDecimal("100"), ModePaiement.CARTE);
        Consultation soldee = cabinet.consultation(cabinet.bennani, cabinet.omar, null, ligne("RX", 11));
        cabinet.facturation.facturer(soldee.getId(), new BigDecimal("100"), ModePaiement.ESPECES);

        List<Facture> nonSoldees = cabinet.facturation.listerNonSoldees();
        assertEquals(List.of(premiere.getId(), seconde.getId()), nonSoldees.stream().map(Facture::getId).toList());
        assertEquals(new BigDecimal("1000.00"), FacturationService.totalRestantDu(nonSoldees));
    }

    @Test
    @DisplayName("EF-20 : état de caisse de la journée, total par mode de paiement")
    void etatDeCaisse() throws Exception {
        Facture facture = cabinet.facturation.facturer(consultation.getId(), new BigDecimal("200"), ModePaiement.ESPECES);
        cabinet.horloge.regler(LUNDI.atTime(17, 0));
        cabinet.facturation.enregistrerPaiement(facture.getId(), new BigDecimal("300"), ModePaiement.CARTE);
        cabinet.facturation.enregistrerPaiement(facture.getId(), new BigDecimal("150"), ModePaiement.ESPECES);
        cabinet.horloge.regler(LUNDI.plusDays(1).atTime(10, 0));
        cabinet.facturation.enregistrerPaiement(facture.getId(), new BigDecimal("50"), ModePaiement.CHEQUE);

        EtatCaisse lundi = cabinet.facturation.etatDeCaisse(LUNDI);
        assertEquals(3, lundi.nombre());
        assertEquals(new BigDecimal("350"), lundi.parMode().get(ModePaiement.ESPECES));
        assertEquals(new BigDecimal("300"), lundi.parMode().get(ModePaiement.CARTE));
        assertEquals(BigDecimal.ZERO, lundi.parMode().get(ModePaiement.CHEQUE));
        assertEquals(new BigDecimal("650"), lundi.total());
        assertEquals(new BigDecimal("50"), cabinet.facturation.etatDeCaisse(LUNDI.plusDays(1)).total());
    }

    @Test
    @DisplayName("confidentialité : la secrétaire voit les consultations à facturer sans les observations médicales")
    void aFacturerSansObservations() throws Exception {
        List<Consultation> aFacturer = cabinet.facturation.aFacturer();
        assertEquals(1, aFacturer.size());
        assertNull(aFacturer.get(0).getObservations());
        assertNull(aFacturer.get(0).getPatient().getAllergies());
        assertEquals(new BigDecimal("700.00"), aFacturer.get(0).getMontantTotal());
    }

    @Test
    @DisplayName("EF-23 / EF-27 : facture en PDF et liste des factures en CSV")
    void documents() throws Exception {
        Facture facture = cabinet.facturation.facturer(consultation.getId(), new BigDecimal("200"), ModePaiement.CARTE);
        byte[] pdf = cabinet.facturation.pdfFacture(facture.getId());
        assertEquals("%PDF", new String(pdf, 0, 4, StandardCharsets.US_ASCII));
        assertEquals("%PDF", new String(cabinet.facturation.pdfEtatDeCaisse(LUNDI), 0, 4, StandardCharsets.US_ASCII));

        String csv = new String(cabinet.facturation.csv(cabinet.facturation.lister(LUNDI, LUNDI)), StandardCharsets.UTF_8);
        assertTrue(csv.contains("FAC-2026-0001;16/11/2026;P-000001;Fatima Zahra El Amrani;Dr Youssef Alami;700,00;200,00;500,00;"
                + "Partiellement payée"), csv);
    }

    @Test
    @DisplayName("numérotation des factures : FAC-année-rang sur quatre chiffres")
    void numero() {
        assertEquals("FAC-2027-0042", FacturationService.numeroFacture(2027, 42));
        assertEquals("P-000123", PatientService.numeroDossier(123));
    }
}
