package ma.emsi.dentagest.dao;

import ma.emsi.dentagest.model.Acte;

/**
 * Accès au catalogue des actes (EF-16). Un acte est identifié par son code ;
 * il n'est jamais supprimé, seulement désactivé, pour conserver l'historique
 * des actes réalisés.
 */
public interface ActeDao extends Dao<Acte, String> {

    /**
     * Enregistre le libellé, le tarif et l'état actif d'un acte existant.
     * Le code ne change pas.
     */
    @Override
    void modifier(Acte acte);
}
