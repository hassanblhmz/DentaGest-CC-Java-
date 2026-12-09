package ma.emsi.dentagest.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

import ma.emsi.dentagest.dao.ActeDao;
import ma.emsi.dentagest.dao.ConsultationDao;
import ma.emsi.dentagest.dao.GestionnaireTransactions;
import ma.emsi.dentagest.dao.PatientDao;
import ma.emsi.dentagest.dao.RendezVousDao;
import ma.emsi.dentagest.exception.DroitInsuffisantException;
import ma.emsi.dentagest.exception.EntiteIntrouvableException;
import ma.emsi.dentagest.exception.MetierException;
import ma.emsi.dentagest.exception.ValidationException;
import ma.emsi.dentagest.model.Acte;
import ma.emsi.dentagest.model.ActeRealise;
import ma.emsi.dentagest.model.Consultation;
import ma.emsi.dentagest.model.Dentiste;
import ma.emsi.dentagest.model.Fonctionnalite;
import ma.emsi.dentagest.model.Patient;
import ma.emsi.dentagest.model.RendezVous;
import ma.emsi.dentagest.model.StatutRendezVous;
import ma.emsi.dentagest.model.Utilisateur;
import ma.emsi.dentagest.service.SaisieConsultation.LigneActe;

/**
 * Consultations et actes réalisés (module M4, EF-14 et EF-15), réservés au
 * dentiste.
 *
 * <ul>
 *   <li>la consultation est enregistrée au nom du dentiste connecté ; il ne
 *       modifie que les siennes ;</li>
 *   <li>une consultation issue d'un rendez-vous marque celui-ci « honoré » ;</li>
 *   <li>RG-04 : le prix de chaque acte est figé au moment où il est ajouté ;</li>
 *   <li>une consultation facturée garde ses actes : la facture doit rester
 *       égale à la somme des actes (RG-05). Seules les observations restent
 *       modifiables.</li>
 * </ul>
 */
public class ConsultationService {

    private static final int LONGUEUR_MAX_OBSERVATIONS = 4000;
    /** Nombre de jours en arrière pendant lesquels un rendez-vous peut encore donner lieu à une consultation. */
    private static final int JOURS_RENDEZ_VOUS_RATTACHABLES = 30;

    private final ConsultationDao consultationDao;
    private final ActeDao acteDao;
    private final PatientDao patientDao;
    private final RendezVousDao rendezVousDao;
    private final Session session;
    private final GestionnaireTransactions transactions;
    private final Clock horloge;

    public ConsultationService(ConsultationDao consultationDao, ActeDao acteDao, PatientDao patientDao,
                               RendezVousDao rendezVousDao, Session session, GestionnaireTransactions transactions,
                               Clock horloge) {
        this.consultationDao = Objects.requireNonNull(consultationDao, "consultationDao");
        this.acteDao = Objects.requireNonNull(acteDao, "acteDao");
        this.patientDao = Objects.requireNonNull(patientDao, "patientDao");
        this.rendezVousDao = Objects.requireNonNull(rendezVousDao, "rendezVousDao");
        this.session = Objects.requireNonNull(session, "session");
        this.transactions = Objects.requireNonNull(transactions, "transactions");
        this.horloge = Objects.requireNonNull(horloge, "horloge");
    }

    // ------------------------------------------------------------------
    //  Consultation
    // ------------------------------------------------------------------

    /**
     * Consultations des jours {@code du} à {@code au} inclus, de la plus
     * récente à la plus ancienne.
     *
     * @param seulementLesMiennes {@code true} pour ne garder que celles du dentiste connecté
     */
    public List<Consultation> lister(LocalDate du, LocalDate au, boolean seulementLesMiennes) throws MetierException {
        Utilisateur utilisateur = session.exigerConnexion();
        session.exigerAcces(Fonctionnalite.CONSULTATIONS);
        return consultationDao.trouverEntre(du.atStartOfDay(), au.plusDays(1).atStartOfDay()).stream()
                .filter(consultation -> !seulementLesMiennes || consultation.getDentiste().equals(utilisateur))
                .toList();
    }

    public Consultation trouver(int id) throws MetierException {
        session.exigerAcces(Fonctionnalite.CONSULTATIONS);
        return charger(id);
    }

    /** Vrai si la consultation a déjà été facturée : ses actes ne peuvent plus changer. */
    public boolean estFacturee(int id) throws MetierException {
        session.exigerAcces(Fonctionnalite.CONSULTATIONS);
        return consultationDao.aUneFacture(id);
    }

