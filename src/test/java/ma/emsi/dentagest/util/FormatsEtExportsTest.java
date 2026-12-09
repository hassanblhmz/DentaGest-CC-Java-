package ma.emsi.dentagest.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import ma.emsi.dentagest.exception.ValidationException;

@DisplayName("Formats de saisie et d'affichage, export CSV")
class FormatsEtExportsTest {

    @Test
    @DisplayName("montants au format français, sans espace insécable")
    void montants() {
        assertEquals("1 200,00 DH", Formats.montant(new BigDecimal("1200")));
        assertEquals("0,00 DH", Formats.montant(null));
        assertEquals("2500,50", Formats.montantCsv(new BigDecimal("2500.5")));
    }

    @ParameterizedTest(name = "« {0} » se lit {1}")
    @CsvSource(delimiter = '|', value = {"250|250.00", "1 200,50|1200.50", "99.9|99.90", "300 DH|300.00"})
    void lireMontant(String saisie, String attendu) throws ValidationException {
        assertEquals(new BigDecimal(attendu), Formats.lireMontant("montant", "Le montant", saisie));
    }

    @ParameterizedTest(name = "montant refusé : « {0} »")
    @ValueSource(strings = {"", "abc", "12,345", "1.2.3"})
    void montantRefuse(String saisie) {
        assertThrows(ValidationException.class, () -> Formats.lireMontant("montant", "Le montant", saisie));
    }

    @Test
    @DisplayName("dates jj/mm/aaaa et heures hh:mm")
    void datesEtHeures() throws ValidationException {
        assertEquals(LocalDate.of(1990, 3, 25), Formats.lireDate("d", "La date", " 25/03/1990 ", true));
        assertNull(Formats.lireDate("d", "La date", "", false));
        assertThrows(ValidationException.class, () -> Formats.lireDate("d", "La date", "31/02/2026", true));
        assertThrows(ValidationException.class, () -> Formats.lireDate("d", "La date", "", true));
        assertEquals(LocalTime.of(9, 30), Formats.lireHeure("h", "9:30"));
        assertEquals(LocalTime.of(14, 5), Formats.lireHeure("h", "14h05"));
        assertEquals(LocalTime.of(9, 30), Formats.lireHeure("h", "9h30"));
        assertThrows(ValidationException.class, () -> Formats.lireHeure("h", "25:00"));
        assertEquals("Mercredi 9 décembre 2026", Formats.dateLongue(LocalDate.of(2026, 12, 9)));
    }

    @Test
    @DisplayName("EF-27 : CSV avec BOM, point-virgule, et échappement des valeurs qui contiennent un séparateur")
    void csv() {
        record Ligne(String nom, String note) {
        }
        byte[] csv = ExportCsv.exporter(List.of(new Ligne("Tazi", "rue 1; app. 2"), new Ligne("Fassi", "dit \"Nawal\"")),
                List.of(ExportCsv.colonne("Nom", Ligne::nom), ExportCsv.colonne("Note", Ligne::note)));
        String texte = new String(csv, StandardCharsets.UTF_8);
        assertTrue(texte.startsWith("﻿Nom;Note\r\n"));
        assertTrue(texte.contains("Tazi;\"rue 1; app. 2\"\r\n"));
        assertTrue(texte.contains("Fassi;\"dit \"\"Nawal\"\"\"\r\n"));
    }
}
