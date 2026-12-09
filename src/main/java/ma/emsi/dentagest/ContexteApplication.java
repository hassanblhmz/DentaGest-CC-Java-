package ma.emsi.dentagest;

import java.time.Clock;

import ma.emsi.dentagest.dao.ActeDao;
import ma.emsi.dentagest.dao.CertificatDao;
import ma.emsi.dentagest.dao.ConsultationDao;
import ma.emsi.dentagest.dao.FactureDao;
import ma.emsi.dentagest.dao.GestionnaireTransactions;
import ma.emsi.dentagest.dao.OrdonnanceDao;
import ma.emsi.dentagest.dao.PaiementDao;
import ma.emsi.dentagest.dao.PatientDao;
import ma.emsi.dentagest.dao.RendezVousDao;
import ma.emsi.dentagest.dao.SequenceDao;
import ma.emsi.dentagest.dao.UtilisateurDao;
import ma.emsi.dentagest.dao.jdbc.ActeDaoJdbc;
import ma.emsi.dentagest.dao.jdbc.CertificatDaoJdbc;
import ma.emsi.dentagest.dao.jdbc.ConsultationDaoJdbc;
import ma.emsi.dentagest.dao.jdbc.FactureDaoJdbc;
import ma.emsi.dentagest.dao.jdbc.GestionnaireTransactionsJdbc;
import ma.emsi.dentagest.dao.jdbc.OrdonnanceDaoJdbc;
import ma.emsi.dentagest.dao.jdbc.PaiementDaoJdbc;
import ma.emsi.dentagest.dao.jdbc.PatientDaoJdbc;
import ma.emsi.dentagest.dao.jdbc.RendezVousDaoJdbc;
import ma.emsi.dentagest.dao.jdbc.SequenceDaoJdbc;
import ma.emsi.dentagest.dao.jdbc.UtilisateurDaoJdbc;
import ma.emsi.dentagest.model.HorairesCabinet;
import ma.emsi.dentagest.service.AuthentificationService;
import ma.emsi.dentagest.service.CatalogueService;
import ma.emsi.dentagest.service.ConsultationService;
import ma.emsi.dentagest.service.DocumentService;
import ma.emsi.dentagest.service.FacturationService;
import ma.emsi.dentagest.service.PatientService;
import ma.emsi.dentagest.service.RendezVousService;
import ma.emsi.dentagest.service.Session;
import ma.emsi.dentagest.service.TableauDeBordService;
import ma.emsi.dentagest.service.UtilisateurService;

/**
 * Assemble les couches de l'application : crée les DAO JDBC, la session et
 * les services, et les relie entre eux. C'est le seul endroit qui connaît
 * les implémentations concrètes ; l'interface ne manipule que les services.
 *
 * <p>Une seule instance est créée au démarrage (voir {@link App}) et passée
 * aux fenêtres.</p>
 */
public final class ContexteApplication {

    private final Session session = new Session();
    private final AuthentificationService authentification;
    private final UtilisateurService utilisateurs;
    private final PatientService patients;
    private final RendezVousService rendezVous;
    private final CatalogueService catalogue;
    private final ConsultationService consultations;
    private final FacturationService facturation;
    private final DocumentService documents;
    private final TableauDeBordService tableauDeBord;

    public ContexteApplication() {
        Clock horloge = Clock.systemDefaultZone();
        GestionnaireTransactions transactions = new GestionnaireTransactionsJdbc();

        UtilisateurDao utilisateurDao = new UtilisateurDaoJdbc();
        PatientDao patientDao = new PatientDaoJdbc();
        RendezVousDao rendezVousDao = new RendezVousDaoJdbc();
        ActeDao acteDao = new ActeDaoJdbc();
        ConsultationDao consultationDao = new ConsultationDaoJdbc();
        FactureDao factureDao = new FactureDaoJdbc();
        PaiementDao paiementDao = new PaiementDaoJdbc();
        OrdonnanceDao ordonnanceDao = new OrdonnanceDaoJdbc(consultationDao);
        CertificatDao certificatDao = new CertificatDaoJdbc(consultationDao);
        SequenceDao sequenceDao = new SequenceDaoJdbc();

        this.authentification = new AuthentificationService(utilisateurDao, session);
        this.utilisateurs = new UtilisateurService(utilisateurDao, session, transactions);
        this.patients = new PatientService(patientDao, rendezVousDao, consultationDao, factureDao, sequenceDao,
                session, transactions, horloge);
        this.rendezVous = new RendezVousService(rendezVousDao, patientDao, utilisateurDao, session, transactions,
                HorairesCabinet.parDefaut(), horloge);
        this.catalogue = new CatalogueService(acteDao, session, transactions);
        this.consultations = new ConsultationService(consultationDao, acteDao, patientDao, rendezVousDao, session,
                transactions, horloge);
        this.facturation = new FacturationService(factureDao, paiementDao, consultationDao, sequenceDao, session,
                transactions, horloge);
        this.documents = new DocumentService(ordonnanceDao, certificatDao, consultationDao, session, transactions,
                horloge);
        this.tableauDeBord = new TableauDeBordService(consultationDao, factureDao, session);
    }

    /** Session de l'utilisateur connecté. */
    public Session session() {
        return session;
    }

    /** Service d'authentification (connexion, déconnexion, mot de passe). */
    public AuthentificationService authentification() {
        return authentification;
    }

    /** Service de gestion des comptes utilisateurs (M1). */
    public UtilisateurService utilisateurs() {
        return utilisateurs;
    }

    /** Dossiers patients (M2). */
    public PatientService patients() {
        return patients;
    }

    /** Rendez-vous et agendas (M3). */
    public RendezVousService rendezVous() {
        return rendezVous;
    }

    /** Catalogue des actes (M4, EF-16). */
    public CatalogueService catalogue() {
        return catalogue;
    }

    /** Consultations et actes réalisés (M4). */
    public ConsultationService consultations() {
        return consultations;
    }

    /** Facturation, paiements et caisse (M5). */
    public FacturationService facturation() {
        return facturation;
    }

    /** Ordonnances et certificats (M6). */
    public DocumentService documents() {
        return documents;
    }

    /** Tableau de bord (M7). */
    public TableauDeBordService tableauDeBord() {
        return tableauDeBord;
    }
}
