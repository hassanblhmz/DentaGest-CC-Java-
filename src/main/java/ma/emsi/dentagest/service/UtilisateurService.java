package ma.emsi.dentagest.service;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;
import java.util.regex.Pattern;

import ma.emsi.dentagest.dao.GestionnaireTransactions;
import ma.emsi.dentagest.dao.UtilisateurDao;
import ma.emsi.dentagest.exception.ContrainteUniciteException;
import ma.emsi.dentagest.exception.EntiteIntrouvableException;
import ma.emsi.dentagest.exception.MetierException;
import ma.emsi.dentagest.exception.ValidationException;
import ma.emsi.dentagest.model.Dentiste;
import ma.emsi.dentagest.model.Fonctionnalite;
import ma.emsi.dentagest.model.Profil;
import ma.emsi.dentagest.model.Utilisateur;
import ma.emsi.dentagest.util.MotDePasseUtil;
import ma.emsi.dentagest.util.Textes;

/**
 * Gestion des comptes utilisateurs par l'administrateur (EF-02) : création,
 * modification, attribution du profil, désactivation et réinitialisation du
 * mot de passe.
 *
 * <p>Chaque méthode vérifie d'abord les droits de l'utilisateur connecté,
 * puis les données, et exécute les lectures et écritures liées dans une même
 * transaction.</p>
 *
 * <p>Règles protégeant l'accès à l'application :</p>
 * <ul>
 *   <li>un administrateur ne peut ni se désactiver ni changer son propre profil ;</li>
 *   <li>il reste toujours au moins un administrateur actif ;</li>
 *   <li>un dentiste qui a des rendez-vous ou des consultations garde son profil
 *       (son compte peut en revanche être désactivé).</li>
 * </ul>
 */
public class UtilisateurService {

    /** Login : 3 à 50 caractères, une lettre puis des lettres minuscules, chiffres, points, tirets. */
    private static final Pattern FORMAT_LOGIN = Pattern.compile("[a-z][a-z0-9._-]{2,49}");

    /** Téléphone : 8 à 20 caractères, chiffres et espaces, avec un « + » initial facultatif. */
    private static final Pattern FORMAT_TELEPHONE = Pattern.compile("\\+?[0-9][0-9 ]{7,18}");

    private static final int LONGUEUR_MAX_NOM = 60;
    private static final int LONGUEUR_MAX_SPECIALITE = 80;

    private final UtilisateurDao utilisateurDao;
    private final Session session;
    private final GestionnaireTransactions transactions;

    public UtilisateurService(UtilisateurDao utilisateurDao, Session session, GestionnaireTransactions transactions) {
        this.utilisateurDao = Objects.requireNonNull(utilisateurDao, "utilisateurDao");
        this.session = Objects.requireNonNull(session, "session");
        this.transactions = Objects.requireNonNull(transactions, "transactions");
    }

    // ------------------------------------------------------------------
    //  Consultation
    // ------------------------------------------------------------------

    /** Liste tous les comptes, triés par nom puis prénom. */
    public List<Utilisateur> lister() throws MetierException {
        session.exigerAcces(Fonctionnalite.UTILISATEURS);
        return utilisateurDao.trouverTous().stream()
                .sorted(FiltresUtilisateur.PAR_NOM)
                .toList();
    }

    /**
     * Filtre et trie une liste de comptes déjà chargée (recherche
     * instantanée de l'écran, sans nouvel accès à la base).
     *
     * @param filtre critère de sélection, voir {@link FiltresUtilisateur}
     * @param tri    ordre du résultat
     */
    public static List<Utilisateur> filtrer(List<Utilisateur> utilisateurs, Predicate<Utilisateur> filtre,
                                            Comparator<Utilisateur> tri) {
        return utilisateurs.stream()
                .filter(filtre)
                .sorted(tri)
                .toList();
    }

    // ------------------------------------------------------------------
    //  Création et modification
    // ------------------------------------------------------------------

