package ma.emsi.dentagest.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@DisplayName("Classes métier")
class ModeleTest {

    private static Dentiste dentiste(int id) {
        Dentiste dentiste = new Dentiste();
        dentiste.setId(id);
        dentiste.setNom("Alami");
        dentiste.setPrenom("Youssef");
        return dentiste;
    }

    private static RendezVous rendezVous(Dentiste dentiste, String debut, int dureeMinutes) {
        RendezVous rendezVous = new RendezVous();
        rendezVous.setDentiste(dentiste);
        rendezVous.setDateHeure(LocalDateTime.parse(debut));
        rendezVous.setDureeMinutes(dureeMinutes);
        return rendezVous;
    }

    // ------------------------------------------------------------------

    @Nested
    @DisplayName("Héritage et égalité des entités")
    class HeritageEtEgalite {

        @Test
        @DisplayName("la fabrique crée la sous-classe correspondant au profil")
        void fabrique() {
            assertInstanceOf(Administrateur.class, Utilisateur.creer(Profil.ADMINISTRATEUR));
            assertInstanceOf(Dentiste.class, Utilisateur.creer(Profil.DENTISTE));
            assertInstanceOf(Secretaire.class, Utilisateur.creer(Profil.SECRETAIRE));
            for (Profil profil : Profil.values()) {
                assertSame(profil, Utilisateur.creer(profil).getProfil());
            }
            assertThrows(IllegalArgumentException.class, () -> Utilisateur.creer(null));
        }

        @Test
        @DisplayName("le nom complet d'un dentiste est précédé de « Dr » (polymorphisme)")
        void nomComplet() {
            Personne secretaire = new Secretaire();
            secretaire.setNom("Tazi");
            secretaire.setPrenom("Salma");

            assertEquals("Salma Tazi", secretaire.getNomComplet());
            assertEquals("Dr Youssef Alami", dentiste(2).getNomComplet());
        }

        @Test
        @DisplayName("deux entités de même type et de même identifiant sont égales")
        void egaliteParIdentifiant() {
            Patient a = new Patient();
            a.setId(7);
            Patient b = new Patient();
            b.setId(7);
            Patient c = new Patient();
            c.setId(8);

            assertEquals(a, b);
            assertEquals(a.hashCode(), b.hashCode());
            assertNotEquals(a, c);

            Set<Patient> ensemble = new HashSet<>();
            ensemble.add(a);
            assertTrue(ensemble.contains(b), "un Set reconnaît le même patient chargé deux fois");
        }

        @Test
        @DisplayName("une entité non enregistrée n'est égale qu'à elle-même")
        void entiteNonEnregistree() {
            Patient a = new Patient();
            Patient b = new Patient();

            assertEquals(a, a);
            assertNotEquals(a, b);
            assertFalse(a.estEnregistree());
        }

        @Test
        @DisplayName("un patient et un utilisateur de même identifiant sont différents")
        void typesDifferents() {
            Patient patient = new Patient();
            patient.setId(2);

            assertNotEquals(patient, dentiste(2));
        }

        @Test
        @DisplayName("un utilisateur reste le même quand son profil change")
        void utilisateurApresChangementDeProfil() {
            Utilisateur avant = dentiste(2);
            Utilisateur apres = new Secretaire();
            apres.setId(2);

            assertEquals(avant, apres);
            assertEquals(avant.hashCode(), apres.hashCode());
        }

        @Test
        @DisplayName("un acte est identifié par son code")
        void acteIdentifieParSonCode() {
            assertEquals(new Acte("DET", "Détartrage", new BigDecimal("400")),
                    new Acte("DET", "Détartrage complet", new BigDecimal("450")));
            assertNotEquals(new Acte("DET", "Détartrage", BigDecimal.TEN), new Acte("EXT", "Détartrage", BigDecimal.TEN));
        }
    }

    // ------------------------------------------------------------------

    @Nested
    @DisplayName("Patient")
    class Patients {

        @Test
        @DisplayName("RG-01 : le numéro de dossier ne peut pas être remplacé")
        void numeroDeDossierImmuable() {
            Patient patient = new Patient();
            patient.setNumeroDossier("P-000001");
            patient.setNumeroDossier("P-000001"); // réaffecter la même valeur est sans effet

            assertThrows(IllegalStateException.class, () -> patient.setNumeroDossier("P-000002"));
            assertEquals("P-000001", patient.getNumeroDossier());
        }

