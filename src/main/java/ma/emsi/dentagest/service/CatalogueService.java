package ma.emsi.dentagest.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

import ma.emsi.dentagest.dao.ActeDao;
import ma.emsi.dentagest.dao.GestionnaireTransactions;
import ma.emsi.dentagest.exception.ContrainteUniciteException;
import ma.emsi.dentagest.exception.EntiteIntrouvableException;
import ma.emsi.dentagest.exception.MetierException;
import ma.emsi.dentagest.exception.ValidationException;
import ma.emsi.dentagest.model.Acte;
import ma.emsi.dentagest.model.Fonctionnalite;
import ma.emsi.dentagest.util.Textes;

/**
 * Catalogue des actes et des tarifs (EF-16) : géré par l'administrateur,
 * consulté par le dentiste.
 *
 * <p>RG-04 : modifier un tarif ne change ni les actes déjà réalisés ni les
 * factures existantes, qui conservent le prix appliqué au moment de l'acte.
 * Un acte n'est jamais supprimé : il est désactivé et ne peut plus être
 * choisi pour une nouvelle consultation.</p>
 */
public class CatalogueService {

    /** Code : 2 à 10 lettres majuscules ou chiffres (DET, EXTC, RX…). */
    private static final Pattern FORMAT_CODE = Pattern.compile("[A-Z0-9]{2,10}");
    private static final int LONGUEUR_MAX_LIBELLE = 120;
    private static final BigDecimal TARIF_MAXIMAL = new BigDecimal("99999999.99");

    /** Tri du catalogue : par libellé. */
    public static final Comparator<Acte> PAR_LIBELLE =
            Comparator.comparing(Acte::getLibelle, String.CASE_INSENSITIVE_ORDER).thenComparing(Acte::getCode);

    private final ActeDao acteDao;
    private final Session session;
    private final GestionnaireTransactions transactions;

    public CatalogueService(ActeDao acteDao, Session session, GestionnaireTransactions transactions) {
        this.acteDao = Objects.requireNonNull(acteDao, "acteDao");
        this.session = Objects.requireNonNull(session, "session");
        this.transactions = Objects.requireNonNull(transactions, "transactions");
    }

    /**
     * Liste le catalogue, trié par libellé.
     *
     * @param inclureInactifs {@code true} pour inclure les actes retirés du catalogue
     */
    public List<Acte> lister(boolean inclureInactifs) throws MetierException {
        session.exigerAcces(Fonctionnalite.CATALOGUE_ACTES);
        return actes(inclureInactifs);
    }

    /**
     * Actes actifs proposés lors de la saisie d'une consultation. Réservé à
     * ceux qui saisissent les consultations.
     */
    public List<Acte> actesProposes() throws MetierException {
        session.exigerAcces(Fonctionnalite.CONSULTATIONS);
        return actes(false);
    }

    private List<Acte> actes(boolean inclureInactifs) {
        return acteDao.trouverTous().stream()
                .filter(acte -> inclureInactifs || acte.isActif())
                .sorted(PAR_LIBELLE)
                .toList();
    }

    /** Ajoute un acte au catalogue. */
    public Acte creer(String code, String libelle, BigDecimal tarif) throws MetierException {
        session.exigerEcriture(Fonctionnalite.CATALOGUE_ACTES);
        String codeNormalise = controlerCode(code);
        Acte acte = new Acte(codeNormalise, controlerLibelle(libelle), controlerTarif(tarif));
        try {
            return transactions.enTransaction(() -> {
                if (acteDao.trouverParId(codeNormalise).isPresent()) {
                    throw codeDejaUtilise(codeNormalise);
                }
                acteDao.creer(acte);
                return acte;
            });
        } catch (ContrainteUniciteException e) {
            throw codeDejaUtilise(codeNormalise);
        }
    }

    /** Modifie le libellé et le tarif d'un acte (RG-04 : sans effet sur les actes déjà réalisés). */
    public Acte modifier(String code, String libelle, BigDecimal tarif) throws MetierException {
        session.exigerEcriture(Fonctionnalite.CATALOGUE_ACTES);
        String nouveauLibelle = controlerLibelle(libelle);
        BigDecimal nouveauTarif = controlerTarif(tarif);
        return transactions.enTransaction(() -> {
            Acte acte = charger(code);
            acte.setLibelle(nouveauLibelle);
            acte.setTarif(nouveauTarif);
            acteDao.modifier(acte);
            return acte;
        });
    }

    /** Retire un acte du catalogue, ou l'y remet. */
    public void definirActif(String code, boolean actif) throws MetierException {
        session.exigerEcriture(Fonctionnalite.CATALOGUE_ACTES);
        transactions.enTransactionSansResultat(() -> {
            Acte acte = charger(code);
            acte.setActif(actif);
            acteDao.modifier(acte);
        });
    }

    private Acte charger(String code) throws EntiteIntrouvableException {
        return acteDao.trouverParId(code).orElseThrow(() -> new EntiteIntrouvableException(
                "Cet acte n'existe plus dans le catalogue."));
    }

    private static String controlerCode(String code) throws ValidationException {
        String saisi = Textes.nettoyer(code);
        if (saisi == null) {
            throw new ValidationException("code", "Le code est obligatoire.");
        }
        String normalise = saisi.toUpperCase(Locale.ROOT);
        if (!FORMAT_CODE.matcher(normalise).matches()) {
            throw new ValidationException("code", "Le code doit contenir de 2 à 10 lettres sans accent ou chiffres, "
                    + "par exemple DET.");
        }
        return normalise;
    }

    private static String controlerLibelle(String libelle) throws ValidationException {
        return Controles.obligatoire("libelle", "Le libellé", libelle, LONGUEUR_MAX_LIBELLE);
    }

    private static BigDecimal controlerTarif(BigDecimal tarif) throws ValidationException {
        Controles.requis("tarif", "Le tarif", tarif);
        if (tarif.signum() < 0) {
            throw new ValidationException("tarif", "Le tarif ne peut pas être négatif.");
        }
        if (tarif.compareTo(TARIF_MAXIMAL) > 0) {
            throw new ValidationException("tarif", "Le tarif est trop élevé.");
        }
        if (tarif.stripTrailingZeros().scale() > 2) {
            throw new ValidationException("tarif", "Le tarif ne peut pas avoir plus de deux décimales.");
        }
        return tarif.setScale(2, RoundingMode.UNNECESSARY);
    }

    private static ValidationException codeDejaUtilise(String code) {
        return new ValidationException("code", "Le code « " + code + " » est déjà utilisé dans le catalogue.");
    }
}
