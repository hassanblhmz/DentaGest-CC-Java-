package ma.emsi.dentagest.service;

import java.util.Comparator;
import java.util.function.Predicate;

import ma.emsi.dentagest.model.Patient;
import ma.emsi.dentagest.model.Sexe;
import ma.emsi.dentagest.util.Textes;

/**
 * Filtres ({@link Predicate}) et tris ({@link Comparator}) de la liste des
 * patients (EF-05). Les filtres se combinent avec {@code and} :
 *
 * <pre>{@code
 * Predicate<Patient> filtre = FiltresPatient.contient("bennis")
 *         .and(FiltresPatient.deSexe(Sexe.MASCULIN))
 *         .and(FiltresPatient.nonArchives());
 * }</pre>
 */
public final class FiltresPatient {

    /** Tri alphabétique : nom, prénom, puis numéro de dossier. */
    public static final Comparator<Patient> PAR_NOM =
            Comparator.comparing(Patient::getNom, String.CASE_INSENSITIVE_ORDER)
                    .thenComparing(Patient::getPrenom, String.CASE_INSENSITIVE_ORDER)
                    .thenComparing(Patient::getNumeroDossier, Comparator.nullsLast(Comparator.naturalOrder()));

    /** Tri par numéro de dossier, c'est-à-dire par ordre d'inscription au cabinet. */
    public static final Comparator<Patient> PAR_NUMERO =
            Comparator.comparing(Patient::getNumeroDossier, Comparator.nullsLast(Comparator.naturalOrder()));

    private FiltresPatient() {
        // classe utilitaire : pas d'instance
    }

    public static Predicate<Patient> tous() {
        return patient -> true;
    }

    /**
     * Patients dont le nom, le prénom, le CIN, le téléphone ou le numéro de
     * dossier contient le texte, sans tenir compte de la casse, des accents
     * ni des espaces du téléphone. « Fatima El Amrani » et « el amrani
     * fatima » trouvent la même patiente. La recherche dans le téléphone ne
     * se fait que si le texte ne contient pas de lettre : « bk234 » cherche
     * une CIN, pas un numéro contenant 234.
     */
    public static Predicate<Patient> contient(String texte) {
        if (Textes.estVide(texte)) {
            return tous();
        }
        String chiffres = texte.chars().anyMatch(Character::isLetter) ? "" : texte.replaceAll("[^0-9]", "");
        return patient -> Textes.contient(patient.getNomComplet(), texte)
                || Textes.contient(patient.getNom() + " " + patient.getPrenom(), texte)
                || Textes.contient(patient.getCin(), texte)
                || Textes.contient(patient.getNumeroDossier(), texte)
                || (chiffres.length() >= 3 && patient.getTelephone() != null
                        && patient.getTelephone().replaceAll("[^0-9]", "").contains(chiffres));
    }

    /** Patients du sexe donné ; {@code null} accepte les deux. */
    public static Predicate<Patient> deSexe(Sexe sexe) {
        return sexe == null ? tous() : patient -> patient.getSexe() == sexe;
    }

    /** Dossiers actifs (non archivés). */
    public static Predicate<Patient> nonArchives() {
        return patient -> !patient.isArchive();
    }
}
