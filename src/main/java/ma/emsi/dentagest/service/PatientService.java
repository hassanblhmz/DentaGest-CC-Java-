package ma.emsi.dentagest.service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Predicate;
import java.util.regex.Pattern;

import ma.emsi.dentagest.dao.ConsultationDao;
import ma.emsi.dentagest.dao.FactureDao;
import ma.emsi.dentagest.dao.GestionnaireTransactions;
import ma.emsi.dentagest.dao.PatientDao;
import ma.emsi.dentagest.dao.RendezVousDao;
import ma.emsi.dentagest.dao.SequenceDao;
import ma.emsi.dentagest.exception.ContrainteUniciteException;
import ma.emsi.dentagest.exception.EntiteIntrouvableException;
import ma.emsi.dentagest.exception.MetierException;
import ma.emsi.dentagest.exception.ValidationException;
import ma.emsi.dentagest.model.Consultation;
import ma.emsi.dentagest.model.Facture;
import ma.emsi.dentagest.model.Fonctionnalite;
import ma.emsi.dentagest.model.Patient;
import ma.emsi.dentagest.model.RendezVous;
import ma.emsi.dentagest.model.Utilisateur;
import ma.emsi.dentagest.util.ExportCsv;
import ma.emsi.dentagest.util.Formats;
import ma.emsi.dentagest.util.Textes;

/**
 * Gestion des dossiers patients (module M2, EF-04 à EF-08).
 *
 * <ul>
 *   <li>RG-01 : le numéro de dossier (P-000001, P-000002…) est attribué
 *       automatiquement à la création et ne change jamais ;</li>
 *   <li>RG-07 : un patient qui a un historique n'est pas supprimé, il est
 *       archivé ;</li>
 *   <li>les antécédents et allergies (EF-06) font partie des données
 *       médicales : seul le dentiste les voit et les renseigne.</li>
 * </ul>
 */
public class PatientService {

    /** CIN marocaine : une ou deux lettres suivies de 1 à 7 chiffres (BE123456, B901234). */
    private static final Pattern FORMAT_CIN = Pattern.compile("[A-Z]{1,2}[0-9]{1,7}");

    private static final int LONGUEUR_MAX_NOM = 60;
    private static final int LONGUEUR_MAX_ADRESSE = 255;
    private static final int LONGUEUR_MAX_TEXTE_MEDICAL = 2000;
    private static final LocalDate NAISSANCE_MINIMALE = LocalDate.of(1900, 1, 1);

    private final PatientDao patientDao;
    private final RendezVousDao rendezVousDao;
    private final ConsultationDao consultationDao;
    private final FactureDao factureDao;
    private final SequenceDao sequenceDao;
    private final Session session;
    private final GestionnaireTransactions transactions;
    private final Clock horloge;

    public PatientService(PatientDao patientDao, RendezVousDao rendezVousDao, ConsultationDao consultationDao,
                          FactureDao factureDao, SequenceDao sequenceDao, Session session,
                          GestionnaireTransactions transactions, Clock horloge) {
        this.patientDao = Objects.requireNonNull(patientDao, "patientDao");
        this.rendezVousDao = Objects.requireNonNull(rendezVousDao, "rendezVousDao");
        this.consultationDao = Objects.requireNonNull(consultationDao, "consultationDao");
        this.factureDao = Objects.requireNonNull(factureDao, "factureDao");
        this.sequenceDao = Objects.requireNonNull(sequenceDao, "sequenceDao");
        this.session = Objects.requireNonNull(session, "session");
        this.transactions = Objects.requireNonNull(transactions, "transactions");
        this.horloge = Objects.requireNonNull(horloge, "horloge");
    }

    // ------------------------------------------------------------------
    //  Consultation de la liste et des dossiers
    // ------------------------------------------------------------------

    /**
     * Liste les patients triés par nom (EF-05).
     *
     * @param inclureArchives {@code true} pour inclure les dossiers archivés
     */
    public List<Patient> lister(boolean inclureArchives) throws MetierException {
        Utilisateur utilisateur = session.exigerConnexion();
        session.exigerAcces(Fonctionnalite.PATIENTS);
        return patientDao.trouverTous(inclureArchives).stream()
                .map(patient -> Confidentialite.proteger(patient, utilisateur))
                .sorted(FiltresPatient.PAR_NOM)
                .toList();
    }

    /** Filtre et trie en mémoire une liste déjà chargée (recherche instantanée de l'écran). */
    public static List<Patient> filtrer(List<Patient> patients, Predicate<Patient> filtre, Comparator<Patient> tri) {
        return patients.stream().filter(filtre).sorted(tri).toList();
    }

    /** Fiche d'un patient. */
    public Patient trouver(int id) throws MetierException {
        Utilisateur utilisateur = session.exigerConnexion();
        session.exigerAcces(Fonctionnalite.PATIENTS);
        return Confidentialite.proteger(charger(id), utilisateur);
    }

