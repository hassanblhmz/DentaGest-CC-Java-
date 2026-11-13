package ma.emsi.dentagest.util;

import org.mindrot.jbcrypt.BCrypt;

/**
 * Hachage et vérification des mots de passe avec BCrypt (RG-08 : les mots de
 * passe ne sont jamais stockés en clair).
 *
 * <p>BCrypt génère un sel aléatoire pour chaque mot de passe et l'inclut
 * dans l'empreinte : deux utilisateurs ayant le même mot de passe n'ont pas
 * la même empreinte. L'algorithme est volontairement lent (le « coût »), ce
 * qui freine les attaques par force brute.</p>
 */
public final class MotDePasseUtil {

    /** Coût BCrypt par défaut : 2^10 itérations. */
    public static final int COUT_PAR_DEFAUT = 10;

    private MotDePasseUtil() {
        // classe utilitaire : pas d'instance
    }

    /** Calcule l'empreinte BCrypt d'un mot de passe avec le coût par défaut. */
    public static String hacher(String motDePasse) {
        return hacher(motDePasse, COUT_PAR_DEFAUT);
    }

    /**
     * Calcule l'empreinte BCrypt d'un mot de passe.
     *
     * @param cout coût BCrypt, entre 4 et 31 (un coût faible n'est acceptable que pour les tests)
     */
    public static String hacher(String motDePasse, int cout) {
        if (motDePasse == null) {
            throw new IllegalArgumentException("Le mot de passe est obligatoire.");
        }
        return BCrypt.hashpw(motDePasse, BCrypt.gensalt(cout));
    }

    /**
     * Vérifie qu'un mot de passe correspond à une empreinte.
     *
     * @return {@code false} si le mot de passe est faux, mais aussi si
     *         l'empreinte est absente ou n'est pas une empreinte BCrypt valide
     */
    public static boolean verifier(String motDePasse, String empreinte) {
        if (motDePasse == null || empreinte == null || empreinte.isBlank()) {
            return false;
        }
        try {
            return BCrypt.checkpw(motDePasse, empreinte);
        } catch (RuntimeException e) {
            // empreinte mal formée : on refuse au lieu de faire échouer l'appelant
            return false;
        }
    }
}
