package ma.emsi.dentagest.dao.jdbc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import ma.emsi.dentagest.exception.ContrainteUniciteException;
import ma.emsi.dentagest.exception.DaoException;
import ma.emsi.dentagest.exception.ValidationException;
import ma.emsi.dentagest.model.Administrateur;
import ma.emsi.dentagest.model.Dentiste;
import ma.emsi.dentagest.model.Profil;
import ma.emsi.dentagest.model.Secretaire;
import ma.emsi.dentagest.model.Utilisateur;
import ma.emsi.dentagest.util.ConnexionBD;

/**
 * Tests d'intégration du DAO JDBC et des transactions, sur une vraie base
 * MySQL chargée avec {@code sql/schema.sql} puis {@code sql/data.sql}.
 *
 * <p>Ils ne s'exécutent que sur demande, car ils ont besoin d'un serveur :</p>
 * <pre>
 * mvn test -Ddentagest.test.bd=true
 * </pre>
 * <p>(ajouter {@code -Ddentagest.db.url=...}, {@code -Ddentagest.db.user=...}
 * et {@code -Ddentagest.db.password=...} pour viser une autre base que celle
 * de {@code db.properties}). Les comptes créés par les tests portent un login
 * commençant par {@code test.} et sont supprimés après chaque test.</p>
 */
@EnabledIfSystemProperty(named = "dentagest.test.bd", matches = "true")
@DisplayName("DAO JDBC des utilisateurs et transactions (base MySQL réelle)")
class UtilisateurDaoJdbcTest {

    /** Empreinte factice de 60 caractères, la taille exacte de la colonne. */
    private static final String NOUVELLE_EMPREINTE = "$2a$04$" + "n".repeat(53);

    private final UtilisateurDaoJdbc dao = new UtilisateurDaoJdbc();
    private final GestionnaireTransactionsJdbc transactions = new GestionnaireTransactionsJdbc();

    @AfterEach
    void supprimerLesComptesDeTest() throws SQLException {
        try (Connection connexion = ConnexionBD.ouvrir();
             PreparedStatement requete = connexion.prepareStatement("DELETE FROM utilisateur WHERE login LIKE ?")) {
            requete.setString(1, "test.%");
            requete.executeUpdate();
        }
    }

    private static Utilisateur nouveau(String login, Profil profil) {
        Utilisateur utilisateur = Utilisateur.creer(profil);
        utilisateur.setLogin(login);
        utilisateur.setNom("Test");
        utilisateur.setPrenom("Élodie");
        utilisateur.setTelephone("0600000000");
        utilisateur.setEmpreinteMotDePasse("$2a$04$abcdefghijklmnopqrstuuJ0vVf4gOqT3b1q8Q9l6mQy0v0Zb1e2G");
        if (utilisateur instanceof Dentiste dentiste) {
            dentiste.setSpecialite("Orthodontie");
        }
        return utilisateur;
    }

    @Test
    @DisplayName("les comptes du jeu de test sont relus avec la bonne sous-classe")
    void lectureDuJeuDeTest() {
        Utilisateur admin = dao.trouverParLogin("admin").orElseThrow();
        Utilisateur alami = dao.trouverParLogin("dr.alami").orElseThrow();
        Utilisateur fassi = dao.trouverParLogin("n.fassi").orElseThrow();

        assertInstanceOf(Administrateur.class, admin);
        assertInstanceOf(Dentiste.class, alami);
        assertEquals("Omnipratique", ((Dentiste) alami).getSpecialite());
        assertEquals("Dr Youssef Alami", alami.getNomComplet());
        assertInstanceOf(Secretaire.class, fassi);
        assertFalse(fassi.isActif());
        assertNotNull(admin.getDateCreation());
        assertEquals(admin, dao.trouverParId(admin.getId()).orElseThrow());
        assertTrue(dao.trouverParLogin("inconnu").isEmpty());
        assertTrue(dao.trouverParId(-1).isEmpty());
        assertTrue(dao.trouverTous().size() >= 5);
    }

    @Test
    @DisplayName("une valeur saisie n'est jamais interprétée comme du SQL")
    void pasDInjectionSql() {
        assertTrue(dao.trouverParLogin("' OR '1'='1").isEmpty());
        assertTrue(dao.trouverParLogin("admin' -- ").isEmpty());
    }

