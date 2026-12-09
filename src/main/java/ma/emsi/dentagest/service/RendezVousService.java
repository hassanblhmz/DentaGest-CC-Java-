package ma.emsi.dentagest.service;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import ma.emsi.dentagest.dao.GestionnaireTransactions;
import ma.emsi.dentagest.dao.PatientDao;
import ma.emsi.dentagest.dao.RendezVousDao;
import ma.emsi.dentagest.dao.UtilisateurDao;
import ma.emsi.dentagest.exception.DroitInsuffisantException;
import ma.emsi.dentagest.exception.EntiteIntrouvableException;
import ma.emsi.dentagest.exception.MetierException;
import ma.emsi.dentagest.exception.RendezVousChevauchementException;
import ma.emsi.dentagest.exception.ValidationException;
import ma.emsi.dentagest.model.Agenda;
import ma.emsi.dentagest.model.Dentiste;
import ma.emsi.dentagest.model.Fonctionnalite;
import ma.emsi.dentagest.model.HorairesCabinet;
import ma.emsi.dentagest.model.NiveauAcces;
import ma.emsi.dentagest.model.Patient;
import ma.emsi.dentagest.model.RendezVous;
import ma.emsi.dentagest.model.StatutRendezVous;
import ma.emsi.dentagest.model.Utilisateur;

/**
 * Rendez-vous et agendas (module M3, EF-09 à EF-13).
 *
 * <ul>
 *   <li>RG-02 : un dentiste ne peut pas avoir deux rendez-vous qui se
 *       chevauchent ; durée par défaut de 30 minutes ;</li>
 *   <li>RG-03 : un rendez-vous ne peut être fixé ni dans le passé, ni en
 *       dehors des horaires du cabinet ;</li>
 *   <li>droits : la secrétaire gère tous les agendas, le dentiste seulement
 *       le sien, l'administrateur les consulte.</li>
 * </ul>
 *
 * <p>Le contrôle de chevauchement et l'enregistrement se font dans une même
 * transaction, après verrouillage de l'agenda du dentiste : deux postes ne
 * peuvent pas réserver le même créneau au même moment.</p>
 */
public class RendezVousService {

    /** Durée minimale d'un rendez-vous, en minutes. */
    public static final int DUREE_MINIMALE = 10;
    /** Durée maximale d'un rendez-vous, en minutes. */
    public static final int DUREE_MAXIMALE = 240;

    private static final int LONGUEUR_MAX_MOTIF = 255;

    private final RendezVousDao rendezVousDao;
    private final PatientDao patientDao;
    private final UtilisateurDao utilisateurDao;
    private final Session session;
    private final GestionnaireTransactions transactions;
    private final HorairesCabinet horaires;
    private final Clock horloge;

    public RendezVousService(RendezVousDao rendezVousDao, PatientDao patientDao, UtilisateurDao utilisateurDao,
                             Session session, GestionnaireTransactions transactions, HorairesCabinet horaires,
                             Clock horloge) {
        this.rendezVousDao = Objects.requireNonNull(rendezVousDao, "rendezVousDao");
        this.patientDao = Objects.requireNonNull(patientDao, "patientDao");
        this.utilisateurDao = Objects.requireNonNull(utilisateurDao, "utilisateurDao");
        this.session = Objects.requireNonNull(session, "session");
        this.transactions = Objects.requireNonNull(transactions, "transactions");
        this.horaires = Objects.requireNonNull(horaires, "horaires");
        this.horloge = Objects.requireNonNull(horloge, "horloge");
    }

    public HorairesCabinet getHoraires() {
        return horaires;
    }

    // ------------------------------------------------------------------
    //  Consultation des agendas (EF-10, EF-13)
    // ------------------------------------------------------------------

    /**
     * Dentistes dont l'utilisateur peut voir l'agenda : tous les dentistes
     * actifs, ou seulement lui-même pour un dentiste.
     */
    public List<Dentiste> listerDentistes() throws MetierException {
        Utilisateur utilisateur = session.exigerConnexion();
        NiveauAcces niveau = session.exigerAcces(Fonctionnalite.RENDEZ_VOUS);
        return utilisateurDao.trouverTous().stream()
                .filter(Dentiste.class::isInstance)
                .map(Dentiste.class::cast)
                .filter(Dentiste::isActif)
                .filter(dentiste -> !niveau.estLimiteAuxDonneesPersonnelles() || dentiste.equals(utilisateur))
                .sorted(FiltresUtilisateur.PAR_NOM)
                .toList();
    }

