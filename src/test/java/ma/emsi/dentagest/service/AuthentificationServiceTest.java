package ma.emsi.dentagest.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import ma.emsi.dentagest.dao.UtilisateurDaoMemoire;
import ma.emsi.dentagest.exception.AuthentificationException;
import ma.emsi.dentagest.exception.CompteBloqueException;
import ma.emsi.dentagest.exception.DroitInsuffisantException;
import ma.emsi.dentagest.exception.ValidationException;
import ma.emsi.dentagest.model.Administrateur;
import ma.emsi.dentagest.model.Profil;
import ma.emsi.dentagest.model.Utilisateur;
import ma.emsi.dentagest.util.MotDePasseUtil;

@DisplayName("Authentification (EF-01, EF-03, RG-08)")
class AuthentificationServiceTest {

    private static final String MOT_DE_PASSE = "admin123";

    private UtilisateurDaoMemoire dao;
    private Session session;
    private HorlogeReglable horloge;
    private AuthentificationService service;

    @BeforeEach
    void preparer() {
        dao = new UtilisateurDaoMemoire();
        session = new Session();
        horloge = new HorlogeReglable();
        service = new AuthentificationService(dao, session, horloge);

        ajouterCompte("admin", Profil.ADMINISTRATEUR, MOT_DE_PASSE, true);
        ajouterCompte("ancien", Profil.SECRETAIRE, "secret123", false);
    }

    private void ajouterCompte(String login, Profil profil, String motDePasse, boolean actif) {
        Utilisateur compte = Utilisateur.creer(profil);
        compte.setLogin(login);
        compte.setNom("Nom");
        compte.setPrenom("Prenom");
        compte.setActif(actif);
        // coût BCrypt minimal : les tests restent rapides
        compte.setEmpreinteMotDePasse(MotDePasseUtil.hacher(motDePasse, 4));
        dao.creer(compte);
    }

    private void echouer(int fois) {
        for (int i = 0; i < fois; i++) {
            assertThrows(AuthentificationException.class, () -> service.connecter("admin", "faux-mot-de-passe"));
        }
    }

    // ------------------------------------------------------------------
    //  Connexion
    // ------------------------------------------------------------------

    @Test
    @DisplayName("des identifiants corrects ouvrent la session")
    void connexionReussie() throws Exception {
        Utilisateur connecte = service.connecter("admin", MOT_DE_PASSE);

        assertInstanceOf(Administrateur.class, connecte);
        assertTrue(session.estOuverte());
        assertSame(connecte, session.getUtilisateur());
    }

    @Test
    @DisplayName("le login est insensible à la casse et aux espaces autour")
    void loginNormalise() throws Exception {
        assertEquals("admin", service.connecter("  ADMIN ", MOT_DE_PASSE).getLogin());
    }

    @Test
    @DisplayName("un mot de passe faux est refusé et indique les tentatives restantes")
    void motDePasseIncorrect() {
        AuthentificationException erreur =
                assertThrows(AuthentificationException.class, () -> service.connecter("admin", "mauvais"));

        assertTrue(erreur.getMessage().contains("2 tentatives"), erreur.getMessage());
        assertFalse(session.estOuverte());
    }

    @Test
    @DisplayName("un login inconnu donne le même message qu'un mot de passe faux")
    void loginInconnu() {
        AuthentificationException inconnu =
                assertThrows(AuthentificationException.class, () -> service.connecter("personne", MOT_DE_PASSE));
        service = new AuthentificationService(dao, session, horloge); // compteur remis à zéro
        AuthentificationException faux =
                assertThrows(AuthentificationException.class, () -> service.connecter("admin", "mauvais"));

        assertEquals(faux.getMessage(), inconnu.getMessage());
    }

    @Test
    @DisplayName("un compte désactivé ne peut pas se connecter, même avec le bon mot de passe")
    void compteDesactive() {
        AuthentificationException erreur =
                assertThrows(AuthentificationException.class, () -> service.connecter("ancien", "secret123"));

        assertTrue(erreur.getMessage().contains("désactivé"));
        assertFalse(session.estOuverte());
    }

    @Test
    @DisplayName("une saisie incomplète n'est pas comptée comme un échec")
    void saisieIncomplete() throws Exception {
        for (int i = 0; i < 5; i++) {
            assertThrows(AuthentificationException.class, () -> service.connecter("", ""));
            assertThrows(AuthentificationException.class, () -> service.connecter("admin", ""));
            assertThrows(AuthentificationException.class, () -> service.connecter(null, null));
        }
        assertEquals(0, service.secondesDeBlocageRestantes());
        service.connecter("admin", MOT_DE_PASSE); // toujours possible
    }

    // ------------------------------------------------------------------
    //  Blocage après trois échecs (EF-01)
    // ------------------------------------------------------------------

    @Test
    @DisplayName("le troisième échec consécutif bloque la saisie pendant une minute")
    void troisEchecsBloquent() {
        echouer(2);
        CompteBloqueException blocage =
                assertThrows(CompteBloqueException.class, () -> service.connecter("admin", "encore-faux"));

        assertEquals(60, blocage.getSecondesRestantes());
        assertEquals(60, service.secondesDeBlocageRestantes());
    }

    @Test
    @DisplayName("pendant le blocage, même le bon mot de passe est refusé")
    void bonMotDePasseRefusePendantLeBlocage() {
        echouer(3);
        horloge.avancer(Duration.ofSeconds(20));

        CompteBloqueException blocage =
                assertThrows(CompteBloqueException.class, () -> service.connecter("admin", MOT_DE_PASSE));
        assertEquals(40, blocage.getSecondesRestantes());
        assertFalse(session.estOuverte());
    }

