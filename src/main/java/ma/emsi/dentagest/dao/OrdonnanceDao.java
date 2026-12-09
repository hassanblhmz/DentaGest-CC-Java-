package ma.emsi.dentagest.dao;

import java.util.List;

import ma.emsi.dentagest.model.Ordonnance;

/** Accès aux ordonnances (EF-21). Une ordonnance est lue avec sa consultation complète. */
public interface OrdonnanceDao extends Dao<Ordonnance, Integer> {

    /** Ordonnances d'un patient, de la plus récente à la plus ancienne. */
    List<Ordonnance> trouverParPatient(int patientId);

    /** Les plus récentes ordonnances, toutes consultations confondues. */
    List<Ordonnance> trouverRecentes(int nombreMax);
}
