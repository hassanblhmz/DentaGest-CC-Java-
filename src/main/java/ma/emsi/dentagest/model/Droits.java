package ma.emsi.dentagest.model;

import static ma.emsi.dentagest.model.NiveauAcces.AUCUN;
import static ma.emsi.dentagest.model.NiveauAcces.COMPLET;
import static ma.emsi.dentagest.model.NiveauAcces.CONSULTATION;
import static ma.emsi.dentagest.model.NiveauAcces.IMPRESSION;
import static ma.emsi.dentagest.model.NiveauAcces.PERSONNEL;

import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Matrice des droits d'accès : pour chaque profil, le niveau d'accès à chaque
 * fonctionnalité. C'est la traduction directe du tableau de la section 4 du
 * cahier des charges ; toute l'application (menus et services) s'y réfère.
 *
 * <p>La matrice est une {@code Map<Profil, Map<Fonctionnalite, NiveauAcces>>}
 * construite une seule fois et non modifiable.</p>
 */
public final class Droits {

    private static final Map<Profil, Map<Fonctionnalite, NiveauAcces>> MATRICE = construire();

    private Droits() {
        // classe utilitaire : pas d'instance
    }

    private static Map<Profil, Map<Fonctionnalite, NiveauAcces>> construire() {
        Map<Profil, Map<Fonctionnalite, NiveauAcces>> matrice = new EnumMap<>(Profil.class);
        for (Profil profil : Profil.values()) {
            matrice.put(profil, new EnumMap<>(Fonctionnalite.class));
        }
        //                                              Administrateur  Dentiste      Secrétaire
        ligne(matrice, Fonctionnalite.UTILISATEURS,       COMPLET,        AUCUN,        AUCUN);
        ligne(matrice, Fonctionnalite.PATIENTS,           CONSULTATION,   COMPLET,      COMPLET);
        ligne(matrice, Fonctionnalite.HISTORIQUE_MEDICAL, AUCUN,          COMPLET,      AUCUN);
        ligne(matrice, Fonctionnalite.RENDEZ_VOUS,        CONSULTATION,   PERSONNEL,    COMPLET);
        ligne(matrice, Fonctionnalite.CONSULTATIONS,      AUCUN,          COMPLET,      AUCUN);
        ligne(matrice, Fonctionnalite.DOCUMENTS,          AUCUN,          COMPLET,      IMPRESSION);
        ligne(matrice, Fonctionnalite.FACTURATION,        CONSULTATION,   CONSULTATION, COMPLET);
        ligne(matrice, Fonctionnalite.CATALOGUE_ACTES,    COMPLET,        CONSULTATION, AUCUN);
        ligne(matrice, Fonctionnalite.TABLEAU_DE_BORD,    COMPLET,        PERSONNEL,    AUCUN);

        // On fige la matrice : personne ne doit pouvoir modifier les droits à l'exécution.
        matrice.replaceAll((profil, droits) -> Collections.unmodifiableMap(droits));
        return Collections.unmodifiableMap(matrice);
    }

    private static void ligne(Map<Profil, Map<Fonctionnalite, NiveauAcces>> matrice, Fonctionnalite fonctionnalite,
                              NiveauAcces administrateur, NiveauAcces dentiste, NiveauAcces secretaire) {
        matrice.get(Profil.ADMINISTRATEUR).put(fonctionnalite, administrateur);
        matrice.get(Profil.DENTISTE).put(fonctionnalite, dentiste);
        matrice.get(Profil.SECRETAIRE).put(fonctionnalite, secretaire);
    }

    /** Niveau d'accès du profil à la fonctionnalité (jamais {@code null}). */
    public static NiveauAcces niveau(Profil profil, Fonctionnalite fonctionnalite) {
        if (profil == null || fonctionnalite == null) {
            return AUCUN;
        }
        return MATRICE.get(profil).getOrDefault(fonctionnalite, AUCUN);
    }

    /** Fonctionnalités accessibles au profil, dans l'ordre du cahier des charges. */
    public static List<Fonctionnalite> fonctionnalitesAccessibles(Profil profil) {
        if (profil == null) {
            return List.of();
        }
        return MATRICE.get(profil).entrySet().stream()
                .filter(entree -> entree.getValue().estAutorise())
                .map(Map.Entry::getKey)
                .toList();
    }
}
