package ma.emsi.dentagest.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import ma.emsi.dentagest.dao.TransactionsDirectes;
import ma.emsi.dentagest.dao.UtilisateurDaoMemoire;
import ma.emsi.dentagest.exception.DroitInsuffisantException;
import ma.emsi.dentagest.exception.EntiteIntrouvableException;
import ma.emsi.dentagest.exception.ValidationException;
import ma.emsi.dentagest.model.Dentiste;
import ma.emsi.dentagest.model.Profil;
import ma.emsi.dentagest.model.Secretaire;
import ma.emsi.dentagest.model.Utilisateur;
import ma.emsi.dentagest.util.MotDePasseUtil;

@DisplayName("Gestion des utilisateurs (EF-02)")
class UtilisateurServiceTest {

    private static final String MOT_DE_PASSE = "motdepasse1";

    private UtilisateurDaoMemoire dao;
    private TransactionsDirectes transactions;
    private Session session;
    private UtilisateurService service;

    private Utilisateur admin;
    private Utilisateur dentiste;
    private Utilisateur secretaire;

    @BeforeEach
    void preparer() {
        dao = new UtilisateurDaoMemoire();
        transactions = new TransactionsDirectes();
        session = new Session();
        service = new UtilisateurService(dao, session, transactions);

        admin = ajouter("admin", Profil.ADMINISTRATEUR, "Idrissi", "Karim");
        dentiste = ajouter("dr.alami", Profil.DENTISTE, "Alami", "Youssef");
        secretaire = ajouter("secretaire", Profil.SECRETAIRE, "Tazi", "Salma");

        session.ouvrir(admin); // par défaut, les tests agissent en tant qu'administrateur
    }

    private Utilisateur ajouter(String login, Profil profil, String nom, String prenom) {
        Utilisateur compte = Utilisateur.creer(profil);
        compte.setLogin(login);
        compte.setNom(nom);
        compte.setPrenom(prenom);
        compte.setEmpreinteMotDePasse(MotDePasseUtil.hacher(MOT_DE_PASSE, 4));
        dao.creer(compte);
        return compte;
    }

    private static SaisieUtilisateur saisie(String login, Profil profil) {
        return new SaisieUtilisateur(login, profil, "Bennani", "Leila", "0661100300", "Chirurgie buccale");
    }

    // ------------------------------------------------------------------
    //  Droits d'accès
    // ------------------------------------------------------------------

    @Test
    @DisplayName("seul l'administrateur peut lister et gérer les comptes")
    void reserveALAdministrateur() {
        for (Utilisateur nonAdmin : List.of(dentiste, secretaire)) {
            session.ouvrir(nonAdmin);
            assertThrows(DroitInsuffisantException.class, () -> service.lister());
            assertThrows(DroitInsuffisantException.class,
                    () -> service.creer(saisie("nouveau", Profil.SECRETAIRE), MOT_DE_PASSE, MOT_DE_PASSE));
            assertThrows(DroitInsuffisantException.class,
                    () -> service.modifier(admin.getId(), saisie("admin", Profil.SECRETAIRE)));
            assertThrows(DroitInsuffisantException.class, () -> service.definirActif(admin.getId(), false));
            assertThrows(DroitInsuffisantException.class,
                    () -> service.reinitialiserMotDePasse(admin.getId(), MOT_DE_PASSE, MOT_DE_PASSE));
        }
        assertEquals(3, dao.taille(), "aucun compte ne doit avoir été créé");
        assertTrue(dao.trouverParId(admin.getId()).orElseThrow().isActif());
    }

    @Test
    @DisplayName("sans session ouverte, tout est refusé")
    void refuseSansSession() {
        session.fermer();
        assertThrows(DroitInsuffisantException.class, () -> service.lister());
    }

    @Test
    @DisplayName("la liste est triée par nom puis prénom")
    void listeTriee() throws Exception {
        ajouter("z.alami", Profil.SECRETAIRE, "alami", "Amina");

        List<String> logins = service.lister().stream().map(Utilisateur::getLogin).toList();

        assertEquals(List.of("z.alami", "dr.alami", "admin", "secretaire"), logins);
    }

    // ------------------------------------------------------------------
    //  Création
    // ------------------------------------------------------------------