        @Test
        @DisplayName("l'âge est calculé en années révolues")
        void age() {
            Patient patient = new Patient();
            patient.setDateNaissance(LocalDate.of(2014, 5, 9));

            assertEquals(12, patient.getAge(LocalDate.of(2026, 11, 13)));
            assertEquals(11, patient.getAge(LocalDate.of(2026, 5, 8)));
            assertEquals(12, patient.getAge(LocalDate.of(2026, 5, 9)));
        }

        @Test
        @DisplayName("les antécédents et allergies déclenchent l'alerte en tête de dossier")
        void alertesMedicales() {
            Patient patient = new Patient();
            assertFalse(patient.aDesAlertesMedicales());

            patient.setAllergies("  ");
            assertFalse(patient.aDesAlertesMedicales());

            patient.setAllergies("Pénicilline");
            assertTrue(patient.aDesAlertesMedicales());
        }

        @Test
        @DisplayName("le code du sexe est celui stocké en base")
        void sexe() {
            assertSame(Sexe.FEMININ, Sexe.depuisCode("F"));
            assertSame(Sexe.MASCULIN, Sexe.depuisCode("m"));
            assertThrows(IllegalArgumentException.class, () -> Sexe.depuisCode("X"));
        }
    }

    // ------------------------------------------------------------------

    @Nested
    @DisplayName("Rendez-vous (RG-02)")
    class RendezVousTests {

        private final Dentiste alami = dentiste(2);
        private final Dentiste bennani = dentiste(3);

        @Test
        @DisplayName("la durée par défaut est de 30 minutes")
        void dureeParDefaut() {
            RendezVous rendezVous = new RendezVous();
            rendezVous.setDateHeure(LocalDateTime.parse("2026-11-16T09:00"));

            assertEquals(30, rendezVous.getDureeMinutes());
            assertEquals(LocalDateTime.parse("2026-11-16T09:30"), rendezVous.getFin());
            assertSame(StatutRendezVous.PREVU, rendezVous.getStatut());
        }

        @Test
        @DisplayName("deux rendez-vous du même dentiste aux plages sécantes se chevauchent")
        void chevauchement() {
            RendezVous neufHeures = rendezVous(alami, "2026-11-16T09:00", 30);

            assertTrue(neufHeures.chevauche(rendezVous(alami, "2026-11-16T09:15", 30)), "commence pendant");
            assertTrue(neufHeures.chevauche(rendezVous(alami, "2026-11-16T08:45", 30)), "finit pendant");
            assertTrue(neufHeures.chevauche(rendezVous(alami, "2026-11-16T08:00", 120)), "englobe");
            assertTrue(neufHeures.chevauche(rendezVous(alami, "2026-11-16T09:10", 10)), "est inclus");
            assertTrue(neufHeures.chevauche(rendezVous(alami, "2026-11-16T09:00", 30)), "même créneau");
            // la relation est symétrique
            assertTrue(rendezVous(alami, "2026-11-16T09:15", 30).chevauche(neufHeures));
        }

        @Test
        @DisplayName("deux rendez-vous qui se suivent exactement ne se chevauchent pas")
        void rendezVousConsecutifs() {
            RendezVous neufHeures = rendezVous(alami, "2026-11-16T09:00", 30);

            assertFalse(neufHeures.chevauche(rendezVous(alami, "2026-11-16T09:30", 30)));
            assertFalse(neufHeures.chevauche(rendezVous(alami, "2026-11-16T08:30", 30)));
            assertFalse(neufHeures.chevauche(rendezVous(alami, "2026-11-17T09:00", 30)), "un autre jour");
        }

        @Test
        @DisplayName("des dentistes différents peuvent recevoir à la même heure")
        void dentistesDifferents() {
            assertFalse(rendezVous(alami, "2026-11-16T09:00", 30).chevauche(rendezVous(bennani, "2026-11-16T09:00", 30)));
        }

        @Test
        @DisplayName("un rendez-vous annulé libère son créneau, un patient absent non")
        void statuts() {
            RendezVous neufHeures = rendezVous(alami, "2026-11-16T09:00", 30);
            RendezVous autre = rendezVous(alami, "2026-11-16T09:00", 30);

            autre.setStatut(StatutRendezVous.ANNULE);
            assertFalse(neufHeures.chevauche(autre));
            assertFalse(autre.chevauche(neufHeures));

            autre.setStatut(StatutRendezVous.ABSENT);
            assertTrue(neufHeures.chevauche(autre));
        }

