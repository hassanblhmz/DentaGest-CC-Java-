package ma.emsi.dentagest.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

import ma.emsi.dentagest.dao.ConsultationDao;
import ma.emsi.dentagest.dao.FactureDao;
import ma.emsi.dentagest.dao.GestionnaireTransactions;
import ma.emsi.dentagest.dao.PaiementDao;
import ma.emsi.dentagest.dao.SequenceDao;
import ma.emsi.dentagest.exception.ContrainteUniciteException;
import ma.emsi.dentagest.exception.EntiteIntrouvableException;
import ma.emsi.dentagest.exception.MetierException;
import ma.emsi.dentagest.exception.PaiementInvalideException;
import ma.emsi.dentagest.exception.ValidationException;
import ma.emsi.dentagest.model.Consultation;
import ma.emsi.dentagest.model.EtatCaisse;
import ma.emsi.dentagest.model.Facture;
import ma.emsi.dentagest.model.Fonctionnalite;
import ma.emsi.dentagest.model.ModePaiement;
import ma.emsi.dentagest.model.Paiement;
import ma.emsi.dentagest.model.StatutFacture;
import ma.emsi.dentagest.model.Utilisateur;
import ma.emsi.dentagest.util.ExportCsv;
import ma.emsi.dentagest.util.Formats;
import ma.emsi.dentagest.util.GenerateurPdf;

/**
 * Facturation et caisse (module M5, EF-17 à EF-20) : gérées par la
 * secrétaire, consultées par l'administrateur et le dentiste.
 *
 * <ul>
 *   <li>RG-05 : le montant d'une facture est la somme des prix de ses actes ;</li>
 *   <li>RG-06 : un paiement est strictement positif et ne dépasse pas le reste
 *       à payer ; la facture est soldée quand il ne reste rien à payer ;</li>
 *   <li>fiabilité : une facture et son premier paiement sont enregistrés dans
 *       une même transaction JDBC, de même qu'un paiement et le nouveau
 *       statut de sa facture.</li>
 * </ul>
 */
public class FacturationService {

    private final FactureDao factureDao;
    private final PaiementDao paiementDao;
    private final ConsultationDao consultationDao;
    private final SequenceDao sequenceDao;
    private final Session session;
    private final GestionnaireTransactions transactions;
    private final Clock horloge;

    public FacturationService(FactureDao factureDao, PaiementDao paiementDao, ConsultationDao consultationDao,
                              SequenceDao sequenceDao, Session session, GestionnaireTransactions transactions,
                              Clock horloge) {
        this.factureDao = Objects.requireNonNull(factureDao, "factureDao");
        this.paiementDao = Objects.requireNonNull(paiementDao, "paiementDao");
        this.consultationDao = Objects.requireNonNull(consultationDao, "consultationDao");
        this.sequenceDao = Objects.requireNonNull(sequenceDao, "sequenceDao");
        this.session = Objects.requireNonNull(session, "session");
        this.transactions = Objects.requireNonNull(transactions, "transactions");
        this.horloge = Objects.requireNonNull(horloge, "horloge");
    }

    /** Vrai si l'utilisateur connecté peut facturer et encaisser (et pas seulement consulter). */
    public boolean peutEncaisser() {
        Utilisateur utilisateur = session.getUtilisateur();
        return utilisateur != null && utilisateur.niveau(Fonctionnalite.FACTURATION).permetEcriture();
    }

    // ------------------------------------------------------------------
    //  Consultation
    // ------------------------------------------------------------------

    /** Factures datées des jours {@code du} à {@code au} inclus, de la plus récente à la plus ancienne. */
    public List<Facture> lister(LocalDate du, LocalDate au) throws MetierException {
        session.exigerAcces(Fonctionnalite.FACTURATION);
        return factureDao.trouverEntre(du, au);
    }

    /** Factures impayées ou partiellement payées, de la plus ancienne à la plus récente (EF-19). */
    public List<Facture> listerNonSoldees() throws MetierException {
        session.exigerAcces(Fonctionnalite.FACTURATION);
        return factureDao.trouverNonSoldees();
    }

