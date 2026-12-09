package ma.emsi.dentagest.dao;

import java.util.List;

import ma.emsi.dentagest.model.Certificat;

/** Accès aux certificats médicaux (EF-22). Un certificat est lu avec sa consultation complète. */
public interface CertificatDao extends Dao<Certificat, Integer> {

    /** Certificats d'un patient, du plus récent au plus ancien. */
    List<Certificat> trouverParPatient(int patientId);

    /** Les plus récents certificats, toutes consultations confondues. */
    List<Certificat> trouverRecents(int nombreMax);
}
