package ma.emsi.dentagest.service;

import java.nio.charset.StandardCharsets;

import ma.emsi.dentagest.exception.ValidationException;

/**
 * Règles de composition d'un mot de passe : au moins 8 caractères, dont au
 * moins une lettre et un chiffre.
 */
public final class PolitiqueMotDePasse {

    /** Longueur minimale, en caractères. */
    public static final int LONGUEUR_MINIMALE = 8;

    /** BCrypt ne prend en compte que les 72 premiers octets du mot de passe. */
    private static final int LONGUEUR_MAXIMALE_OCTETS = 72;

    /** Rappel de la règle, affiché sous les champs de saisie. */
    public static final String DESCRIPTION =
            "Au moins " + LONGUEUR_MINIMALE + " caractères, dont une lettre et un chiffre.";

    private PolitiqueMotDePasse() {
        // classe utilitaire : pas d'instance
    }

    /**
     * Vérifie qu'un nouveau mot de passe respecte les règles et qu'il a été
     * saisi deux fois à l'identique.
     *
     * @throws ValidationException avec le champ « motDePasse » ou « confirmation »
     */
    public static void valider(String motDePasse, String confirmation) throws ValidationException {
        if (motDePasse == null || motDePasse.isEmpty()) {
            throw new ValidationException("motDePasse", "Le mot de passe est obligatoire.");
        }
        if (motDePasse.length() < LONGUEUR_MINIMALE) {
            throw new ValidationException("motDePasse",
                    "Le mot de passe doit contenir au moins " + LONGUEUR_MINIMALE + " caractères.");
        }
        if (motDePasse.getBytes(StandardCharsets.UTF_8).length > LONGUEUR_MAXIMALE_OCTETS) {
            throw new ValidationException("motDePasse", "Le mot de passe est trop long.");
        }
        boolean contientLettre = motDePasse.chars().anyMatch(Character::isLetter);
        boolean contientChiffre = motDePasse.chars().anyMatch(Character::isDigit);
        if (!contientLettre || !contientChiffre) {
            throw new ValidationException("motDePasse",
                    "Le mot de passe doit contenir au moins une lettre et un chiffre.");
        }
        if (!motDePasse.equals(confirmation)) {
            throw new ValidationException("confirmation", "La confirmation ne correspond pas au mot de passe.");
        }
    }
}