    @Test
    @DisplayName("la création normalise la saisie, hache le mot de passe et active le compte")
    void creation() throws Exception {
        Utilisateur cree = service.creer(
                new SaisieUtilisateur("  Dr.Bennani ", Profil.DENTISTE, " Bennani ", " Leila ", " 0661100300 ",
                        " Chirurgie buccale "),
                MOT_DE_PASSE, MOT_DE_PASSE);

        assertNotNull(cree.getId());
        Utilisateur relu = dao.trouverParId(cree.getId()).orElseThrow();
        assertInstanceOf(Dentiste.class, relu);
        assertEquals("dr.bennani", relu.getLogin());
        assertEquals("Bennani", relu.getNom());
        assertEquals("Leila", relu.getPrenom());
        assertEquals("0661100300", relu.getTelephone());
        assertEquals("Chirurgie buccale", ((Dentiste) relu).getSpecialite());
        assertTrue(relu.isActif());
        // RG-08 : seule l'empreinte est stockée
        assertNotEquals(MOT_DE_PASSE, relu.getEmpreinteMotDePasse());
        assertTrue(MotDePasseUtil.verifier(MOT_DE_PASSE, relu.getEmpreinteMotDePasse()));
        assertEquals(1, transactions.getNombreDeTransactions());
    }

    @Test
    @DisplayName("les champs facultatifs vides sont enregistrés à null")
    void champsFacultatifs() throws Exception {
        Utilisateur cree = service.creer(
                new SaisieUtilisateur("n.fassi", Profil.SECRETAIRE, "Fassi", "Nawal", "   ", "Orthodontie"),
                MOT_DE_PASSE, MOT_DE_PASSE);

        assertInstanceOf(Secretaire.class, cree);
        assertNull(cree.getTelephone());
    }

    @ParameterizedTest(name = "login « {0} » déjà pris")
    @ValueSource(strings = {"admin", "ADMIN", " Admin "})
    @DisplayName("deux comptes ne peuvent pas avoir le même login")
    void loginEnDouble(String login) {
        ValidationException erreur = assertThrows(ValidationException.class,
                () -> service.creer(saisie(login, Profil.SECRETAIRE), MOT_DE_PASSE, MOT_DE_PASSE));

        assertEquals("login", erreur.getChamp());
        assertEquals(3, dao.taille());
    }

    @ParameterizedTest(name = "login « {0} » refusé")
    @ValueSource(strings = {"", "  ", "ab", "1admin", "nom prenom", "héloïse", "a@b", ".point"})
    @DisplayName("le login doit respecter le format attendu")
    void loginInvalide(String login) {
        ValidationException erreur = assertThrows(ValidationException.class,
                () -> service.creer(saisie(login, Profil.SECRETAIRE), MOT_DE_PASSE, MOT_DE_PASSE));
        assertEquals("login", erreur.getChamp());
    }

    @ParameterizedTest(name = "{0} : « {1} », « {2} », « {3} »")
    @CsvSource(nullValues = "NULL", value = {
            "nom,          '',       Leila,    0661100300",
            "nom,          NULL,     Leila,    0661100300",
            "prenom,       Bennani,  '   ',    0661100300",
            "telephone,    Bennani,  Leila,    12ab",
            "telephone,    Bennani,  Leila,    123",
    })
    @DisplayName("les champs obligatoires et le format du téléphone sont contrôlés")
    void champsControles(String champAttendu, String nom, String prenom, String telephone) {
        SaisieUtilisateur invalide = new SaisieUtilisateur("nouveau", Profil.SECRETAIRE, nom, prenom, telephone, null);

        ValidationException erreur = assertThrows(ValidationException.class,
                () -> service.creer(invalide, MOT_DE_PASSE, MOT_DE_PASSE));
        assertEquals(champAttendu, erreur.getChamp());
    }

    @Test
    @DisplayName("le profil et un mot de passe conforme sont obligatoires")
    void profilEtMotDePasseObligatoires() {
        ValidationException sansProfil = assertThrows(ValidationException.class,
                () -> service.creer(saisie("nouveau", null), MOT_DE_PASSE, MOT_DE_PASSE));
        assertEquals("profil", sansProfil.getChamp());

        ValidationException motDePasseFaible = assertThrows(ValidationException.class,
                () -> service.creer(saisie("nouveau", Profil.SECRETAIRE), "court1", "court1"));
        assertEquals("motDePasse", motDePasseFaible.getChamp());

        ValidationException confirmationDifferente = assertThrows(ValidationException.class,
                () -> service.creer(saisie("nouveau", Profil.SECRETAIRE), MOT_DE_PASSE, "autrechose1"));
        assertEquals("confirmation", confirmationDifferente.getChamp());

        assertEquals(3, dao.taille());
    }

    // ------------------------------------------------------------------
    //  Modification
    // ------------------------------------------------------------------

    @Test
    @DisplayName("la modification ne touche ni au mot de passe ni à l'état actif")
    void modification() throws Exception {
        String empreinteAvant = dao.trouverParId(secretaire.getId()).orElseThrow().getEmpreinteMotDePasse();

        service.modifier(secretaire.getId(),
                new SaisieUtilisateur("s.tazi", Profil.SECRETAIRE, "Tazi El Fassi", "Salma", "0661999888", null));

        Utilisateur relu = dao.trouverParId(secretaire.getId()).orElseThrow();
        assertEquals("s.tazi", relu.getLogin());
        assertEquals("Tazi El Fassi", relu.getNom());
        assertEquals("0661999888", relu.getTelephone());
        assertEquals(empreinteAvant, relu.getEmpreinteMotDePasse());
        assertTrue(relu.isActif());
    }

