package ma.emsi.dentagest.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import ma.emsi.dentagest.exception.ValidationException;
import ma.emsi.dentagest.service.PolitiqueMotDePasse;

@DisplayName("Utilitaires : mots de passe et textes")
class UtilitairesTest {

    private static final int COUT_DE_TEST = 4;

    @Test
    @DisplayName("RG-08 : l'empreinte ne contient pas le mot de passe et se vérifie")
    void hachage() {
        String empreinte = MotDePasseUtil.hacher("secret123", COUT_DE_TEST);

        assertNotEquals("secret123", empreinte);
        assertFalse(empreinte.contains("secret123"));
        assertEquals(60, empreinte.length(), "une empreinte BCrypt tient dans la colonne CHAR(60)");
        assertTrue(MotDePasseUtil.verifier("secret123", empreinte));
        assertFalse(MotDePasseUtil.verifier("Secret123", empreinte));
        assertFalse(MotDePasseUtil.verifier("", empreinte));
    }

    @Test
    @DisplayName("deux hachages du même mot de passe diffèrent (sel aléatoire)")
    void selAleatoire() {
        String premiere = MotDePasseUtil.hacher("secret123", COUT_DE_TEST);
        String seconde = MotDePasseUtil.hacher("secret123", COUT_DE_TEST);

        assertNotEquals(premiere, seconde);
        assertTrue(MotDePasseUtil.verifier("secret123", premiere));
        assertTrue(MotDePasseUtil.verifier("secret123", seconde));
    }

    @Test
    @DisplayName("le coût par défaut est appliqué aux nouvelles empreintes")
    void coutParDefaut() {
        assertTrue(MotDePasseUtil.hacher("secret123").startsWith("$2a$10$"));
    }

    @Test
    @DisplayName("une empreinte absente ou mal formée est refusée sans erreur")
    void empreinteInvalide() {
        assertFalse(MotDePasseUtil.verifier("secret123", null));
        assertFalse(MotDePasseUtil.verifier("secret123", ""));
        assertFalse(MotDePasseUtil.verifier("secret123", "secret123"));
        assertFalse(MotDePasseUtil.verifier("secret123", "$2a$10$tronquee"));
        assertFalse(MotDePasseUtil.verifier(null, MotDePasseUtil.hacher("secret123", COUT_DE_TEST)));
        assertThrows(IllegalArgumentException.class, () -> MotDePasseUtil.hacher(null));
    }

    @Test
    @DisplayName("les empreintes du jeu de test (sql/data.sql) correspondent aux mots de passe annoncés")
    void empreintesDuJeuDeTest() {
        assertTrue(MotDePasseUtil.verifier("admin123",
                "$2a$10$QuVRqxf5C/XiZfjkb2FOR.hzah5UA2d4pUzz7fzKF6jFaePNodqam"));
        assertTrue(MotDePasseUtil.verifier("dentiste123",
                "$2a$10$vOnzjVYKSZ/gAFqPrBYkiO9XZ9u7.MtsEyoVR1lje/9z0JEGC7hme"));
        assertTrue(MotDePasseUtil.verifier("dentiste123",
                "$2a$10$Rmhx21egS5dXmyQztMY.ROUkug3FGiNITts3wprxktPqYqf8Ut00y"));
        assertTrue(MotDePasseUtil.verifier("secret123",
                "$2a$10$/cE8CUj5EQVR3zZi.fB58.c1e/vT5kdugwPZoTOtOjMrOvgnD8GDe"));
        assertTrue(MotDePasseUtil.verifier("secret123",
                "$2a$10$oItaJhbppLjiTOBokjatG.SJIdqozRjghYn6Ynt7Okq49TaN5EVcy"));
    }

    @Test
    @DisplayName("la politique exige 8 caractères, une lettre, un chiffre et une confirmation identique")
    void politiqueDeMotDePasse() throws Exception {
        PolitiqueMotDePasse.valider("admin123", "admin123");
        PolitiqueMotDePasse.valider("Très-long mot de passe 2026 !", "Très-long mot de passe 2026 !");

        assertEquals("motDePasse", refus(null, null));
        assertEquals("motDePasse", refus("", ""));
        assertEquals("motDePasse", refus("abc1234", "abc1234"));          // 7 caractères
        assertEquals("motDePasse", refus("abcdefgh", "abcdefgh"));        // pas de chiffre
        assertEquals("motDePasse", refus("12345678", "12345678"));        // pas de lettre
        assertEquals("motDePasse", refus("a1".repeat(40), "a1".repeat(40))); // plus de 72 octets
        assertEquals("confirmation", refus("admin123", "admin124"));
        assertEquals("confirmation", refus("admin123", null));
    }

    private static String refus(String motDePasse, String confirmation) {
        return assertThrows(ValidationException.class,
                () -> PolitiqueMotDePasse.valider(motDePasse, confirmation)).getChamp();
    }

    @Test
    @DisplayName("la recherche de texte ignore la casse, les accents et les espaces autour")
    void textes() {
        assertEquals("secretaire", Textes.normaliser("  Secrétaire "));
        assertEquals("", Textes.normaliser(null));
        assertTrue(Textes.contient("Détartrage annuel", "DETAR"));
        assertTrue(Textes.contient("El Amrani", "amr"));
        assertFalse(Textes.contient(null, "x"));
        assertTrue(Textes.estVide("   "));
        assertNull(Textes.nettoyer("   "));
        assertEquals("Tazi", Textes.nettoyer("  Tazi "));
    }
}
