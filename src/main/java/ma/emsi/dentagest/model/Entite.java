package ma.emsi.dentagest.model;

import java.util.Objects;

/**
 * Classe de base des objets métier identifiés par une clé technique
 * (la colonne {@code id} auto-incrémentée de la base).
 *
 * <p>Elle centralise {@code equals} et {@code hashCode} : deux entités sont
 * égales si elles sont du même type et portent le même identifiant. Une entité
 * qui n'a pas encore été enregistrée (identifiant {@code null}) n'est égale
 * qu'à elle-même.</p>
 *
 * <p>Remarque : le code de hachage dépend de l'identifiant. Il ne faut donc
 * pas placer une entité dans un {@code HashSet} ou comme clé d'une
 * {@code HashMap} avant de l'avoir enregistrée en base.</p>
 */
public abstract class Entite {

    private Integer id;

    public Integer getId() {
        return id;
    }

    public void setId(Integer id) {
        this.id = id;
    }

    /** Indique si l'entité a déjà été enregistrée en base. */
    public boolean estEnregistree() {
        return id != null;
    }

    /**
     * Type utilisé pour comparer deux entités. Par défaut c'est la classe
     * concrète ; une hiérarchie stockée dans une seule table (les
     * utilisateurs) le redéfinit pour que toutes ses sous-classes partagent
     * le même espace d'identifiants.
     */
    protected Class<?> typeEntite() {
        return getClass();
    }

    @Override
    public final boolean equals(Object objet) {
        if (this == objet) {
            return true;
        }
        if (!(objet instanceof Entite autre)) {
            return false;
        }
        return id != null && id.equals(autre.id) && typeEntite() == autre.typeEntite();
    }

    @Override
    public final int hashCode() {
        return Objects.hash(typeEntite(), id);
    }
}