    /**
     * Historique complet d'un patient (EF-07) : rendez-vous, et selon les
     * droits de l'utilisateur, consultations et actes (dentiste) et factures.
     */
    public HistoriquePatient historique(int id) throws MetierException {
        Utilisateur utilisateur = session.exigerConnexion();
        session.exigerAcces(Fonctionnalite.PATIENTS);
        Patient patient = Confidentialite.proteger(charger(id), utilisateur);

        List<RendezVous> rendezVous = rendezVousDao.trouverParPatient(id);
        rendezVous.forEach(rdv -> rdv.setPatient(patient));

        boolean accesMedical = Confidentialite.peutVoirDonneesMedicales(utilisateur);
        List<Consultation> consultations = accesMedical ? consultationDao.trouverParPatient(id) : List.of();

        boolean accesFactures = utilisateur.peutAcceder(Fonctionnalite.FACTURATION);
        List<Facture> factures = accesFactures ? factureDao.trouverParPatient(id) : List.of();

        return new HistoriquePatient(patient, rendezVous, consultations, factures, accesMedical, accesFactures);
    }

    /** Vrai si l'utilisateur connecté voit et renseigne les antécédents et les allergies. */
    public boolean peutModifierDonneesMedicales() {
        return Confidentialite.peutModifierDonneesMedicales(session.getUtilisateur());
    }

    // ------------------------------------------------------------------
    //  Création et modification (EF-04, EF-06)
    // ------------------------------------------------------------------

    /**
     * Crée un dossier et lui attribue le numéro suivant (RG-01). Le compteur
     * est lu et incrémenté dans la même transaction que l'insertion : deux
     * postes ne peuvent pas obtenir le même numéro.
     *
     * @return le patient créé, avec son identifiant et son numéro de dossier
     */
    public Patient creer(SaisiePatient saisie) throws MetierException {
        Utilisateur utilisateur = session.exigerConnexion();
        session.exigerEcriture(Fonctionnalite.PATIENTS);
        SaisiePatient donnees = controler(saisie);
        try {
            return transactions.enTransaction(() -> {
                verifierCinLibre(donnees.cin(), null);
                Patient patient = new Patient();
                appliquer(donnees, patient, utilisateur);
                patient.setNumeroDossier(numeroDossier(sequenceDao.prochaineValeur(SequenceDao.PATIENT)));
                patientDao.creer(patient);
                return patient;
            });
        } catch (ContrainteUniciteException e) {
            throw cinDejaUtilisee(donnees.cin());
        }
    }

    /**
     * Modifie la fiche d'un patient. Le numéro de dossier ne change pas
     * (RG-01). Si l'utilisateur n'a pas accès aux données médicales, les
     * antécédents et allergies déjà enregistrés sont conservés tels quels.
     */
    public Patient modifier(int id, SaisiePatient saisie) throws MetierException {
        Utilisateur utilisateur = session.exigerConnexion();
        session.exigerEcriture(Fonctionnalite.PATIENTS);
        SaisiePatient donnees = controler(saisie);
        try {
            Patient modifie = transactions.enTransaction(() -> {
                Patient patient = charger(id);
                verifierCinLibre(donnees.cin(), id);
                appliquer(donnees, patient, utilisateur);
                patientDao.modifier(patient);
                return patient;
            });
            return Confidentialite.proteger(modifie, utilisateur);
        } catch (ContrainteUniciteException e) {
            throw cinDejaUtilisee(donnees.cin());
        }
    }

    // ------------------------------------------------------------------
    //  Archivage et suppression (EF-08, RG-07)
    // ------------------------------------------------------------------

    /** Archive ou réactive un dossier. Un dossier archivé n'apparaît plus dans les listes de choix. */
    public void definirArchive(int id, boolean archive) throws MetierException {
        session.exigerEcriture(Fonctionnalite.PATIENTS);
        transactions.enTransactionSansResultat(() -> {
            charger(id);
            patientDao.definirArchive(id, archive);
        });
    }

    /**
     * Supprime une fiche créée par erreur. RG-07 : un patient qui a des
     * rendez-vous ou des consultations ne peut pas être supprimé ; il faut
     * l'archiver.
     */
    public void supprimer(int id) throws MetierException {
        session.exigerEcriture(Fonctionnalite.PATIENTS);
        transactions.enTransactionSansResultat(() -> {
            Patient patient = charger(id);
            if (patientDao.aUnHistorique(id)) {
                throw new ValidationException("Le dossier de " + patient.getNomComplet() + " a des rendez-vous ou "
                        + "des consultations : il ne peut pas être supprimé. Archivez-le à la place.");
            }
            patientDao.supprimer(id);
        });
    }

    /** Vrai si le patient a un historique et ne peut donc qu'être archivé. */
    public boolean aUnHistorique(int id) throws MetierException {
        session.exigerAcces(Fonctionnalite.PATIENTS);
        return patientDao.aUnHistorique(id);
    }

