package ma.emsi.dentagest.service;

import static ma.emsi.dentagest.service.CabinetDeTest.LUNDI;
import static ma.emsi.dentagest.service.CabinetDeTest.ligne;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import ma.emsi.dentagest.exception.DroitInsuffisantException;
import ma.emsi.dentagest.exception.ValidationException;
import ma.emsi.dentagest.model.Certificat;
import ma.emsi.dentagest.model.Consultation;
import ma.emsi.dentagest.model.DocumentMedical;
import ma.emsi.dentagest.model.Ordonnance;

@DisplayName("Ordonnances et certificats (M6, EF-21 à EF-23)")
class DocumentServiceTest {

    private CabinetDeTest cabinet;
    private Consultation consultation;

    @BeforeEach
    void preparer() throws Exception {
        cabinet = new CabinetDeTest();
        cabinet.horloge.regler(LUNDI.atTime(10, 0));
        consultation = cabinet.consultation(cabinet.alami, cabinet.fatima, null, ligne("OBT", 26));
        cabinet.en(cabinet.alami);
    }

    @Test
    @DisplayName("EF-21 / EF-22 : le dentiste rédige une ordonnance et un certificat pour sa consultation")
    void rediger() throws Exception {
        assertTrue(cabinet.documents.peutRediger());
        Ordonnance ordonnance = cabinet.documents.creerOrdonnance(consultation.getId(), LUNDI,
                "Paracétamol 1 g : 1 comprimé toutes les 6 heures pendant 3 jours");
        Certificat certificat = cabinet.documents.creerCertificat(consultation.getId(), LUNDI, "Soins dentaires", 2);
        assertEquals(2, certificat.getDureeReposJours());

        List<DocumentMedical> documents = cabinet.documents.parPatient(cabinet.fatima.getId());
        assertEquals(2, documents.size());
        cabinet.documents.modifierOrdonnance(ordonnance.getId(), LUNDI, "Ibuprofène 400 mg");
        assertEquals("Ibuprofène 400 mg", cabinet.base.ordonnances().trouverParId(ordonnance.getId()).orElseThrow()
                .getContenu());
    }

    @Test
    @DisplayName("seul le dentiste de la consultation rédige ses documents ; la secrétaire imprime seulement")
    void droits() throws Exception {
        cabinet.en(cabinet.bennani);
        assertThrows(DroitInsuffisantException.class,
                () -> cabinet.documents.creerOrdonnance(consultation.getId(), LUNDI, "Paracétamol"));

        cabinet.en(cabinet.alami);
        Ordonnance ordonnance = cabinet.documents.creerOrdonnance(consultation.getId(), LUNDI, "Paracétamol");

        cabinet.en(cabinet.secretaire);
        assertFalse(cabinet.documents.peutRediger());
        assertThrows(DroitInsuffisantException.class,
                () -> cabinet.documents.creerCertificat(consultation.getId(), LUNDI, "Soins", 1));
        List<DocumentMedical> recents = cabinet.documents.listerRecents();
        assertEquals(1, recents.size());
        assertNull(recents.get(0).getConsultation().getObservations(), "pas d'observations médicales pour la secrétaire");
        byte[] pdf = cabinet.documents.pdf(ordonnance);
        assertEquals("%PDF", new String(pdf, 0, 4, StandardCharsets.US_ASCII));

        cabinet.en(cabinet.admin);
        assertThrows(DroitInsuffisantException.class, () -> cabinet.documents.listerRecents());
    }

    @Test
    @DisplayName("contrôles : prescription obligatoire, date entre la consultation et aujourd'hui, repos de 0 à 90 jours")
    void controles() {
        assertEquals("contenu", assertThrows(ValidationException.class,
                () -> cabinet.documents.creerOrdonnance(consultation.getId(), LUNDI, "  ")).getChamp());
        assertEquals("date", assertThrows(ValidationException.class,
                () -> cabinet.documents.creerOrdonnance(consultation.getId(), LUNDI.plusDays(1), "Paracétamol")).getChamp());
        assertEquals("date", assertThrows(ValidationException.class,
                () -> cabinet.documents.creerOrdonnance(consultation.getId(), LUNDI.minusDays(1), "Paracétamol")).getChamp());
        assertEquals("duree", assertThrows(ValidationException.class,
                () -> cabinet.documents.creerCertificat(consultation.getId(), LUNDI, "Soins", 91)).getChamp());
        assertEquals("duree", assertThrows(ValidationException.class,
                () -> cabinet.documents.creerCertificat(consultation.getId(), LUNDI, "Soins", -1)).getChamp());
    }

    @Test
    @DisplayName("EF-23 : ordonnance et certificat exportés en PDF")
    void pdf() throws Exception {
        Ordonnance ordonnance = cabinet.documents.creerOrdonnance(consultation.getId(), LUNDI, "Amoxicilline 1 g");
        Certificat certificat = cabinet.documents.creerCertificat(consultation.getId(), LUNDI, "Extraction", 3);
        for (DocumentMedical document : List.of(ordonnance, certificat)) {
            byte[] pdf = cabinet.documents.pdf(document);
            assertTrue(pdf.length > 1000);
            assertEquals("%PDF", new String(pdf, 0, 4, StandardCharsets.US_ASCII));
        }
        assertInstanceOf(Certificat.class, cabinet.documents.listerRecents().stream()
                .filter(d -> d.getTitre().startsWith("Certificat")).findFirst().orElseThrow());
    }
}
