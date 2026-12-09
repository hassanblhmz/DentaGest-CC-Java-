package ma.emsi.dentagest.dao;

/**
 * Compteurs de numérotation (table {@code sequence_numero}) : numéros de
 * dossier des patients et numéros de facture.
 *
 * <p>La méthode doit être appelée dans une transaction : la ligne du compteur
 * reste verrouillée jusqu'à la fin de celle-ci, si bien que deux postes ne
 * peuvent pas obtenir le même numéro (RG-01).</p>
 */
public interface SequenceDao {

    /** Clé du compteur des numéros de dossier. */
    String PATIENT = "PATIENT";

    /** Clé du compteur des factures d'une année : FACTURE_2026, FACTURE_2027… */
    static String cleFacture(int annee) {
        return "FACTURE_" + annee;
    }

    /**
     * Incrémente le compteur et retourne sa nouvelle valeur. Un compteur qui
     * n'existe pas encore est créé et vaut alors 1.
     */
    int prochaineValeur(String cle);
}