        @Test
        @DisplayName("un rendez-vous ne se chevauche pas lui-même")
        void luiMeme() {
            RendezVous rendezVous = rendezVous(alami, "2026-11-16T09:00", 30);

            assertFalse(rendezVous.chevauche(rendezVous));
            assertFalse(rendezVous.chevauche(null));
        }
    }

    // ------------------------------------------------------------------

    @Nested
    @DisplayName("Actes, consultation et facture (RG-04 à RG-06)")
    class Facturation {

        @ParameterizedTest(name = "dent {0} valide")
        @ValueSource(ints = {11, 18, 21, 28, 31, 38, 41, 48, 26, 46})
        void dentsValides(int numero) {
            assertTrue(ActeRealise.estDentValide(numero));
        }

        @ParameterizedTest(name = "dent {0} refusée")
        @ValueSource(ints = {0, 1, 10, 19, 20, 29, 30, 39, 40, 49, 51, 55, 85, -11, 111})
        void dentsInvalides(int numero) {
            assertFalse(ActeRealise.estDentValide(numero));
        }

        @Test
        @DisplayName("RG-04 : le prix appliqué ne suit pas les changements du catalogue")
        void prixFige() {
            Acte couronne = new Acte("COUR", "Couronne céramique", new BigDecimal("2300.00"));
            ActeRealise realise = new ActeRealise(couronne, 46);

            couronne.setTarif(new BigDecimal("2500.00")); // le tarif du catalogue augmente ensuite

            assertEquals(new BigDecimal("2300.00"), realise.getPrixApplique());
        }

        @Test
        @DisplayName("RG-05 : le montant d'une consultation est la somme des prix de ses actes")
        void montantDeLaConsultation() {
            Consultation consultation = new Consultation();
            assertEquals(BigDecimal.ZERO, consultation.getMontantTotal());

            consultation.ajouterActe(new ActeRealise(new Acte("CONS", "Consultation", new BigDecimal("200.00")), null));
            consultation.ajouterActe(new ActeRealise(new Acte("RX", "Radiographie", new BigDecimal("100.00")), 46));
            ActeRealise devitalisation = new ActeRealise(new Acte("DEV", "Dévitalisation", new BigDecimal("900.00")), 46);
            consultation.ajouterActe(devitalisation);

            assertEquals(new BigDecimal("1200.00"), consultation.getMontantTotal());
            assertSame(consultation, devitalisation.getConsultation());
            assertThrows(UnsupportedOperationException.class, () -> consultation.getActes().clear());

            consultation.retirerActe(devitalisation);
            assertEquals(new BigDecimal("300.00"), consultation.getMontantTotal());
        }

        @Test
        @DisplayName("RG-06 : le reste à payer et le statut suivent les paiements")
        void resteAPayerEtStatut() {
            Facture facture = new Facture();
            facture.setMontantTotal(new BigDecimal("700.00"));

            assertEquals(new BigDecimal("700.00"), facture.getResteAPayer());
            assertSame(StatutFacture.IMPAYEE, facture.calculerStatut());

            facture.ajouterPaiement(new Paiement(LocalDateTime.now(), new BigDecimal("300.00"), ModePaiement.ESPECES));
            assertEquals(new BigDecimal("400.00"), facture.getResteAPayer());
            assertSame(StatutFacture.PARTIELLE, facture.getStatut());
            assertFalse(facture.estSoldee());

            Paiement solde = new Paiement(LocalDateTime.now(), new BigDecimal("400.00"), ModePaiement.CARTE);
            facture.ajouterPaiement(solde);
            assertEquals(0, facture.getResteAPayer().signum());
            assertSame(StatutFacture.SOLDEE, facture.getStatut());
            assertTrue(facture.estSoldee());
            assertSame(facture, solde.getFacture());
            assertEquals(new BigDecimal("700.00"), facture.getMontantPaye());
        }

        @Test
        @DisplayName("les documents médicaux partagent une base commune")
        void documentsMedicaux() {
            DocumentMedical ordonnance = new Ordonnance();
            Certificat certificat = new Certificat();
            certificat.setDureeReposJours(2);

            assertEquals("Ordonnance", ordonnance.getTitre());
            assertEquals("Certificat médical", certificat.getTitre());
            assertEquals(2, certificat.getDureeReposJours());
        }
    }
}