    /**
     * Agenda d'un dentiste du jour {@code debut} au jour {@code fin} inclus
     * (une journée ou une semaine, EF-10).
     */
    public Agenda agenda(int dentisteId, LocalDate debut, LocalDate fin) throws MetierException {
        Utilisateur utilisateur = session.exigerConnexion();
        NiveauAcces niveau = session.exigerAcces(Fonctionnalite.RENDEZ_VOUS);
        if (niveau.estLimiteAuxDonneesPersonnelles() && !session.estUtilisateurConnecte(dentisteId)) {
            throw new DroitInsuffisantException("Vous ne pouvez consulter que votre propre agenda.");
        }
        Dentiste dentiste = chargerDentiste(dentisteId);
        List<RendezVous> rendezVous = rendezVousDao.trouverParDentisteEntre(dentisteId, debut.atStartOfDay(),
                fin.plusDays(1).atStartOfDay());
        rendezVous.forEach(rdv -> Confidentialite.proteger(rdv.getPatient(), utilisateur));
        return Agenda.construire(dentiste, debut, fin, rendezVous);
    }

    /**
     * Rendez-vous d'une journée, tous dentistes confondus (ou seulement ceux
     * du dentiste connecté), triés par heure : liste affichée au démarrage
     * (EF-13).
     */
    public List<RendezVous> duJour(LocalDate jour) throws MetierException {
        Utilisateur utilisateur = session.exigerConnexion();
        NiveauAcces niveau = session.exigerAcces(Fonctionnalite.RENDEZ_VOUS);
        return rendezVousDao.trouverEntre(jour.atStartOfDay(), jour.plusDays(1).atStartOfDay()).stream()
                .filter(rdv -> !niveau.estLimiteAuxDonneesPersonnelles() || rdv.getDentiste().equals(utilisateur))
                .map(rdv -> {
                    Confidentialite.proteger(rdv.getPatient(), utilisateur);
                    return rdv;
                })
                .sorted(Agenda.PAR_HEURE)
                .toList();
    }

    /**
     * Rendez-vous prévus qui commencent dans la fenêtre donnée à partir de
     * maintenant : sert à l'alerte 15 minutes avant (EF-13).
     */
    public List<RendezVous> prochains(Duration fenetre) throws MetierException {
        LocalDateTime maintenant = LocalDateTime.now(horloge);
        LocalDateTime limite = maintenant.plus(fenetre);
        Utilisateur utilisateur = session.exigerConnexion();
        NiveauAcces niveau = session.exigerAcces(Fonctionnalite.RENDEZ_VOUS);
        return rendezVousDao.trouverEntre(maintenant, limite).stream()
                .filter(rdv -> rdv.getStatut() == StatutRendezVous.PREVU)
                .filter(rdv -> !niveau.estLimiteAuxDonneesPersonnelles() || rdv.getDentiste().equals(utilisateur))
                .sorted(Agenda.PAR_HEURE)
                .toList();
    }

    /** Rendez-vous par identifiant. */
    public RendezVous trouver(int id) throws MetierException {
        Utilisateur utilisateur = session.exigerConnexion();
        NiveauAcces niveau = session.exigerAcces(Fonctionnalite.RENDEZ_VOUS);
        RendezVous rendezVous = charger(id);
        if (niveau.estLimiteAuxDonneesPersonnelles() && !rendezVous.getDentiste().equals(utilisateur)) {
            throw new DroitInsuffisantException("Ce rendez-vous ne figure pas dans votre agenda.");
        }
        Confidentialite.proteger(rendezVous.getPatient(), utilisateur);
        return rendezVous;
    }

    // ------------------------------------------------------------------
    //  Planification, déplacement, annulation (EF-09, EF-11, EF-12)
    // ------------------------------------------------------------------

