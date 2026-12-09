package ma.emsi.dentagest.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;

import ma.emsi.dentagest.dao.BaseMemoire;
import ma.emsi.dentagest.dao.TransactionsDirectes;
import ma.emsi.dentagest.dao.UtilisateurDaoMemoire;
import ma.emsi.dentagest.model.Acte;
import ma.emsi.dentagest.model.Dentiste;
import ma.emsi.dentagest.model.HorairesCabinet;
import ma.emsi.dentagest.model.Patient;
import ma.emsi.dentagest.model.Profil;
import ma.emsi.dentagest.model.Sexe;
import ma.emsi.dentagest.model.Utilisateur;

/**
 * Cabinet de test pour les services des modules M2 à M7 : base en mémoire,
 * comptes des trois profils, quelques actes et patients, et une horloge
 * réglable fixée au lundi 16 novembre 2026 à 8 h.
 *
 * <p>Chaque test crée son propre cabinet : les tests restent indépendants.</p>
 */
final class CabinetDeTest {

    /** Lundi 16 novembre 2026, 8 h : le cabinet ouvre à 9 h. */
    static final LocalDateTime DEBUT = LocalDateTime.of(2026, 11, 16, 8, 0);
    static final LocalDate LUNDI = DEBUT.toLocalDate();

    /** Horloge dont on règle l'heure à la main. */
    static final class Horloge extends Clock {
        private LocalDateTime maintenant = DEBUT;

        void regler(LocalDateTime nouvelle) {
            maintenant = nouvelle;
        }

        void avancer(Duration duree) {
            maintenant = maintenant.plus(duree);
        }

        @Override
        public Instant instant() {
            return maintenant.toInstant(ZoneOffset.UTC);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }
    }

    final BaseMemoire base = new BaseMemoire();
    final UtilisateurDaoMemoire utilisateurs = new UtilisateurDaoMemoire();
    final TransactionsDirectes transactions = new TransactionsDirectes();
    final Session session = new Session();
    final Horloge horloge = new Horloge();

    final Utilisateur admin;
    final Dentiste alami;
    final Dentiste bennani;
    final Utilisateur secretaire;

    final Patient fatima;
    final Patient omar;

    final PatientService patients;
    final RendezVousService rendezVous;
    final CatalogueService catalogue;
    final ConsultationService consultations;
    final FacturationService facturation;
    final DocumentService documents;
    final TableauDeBordService tableauDeBord;

    CabinetDeTest() {
        admin = compte("admin", Profil.ADMINISTRATEUR, "Idrissi", "Karim");
        alami = (Dentiste) compte("dr.alami", Profil.DENTISTE, "Alami", "Youssef");
        bennani = (Dentiste) compte("dr.bennani", Profil.DENTISTE, "Bennani", "Leila");
        secretaire = compte("secretaire", Profil.SECRETAIRE, "Tazi", "Salma");

        acte("CONS", "Consultation", "200.00");
        acte("DET", "Détartrage", "400.00");
        acte("OBT", "Obturation composite", "500.00");
        acte("RX", "Radiographie rétro-alvéolaire", "100.00");

        patients = new PatientService(base.patients(), base.rendezVous(), base.consultations(), base.factures(),
                base.sequences(), session, transactions, horloge);
        rendezVous = new RendezVousService(base.rendezVous(), base.patients(), utilisateurs, session, transactions,
                HorairesCabinet.parDefaut(), horloge);
        catalogue = new CatalogueService(base.actes(), session, transactions);
        consultations = new ConsultationService(base.consultations(), base.actes(), base.patients(), base.rendezVous(),
                session, transactions, horloge);
        facturation = new FacturationService(base.factures(), base.paiements(), base.consultations(), base.sequences(),
                session, transactions, horloge);
        documents = new DocumentService(base.ordonnances(), base.certificats(), base.consultations(), session,
                transactions, horloge);
        tableauDeBord = new TableauDeBordService(base.consultations(), base.factures(), session);

        fatima = patient("El Amrani", "Fatima Zahra", "BE123456", Sexe.FEMININ, "Diabète de type 2", "Pénicilline");
        omar = patient("Berrada", "Omar", "BK234567", Sexe.MASCULIN, null, null);
    }

    private Utilisateur compte(String login, Profil profil, String nom, String prenom) {
        Utilisateur compte = Utilisateur.creer(profil);
        compte.setLogin(login);
        compte.setNom(nom);
        compte.setPrenom(prenom);
        compte.setEmpreinteMotDePasse("$2a$04$" + "x".repeat(53));
        utilisateurs.creer(compte);
        return compte;
    }

    private void acte(String code, String libelle, String tarif) {
        base.actes().creer(new Acte(code, libelle, new BigDecimal(tarif)));
    }

    private Patient patient(String nom, String prenom, String cin, Sexe sexe, String antecedents, String allergies) {
        Patient patient = new Patient();
        patient.setNumeroDossier("P-00000" + (base.patients().trouverTous(true).size() + 1));
        patient.setNom(nom);
        patient.setPrenom(prenom);
        patient.setCin(cin);
        patient.setDateNaissance(LocalDate.of(1985, 3, 14));
        patient.setSexe(sexe);
        patient.setTelephone("0661234567");
        patient.setAntecedents(antecedents);
        patient.setAllergies(allergies);
        base.patients().creer(patient);
        base.initialiserCompteur("PATIENT", base.patients().trouverTous(true).size());
        return patient;
    }

    /** Ouvre la session au nom de l'utilisateur. */
    CabinetDeTest en(Utilisateur utilisateur) {
        session.ouvrir(utilisateur);
        return this;
    }

    /** Planifie un rendez-vous au nom de la secrétaire, puis rétablit la session précédente. */
    ma.emsi.dentagest.model.RendezVous rdv(Patient patient, Dentiste dentiste, LocalDateTime debut, int duree)
            throws Exception {
        Utilisateur precedent = session.getUtilisateur();
        session.ouvrir(secretaire);
        try {
            return rendezVous.planifier(new SaisieRendezVous(patient.getId(), dentiste.getId(), debut, duree, "Contrôle"));
        } finally {
            session.ouvrir(precedent);
        }
    }

    /** Enregistre une consultation au nom du dentiste, puis rétablit la session précédente. */
    ma.emsi.dentagest.model.Consultation consultation(Dentiste dentiste, Patient patient, Integer rendezVousId,
                                                      SaisieConsultation.LigneActe... actes) throws Exception {
        Utilisateur precedent = session.getUtilisateur();
        session.ouvrir(dentiste);
        try {
            return consultations.creer(new SaisieConsultation(patient.getId(), rendezVousId,
                    LocalDateTime.now(horloge), "Observations", java.util.List.of(actes)));
        } finally {
            session.ouvrir(precedent);
        }
    }

    static SaisieConsultation.LigneActe ligne(String code, Integer dent) {
        return new SaisieConsultation.LigneActe(null, code, dent);
    }
}