    /**
     * Crée un compte actif avec son mot de passe initial.
     *
     * @return le compte créé, avec son identifiant
     * @throws ValidationException si une donnée est incorrecte ou si le login est déjà pris
     */
    public Utilisateur creer(SaisieUtilisateur saisie, String motDePasse, String confirmation)
            throws MetierException {
        session.exigerEcriture(Fonctionnalite.UTILISATEURS);
        SaisieUtilisateur donnees = controler(saisie);
        PolitiqueMotDePasse.valider(motDePasse, confirmation);
        // le hachage est lent : on le fait avant d'ouvrir la transaction
        String empreinte = MotDePasseUtil.hacher(motDePasse);

        try {
            return transactions.enTransaction(() -> {
                if (utilisateurDao.trouverParLogin(donnees.login()).isPresent()) {
                    throw loginDejaUtilise(donnees.login());
                }
                Utilisateur utilisateur = Utilisateur.creer(donnees.profil());
                appliquer(donnees, utilisateur);
                utilisateur.setEmpreinteMotDePasse(empreinte);
                utilisateur.setActif(true);
                utilisateurDao.creer(utilisateur);
                return utilisateur;
            });
        } catch (ContrainteUniciteException e) {
            // un autre poste a créé le même login entre notre contrôle et l'insertion
            throw loginDejaUtilise(donnees.login());
        }
    }

    /**
     * Modifie un compte : login, nom, prénom, téléphone, spécialité et profil.
     * Le mot de passe et l'état actif ne sont pas concernés.
     *
     * @return le compte modifié (une nouvelle instance si le profil a changé)
     */
    public Utilisateur modifier(int id, SaisieUtilisateur saisie) throws MetierException {
        session.exigerEcriture(Fonctionnalite.UTILISATEURS);
        SaisieUtilisateur donnees = controler(saisie);

        Utilisateur modifie;
        try {
            modifie = transactions.enTransaction(() -> {
                Utilisateur existant = charger(id);

                boolean loginPrisParUnAutre = utilisateurDao.trouverParLogin(donnees.login())
                        .filter(autre -> !autre.getId().equals(existant.getId()))
                        .isPresent();
                if (loginPrisParUnAutre) {
                    throw loginDejaUtilise(donnees.login());
                }
                if (existant.getProfil() != donnees.profil()) {
                    controlerChangementDeProfil(existant);
                }

                // le profil détermine la classe : on reconstruit l'objet avec le profil demandé
                Utilisateur resultat = Utilisateur.creer(donnees.profil());
                resultat.setId(existant.getId());
                resultat.setEmpreinteMotDePasse(existant.getEmpreinteMotDePasse());
                resultat.setActif(existant.isActif());
                resultat.setDateCreation(existant.getDateCreation());
                appliquer(donnees, resultat);
                utilisateurDao.modifier(resultat);
                return resultat;
            });
        } catch (ContrainteUniciteException e) {
            throw loginDejaUtilise(donnees.login());
        }
        if (session.estUtilisateurConnecte(modifie.getId())) {
            // l'administrateur a modifié sa propre fiche : la session reflète les nouvelles données
            session.ouvrir(modifie);
        }
        return modifie;
    }

    /** Refuse un changement de profil qui ferait perdre l'accès à l'administration ou casserait l'historique. */
    private void controlerChangementDeProfil(Utilisateur existant) throws ValidationException {
        if (session.estUtilisateurConnecte(existant.getId())) {
            throw new ValidationException("profil", "Vous ne pouvez pas changer votre propre profil.");
        }
        if (estDernierAdministrateurActif(existant)) {
            throw new ValidationException("profil",
                    "Ce compte est le dernier administrateur actif : son profil ne peut pas être changé.");
        }
        if (existant.getProfil() == Profil.DENTISTE && utilisateurDao.aUneActiviteDeDentiste(existant.getId())) {
            throw new ValidationException("profil", "Ce dentiste a des rendez-vous ou des consultations : "
                    + "son profil ne peut pas être changé. Vous pouvez désactiver son compte.");
        }
    }

    // ------------------------------------------------------------------
    //  Activation, désactivation, mot de passe
    // ------------------------------------------------------------------

    /**
     * Active ou désactive un compte. Un compte désactivé ne peut plus se
     * connecter, mais reste dans la base avec son historique.
     */
    public void definirActif(int id, boolean actif) throws MetierException {
        session.exigerEcriture(Fonctionnalite.UTILISATEURS);
        transactions.enTransactionSansResultat(() -> {
            Utilisateur existant = charger(id);
            if (!actif) {
                if (session.estUtilisateurConnecte(id)) {
                    throw new ValidationException("Vous ne pouvez pas désactiver votre propre compte.");
                }
                if (estDernierAdministrateurActif(existant)) {
                    throw new ValidationException(
                            "Ce compte est le dernier administrateur actif : il ne peut pas être désactivé.");
                }
            }
            utilisateurDao.definirActif(id, actif);
        });
    }