    /**
     * Planifie un nouveau rendez-vous.
     *
     * @throws RendezVousChevauchementException si le créneau chevauche un autre rendez-vous du dentiste (EF-11)
     * @throws ValidationException              si la saisie est incorrecte, dans le passé ou hors horaires (RG-03)
     */
    public RendezVous planifier(SaisieRendezVous saisie) throws MetierException {
        NiveauAcces niveau = session.exigerEcriture(Fonctionnalite.RENDEZ_VOUS);
        controlerSaisie(saisie);
        exigerSonAgenda(niveau, saisie.dentisteId());
        return transactions.enTransaction(() -> {
            Patient patient = chargerPatient(saisie.patientId());
            if (patient.isArchive()) {
                throw new ValidationException("patient", "Le dossier de ce patient est archivé : réactivez-le "
                        + "avant de lui donner un rendez-vous.");
            }
            Dentiste dentiste = chargerDentisteActif(saisie.dentisteId());

            RendezVous rendezVous = new RendezVous();
            rendezVous.setPatient(patient);
            rendezVous.setDentiste(dentiste);
            rendezVous.setDateHeure(saisie.dateHeure());
            rendezVous.setDureeMinutes(saisie.dureeMinutes());
            rendezVous.setMotif(saisie.motif().trim());
            rendezVous.setStatut(StatutRendezVous.PREVU);

            verifierCreneauLibre(rendezVous);
            rendezVousDao.creer(rendezVous);
            return rendezVous;
        });
    }

    /**
     * Déplace un rendez-vous prévu : nouvelle date, heure, durée, motif ou
     * dentiste. Le patient ne change pas.
     */
    public RendezVous deplacer(int id, SaisieRendezVous saisie) throws MetierException {
        NiveauAcces niveau = session.exigerEcriture(Fonctionnalite.RENDEZ_VOUS);
        controlerSaisie(saisie);
        exigerSonAgenda(niveau, saisie.dentisteId());
        return transactions.enTransaction(() -> {
            RendezVous rendezVous = charger(id);
            exigerSonAgenda(niveau, rendezVous.getDentiste().getId());
            if (rendezVous.getStatut() != StatutRendezVous.PREVU) {
                throw new ValidationException("Seul un rendez-vous prévu peut être déplacé (statut actuel : "
                        + rendezVous.getStatut().getLibelle().toLowerCase() + ").");
            }
            Dentiste dentiste = rendezVous.getDentiste().getId().equals(saisie.dentisteId())
                    ? rendezVous.getDentiste() : chargerDentisteActif(saisie.dentisteId());
            rendezVous.setDentiste(dentiste);
            rendezVous.setDateHeure(saisie.dateHeure());
            rendezVous.setDureeMinutes(saisie.dureeMinutes());
            rendezVous.setMotif(saisie.motif().trim());

            verifierCreneauLibre(rendezVous);
            rendezVousDao.modifier(rendezVous);
            return rendezVous;
        });
    }

    /** Annule un rendez-vous prévu : le créneau est libéré, le rendez-vous reste dans l'historique. */
    public void annuler(int id) throws MetierException {
        changerStatut(id, StatutRendezVous.ANNULE);
    }

    /**
     * Change le statut d'un rendez-vous (EF-12).
     *
     * <ul>
     *   <li>un rendez-vous annulé ne change plus de statut ;</li>
     *   <li>seul un rendez-vous prévu peut être annulé ;</li>
     *   <li>« honoré » et « patient absent » ne s'appliquent qu'à un rendez-vous dont l'heure est passée ;</li>
     *   <li>un rendez-vous suivi d'une consultation reste « honoré ».</li>
     * </ul>
     */
    public RendezVous changerStatut(int id, StatutRendezVous nouveau) throws MetierException {
        NiveauAcces niveau = session.exigerEcriture(Fonctionnalite.RENDEZ_VOUS);
        Controles.requis("statut", "Le statut", nouveau);
        return transactions.enTransaction(() -> {
            RendezVous rendezVous = charger(id);
            exigerSonAgenda(niveau, rendezVous.getDentiste().getId());
            StatutRendezVous actuel = rendezVous.getStatut();
            if (actuel == nouveau) {
                return rendezVous;
            }
            if (actuel == StatutRendezVous.ANNULE) {
                throw new ValidationException("Ce rendez-vous a été annulé : son statut ne peut plus changer.");
            }
            if (nouveau == StatutRendezVous.ANNULE && actuel != StatutRendezVous.PREVU) {
                throw new ValidationException("Seul un rendez-vous prévu peut être annulé.");
            }
            if ((nouveau == StatutRendezVous.HONORE || nouveau == StatutRendezVous.ABSENT)
                    && rendezVous.getDateHeure().isAfter(LocalDateTime.now(horloge))) {
                throw new ValidationException("Ce rendez-vous n'a pas encore eu lieu : il ne peut pas être marqué "
                        + "« " + nouveau.getLibelle().toLowerCase() + " ».");
            }
            if (actuel == StatutRendezVous.HONORE && rendezVousDao.aUneConsultation(id)) {
                throw new ValidationException("Une consultation a été enregistrée pour ce rendez-vous : il reste honoré.");
            }
            rendezVous.setStatut(nouveau);
            rendezVousDao.modifier(rendezVous);
            return rendezVous;
        });
    }

