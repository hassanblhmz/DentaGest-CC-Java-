package ma.emsi.dentagest.model;

import static ma.emsi.dentagest.model.NiveauAcces.AUCUN;
import static ma.emsi.dentagest.model.NiveauAcces.COMPLET;
import static ma.emsi.dentagest.model.NiveauAcces.CONSULTATION;
import static ma.emsi.dentagest.model.NiveauAcces.IMPRESSION;
import static ma.emsi.dentagest.model.NiveauAcces.PERSONNEL;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@DisplayName("Droits d'accès (cahier des charges, section 4)")
class DroitsTest {

    /** Le tableau du cahier des charges, ligne par ligne. */
    @ParameterizedTest(name = "{0} : administrateur = {1}, dentiste = {2}, secrétaire = {3}")
    @CsvSource({
            "UTILISATEURS,       COMPLET,      AUCUN,        AUCUN",
            "PATIENTS,           CONSULTATION, COMPLET,      COMPLET",
            "HISTORIQUE_MEDICAL, AUCUN,        COMPLET,      AUCUN",
            "RENDEZ_VOUS,        CONSULTATION, PERSONNEL,    COMPLET",
            "CONSULTATIONS,      AUCUN,        COMPLET,      AUCUN",
            "DOCUMENTS,          AUCUN,        COMPLET,      IMPRESSION",
            "FACTURATION,        CONSULTATION, CONSULTATION, COMPLET",
            "CATALOGUE_ACTES,    COMPLET,      CONSULTATION, AUCUN",
            "TABLEAU_DE_BORD,    COMPLET,      PERSONNEL,    AUCUN",
    })
    void matriceConformeAuCahierDesCharges(Fonctionnalite fonctionnalite, NiveauAcces administrateur,
                                           NiveauAcces dentiste, NiveauAcces secretaire) {
        assertEquals(administrateur, Droits.niveau(Profil.ADMINISTRATEUR, fonctionnalite));
        assertEquals(dentiste, Droits.niveau(Profil.DENTISTE, fonctionnalite));
        assertEquals(secretaire, Droits.niveau(Profil.SECRETAIRE, fonctionnalite));
    }

    @Test
    @DisplayName("chaque fonctionnalité a un niveau défini pour chaque profil")
    void matriceComplete() {
        for (Profil profil : Profil.values()) {
            for (Fonctionnalite fonctionnalite : Fonctionnalite.values()) {
                // getOrDefault masquerait un oubli : on vérifie que le tableau du test couvre toutes les lignes
                assertTrue(Droits.niveau(profil, fonctionnalite) != null);
            }
        }
        assertEquals(9, Fonctionnalite.values().length, "une nouvelle fonctionnalité doit être ajoutée à ce test");
    }

    @Test
    @DisplayName("un profil ou une fonctionnalité absents ne donnent aucun droit")
    void valeursNulles() {
        assertEquals(AUCUN, Droits.niveau(null, Fonctionnalite.PATIENTS));
        assertEquals(AUCUN, Droits.niveau(Profil.DENTISTE, null));
        assertEquals(List.of(), Droits.fonctionnalitesAccessibles(null));
    }

    @Test
    @DisplayName("les fonctionnalités accessibles suivent la matrice")
    void fonctionnalitesAccessibles() {
        assertEquals(
                List.of(Fonctionnalite.PATIENTS, Fonctionnalite.RENDEZ_VOUS, Fonctionnalite.DOCUMENTS,
                        Fonctionnalite.FACTURATION),
                Droits.fonctionnalitesAccessibles(Profil.SECRETAIRE));
    }

    @Test
    @DisplayName("un utilisateur a les droits de son profil")
    void droitsPortesParLUtilisateur() {
        Utilisateur dentiste = new Dentiste();
        Utilisateur secretaire = new Secretaire();

        assertTrue(dentiste.peutAcceder(Fonctionnalite.HISTORIQUE_MEDICAL));
        assertFalse(secretaire.peutAcceder(Fonctionnalite.HISTORIQUE_MEDICAL));
        assertEquals(IMPRESSION, secretaire.niveau(Fonctionnalite.DOCUMENTS));
    }

    @Test
    @DisplayName("seuls les accès complet et personnel permettent d'écrire")
    void niveauxEnEcriture() {
        assertTrue(COMPLET.permetEcriture());
        assertTrue(PERSONNEL.permetEcriture());
        assertFalse(CONSULTATION.permetEcriture());
        assertFalse(IMPRESSION.permetEcriture());
        assertFalse(AUCUN.permetEcriture());

        assertFalse(AUCUN.estAutorise());
        assertTrue(IMPRESSION.estAutorise());
        assertTrue(PERSONNEL.estLimiteAuxDonneesPersonnelles());
        assertFalse(COMPLET.estLimiteAuxDonneesPersonnelles());
    }
}
