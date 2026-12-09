package ma.emsi.dentagest.service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

import ma.emsi.dentagest.dao.CertificatDao;
import ma.emsi.dentagest.dao.ConsultationDao;
import ma.emsi.dentagest.dao.GestionnaireTransactions;
import ma.emsi.dentagest.dao.OrdonnanceDao;
import ma.emsi.dentagest.exception.DroitInsuffisantException;
import ma.emsi.dentagest.exception.EntiteIntrouvableException;
import ma.emsi.dentagest.exception.MetierException;
import ma.emsi.dentagest.exception.ValidationException;
import ma.emsi.dentagest.model.Certificat;
import ma.emsi.dentagest.model.Consultation;
import ma.emsi.dentagest.model.DocumentMedical;
import ma.emsi.dentagest.model.Fonctionnalite;
import ma.emsi.dentagest.model.Ordonnance;
import ma.emsi.dentagest.model.Utilisateur;
import ma.emsi.dentagest.util.GenerateurPdf;

/**
 * Ordonnances et certificats médicaux (module M6, EF-21 à EF-23).
 *
 * <p>Le dentiste rédige les documents de ses propres consultations ; la
 * secrétaire (accès « impression ») peut seulement les lister et les
 * imprimer ou les exporter en PDF.</p>
 */
public class DocumentService {

    /** Nombre de documents affichés par défaut dans la liste. */
    public static final int NOMBRE_RECENTS = 200;
    /** Durée maximale d'un repos prescrit par certificat, en jours. */
    public static final int REPOS_MAXIMAL_JOURS = 90;

    private static final int LONGUEUR_MAX_CONTENU = 4000;

    /** Ordre d'affichage : du plus récent au plus ancien. */
    private static final Comparator<DocumentMedical> PLUS_RECENT_D_ABORD =
            Comparator.comparing(DocumentMedical::getDate).thenComparing(DocumentMedical::getId).reversed();

    private final OrdonnanceDao ordonnanceDao;
    private final CertificatDao certificatDao;
    private final ConsultationDao consultationDao;
    private final Session session;
    private final GestionnaireTransactions transactions;
    private final Clock horloge;

    public DocumentService(OrdonnanceDao ordonnanceDao, CertificatDao certificatDao, ConsultationDao consultationDao,
                           Session session, GestionnaireTransactions transactions, Clock horloge) {
        this.ordonnanceDao = Objects.requireNonNull(ordonnanceDao, "ordonnanceDao");
        this.certificatDao = Objects.requireNonNull(certificatDao, "certificatDao");
        this.consultationDao = Objects.requireNonNull(consultationDao, "consultationDao");
        this.session = Objects.requireNonNull(session, "session");
        this.transactions = Objects.requireNonNull(transactions, "transactions");
        this.horloge = Objects.requireNonNull(horloge, "horloge");
    }

    /** Vrai si l'utilisateur connecté peut rédiger des documents (et pas seulement les imprimer). */
    public boolean peutRediger() {
        Utilisateur utilisateur = session.getUtilisateur();
        return utilisateur != null && utilisateur.niveau(Fonctionnalite.DOCUMENTS).permetEcriture();
    }

    // ------------------------------------------------------------------
    //  Consultation
    // ------------------------------------------------------------------

    /** Ordonnances et certificats les plus récents, mélangés, du plus récent au plus ancien. */
    public List<DocumentMedical> listerRecents() throws MetierException {
        Utilisateur utilisateur = session.exigerConnexion();
        session.exigerAcces(Fonctionnalite.DOCUMENTS);
        return Stream.concat(ordonnanceDao.trouverRecentes(NOMBRE_RECENTS).stream(),
                        certificatDao.trouverRecents(NOMBRE_RECENTS).stream())
                .sorted(PLUS_RECENT_D_ABORD)
                .limit(NOMBRE_RECENTS)
                .map(document -> proteger(document, utilisateur))
                .toList();
    }

    /** Documents d'un patient, du plus récent au plus ancien. */
    public List<DocumentMedical> parPatient(int patientId) throws MetierException {
        Utilisateur utilisateur = session.exigerConnexion();
        session.exigerAcces(Fonctionnalite.DOCUMENTS);
        return Stream.concat(ordonnanceDao.trouverParPatient(patientId).stream(),
                        certificatDao.trouverParPatient(patientId).stream())
                .sorted(PLUS_RECENT_D_ABORD)
                .map(document -> proteger(document, utilisateur))
                .toList();
    }

    /** Document au format PDF, prêt à être imprimé ou enregistré (EF-23). */
    public byte[] pdf(DocumentMedical document) throws MetierException {
        session.exigerAcces(Fonctionnalite.DOCUMENTS);
        if (document instanceof Ordonnance ordonnance) {
            return GenerateurPdf.ordonnance(chargerOrdonnance(ordonnance.getId()));
        }
        if (document instanceof Certificat certificat) {
            return GenerateurPdf.certificat(chargerCertificat(certificat.getId()));
        }
        throw new IllegalArgumentException("Type de document inconnu : " + document);
    }

    // ------------------------------------------------------------------
    //  Rédaction (EF-21, EF-22)
    // ------------------------------------------------------------------