    @Test
    @DisplayName("le blocage est levé exactement au bout d'une minute")
    void blocageLeveApresUneMinute() throws Exception {
        echouer(3);

        horloge.avancer(Duration.ofSeconds(59));
        assertEquals(1, service.secondesDeBlocageRestantes());
        assertThrows(CompteBloqueException.class, () -> service.connecter("admin", MOT_DE_PASSE));

        horloge.avancer(Duration.ofSeconds(1));
        assertEquals(0, service.secondesDeBlocageRestantes());
        service.connecter("admin", MOT_DE_PASSE);
        assertTrue(session.estOuverte());
    }

    @Test
    @DisplayName("après un blocage, l'utilisateur dispose de trois nouvelles tentatives")
    void compteurRemisAZeroApresLeBlocage() {
        echouer(3);
        horloge.avancer(AuthentificationService.DUREE_BLOCAGE);

        AuthentificationException erreur =
                assertThrows(AuthentificationException.class, () -> service.connecter("admin", "faux"));
        assertFalse(erreur instanceof CompteBloqueException);
        assertTrue(erreur.getMessage().contains("2 tentatives"), erreur.getMessage());
    }

    @Test
    @DisplayName("une connexion réussie remet le compteur d'échecs à zéro")
    void succesRemetLeCompteurAZero() throws Exception {
        echouer(2);
        service.connecter("admin", MOT_DE_PASSE);
        service.deconnecter();

        // deux nouveaux échecs : ce ne sont pas les 3e et 4e, la saisie n'est pas bloquée
        echouer(2);
        assertEquals(0, service.secondesDeBlocageRestantes());
    }

    @Test
    @DisplayName("les échecs se cumulent même en changeant de login")
    void echecsCumulesEntreLogins() {
        assertThrows(AuthentificationException.class, () -> service.connecter("admin", "faux"));
        assertThrows(AuthentificationException.class, () -> service.connecter("inconnu", "faux"));
        assertThrows(CompteBloqueException.class, () -> service.connecter("autre", "faux"));
    }

    @Test
    @DisplayName("un compte désactivé avec le bon mot de passe ne déclenche pas le blocage")
    void compteDesactiveNeBloquePas() {
        for (int i = 0; i < 4; i++) {
            AuthentificationException erreur =
                    assertThrows(AuthentificationException.class, () -> service.connecter("ancien", "secret123"));
            assertFalse(erreur instanceof CompteBloqueException);
        }
        assertEquals(0, service.secondesDeBlocageRestantes());
    }

    // ------------------------------------------------------------------
    //  Déconnexion et changement de mot de passe (EF-03)
    // ------------------------------------------------------------------

    @Test
    @DisplayName("la déconnexion ferme la session")
    void deconnexion() throws Exception {
        service.connecter("admin", MOT_DE_PASSE);
        service.deconnecter();

        assertFalse(session.estOuverte());
        assertNull(session.getUtilisateur());
    }

    @Test
    @DisplayName("après un changement, seul le nouveau mot de passe permet de se connecter")
    void changementDeMotDePasse() throws Exception {
        service.connecter("admin", MOT_DE_PASSE);
        service.changerMotDePasse(MOT_DE_PASSE, "nouveau2026", "nouveau2026");
        service.deconnecter();

        assertThrows(AuthentificationException.class, () -> service.connecter("admin", MOT_DE_PASSE));
        service.connecter("admin", "nouveau2026");
        assertTrue(session.estOuverte());
    }

    @Test
    @DisplayName("RG-08 : le mot de passe n'est jamais stocké en clair")
    void motDePasseStockeHache() throws Exception {
        service.connecter("admin", MOT_DE_PASSE);
        service.changerMotDePasse(MOT_DE_PASSE, "nouveau2026", "nouveau2026");

        String stocke = dao.trouverParLogin("admin").orElseThrow().getEmpreinteMotDePasse();
        assertNotEquals("nouveau2026", stocke);
        assertFalse(stocke.contains("nouveau2026"));
        assertTrue(stocke.startsWith("$2a$"), "empreinte BCrypt attendue");
        assertEquals(60, stocke.length());
    }

    @Test
    @DisplayName("le changement exige le mot de passe actuel")
    void changementRefuseSiMotDePasseActuelFaux() throws Exception {
        service.connecter("admin", MOT_DE_PASSE);

        assertThrows(AuthentificationException.class,
                () -> service.changerMotDePasse("pas-le-bon", "nouveau2026", "nouveau2026"));
        service.deconnecter();
        service.connecter("admin", MOT_DE_PASSE); // l'ancien mot de passe est toujours valable
    }

    @Test
    @DisplayName("le nouveau mot de passe doit respecter les règles")
    void changementRefuseSiNouveauMotDePasseInvalide() throws Exception {
        service.connecter("admin", MOT_DE_PASSE);

        ValidationException tropCourt = assertThrows(ValidationException.class,
                () -> service.changerMotDePasse(MOT_DE_PASSE, "abc1", "abc1"));
        assertEquals("motDePasse", tropCourt.getChamp());

        ValidationException confirmation = assertThrows(ValidationException.class,
                () -> service.changerMotDePasse(MOT_DE_PASSE, "nouveau2026", "nouveau2027"));
        assertEquals("confirmation", confirmation.getChamp());

        ValidationException identique = assertThrows(ValidationException.class,
                () -> service.changerMotDePasse(MOT_DE_PASSE, MOT_DE_PASSE, MOT_DE_PASSE));
        assertEquals("motDePasse", identique.getChamp());
    }

    @Test
    @DisplayName("il faut être connecté pour changer de mot de passe")
    void changementRefuseSansSession() {
        assertThrows(DroitInsuffisantException.class,
                () -> service.changerMotDePasse(MOT_DE_PASSE, "nouveau2026", "nouveau2026"));
    }
}
