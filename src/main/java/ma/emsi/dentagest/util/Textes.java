package ma.emsi.dentagest.util;

import java.text.Normalizer;
import java.util.Locale;

/** Petites fonctions de manipulation de texte partagées par les services et l'interface. */
public final class Textes {

    private Textes() {
        // classe utilitaire : pas d'instance
    }

    /** Vrai si le texte est {@code null}, vide ou composé uniquement d'espaces. */
    public static boolean estVide(String texte) {
        return texte == null || texte.isBlank();
    }

    /** Supprime les espaces de début et de fin ; un texte vide devient {@code null}. */
    public static String nettoyer(String texte) {
        return estVide(texte) ? null : texte.trim();
    }

    /**
     * Met un texte sous une forme comparable pour la recherche : minuscules,
     * sans accents ni espaces superflus. Ainsi « Secrétaire » et
     * « secretaire » sont considérés comme identiques.
     */
    public static String normaliser(String texte) {
        if (texte == null) {
            return "";
        }
        String sansAccents = Normalizer.normalize(texte, Normalizer.Form.NFD).replaceAll("\\p{M}+", "");
        return sansAccents.toLowerCase(Locale.ROOT).trim();
    }

    /** Vrai si {@code texte} contient {@code recherche}, sans tenir compte de la casse ni des accents. */
    public static boolean contient(String texte, String recherche) {
        return normaliser(texte).contains(normaliser(recherche));
    }
}
