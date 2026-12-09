package ma.emsi.dentagest.service;

import java.util.regex.Pattern;

import ma.emsi.dentagest.exception.ValidationException;
import ma.emsi.dentagest.util.Textes;

/**
 * Contrôles de saisie partagés par les services : champ obligatoire,
 * longueur maximale, format du téléphone. Chaque contrôle lève une
 * {@link ValidationException} qui désigne le champ en cause.
 */
final class Controles {

    /** Téléphone : 8 à 20 caractères, chiffres et espaces, avec un « + » initial facultatif. */
    private static final Pattern FORMAT_TELEPHONE = Pattern.compile("\\+?[0-9][0-9 ]{7,18}");

    private Controles() {
        // classe utilitaire : pas d'instance
    }

    /** Texte obligatoire : retourne la valeur sans espaces superflus. */
    static String obligatoire(String champ, String libelle, String valeur, int longueurMax)
            throws ValidationException {
        String nettoyee = Textes.nettoyer(valeur);
        if (nettoyee == null) {
            throw new ValidationException(champ, libelle + " est obligatoire.");
        }
        return longueur(champ, libelle, nettoyee, longueurMax);
    }

    /** Texte facultatif : retourne la valeur nettoyée, ou {@code null} si elle est vide. */
    static String facultatif(String champ, String libelle, String valeur, int longueurMax)
            throws ValidationException {
        String nettoyee = Textes.nettoyer(valeur);
        return nettoyee == null ? null : longueur(champ, libelle, nettoyee, longueurMax);
    }

    private static String longueur(String champ, String libelle, String valeur, int longueurMax)
            throws ValidationException {
        if (valeur.length() > longueurMax) {
            throw new ValidationException(champ, libelle + " ne doit pas dépasser " + longueurMax + " caractères.");
        }
        return valeur;
    }

    /** Téléphone facultatif. */
    static String telephone(String champ, String valeur) throws ValidationException {
        String telephone = Textes.nettoyer(valeur);
        if (telephone != null && !FORMAT_TELEPHONE.matcher(telephone).matches()) {
            throw new ValidationException(champ, "Le téléphone doit contenir de 8 à 20 chiffres, par exemple 0661234567.");
        }
        return telephone;
    }

    /** Valeur obligatoire d'une liste de choix. */
    static <T> T requis(String champ, String libelle, T valeur) throws ValidationException {
        if (valeur == null) {
            throw new ValidationException(champ, libelle + " est obligatoire.");
        }
        return valeur;
    }
}