    @Test
    @DisplayName("un compte peut garder son login, mais pas prendre celui d'un autre")
    void loginUniqueEnModification() throws Exception {
        service.modifier(secretaire.getId(), saisie("secretaire", Profil.SECRETAIRE)); // inchangé : accepté

        ValidationException erreur = assertThrows(ValidationException.class,
                () -> service.modifier(secretaire.getId(), saisie("dr.alami", Profil.SECRETAIRE)));
        assertEquals("login", erreur.getChamp());
    }

    @Test
    @DisplayName("changer le profil change la classe de l'utilisateur")
    void changementDeProfil() throws Exception {
        Utilisateur modifie = service.modifier(dentiste.getId(), saisie("dr.alami", Profil.SECRETAIRE));

        assertInstanceOf(Secretaire.class, modifie);
        assertInstanceOf(Secretaire.class, dao.trouverParId(dentiste.getId()).orElseThrow());
        assertEquals(dentiste.getId(), modifie.getId());
    }

    @Test
    @DisplayName("un dentiste ayant des rendez-vous ou des consultations garde son profil")
    void dentisteAvecActiviteGardeSonProfil() {
        dao.declarerActiviteDeDentiste(dentiste.getId());

        ValidationException erreur = assertThrows(ValidationException.class,
                () -> service.modifier(dentiste.getId(), saisie("dr.alami", Profil.SECRETAIRE)));
        assertEquals("profil", erreur.getChamp());
        assertInstanceOf(Dentiste.class, dao.trouverParId(dentiste.getId()).orElseThrow());
    }

    @Test
    @DisplayName("un dentiste ayant une activité peut toujours modifier ses autres informations")
    void dentisteAvecActiviteResteModifiable() throws Exception {
        dao.declarerActiviteDeDentiste(dentiste.getId());

        service.modifier(dentiste.getId(),
                new SaisieUtilisateur("dr.alami", Profil.DENTISTE, "Alami", "Youssef", null, "Parodontologie"));

        assertEquals("Parodontologie", ((Dentiste) dao.trouverParId(dentiste.getId()).orElseThrow()).getSpecialite());
    }

    @Test
    @DisplayName("l'administrateur ne peut pas changer son propre profil")
    void pasDeChangementDeSonPropreProfil() {
        ajouter("admin2", Profil.ADMINISTRATEUR, "Second", "Admin"); // il n'est pas le dernier administrateur

        ValidationException erreur = assertThrows(ValidationException.class,
                () -> service.modifier(admin.getId(), saisie("admin", Profil.SECRETAIRE)));
        assertEquals("profil", erreur.getChamp());
        assertEquals(Profil.ADMINISTRATEUR, dao.trouverParId(admin.getId()).orElseThrow().getProfil());
    }

    @Test
    @DisplayName("le dernier administrateur actif garde son profil")
    void dernierAdministrateurGardeSonProfil() {
        Utilisateur admin2 = ajouter("admin2", Profil.ADMINISTRATEUR, "Second", "Admin");
        // l'administrateur connecté a été désactivé entre-temps depuis un autre poste
        dao.definirActif(admin.getId(), false);

        ValidationException erreur = assertThrows(ValidationException.class,
                () -> service.modifier(admin2.getId(), saisie("admin2", Profil.SECRETAIRE)));
        assertEquals("profil", erreur.getChamp());
    }

    @Test
    @DisplayName("quand l'administrateur modifie sa propre fiche, la session est mise à jour")
    void sessionMiseAJour() throws Exception {
        service.modifier(admin.getId(),
                new SaisieUtilisateur("admin", Profil.ADMINISTRATEUR, "Idrissi", "Karim Amine", null, null));

        assertEquals("Karim Amine", session.getUtilisateur().getPrenom());
    }

    @Test
    @DisplayName("modifier un compte inexistant est signalé")
    void compteInexistant() {
        assertThrows(EntiteIntrouvableException.class, () -> service.modifier(999, saisie("fantome", Profil.SECRETAIRE)));
        assertThrows(EntiteIntrouvableException.class, () -> service.definirActif(999, false));
        assertThrows(EntiteIntrouvableException.class,
                () -> service.reinitialiserMotDePasse(999, MOT_DE_PASSE, MOT_DE_PASSE));
    }

    // ------------------------------------------------------------------
    //  Activation et désactivation
    // ------------------------------------------------------------------

