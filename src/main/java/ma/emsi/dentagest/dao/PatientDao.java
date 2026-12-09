package ma.emsi.dentagest.dao;

import java.util.List;
import java.util.Optional;

import ma.emsi.dentagest.model.Patient;

/**
 * Accès aux dossiers des patients (module M2).
 *
 * <p>RG-07 : un patient qui a un historique n'est jamais supprimé, il est
 * archivé. La suppression ne sert qu'à retirer une fiche créée par erreur,
 * sans aucun rendez-vous ni consultation.</p>
 */
public interface PatientDao extends Dao<Patient, Integer> {

    /**
     * Liste les patients triés par nom puis prénom.
     *
     * @param inclureArchives {@code true} pour inclure les dossiers archivés
     */
    List<Patient> trouverTous(boolean inclureArchives);

    /** Tous les patients, archivés compris. */
    @Override
    default List<Patient> trouverTous() {
        return trouverTous(true);
    }

    /** Recherche un patient par son numéro de dossier. */
    Optional<Patient> trouverParNumeroDossier(String numeroDossier);

    /** Recherche un patient par son numéro de CIN. */
    Optional<Patient> trouverParCin(String cin);

    /** Archive ou désarchive un dossier (EF-08). */
    void definirArchive(int id, boolean archive);

    /** Vrai si le patient a au moins un rendez-vous ou une consultation (RG-07). */
    boolean aUnHistorique(int id);

    /** Supprime une fiche sans historique. */
    void supprimer(int id);
}