    /** Montant total restant à encaisser sur les factures non soldées. */
    public static BigDecimal totalRestantDu(List<Facture> factures) {
        return factures.stream().map(Facture::getResteAPayer).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /**
     * Facture avec le détail de sa consultation (actes et prix). Les
     * observations médicales sont retirées pour les profils qui n'y ont pas
     * accès.
     */
    public Facture detail(int id) throws MetierException {
        Utilisateur utilisateur = session.exigerConnexion();
        session.exigerAcces(Fonctionnalite.FACTURATION);
        Facture facture = chargerFacture(id);
        consultationDao.trouverParId(facture.getConsultation().getId())
                .map(consultation -> Confidentialite.proteger(consultation, utilisateur))
                .ifPresent(facture::setConsultation);
        return facture;
    }

    /** Consultations qui ont des actes et pas encore de facture, de la plus ancienne à la plus récente. */
    public List<Consultation> aFacturer() throws MetierException {
        Utilisateur utilisateur = session.exigerConnexion();
        session.exigerAcces(Fonctionnalite.FACTURATION);
        return consultationDao.trouverSansFacture().stream()
                .map(consultation -> Confidentialite.proteger(consultation, utilisateur))
                .toList();
    }

    // ------------------------------------------------------------------
    //  Facturation et paiements (EF-17, EF-18)
    // ------------------------------------------------------------------

    /**
     * Génère la facture d'une consultation (EF-17). Son montant est calculé à
     * partir des prix appliqués des actes (RG-05) et son numéro
     * (FAC-2026-0009) est attribué dans la transaction.
     *
     * @param paiementInitial montant réglé tout de suite, ou {@code null} : il est enregistré dans la même
     *                        transaction que la facture
     * @param mode            mode du paiement initial (ignoré sans paiement initial)
     */
    public Facture facturer(int consultationId, BigDecimal paiementInitial, ModePaiement mode)
            throws MetierException {
        session.exigerEcriture(Fonctionnalite.FACTURATION);
        if (paiementInitial != null) {
            Controles.requis("mode", "Le mode de paiement", mode);
        }
        try {
            return transactions.enTransaction(() -> {
                Consultation consultation = consultationDao.trouverParId(consultationId).orElseThrow(
                        () -> new EntiteIntrouvableException("Cette consultation n'existe plus."));
                if (consultation.getActes().isEmpty()) {
                    throw new ValidationException("Cette consultation n'a aucun acte : il n'y a rien à facturer.");
                }
                if (factureDao.trouverParConsultation(consultationId).isPresent()) {
                    throw dejaFacturee();
                }
                LocalDate aujourdhui = LocalDate.now(horloge);
                Facture facture = new Facture();
                facture.setConsultation(consultation);
                facture.setDate(aujourdhui);
                facture.setMontantTotal(consultation.getMontantTotal());
                facture.setStatut(StatutFacture.IMPAYEE);
                facture.setNumero(numeroFacture(aujourdhui.getYear(),
                        sequenceDao.prochaineValeur(SequenceDao.cleFacture(aujourdhui.getYear()))));
                factureDao.creer(facture);

                if (paiementInitial != null && paiementInitial.signum() != 0) {
                    encaisser(facture, paiementInitial, mode);
                }
                return facture;
            });
        } catch (ContrainteUniciteException e) {
            // un autre poste a facturé la même consultation au même moment
            throw dejaFacturee();
        }
    }

    /**
     * Enregistre un paiement (EF-18). La facture est verrouillée pendant la
     * transaction : deux paiements simultanés ne peuvent pas dépasser
     * ensemble le reste à payer (RG-06).
     *
     * @return la facture à jour, avec le nouveau paiement et son nouveau statut
     * @throws PaiementInvalideException si le montant est nul, négatif ou supérieur au reste à payer
     */
    public Facture enregistrerPaiement(int factureId, BigDecimal montant, ModePaiement mode) throws MetierException {
        session.exigerEcriture(Fonctionnalite.FACTURATION);
        Controles.requis("montant", "Le montant", montant);
        Controles.requis("mode", "Le mode de paiement", mode);
        return transactions.enTransaction(() -> {
            factureDao.verrouiller(factureId);
            Facture facture = chargerFacture(factureId);
            encaisser(facture, montant, mode);
            return facture;
        });
    }

    /** RG-06 : contrôle le montant, enregistre le paiement et met à jour le statut de la facture. */
    private void encaisser(Facture facture, BigDecimal montant, ModePaiement mode) throws PaiementInvalideException {
        if (montant.signum() <= 0) {
            throw new PaiementInvalideException("Le montant d'un paiement doit être strictement positif.");
        }
        if (facture.estSoldee()) {
            throw new PaiementInvalideException("La facture " + facture.getNumero() + " est déjà soldée.");
        }
        if (montant.compareTo(facture.getResteAPayer()) > 0) {
            throw new PaiementInvalideException("Le paiement de " + Formats.montant(montant)
                    + " dépasse le reste à payer de la facture " + facture.getNumero() + " ("
                    + Formats.montant(facture.getResteAPayer()) + ").");
        }
        Paiement paiement = new Paiement(LocalDateTime.now(horloge), montant, mode);
        facture.ajouterPaiement(paiement);
        paiementDao.creer(paiement);
        factureDao.modifierStatut(facture.getId(), facture.getStatut());
    }

    // ------------------------------------------------------------------
    //  Caisse (EF-20)
    // ------------------------------------------------------------------

    /** État de caisse d'une journée : total encaissé par mode de paiement. */
    public EtatCaisse etatDeCaisse(LocalDate jour) throws MetierException {
        session.exigerAcces(Fonctionnalite.FACTURATION);
        return EtatCaisse.calculer(jour, paiementDao.trouverEntre(jour.atStartOfDay(), jour.plusDays(1).atStartOfDay()));
    }

    // ------------------------------------------------------------------
    //  Documents (EF-20, EF-23, EF-27)
    // ------------------------------------------------------------------

    /** Facture au format PDF (EF-23). */
    public byte[] pdfFacture(int id) throws MetierException {
        Facture facture = detail(id);
        return GenerateurPdf.facture(facture, facture.getConsultation());
    }

    /** État de caisse de la journée au format PDF. */
    public byte[] pdfEtatDeCaisse(LocalDate jour) throws MetierException {
        return GenerateurPdf.etatCaisse(etatDeCaisse(jour));
    }

    /** Liste de factures au format CSV (EF-27). */
    public byte[] csv(List<Facture> factures) throws MetierException {
        session.exigerAcces(Fonctionnalite.FACTURATION);
        return ExportCsv.exporter(factures, List.of(
                ExportCsv.colonne("Numéro", Facture::getNumero),
                ExportCsv.colonne("Date", facture -> Formats.date(facture.getDate())),
                ExportCsv.colonne("N° dossier", facture -> facture.getConsultation().getPatient().getNumeroDossier()),
                ExportCsv.colonne("Patient", facture -> facture.getConsultation().getPatient().getNomComplet()),
                ExportCsv.colonne("Praticien", facture -> facture.getConsultation().getDentiste().getNomComplet()),
                ExportCsv.colonne("Montant (DH)", facture -> Formats.montantCsv(facture.getMontantTotal())),
                ExportCsv.colonne("Payé (DH)", facture -> Formats.montantCsv(facture.getMontantPaye())),
                ExportCsv.colonne("Reste (DH)", facture -> Formats.montantCsv(facture.getResteAPayer())),
                ExportCsv.colonne("Statut", facture -> facture.getStatut().getLibelle())));
    }

    // ------------------------------------------------------------------

    /** Numéro de facture : année et rang sur quatre chiffres, FAC-2026-0009. */
    static String numeroFacture(int annee, int rang) {
        return String.format("FAC-%d-%04d", annee, rang);
    }

    private Facture chargerFacture(int id) throws EntiteIntrouvableException {
        return factureDao.trouverParId(id).orElseThrow(() -> new EntiteIntrouvableException(
                "Cette facture n'existe plus. Actualisez la liste."));
    }

    private static ValidationException dejaFacturee() {
        return new ValidationException("Cette consultation a déjà été facturée.");
    }
}