    @Test
    @DisplayName("un compte peut être désactivé puis réactivé")
    void desactivationPuisReactivation() throws Exception {
        service.definirActif(secretaire.getId(), false);
        assertFalse(dao.trouverParId(secretaire.getId()).orElseThrow().isActif());

        service.definirActif(secretaire.getId(), true);
        assertTrue(dao.trouverParId(secretaire.getId()).orElseThrow().isActif());
    }

    @Test
    @DisplayName("un compte désactivé ne peut plus se connecter")
    void compteDesactiveNeSeConnectePlus() throws Exception {
        service.definirActif(secretaire.getId(), false);

        AuthentificationService authentification = new AuthentificationService(dao, new Session());
        assertThrows(ma.emsi.dentagest.exception.AuthentificationException.class,
                () -> authentification.connecter("secretaire", MOT_DE_PASSE));
    }

    @Test
    @DisplayName("l'administrateur ne peut pas désactiver son propre compte")
    void pasDAutoDesactivation() {
        ajouter("admin2", Profil.ADMINISTRATEUR, "Second", "Admin");

        assertThrows(ValidationException.class, () -> service.definirActif(admin.getId(), false));
        assertTrue(dao.trouverParId(admin.getId()).orElseThrow().isActif());
    }

    @Test
    @DisplayName("le dernier administrateur actif ne peut pas être désactivé")
    void dernierAdministrateurNonDesactivable() {
        Utilisateur admin2 = ajouter("admin2", Profil.ADMINISTRATEUR, "Second", "Admin");
        dao.definirActif(admin.getId(), false); // désactivé entre-temps depuis un autre poste

        assertThrows(ValidationException.class, () -> service.definirActif(admin2.getId(), false));
        assertTrue(dao.trouverParId(admin2.getId()).orElseThrow().isActif());
    }

    @Test
    @DisplayName("un administrateur peut en désactiver un autre tant qu'il en reste un actif")
    void desactivationDUnAutreAdministrateur() throws Exception {
        Utilisateur admin2 = ajouter("admin2", Profil.ADMINISTRATEUR, "Second", "Admin");

        service.definirActif(admin2.getId(), false);

        assertFalse(dao.trouverParId(admin2.getId()).orElseThrow().isActif());
        assertEquals(1, dao.compterAdministrateursActifs());
    }

    // ------------------------------------------------------------------
    //  Réinitialisation du mot de passe
    // ------------------------------------------------------------------

    @Test
    @DisplayName("après réinitialisation, seul le nouveau mot de passe fonctionne")
    void reinitialisation() throws Exception {
        service.reinitialiserMotDePasse(secretaire.getId(), "bienvenue2026", "bienvenue2026");

        String empreinte = dao.trouverParId(secretaire.getId()).orElseThrow().getEmpreinteMotDePasse();
        assertTrue(MotDePasseUtil.verifier("bienvenue2026", empreinte));
        assertFalse(MotDePasseUtil.verifier(MOT_DE_PASSE, empreinte));
    }

    @Test
    @DisplayName("la réinitialisation applique les règles de mot de passe")
    void reinitialisationControlee() {
        ValidationException erreur = assertThrows(ValidationException.class,
                () -> service.reinitialiserMotDePasse(secretaire.getId(), "sanschiffre", "sanschiffre"));
        assertEquals("motDePasse", erreur.getChamp());
    }

    // ------------------------------------------------------------------
    //  Recherche et tri en mémoire
    // ------------------------------------------------------------------

    @Test
    @DisplayName("les filtres se combinent et ignorent la casse et les accents")
    void filtres() throws Exception {
        service.definirActif(secretaire.getId(), false);
        List<Utilisateur> tous = service.lister();

        assertEquals(List.of("dr.alami"), logins(tous, FiltresUtilisateur.contient("ALA")));
        assertEquals(List.of("secretaire"), logins(tous, FiltresUtilisateur.contient("sécrétaire")));
        assertEquals(List.of("dr.alami"), logins(tous, FiltresUtilisateur.deProfil(Profil.DENTISTE)));
        assertEquals(List.of("dr.alami", "admin"), logins(tous, FiltresUtilisateur.actifsSeulement()));
        assertEquals(List.of(), logins(tous,
                FiltresUtilisateur.contient("tazi").and(FiltresUtilisateur.actifsSeulement())));
        assertEquals(3, logins(tous, FiltresUtilisateur.contient("  ").and(FiltresUtilisateur.deProfil(null))).size());
    }

    private static List<String> logins(List<Utilisateur> utilisateurs,
                                       java.util.function.Predicate<Utilisateur> filtre) {
        return UtilisateurService.filtrer(utilisateurs, filtre, FiltresUtilisateur.PAR_NOM).stream()
                .map(Utilisateur::getLogin)
                .toList();
    }
}