    /** Liste de patients au format CSV (EF-27), sans les données médicales. */
    public byte[] csv(List<Patient> patients) throws MetierException {
        session.exigerAcces(Fonctionnalite.PATIENTS);
        LocalDate aujourdhui = LocalDate.now(horloge);
        return ExportCsv.exporter(patients, List.of(
                ExportCsv.colonne("N° dossier", Patient::getNumeroDossier),
                ExportCsv.colonne("Nom", Patient::getNom),
                ExportCsv.colonne("Prénom", Patient::getPrenom),
                ExportCsv.colonne("CIN", Patient::getCin),
                ExportCsv.colonne("Date de naissance", patient -> Formats.date(patient.getDateNaissance())),
                ExportCsv.colonne("Âge", patient -> patient.getAge(aujourdhui)),
                ExportCsv.colonne("Sexe", patient -> patient.getSexe().getLibelle()),
                ExportCsv.colonne("Téléphone", Patient::getTelephone),
                ExportCsv.colonne("Adresse", Patient::getAdresse),
                ExportCsv.colonne("Archivé", patient -> patient.isArchive() ? "oui" : "non")));
    }

    // ------------------------------------------------------------------
    //  Contrôles
    // ------------------------------------------------------------------

    /** Numéro de dossier à partir de la valeur du compteur : 11 → P-000011. */
    static String numeroDossier(int valeur) {
        return String.format("P-%06d", valeur);
    }

    private Patient charger(int id) throws EntiteIntrouvableException {
        return patientDao.trouverParId(id).orElseThrow(() -> new EntiteIntrouvableException(
                "Ce dossier patient n'existe plus. Actualisez la liste des patients."));
    }

    private void verifierCinLibre(String cin, Integer idPatient) throws ValidationException {
        if (cin == null) {
            return;
        }
        boolean priseParUnAutre = patientDao.trouverParCin(cin)
                .filter(autre -> !autre.getId().equals(idPatient))
                .isPresent();
        if (priseParUnAutre) {
            throw cinDejaUtilisee(cin);
        }
    }

    private static ValidationException cinDejaUtilisee(String cin) {
        return new ValidationException("cin", "Un autre patient est déjà enregistré avec la CIN « " + cin + " ».");
    }

    /** Contrôle la saisie et la retourne normalisée (espaces retirés, CIN en majuscules, champs vides à null). */
    private SaisiePatient controler(SaisiePatient saisie) throws ValidationException {
        if (saisie == null) {
            throw new ValidationException("Les données du patient sont obligatoires.");
        }
        String nom = Controles.obligatoire("nom", "Le nom", saisie.nom(), LONGUEUR_MAX_NOM);
        String prenom = Controles.obligatoire("prenom", "Le prénom", saisie.prenom(), LONGUEUR_MAX_NOM);

        String cin = Textes.nettoyer(saisie.cin());
        if (cin != null) {
            cin = cin.replace(" ", "").toUpperCase(Locale.ROOT);
            if (!FORMAT_CIN.matcher(cin).matches()) {
                throw new ValidationException("cin",
                        "La CIN doit comporter une ou deux lettres suivies de chiffres, par exemple BE123456.");
            }
        }

        LocalDate naissance = Controles.requis("dateNaissance", "La date de naissance", saisie.dateNaissance());
        if (naissance.isAfter(LocalDate.now(horloge))) {
            throw new ValidationException("dateNaissance", "La date de naissance ne peut pas être dans le futur.");
        }
        if (naissance.isBefore(NAISSANCE_MINIMALE)) {
            throw new ValidationException("dateNaissance", "La date de naissance est trop ancienne.");
        }
        Controles.requis("sexe", "Le sexe", saisie.sexe());
        String telephone = Controles.telephone("telephone", saisie.telephone());
        String adresse = Controles.facultatif("adresse", "L'adresse", saisie.adresse(), LONGUEUR_MAX_ADRESSE);
        String antecedents = Controles.facultatif("antecedents", "Les antécédents", saisie.antecedents(),
                LONGUEUR_MAX_TEXTE_MEDICAL);
        String allergies = Controles.facultatif("allergies", "Les allergies", saisie.allergies(),
                LONGUEUR_MAX_TEXTE_MEDICAL);
        return new SaisiePatient(nom, prenom, cin, naissance, saisie.sexe(), telephone, adresse, antecedents,
                allergies);
    }

    /** Reporte la saisie dans la fiche ; les données médicales seulement si l'utilisateur peut les renseigner. */
    private static void appliquer(SaisiePatient donnees, Patient patient, Utilisateur utilisateur) {
        patient.setNom(donnees.nom());
        patient.setPrenom(donnees.prenom());
        patient.setCin(donnees.cin());
        patient.setDateNaissance(donnees.dateNaissance());
        patient.setSexe(donnees.sexe());
        patient.setTelephone(donnees.telephone());
        patient.setAdresse(donnees.adresse());
        if (Confidentialite.peutModifierDonneesMedicales(utilisateur)) {
            patient.setAntecedents(donnees.antecedents());
            patient.setAllergies(donnees.allergies());
        }
    }
}