    /**
     * Attribue un nouveau mot de passe à un compte, par exemple quand son
     * titulaire l'a oublié. L'administrateur ne connaît jamais l'ancien.
     */
    public void reinitialiserMotDePasse(int id, String nouveau, String confirmation) throws MetierException {
        session.exigerEcriture(Fonctionnalite.UTILISATEURS);
        PolitiqueMotDePasse.valider(nouveau, confirmation);
        String empreinte = MotDePasseUtil.hacher(nouveau);
        transactions.enTransactionSansResultat(() -> {
            charger(id);
            utilisateurDao.modifierMotDePasse(id, empreinte);
        });
        if (session.estUtilisateurConnecte(id)) {
            session.getUtilisateur().setEmpreinteMotDePasse(empreinte);
        }
    }

    // ------------------------------------------------------------------
    //  Contrôles
    // ------------------------------------------------------------------

    private Utilisateur charger(int id) throws EntiteIntrouvableException {
        return utilisateurDao.trouverParId(id)
                .orElseThrow(() -> new EntiteIntrouvableException(
                        "Ce compte n'existe plus. Actualisez la liste des utilisateurs."));
    }

    private boolean estDernierAdministrateurActif(Utilisateur utilisateur) {
        return utilisateur.getProfil() == Profil.ADMINISTRATEUR
                && utilisateur.isActif()
                && utilisateurDao.compterAdministrateursActifs() <= 1;
    }

    /**
     * Contrôle la saisie et la retourne normalisée : espaces superflus
     * retirés, login en minuscules, champs facultatifs vides ramenés à
     * {@code null}, spécialité conservée pour un dentiste seulement.
     */
    private static SaisieUtilisateur controler(SaisieUtilisateur saisie) throws ValidationException {
        if (saisie == null) {
            throw new ValidationException("Les données du compte sont obligatoires.");
        }
        String login = AuthentificationService.normaliserLogin(saisie.login());
        if (Textes.estVide(login)) {
            throw new ValidationException("login", "Le login est obligatoire.");
        }
        if (!FORMAT_LOGIN.matcher(login).matches()) {
            throw new ValidationException("login", "Le login doit contenir de 3 à 50 caractères : il commence par "
                    + "une lettre et n'utilise que des lettres sans accent, des chiffres, des points et des tirets.");
        }
        String nom = obligatoire("nom", "Le nom", saisie.nom(), LONGUEUR_MAX_NOM);
        String prenom = obligatoire("prenom", "Le prénom", saisie.prenom(), LONGUEUR_MAX_NOM);
        if (saisie.profil() == null) {
            throw new ValidationException("profil", "Le profil est obligatoire.");
        }
        String telephone = Textes.nettoyer(saisie.telephone());
        if (telephone != null && !FORMAT_TELEPHONE.matcher(telephone).matches()) {
            throw new ValidationException("telephone",
                    "Le téléphone doit contenir de 8 à 20 chiffres, par exemple 0661234567.");
        }
        String specialite = saisie.profil() == Profil.DENTISTE ? Textes.nettoyer(saisie.specialite()) : null;
        if (specialite != null && specialite.length() > LONGUEUR_MAX_SPECIALITE) {
            throw new ValidationException("specialite",
                    "La spécialité ne doit pas dépasser " + LONGUEUR_MAX_SPECIALITE + " caractères.");
        }
        return new SaisieUtilisateur(login, saisie.profil(), nom, prenom, telephone, specialite);
    }

    private static String obligatoire(String champ, String libelle, String valeur, int longueurMax)
            throws ValidationException {
        String nettoyee = Textes.nettoyer(valeur);
        if (nettoyee == null) {
            throw new ValidationException(champ, libelle + " est obligatoire.");
        }
        if (nettoyee.length() > longueurMax) {
            throw new ValidationException(champ, libelle + " ne doit pas dépasser " + longueurMax + " caractères.");
        }
        return nettoyee;
    }

    /** Reporte la saisie contrôlée dans l'objet métier. */
    private static void appliquer(SaisieUtilisateur donnees, Utilisateur utilisateur) {
        utilisateur.setLogin(donnees.login());
        utilisateur.setNom(donnees.nom());
        utilisateur.setPrenom(donnees.prenom());
        utilisateur.setTelephone(donnees.telephone());
        if (utilisateur instanceof Dentiste dentiste) {
            dentiste.setSpecialite(donnees.specialite());
        }
    }

    private static ValidationException loginDejaUtilise(String login) {
        return new ValidationException("login", "Le login « " + login + " » est déjà utilisé par un autre compte.");
    }
}