    // ------------------------------------------------------------------
    //  Règles de gestion
    // ------------------------------------------------------------------

    /**
     * RG-02 : cherche, parmi les rendez-vous du dentiste le même jour, un
     * rendez-vous qui chevauche le nouveau créneau. L'agenda est d'abord
     * verrouillé jusqu'à la fin de la transaction.
     */
    private void verifierCreneauLibre(RendezVous candidat) throws RendezVousChevauchementException {
        int dentisteId = candidat.getDentiste().getId();
        rendezVousDao.verrouillerAgenda(dentisteId);
        LocalDate jour = candidat.getDateHeure().toLocalDate();
        Optional<RendezVous> conflit = rendezVousDao
                .trouverParDentisteEntre(dentisteId, jour.atStartOfDay(), jour.plusDays(1).atStartOfDay())
                .stream()
                .filter(existant -> !existant.getId().equals(candidat.getId()))
                .filter(candidat::chevauche)
                .findFirst();
        if (conflit.isPresent()) {
            throw new RendezVousChevauchementException(conflit.get());
        }
    }

    /** Contrôles qui ne demandent pas d'accès à la base : champs, durée, passé (RG-03), horaires (RG-03). */
    private void controlerSaisie(SaisieRendezVous saisie) throws ValidationException {
        if (saisie == null) {
            throw new ValidationException("Les données du rendez-vous sont obligatoires.");
        }
        Controles.requis("patient", "Le patient", saisie.patientId());
        Controles.requis("dentiste", "Le dentiste", saisie.dentisteId());
        LocalDateTime debut = Controles.requis("date", "La date", saisie.dateHeure());
        Controles.obligatoire("motif", "Le motif", saisie.motif(), LONGUEUR_MAX_MOTIF);
        if (saisie.dureeMinutes() < DUREE_MINIMALE || saisie.dureeMinutes() > DUREE_MAXIMALE) {
            throw new ValidationException("duree", "La durée doit être comprise entre " + DUREE_MINIMALE + " et "
                    + DUREE_MAXIMALE + " minutes.");
        }
        if (debut.isBefore(LocalDateTime.now(horloge))) {
            throw new ValidationException("date", "Un rendez-vous ne peut pas être fixé dans le passé (RG-03).");
        }
        if (!horaires.estOuvert(debut.toLocalDate())) {
            throw new ValidationException("date", "Le cabinet est fermé ce jour-là. Il est ouvert "
                    + horaires.description() + ".");
        }
        if (!horaires.contient(debut, saisie.dureeMinutes())) {
            throw new ValidationException("heure", "Le rendez-vous doit se tenir pendant les horaires du cabinet, "
                    + horaires.description() + " (RG-03).");
        }
    }

    /** Un dentiste (accès « son agenda ») ne gère que ses propres rendez-vous. */
    private void exigerSonAgenda(NiveauAcces niveau, Integer dentisteId) throws DroitInsuffisantException {
        if (niveau.estLimiteAuxDonneesPersonnelles() && !session.estUtilisateurConnecte(dentisteId)) {
            throw new DroitInsuffisantException("Vous ne pouvez gérer que les rendez-vous de votre propre agenda.");
        }
    }

    private RendezVous charger(int id) throws EntiteIntrouvableException {
        return rendezVousDao.trouverParId(id).orElseThrow(() -> new EntiteIntrouvableException(
                "Ce rendez-vous n'existe plus. Actualisez l'agenda."));
    }

    private Patient chargerPatient(int id) throws EntiteIntrouvableException {
        return patientDao.trouverParId(id).orElseThrow(() -> new EntiteIntrouvableException(
                "Ce patient n'existe plus. Actualisez la liste des patients."));
    }

    private Dentiste chargerDentiste(int id) throws EntiteIntrouvableException {
        return utilisateurDao.trouverParId(id)
                .filter(Dentiste.class::isInstance)
                .map(Dentiste.class::cast)
                .orElseThrow(() -> new EntiteIntrouvableException("Ce dentiste n'existe pas."));
    }

    private Dentiste chargerDentisteActif(int id) throws MetierException {
        Dentiste dentiste = chargerDentiste(id);
        if (!dentiste.isActif()) {
            throw new ValidationException("dentiste", "Le compte de " + dentiste.getNomComplet()
                    + " est désactivé : il ne reçoit plus de rendez-vous.");
        }
        return dentiste;
    }
}
