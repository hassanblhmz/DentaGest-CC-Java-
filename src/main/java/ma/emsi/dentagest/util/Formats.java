package ma.emsi.dentagest.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.Locale;

import ma.emsi.dentagest.exception.ValidationException;

/**
 * Formats d'affichage et de saisie communs à l'interface, aux documents PDF
 * et aux exports CSV : dates à la française, heures, montants en dirhams.
 */
public final class Formats {

    /** Date courte : 09/12/2026. */
    public static final DateTimeFormatter DATE =
            DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT);
    /** Heure : 14:30. */
    public static final DateTimeFormatter HEURE =
            DateTimeFormatter.ofPattern("HH:mm").withResolverStyle(ResolverStyle.STRICT);
    /** Date et heure : 09/12/2026 14:30. */
    public static final DateTimeFormatter DATE_HEURE = DateTimeFormatter.ofPattern("dd/MM/uuuu HH:mm");
    /** Date longue : mercredi 9 décembre 2026. */
    public static final DateTimeFormatter DATE_LONGUE = DateTimeFormatter.ofPattern("EEEE d MMMM uuuu", Locale.FRENCH);
    /** Jour abrégé de l'agenda : lun. 07/12. */
    public static final DateTimeFormatter JOUR_COURT = DateTimeFormatter.ofPattern("EEE dd/MM", Locale.FRENCH);
    /** Mois : décembre 2026. */
    public static final DateTimeFormatter MOIS = DateTimeFormatter.ofPattern("MMMM uuuu", Locale.FRENCH);

    private Formats() {
        // classe utilitaire : pas d'instance
    }

    public static String date(LocalDate date) {
        return date == null ? "" : date.format(DATE);
    }

    public static String date(LocalDateTime dateHeure) {
        return dateHeure == null ? "" : dateHeure.format(DATE);
    }

    public static String heure(LocalDateTime dateHeure) {
        return dateHeure == null ? "" : dateHeure.format(HEURE);
    }

    public static String dateHeure(LocalDateTime dateHeure) {
        return dateHeure == null ? "" : dateHeure.format(DATE_HEURE);
    }

    /** Date longue avec une majuscule initiale : « Mercredi 9 décembre 2026 ». */
    public static String dateLongue(LocalDate date) {
        return majusculeInitiale(date.format(DATE_LONGUE));
    }

    public static String majusculeInitiale(String texte) {
        return texte == null || texte.isEmpty() ? "" : texte.substring(0, 1).toUpperCase(Locale.FRENCH)
                + texte.substring(1);
    }

    /**
     * Montant en dirhams : « 1 200,00 DH ». Les espaces insécables du format
     * français sont remplacées par des espaces ordinaires : certaines polices
     * des PDF ne les contiennent pas.
     */
    public static String montant(BigDecimal montant) {
        return nombre(montant) + " DH";
    }

    /** Montant sans unité : « 1 200,00 ». */
    public static String nombre(BigDecimal montant) {
        NumberFormat format = NumberFormat.getNumberInstance(Locale.FRANCE);
        format.setMinimumFractionDigits(2);
        format.setMaximumFractionDigits(2);
        BigDecimal valeur = montant == null ? BigDecimal.ZERO : montant;
        return format.format(valeur).replace('\u202F', ' ').replace('\u00A0', ' ');
    }

    /** Montant pour un export CSV : deux décimales, virgule décimale, sans séparateur de milliers. */
    public static String montantCsv(BigDecimal montant) {
        BigDecimal valeur = montant == null ? BigDecimal.ZERO : montant;
        return valeur.setScale(2, RoundingMode.HALF_UP).toPlainString().replace('.', ',');
    }

    // ------------------------------------------------------------------
    //  Lecture des saisies
    // ------------------------------------------------------------------

    /**
     * Lit une date saisie au format jj/mm/aaaa.
     *
     * @param champ       nom du champ, repris par l'exception
     * @param libelle     libellé du champ pour le message (« La date de naissance »)
     * @param obligatoire si faux, un texte vide donne {@code null}
     * @throws ValidationException si la date est absente alors qu'obligatoire, ou mal écrite
     */
    public static LocalDate lireDate(String champ, String libelle, String texte, boolean obligatoire)
            throws ValidationException {
        String saisie = Textes.nettoyer(texte);
        if (saisie == null) {
            if (obligatoire) {
                throw new ValidationException(champ, libelle + " est obligatoire.");
            }
            return null;
        }
        try {
            return LocalDate.parse(saisie, DATE);
        } catch (DateTimeParseException e) {
            throw new ValidationException(champ, libelle + " doit être une date valide au format jj/mm/aaaa, "
                    + "par exemple 25/03/1990.");
        }
    }

    /** Lit une heure saisie au format hh:mm (« 9:30 » est accepté). */
    public static LocalTime lireHeure(String champ, String texte) throws ValidationException {
        String saisie = Textes.nettoyer(texte);
        if (saisie == null) {
            throw new ValidationException(champ, "L'heure est obligatoire.");
        }
        saisie = saisie.replace('h', ':').replace('H', ':');
        if (saisie.matches("\\d:\\d\\d")) {
            saisie = "0" + saisie;
        }
        try {
            return LocalTime.parse(saisie, HEURE);
        } catch (DateTimeParseException e) {
            throw new ValidationException(champ, "L'heure doit être au format hh:mm, par exemple 14:30.");
        }
    }

    /**
     * Lit un montant saisi avec une virgule ou un point décimal (« 1200,50 »,
     * « 1 200.50 »).
     */
    public static BigDecimal lireMontant(String champ, String libelle, String texte) throws ValidationException {
        String saisie = Textes.nettoyer(texte);
        if (saisie == null) {
            throw new ValidationException(champ, libelle + " est obligatoire.");
        }
        String normalise = saisie.replace(" ", "").replace("\u00A0", "").replace("\u202F", "")
                .replace(',', '.').replaceAll("(?i)dh$", "");
        try {
            BigDecimal valeur = new BigDecimal(normalise);
            if (valeur.scale() > 2) {
                throw new ValidationException(champ, libelle + " ne peut pas avoir plus de deux décimales.");
            }
            return valeur.setScale(2, RoundingMode.UNNECESSARY);
        } catch (NumberFormatException | ArithmeticException e) {
            throw new ValidationException(champ, libelle + " doit être un nombre, par exemple 250,00.");
        }
    }
}
