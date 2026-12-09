package ma.emsi.dentagest.service;

import static ma.emsi.dentagest.service.CabinetDeTest.LUNDI;
import static ma.emsi.dentagest.service.CabinetDeTest.ligne;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import ma.emsi.dentagest.exception.DroitInsuffisantException;
import ma.emsi.dentagest.exception.ValidationException;
import ma.emsi.dentagest.model.Consultation;
import ma.emsi.dentagest.model.ModePaiement;
import ma.emsi.dentagest.service.TableauDeBord.ActeFrequent;
import ma.emsi.dentagest.service.TableauDeBord.ActiviteDentiste;

@DisplayName("Tableau de bord (M7, EF-24 et EF-25)")
class TableauDeBordTest {

    private CabinetDeTest cabinet;

    /**
     * Activité de test : lundi, Dr Alami (consultation + obturation, 700 DH,
     * réglée 300) ; mardi, Dr Bennani (deux consultations : détartrage 400 DH
     * soldé, consultation + radio 300 DH impayée). Total facturé : 1 400 DH.
     */
    @BeforeEach
    void preparer() throws Exception {
        cabinet = new CabinetDeTest();
        cabinet.horloge.regler(LUNDI.atTime(10, 0));
        Consultation alami = cabinet.consultation(cabinet.alami, cabinet.fatima, null, ligne("CONS", null), ligne("OBT", 26));
        cabinet.en(cabinet.secretaire);
        cabinet.facturation.facturer(alami.getId(), new BigDecimal("300"), ModePaiement.CARTE);

        cabinet.horloge.regler(LUNDI.plusDays(1).atTime(11, 0));
        Consultation detartrage = cabinet.consultation(cabinet.bennani, cabinet.omar, null, ligne("DET", null));
        Consultation controle = cabinet.consultation(cabinet.bennani, cabinet.fatima, null, ligne("CONS", null), ligne("RX", 46));
        cabinet.facturation.facturer(detartrage.getId(), new BigDecimal("400"), ModePaiement.ESPECES);
        cabinet.facturation.facturer(controle.getId(), null, null);
        cabinet.en(cabinet.admin);
    }

    @Test
    @DisplayName("EF-24 : chiffre d'affaires par jour (jours vides à zéro) et par mois, consultations, impayés")
    void indicateursDuCabinet() throws Exception {
        TableauDeBord tableau = cabinet.tableauDeBord.indicateurs(LUNDI.minusDays(15), LUNDI.plusDays(20));
        assertNull(tableau.dentiste());
        assertEquals(new BigDecimal("1400.00"), tableau.chiffreAffaires());
        assertEquals(3, tableau.nombreConsultations());
        assertEquals(3, tableau.nombreFactures());
        assertEquals(new BigDecimal("700.00"), tableau.montantImpayes(), "400 restants + 300 impayés");
        assertEquals(2, tableau.nombreImpayes());
        assertEquals(new BigDecimal("466.67"), tableau.panierMoyen());

        assertEquals(36, tableau.caParJour().size(), "un point par jour de la période");
        assertEquals(new BigDecimal("700.00"), tableau.caDu(LUNDI));
        assertEquals(new BigDecimal("700.00"), tableau.caDu(LUNDI.plusDays(1)));
        assertEquals(BigDecimal.ZERO, tableau.caDu(LUNDI.plusDays(2)));
        assertEquals(List.of(YearMonth.of(2026, 11), YearMonth.of(2026, 12)), List.copyOf(tableau.caParMois().keySet()));
        assertEquals(new BigDecimal("1400.00"), tableau.caParMois().get(YearMonth.of(2026, 11)));
    }

    @Test
    @DisplayName("EF-25 : actes les plus réalisés et activité de chaque dentiste")
    void actesEtDentistes() throws Exception {
        TableauDeBord tableau = cabinet.tableauDeBord.indicateurs(LUNDI, LUNDI.plusDays(6));
        ActeFrequent premier = tableau.actesLesPlusRealises().get(0);
        assertEquals("CONS", premier.code());
        assertEquals(2, premier.nombre());
        assertEquals(new BigDecimal("400.00"), premier.montant());
        assertEquals(4, tableau.actesLesPlusRealises().size());

        List<ActiviteDentiste> activite = tableau.activiteParDentiste();
        assertEquals(List.of("Alami", "Bennani"), activite.stream().map(a -> a.dentiste().getNom()).toList(),
                "classés par chiffre d'affaires décroissant, puis par nom à chiffre égal");
        ActiviteDentiste bennani = activite.get(1);
        assertEquals(2, bennani.consultations());
        assertEquals(3, bennani.actes());
        assertEquals(new BigDecimal("700.00"), bennani.chiffreAffaires());
        assertEquals(1, activite.get(0).consultations());
    }

    @Test
    @DisplayName("le dentiste ne voit que son activité ; la secrétaire n'a pas accès au tableau de bord")
    void droits() throws Exception {
        cabinet.en(cabinet.alami);
        TableauDeBord tableau = cabinet.tableauDeBord.indicateurs(LUNDI, LUNDI.plusDays(6));
        assertEquals(cabinet.alami, tableau.dentiste());
        assertEquals(new BigDecimal("700.00"), tableau.chiffreAffaires());
        assertEquals(1, tableau.nombreConsultations());
        assertEquals(new BigDecimal("400.00"), tableau.montantImpayes());
        assertEquals(1, tableau.activiteParDentiste().size());

        cabinet.en(cabinet.secretaire);
        assertThrows(DroitInsuffisantException.class, () -> cabinet.tableauDeBord.indicateurs(LUNDI, LUNDI));
    }

    @Test
    @DisplayName("une période inversée ou de plus de deux ans est refusée")
    void periode() {
        assertThrows(ValidationException.class, () -> cabinet.tableauDeBord.indicateurs(LUNDI, LUNDI.minusDays(1)));
        assertThrows(ValidationException.class, () -> cabinet.tableauDeBord.indicateurs(LUNDI.minusYears(3), LUNDI));
    }
}
