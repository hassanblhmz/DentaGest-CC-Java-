package ma.emsi.dentagest.service;

import java.util.Comparator;
import java.util.function.Predicate;

import ma.emsi.dentagest.model.Dentiste;
import ma.emsi.dentagest.model.Profil;
import ma.emsi.dentagest.model.Utilisateur;
import ma.emsi.dentagest.util.Textes;

/**
 * Filtres ({@link Predicate}) et tris ({@link Comparator}) de la liste des
 * comptes. Les filtres se combinent avec {@code and} / {@code or} :
 *
 * <pre>{@code
 * Predicate<Utilisateur> filtre = FiltresUtilisateur.contient("ala")
 *         .and(FiltresUtilisateur.deProfil(Profil.DENTISTE))
 *         .and(FiltresUtilisateur.actifsSeulement());
 * }</pre>
 */
public final class FiltresUtilisateur {

    /** Tri par défaut : nom puis prénom, sans tenir compte de la casse, puis login. */
    public static final Comparator<Utilisateur> PAR_NOM =
            Comparator.comparing(Utilisateur::getNom, String.CASE_INSENSITIVE_ORDER)
                    .thenComparing(Utilisateur::getPrenom, String.CASE_INSENSITIVE_ORDER)
                    .thenComparing(Utilisateur::getLogin);

    private FiltresUtilisateur() {
        // classe utilitaire : pas d'instance
    }

    /** Filtre qui accepte tous les comptes. */
    public static Predicate<Utilisateur> tous() {
        return utilisateur -> true;
    }

    /**
     * Comptes dont le login, le nom, le prénom, le téléphone ou la
     * spécialité contient le texte, sans tenir compte de la casse ni des
     * accents. Un texte vide accepte tous les comptes.
     */
    public static Predicate<Utilisateur> contient(String texte) {
        if (Textes.estVide(texte)) {
            return tous();
        }
        return utilisateur -> Textes.contient(utilisateur.getLogin(), texte)
                || Textes.contient(utilisateur.getNom(), texte)
                || Textes.contient(utilisateur.getPrenom(), texte)
                || Textes.contient(utilisateur.getTelephone(), texte)
                || (utilisateur instanceof Dentiste dentiste && Textes.contient(dentiste.getSpecialite(), texte));
    }

    /** Comptes du profil donné ; {@code null} accepte tous les profils. */
    public static Predicate<Utilisateur> deProfil(Profil profil) {
        if (profil == null) {
            return tous();
        }
        return utilisateur -> utilisateur.getProfil() == profil;
    }

    /** Comptes actifs uniquement. */
    public static Predicate<Utilisateur> actifsSeulement() {
        return Utilisateur::isActif;
    }
}
