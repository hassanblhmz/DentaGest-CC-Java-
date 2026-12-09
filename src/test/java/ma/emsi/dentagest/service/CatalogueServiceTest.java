package ma.emsi.dentagest.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import ma.emsi.dentagest.exception.DroitInsuffisantException;
import ma.emsi.dentagest.exception.ValidationException;
import ma.emsi.dentagest.model.Acte;

@DisplayName("Catalogue des actes (EF-16)")
class CatalogueServiceTest {

    private CabinetDeTest cabinet;

    @BeforeEach
    void preparer() {
        cabinet = new CabinetDeTest();
        cabinet.en(cabinet.admin);
    }

    @Test
    @DisplayName("l'administrateur ajoute, modifie et retire un acte ; le code est mis en majuscules")
    void gerer() throws Exception {
        Acte cree = cabinet.catalogue.creer(" pano ", "Radiographie panoramique", new BigDecimal("300"));
        assertEquals("PANO", cree.getCode());
        assertEquals(new BigDecimal("300.00"), cree.getTarif());
        assertEquals(5, cabinet.catalogue.lister(false).size());

        cabinet.catalogue.modifier("PANO", "Panoramique dentaire", new BigDecimal("350.50"));
        assertEquals(new BigDecimal("350.50"), cabinet.base.actes().trouverParId("PANO").orElseThrow().getTarif());

        cabinet.catalogue.definirActif("PANO", false);
        assertEquals(4, cabinet.catalogue.lister(false).size());
        assertEquals(5, cabinet.catalogue.lister(true).size(), "un acte retiré reste dans le catalogue complet");
        cabinet.en(cabinet.alami);
        assertTrue(cabinet.catalogue.actesProposes().stream().noneMatch(acte -> acte.getCode().equals("PANO")));
    }

    @Test
    @DisplayName("le catalogue est trié par libellé")
    void tri() throws Exception {
        assertEquals("Consultation", cabinet.catalogue.lister(true).get(0).getLibelle());
    }

    @Test
    @DisplayName("un code déjà utilisé est refusé")
    void codeUnique() {
        assertEquals("code", assertThrows(ValidationException.class,
                () -> cabinet.catalogue.creer("det", "Doublon", BigDecimal.TEN)).getChamp());
    }

    @ParameterizedTest(name = "tarif refusé : {0}")
    @ValueSource(strings = {"-1", "10.555", "100000000"})
    void tarifInvalide(String tarif) {
        assertEquals("tarif", assertThrows(ValidationException.class,
                () -> cabinet.catalogue.creer("TEST", "Test", new BigDecimal(tarif))).getChamp());
    }

    @Test
    @DisplayName("droits : le dentiste consulte le catalogue sans le modifier, la secrétaire n'y a pas accès")
    void droits() throws Exception {
        cabinet.en(cabinet.alami);
        assertFalse(cabinet.catalogue.lister(true).isEmpty());
        assertThrows(DroitInsuffisantException.class, () -> cabinet.catalogue.creer("TEST", "Test", BigDecimal.TEN));
        cabinet.en(cabinet.secretaire);
        assertThrows(DroitInsuffisantException.class, () -> cabinet.catalogue.lister(true));
    }
}