    /**
     * Rendez-vous du patient avec le dentiste connecté qui peuvent être
     * rattachés à une nouvelle consultation : prévus ou honorés, des
     * 30 derniers jours jusqu'à la fin de la journée, et sans consultation.
     */
    public List<RendezVous> rendezVousRattachables(int patientId) throws MetierException {
        Utilisateur utilisateur = session.exigerConnexion();
        session.exigerEcriture(Fonctionnalite.CONSULTATIONS);
        LocalDate aujourdhui = LocalDate.now(horloge);
        LocalDateTime debut = aujourdhui.minusDays(JOURS_RENDEZ_VOUS_RATTACHABLES).atStartOfDay();
        LocalDateTime fin = aujourdhui.plusDays(1).atStartOfDay();
        return rendezVousDao.trouverParDentisteEntre(utilisateur.getId(), debut, fin).stream()
                .filter(rdv -> rdv.getPatient().getId().equals(patientId))
                .filter(rdv -> rdv.getStatut() == StatutRendezVous.PREVU || rdv.getStatut() == StatutRendezVous.HONORE)
                .filter(rdv -> !rendezVousDao.aUneConsultation(rdv.getId()))
                .sorted(java.util.Comparator.comparing(RendezVous::getDateHeure).reversed())
                .toList();
    }

    // ------------------------------------------------------------------
    //  Enregistrement
    // ------------------------------------------------------------------

    /**
     * Enregistre une nouvelle consultation et ses actes, au nom du dentiste
     * connecté. Si elle provient d'un rendez-vous, celui-ci passe au statut
     * « honoré » dans la même transaction.
     */
    public Consultation creer(SaisieConsultation saisie) throws MetierException {
        Dentiste dentiste = dentisteConnecte();
        String observations = controlerEntete(saisie);
        return transactions.enTransaction(() -> {
            Patient patient = patientDao.trouverParId(saisie.patientId()).orElseThrow(
                    () -> new EntiteIntrouvableException("Ce patient n'existe plus."));
            if (patient.isArchive()) {
                throw new ValidationException("patient", "Le dossier de ce patient est archivé : réactivez-le avant "
                        + "d'enregistrer une consultation.");
            }
            Consultation consultation = new Consultation();
            consultation.setPatient(patient);
            consultation.setDentiste(dentiste);
            consultation.setDate(saisie.date());
            consultation.setObservations(observations);

            if (saisie.rendezVousId() != null) {
                RendezVous rendezVous = rendezVousAssocie(saisie.rendezVousId(), patient, dentiste);
                consultation.setRendezVous(rendezVous);
                if (rendezVous.getStatut() != StatutRendezVous.HONORE) {
                    rendezVous.setStatut(StatutRendezVous.HONORE);
                    rendezVousDao.modifier(rendezVous);
                }
            }
            for (ActeRealise acte : construireActes(saisie.actes(), Map.of())) {
                consultation.ajouterActe(acte);
            }
            consultationDao.creer(consultation);
            return consultation;
        });
    }

    /**
     * Modifie une consultation du dentiste connecté : date, observations et
     * actes. Les actes déjà enregistrés gardent leur prix (RG-04) ; une
     * consultation facturée ne peut plus changer d'actes.
     */
    public Consultation modifier(int id, SaisieConsultation saisie) throws MetierException {
        Dentiste dentiste = dentisteConnecte();
        String observations = controlerEntete(saisie);
        return transactions.enTransaction(() -> {
            Consultation consultation = charger(id);
            if (!consultation.getDentiste().equals(dentiste)) {
                throw new DroitInsuffisantException("Vous ne pouvez modifier que vos propres consultations.");
            }
            Map<Integer, ActeRealise> existants = consultation.getActes().stream()
                    .collect(Collectors.toMap(ActeRealise::getId, Function.identity()));
            List<ActeRealise> nouveauxActes = construireActes(saisie.actes(), existants);

            if (consultationDao.aUneFacture(id) && actesModifies(consultation.getActes(), nouveauxActes)) {
                throw new ValidationException("actes", "Cette consultation est déjà facturée : ses actes ne peuvent "
                        + "plus être modifiés. Seules les observations peuvent l'être.");
            }
            consultation.setDate(saisie.date());
            consultation.setObservations(observations);
            consultation.setActes(nouveauxActes);
            consultationDao.modifier(consultation);
            return consultation;
        });
    }

    // ------------------------------------------------------------------
    //  Règles de gestion
    // ------------------------------------------------------------------