    @Test
    @DisplayName("création, modification, mot de passe et activation sont enregistrés")
    void cycleDeVie() {
        Utilisateur cree = nouveau("test.cycle", Profil.DENTISTE);
        dao.creer(cree);
        assertNotNull(cree.getId(), "l'identifiant généré est reporté dans l'objet");

        Utilisateur relu = dao.trouverParId(cree.getId()).orElseThrow();
        assertEquals("Élodie", relu.getPrenom(), "les accents sont conservés");
        assertEquals("Orthodontie", ((Dentiste) relu).getSpecialite());
        assertTrue(relu.isActif());

        // changement de profil : la spécialité disparaît avec le profil dentiste
        Utilisateur modifie = Utilisateur.creer(Profil.SECRETAIRE);
        modifie.setId(cree.getId());
        modifie.setLogin("test.cycle2");
        modifie.setNom("Modifié");
        modifie.setPrenom("Élodie");
        modifie.setActif(true);
        dao.modifier(modifie);
        dao.modifierMotDePasse(cree.getId(), NOUVELLE_EMPREINTE);
        dao.definirActif(cree.getId(), false);

        Utilisateur final_ = dao.trouverParLogin("test.cycle2").orElseThrow();
        assertInstanceOf(Secretaire.class, final_);
        assertEquals("Modifié", final_.getNom());
        assertEquals(null, final_.getTelephone());
        assertEquals(NOUVELLE_EMPREINTE,
                final_.getEmpreinteMotDePasse());
        assertFalse(final_.isActif());
    }

    @Test
    @DisplayName("un login en double est signalé par une exception dédiée")
    void loginEnDouble() {
        dao.creer(nouveau("test.doublon", Profil.SECRETAIRE));

        assertThrows(ContrainteUniciteException.class, () -> dao.creer(nouveau("test.doublon", Profil.SECRETAIRE)));
        assertThrows(ContrainteUniciteException.class, () -> dao.creer(nouveau("TEST.DOUBLON", Profil.SECRETAIRE)),
                "la base ne distingue pas la casse des logins");
    }

    @Test
    @DisplayName("modifier un compte inexistant est une erreur")
    void compteInexistant() {
        assertThrows(DaoException.class, () -> dao.definirActif(-1, false));
        assertThrows(DaoException.class, () -> dao.modifierMotDePasse(-1, "x"));
    }

    @Test
    @DisplayName("les requêtes de contrôle reflètent le jeu de test")
    void requetesDeControle() {
        int alami = dao.trouverParLogin("dr.alami").orElseThrow().getId();
        int secretaire = dao.trouverParLogin("secretaire").orElseThrow().getId();

        assertTrue(dao.aUneActiviteDeDentiste(alami), "le Dr Alami a des rendez-vous dans le jeu de test");
        assertFalse(dao.aUneActiviteDeDentiste(secretaire));
        assertEquals(1, dao.compterAdministrateursActifs());
    }

    @Test
    @DisplayName("une transaction qui échoue n'enregistre rien (rollback)")
    void rollback() {
        assertThrows(ValidationException.class, () -> transactions.enTransactionSansResultat(() -> {
            dao.creer(nouveau("test.rollback1", Profil.SECRETAIRE));
            dao.creer(nouveau("test.rollback2", Profil.SECRETAIRE));
            // visible à l'intérieur de la transaction…
            assertTrue(dao.trouverParLogin("test.rollback1").isPresent());
            throw new ValidationException("règle de gestion non respectée");
        }));

        // … mais plus après son annulation
        assertTrue(dao.trouverParLogin("test.rollback1").isEmpty());
        assertTrue(dao.trouverParLogin("test.rollback2").isEmpty());
    }

    @Test
    @DisplayName("une erreur technique annule aussi la transaction")
    void rollbackSurErreurTechnique() {
        assertThrows(ContrainteUniciteException.class, () -> transactions.enTransactionSansResultat(() -> {
            dao.creer(nouveau("test.technique", Profil.SECRETAIRE));
            dao.creer(nouveau("admin", Profil.SECRETAIRE)); // login déjà pris : la base refuse
        }));

        assertTrue(dao.trouverParLogin("test.technique").isEmpty());
    }

    @Test
    @DisplayName("une transaction réussie enregistre toutes ses écritures (commit)")
    void commit() throws Exception {
        Integer id = transactions.enTransaction(() -> {
            Utilisateur premier = nouveau("test.commit1", Profil.SECRETAIRE);
            dao.creer(premier);
            // une transaction imbriquée rejoint la transaction en cours
            transactions.enTransactionSansResultat(() -> dao.creer(nouveau("test.commit2", Profil.DENTISTE)));
            return premier.getId();
        });

        assertEquals("test.commit1", dao.trouverParId(id).orElseThrow().getLogin());
        assertTrue(dao.trouverParLogin("test.commit2").isPresent());
    }
}