    /** Rédige une ordonnance pour une consultation du dentiste connecté. */
    public Ordonnance creerOrdonnance(int consultationId, LocalDate date, String prescription) throws MetierException {
        session.exigerEcriture(Fonctionnalite.DOCUMENTS);
        String contenu = Controles.obligatoire("contenu", "La prescription", prescription, LONGUEUR_MAX_CONTENU);
        return transactions.enTransaction(() -> {
            Consultation consultation = consultationDuDentiste(consultationId);
            controlerDate(date, consultation);
            Ordonnance ordonnance = new Ordonnance();
            ordonnance.setConsultation(consultation);
            ordonnance.setDate(date);
            ordonnance.setContenu(contenu);
            ordonnanceDao.creer(ordonnance);
            return ordonnance;
        });
    }

    public Ordonnance modifierOrdonnance(int id, LocalDate date, String prescription) throws MetierException {
        session.exigerEcriture(Fonctionnalite.DOCUMENTS);
        String contenu = Controles.obligatoire("contenu", "La prescription", prescription, LONGUEUR_MAX_CONTENU);
        return transactions.enTransaction(() -> {
            Ordonnance ordonnance = chargerOrdonnance(id);
            exigerAuteur(ordonnance.getConsultation());
            controlerDate(date, ordonnance.getConsultation());
            ordonnance.setDate(date);
            ordonnance.setContenu(contenu);
            ordonnanceDao.modifier(ordonnance);
            return ordonnance;
        });
    }

    /** Établit un certificat médical (motif et durée de repos) pour une consultation du dentiste connecté. */
    public Certificat creerCertificat(int consultationId, LocalDate date, String motif, int dureeReposJours)
            throws MetierException {
        session.exigerEcriture(Fonctionnalite.DOCUMENTS);
        String contenu = Controles.obligatoire("contenu", "Le motif", motif, LONGUEUR_MAX_CONTENU);
        controlerDuree(dureeReposJours);
        return transactions.enTransaction(() -> {
            Consultation consultation = consultationDuDentiste(consultationId);
            controlerDate(date, consultation);
            Certificat certificat = new Certificat();
            certificat.setConsultation(consultation);
            certificat.setDate(date);
            certificat.setContenu(contenu);
            certificat.setDureeReposJours(dureeReposJours);
            certificatDao.creer(certificat);
            return certificat;
        });
    }

    public Certificat modifierCertificat(int id, LocalDate date, String motif, int dureeReposJours)
            throws MetierException {
        session.exigerEcriture(Fonctionnalite.DOCUMENTS);
        String contenu = Controles.obligatoire("contenu", "Le motif", motif, LONGUEUR_MAX_CONTENU);
        controlerDuree(dureeReposJours);
        return transactions.enTransaction(() -> {
            Certificat certificat = chargerCertificat(id);
            exigerAuteur(certificat.getConsultation());
            controlerDate(date, certificat.getConsultation());
            certificat.setDate(date);
            certificat.setContenu(contenu);
            certificat.setDureeReposJours(dureeReposJours);
            certificatDao.modifier(certificat);
            return certificat;
        });
    }

    // ------------------------------------------------------------------
    //  Contrôles
    // ------------------------------------------------------------------

    private Consultation consultationDuDentiste(int consultationId) throws MetierException {
        Consultation consultation = consultationDao.trouverParId(consultationId).orElseThrow(
                () -> new EntiteIntrouvableException("Cette consultation n'existe plus."));
        exigerAuteur(consultation);
        return consultation;
    }

    /** Seul le dentiste de la consultation rédige ses documents. */
    private void exigerAuteur(Consultation consultation) throws DroitInsuffisantException {
        if (!session.estUtilisateurConnecte(consultation.getDentiste().getId())) {
            throw new DroitInsuffisantException("Seul le dentiste qui a reçu le patient ("
                    + consultation.getDentiste().getNomComplet() + ") peut rédiger les documents de cette consultation.");
        }
    }

    /** Le document est daté entre le jour de la consultation et aujourd'hui. */
    private void controlerDate(LocalDate date, Consultation consultation) throws ValidationException {
        Controles.requis("date", "La date", date);
        if (date.isAfter(LocalDate.now(horloge))) {
            throw new ValidationException("date", "Le document ne peut pas être daté dans le futur.");
        }
        if (consultation.getDate() != null && date.isBefore(consultation.getDate().toLocalDate())) {
            throw new ValidationException("date", "Le document ne peut pas être antérieur à la consultation.");
        }
    }

    private static void controlerDuree(int dureeReposJours) throws ValidationException {
        if (dureeReposJours < 0 || dureeReposJours > REPOS_MAXIMAL_JOURS) {
            throw new ValidationException("duree", "La durée de repos doit être comprise entre 0 et "
                    + REPOS_MAXIMAL_JOURS + " jours.");
        }
    }

    private Ordonnance chargerOrdonnance(int id) throws EntiteIntrouvableException {
        return ordonnanceDao.trouverParId(id).orElseThrow(() -> new EntiteIntrouvableException(
                "Cette ordonnance n'existe plus. Actualisez la liste."));
    }

    private Certificat chargerCertificat(int id) throws EntiteIntrouvableException {
        return certificatDao.trouverParId(id).orElseThrow(() -> new EntiteIntrouvableException(
                "Ce certificat n'existe plus. Actualisez la liste."));
    }

    private static <D extends DocumentMedical> D proteger(D document, Utilisateur utilisateur) {
        Confidentialite.proteger(document.getConsultation(), utilisateur);
        return document;
    }
}
