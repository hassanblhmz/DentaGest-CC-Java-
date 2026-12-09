package ma.emsi.dentagest.dao.jdbc;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import ma.emsi.dentagest.dao.ConsultationDao;
import ma.emsi.dentagest.model.Consultation;
import ma.emsi.dentagest.model.DocumentMedical;

/**
 * Code commun aux DAO des documents médicaux : un document est lu avec sa
 * consultation complète (patient, dentiste, actes), chargée par le
 * {@link ConsultationDao}.
 */
final class DocumentsJdbc {

    private DocumentsJdbc() {
        // classe utilitaire : pas d'instance
    }

    /**
     * Remplace la consultation « vide » (identifiant seul) de chaque document
     * par la consultation complète. Les consultations sont lues une seule
     * fois chacune, même si plusieurs documents la partagent.
     */
    static <D extends DocumentMedical> List<D> completer(List<D> documents, ConsultationDao consultations) {
        Map<Integer, Optional<Consultation>> cache = documents.stream()
                .map(document -> document.getConsultation().getId())
                .distinct()
                .collect(Collectors.toMap(Function.identity(), consultations::trouverParId));
        documents.forEach(document -> cache.get(document.getConsultation().getId())
                .ifPresent(document::setConsultation));
        return documents;
    }

    /** Consultation réduite à son identifiant, complétée ensuite par {@link #completer}. */
    static Consultation reference(int consultationId) {
        Consultation consultation = new Consultation();
        consultation.setId(consultationId);
        return consultation;
    }
}