    /**
     * Construit les actes réalisés à partir des lignes saisies. Une ligne qui
     * désigne un acte déjà enregistré reprend cet acte et son prix ; une
     * nouvelle ligne fige le tarif actuel du catalogue (RG-04).
     */
    private List<ActeRealise> construireActes(List<LigneActe> lignes, Map<Integer, ActeRealise> existants)
            throws ValidationException {
        List<ActeRealise> actes = new ArrayList<>();
        for (LigneActe ligne : lignes) {
            Integer dent = ligne.dent();
            if (dent != null && !ActeRealise.estDentValide(dent)) {
                throw new ValidationException("actes", "Le numéro de dent " + dent + " n'existe pas. La numérotation "
                        + "internationale va de 11 à 18, 21 à 28, 31 à 38 et 41 à 48.");
            }
            ActeRealise existant = ligne.id() == null ? null : existants.get(ligne.id());
            if (existant != null && existant.getActe().getCode().equals(ligne.code())) {
                ActeRealise conserve = new ActeRealise();
                conserve.setActe(existant.getActe());
                conserve.setDent(dent);
                conserve.setPrixApplique(existant.getPrixApplique());
                actes.add(conserve);
                continue;
            }
            Acte acte = acteDao.trouverParId(ligne.code()).orElseThrow(() -> new ValidationException("actes",
                    "L'acte « " + ligne.code() + " » n'existe pas dans le catalogue."));
            if (!acte.isActif()) {
                throw new ValidationException("actes", "L'acte « " + acte.getLibelle() + " » a été retiré du catalogue.");
            }
            actes.add(new ActeRealise(acte, dent));
        }
        return actes;
    }

    /** Compare deux listes d'actes sur le code, la dent et le prix, sans tenir compte de l'ordre. */
    private static boolean actesModifies(List<ActeRealise> avant, List<ActeRealise> apres) {
        Function<ActeRealise, String> cle = acte -> acte.getActe().getCode() + "|" + acte.getDent() + "|"
                + acte.getPrixApplique().stripTrailingZeros().toPlainString();
        Map<String, Long> compteAvant = avant.stream().collect(Collectors.groupingBy(cle, Collectors.counting()));
        Map<String, Long> compteApres = apres.stream().collect(Collectors.groupingBy(cle, Collectors.counting()));
        return !compteAvant.equals(compteApres);
    }

    private RendezVous rendezVousAssocie(int rendezVousId, Patient patient, Dentiste dentiste) throws MetierException {
        RendezVous rendezVous = rendezVousDao.trouverParId(rendezVousId).orElseThrow(
                () -> new EntiteIntrouvableException("Ce rendez-vous n'existe plus."));
        if (!rendezVous.getPatient().equals(patient) || !rendezVous.getDentiste().equals(dentiste)) {
            throw new ValidationException("rendezVous", "Ce rendez-vous ne concerne pas ce patient dans votre agenda.");
        }
        if (rendezVous.getStatut() == StatutRendezVous.ANNULE || rendezVous.getStatut() == StatutRendezVous.ABSENT) {
            throw new ValidationException("rendezVous", "Ce rendez-vous est « "
                    + rendezVous.getStatut().getLibelle().toLowerCase() + " » : il ne peut pas donner lieu à une "
                    + "consultation.");
        }
        if (rendezVousDao.aUneConsultation(rendezVousId)) {
            throw new ValidationException("rendezVous", "Une consultation est déjà enregistrée pour ce rendez-vous.");
        }
        return rendezVous;
    }

    /** Contrôles communs à la création et à la modification ; retourne les observations nettoyées. */
    private String controlerEntete(SaisieConsultation saisie) throws ValidationException {
        if (saisie == null) {
            throw new ValidationException("Les données de la consultation sont obligatoires.");
        }
        Controles.requis("patient", "Le patient", saisie.patientId());
        LocalDateTime date = Controles.requis("date", "La date", saisie.date());
        if (date.isAfter(LocalDateTime.now(horloge).plusMinutes(5))) {
            throw new ValidationException("date", "Une consultation ne peut pas être datée dans le futur.");
        }
        return Controles.facultatif("observations", "Les observations", saisie.observations(),
                LONGUEUR_MAX_OBSERVATIONS);
    }

    private Dentiste dentisteConnecte() throws DroitInsuffisantException {
        session.exigerEcriture(Fonctionnalite.CONSULTATIONS);
        if (!(session.exigerConnexion() instanceof Dentiste dentiste)) {
            throw new DroitInsuffisantException("Seul un dentiste peut enregistrer une consultation.");
        }
        return dentiste;
    }

    private Consultation charger(int id) throws EntiteIntrouvableException {
        return consultationDao.trouverParId(id).orElseThrow(() -> new EntiteIntrouvableException(
                "Cette consultation n'existe plus. Actualisez la liste."));
    }
}
