package ma.emsi.dentagest.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

import ma.emsi.dentagest.dao.UtilisateurDao;
import ma.emsi.dentagest.exception.AuthentificationException;
import ma.emsi.dentagest.exception.CompteBloqueException;
import ma.emsi.dentagest.exception.EntiteIntrouvableException;
import ma.emsi.dentagest.exception.MetierException;
import ma.emsi.dentagest.exception.ValidationException;
import ma.emsi.dentagest.model.Utilisateur;
import ma.emsi.dentagest.util.MotDePasseUtil;
import ma.emsi.dentagest.util.Textes;

/**
 * Authentification (module M1) : connexion, déconnexion et changement de
 * mot de passe.
 *
 * <p>EF-01 : trois échecs consécutifs bloquent la saisie pendant une minute.
 * Le compteur d'échecs porte sur l'écran de connexion du poste, quel que
 * soit l'identifiant essayé : changer d'identifiant ne contourne pas le
 * blocage. Il est tenu en mémoire et revient à zéro après une connexion
 * réussie ou à la fin d'un blocage.</p>
 *
 * <p>L'heure est fournie par une {@link Clock} : les tests unitaires peuvent
 * ainsi « avancer le temps » sans attendre réellement une minute.</p>
 */
public class AuthentificationService {

    /** Nombre d'échecs consécutifs qui déclenche le blocage (EF-01). */
    public static final int NOMBRE_MAX_ECHECS = 3;

    /** Durée du blocage de la saisie (EF-01). */
    public static final Duration DUREE_BLOCAGE = Duration.ofMinutes(1);

    /**
     * Empreinte sans compte associé. Quand l'identifiant saisi n'existe pas,
     * on vérifie quand même le mot de passe contre cette empreinte : la
     * réponse prend ainsi le même temps que pour un identifiant existant, et
     * le temps de réponse ne révèle pas quels identifiants existent.
     */
    private static final String EMPREINTE_FACTICE = MotDePasseUtil.hacher("aucun-compte-ne-correspond");

    private final UtilisateurDao utilisateurDao;
    private final Session session;
    private final Clock horloge;

    private int echecsConsecutifs;
    private Instant finBlocage;

    public AuthentificationService(UtilisateurDao utilisateurDao, Session session) {
        this(utilisateurDao, session, Clock.systemDefaultZone());
    }

    public AuthentificationService(UtilisateurDao utilisateurDao, Session session, Clock horloge) {
        this.utilisateurDao = Objects.requireNonNull(utilisateurDao, "utilisateurDao");
        this.session = Objects.requireNonNull(session, "session");
        this.horloge = Objects.requireNonNull(horloge, "horloge");
    }

    /**
     * Authentifie un utilisateur et ouvre la session (EF-01).
     *
     * @return l'utilisateur connecté
     * @throws CompteBloqueException     si la saisie est bloquée, ou vient de l'être par ce troisième échec
     * @throws AuthentificationException si les identifiants sont incorrects ou le compte désactivé
     */
    public synchronized Utilisateur connecter(String login, String motDePasse) throws AuthentificationException {
        long attente = secondesDeBlocageRestantes();
        if (attente > 0) {
            throw new CompteBloqueException(attente);
        }
        if (Textes.estVide(login) || motDePasse == null || motDePasse.isEmpty()) {
            // saisie incomplète : ce n'est pas une tentative, elle n'est pas comptée
            throw new AuthentificationException("Saisissez votre identifiant et votre mot de passe.");
        }

        Optional<Utilisateur> trouve = utilisateurDao.trouverParLogin(normaliserLogin(login));
        String empreinte = trouve.map(Utilisateur::getEmpreinteMotDePasse).orElse(EMPREINTE_FACTICE);
        boolean motDePasseCorrect = MotDePasseUtil.verifier(motDePasse, empreinte);

        if (trouve.isEmpty() || !motDePasseCorrect) {
            // même message dans les deux cas, pour ne pas révéler si l'identifiant existe
            throw enregistrerEchec();
        }
        Utilisateur utilisateur = trouve.get();
        if (!utilisateur.isActif()) {
            throw new AuthentificationException(
                    "Ce compte est désactivé. Adressez-vous à l'administrateur du cabinet.");
        }
        echecsConsecutifs = 0;
        finBlocage = null;
        session.ouvrir(utilisateur);
        return utilisateur;
    }

    /** Compte un échec et prépare l'exception à lever ; au troisième, la saisie est bloquée. */
    private AuthentificationException enregistrerEchec() {
        echecsConsecutifs++;
        if (echecsConsecutifs >= NOMBRE_MAX_ECHECS) {
            echecsConsecutifs = 0;
            finBlocage = horloge.instant().plus(DUREE_BLOCAGE);
            return new CompteBloqueException(DUREE_BLOCAGE.toSeconds());
        }
        int restantes = NOMBRE_MAX_ECHECS - echecsConsecutifs;
        return new AuthentificationException("Identifiant ou mot de passe incorrect. Il vous reste "
                + restantes + (restantes > 1 ? " tentatives." : " tentative."));
    }

    /**
     * Nombre de secondes pendant lesquelles la saisie reste bloquée, arrondi
     * à la seconde supérieure ; 0 si elle n'est pas bloquée.
     */
    public synchronized long secondesDeBlocageRestantes() {
        if (finBlocage == null) {
            return 0;
        }
        Duration restant = Duration.between(horloge.instant(), finBlocage);
        if (restant.isZero() || restant.isNegative()) {
            finBlocage = null;
            return 0;
        }
        return (restant.toMillis() + 999) / 1000;
    }

    /** Ferme la session de l'utilisateur connecté (EF-03). */
    public void deconnecter() {
        session.fermer();
    }

    /**
     * Change le mot de passe de l'utilisateur connecté (EF-03). Le mot de
     * passe actuel est redemandé : une session laissée ouverte ne suffit pas
     * pour s'approprier le compte.
     *
     * @throws AuthentificationException si le mot de passe actuel est faux
     * @throws ValidationException       si le nouveau mot de passe ne respecte pas les règles
     */
    public void changerMotDePasse(String motDePasseActuel, String nouveau, String confirmation)
            throws MetierException {
        Utilisateur connecte = session.exigerConnexion();
        // on relit le compte en base : l'empreinte en mémoire peut dater
        Utilisateur compte = utilisateurDao.trouverParId(connecte.getId())
                .orElseThrow(() -> new EntiteIntrouvableException("Votre compte n'existe plus."));
        if (!MotDePasseUtil.verifier(motDePasseActuel, compte.getEmpreinteMotDePasse())) {
            throw new AuthentificationException("Le mot de passe actuel est incorrect.");
        }
        PolitiqueMotDePasse.valider(nouveau, confirmation);
        if (nouveau.equals(motDePasseActuel)) {
            throw new ValidationException("motDePasse", "Le nouveau mot de passe doit être différent de l'actuel.");
        }
        String empreinte = MotDePasseUtil.hacher(nouveau);
        utilisateurDao.modifierMotDePasse(compte.getId(), empreinte);
        connecte.setEmpreinteMotDePasse(empreinte);
    }

    /** Les identifiants sont enregistrés en minuscules : la saisie n'est pas sensible à la casse. */
    static String normaliserLogin(String login) {
        return login == null ? null : login.trim().toLowerCase(Locale.ROOT);
    }
}
