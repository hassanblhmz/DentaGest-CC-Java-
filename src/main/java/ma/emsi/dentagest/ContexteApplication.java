package ma.emsi.dentagest;

import ma.emsi.dentagest.dao.GestionnaireTransactions;
import ma.emsi.dentagest.dao.UtilisateurDao;
import ma.emsi.dentagest.dao.jdbc.GestionnaireTransactionsJdbc;
import ma.emsi.dentagest.dao.jdbc.UtilisateurDaoJdbc;
import ma.emsi.dentagest.service.AuthentificationService;
import ma.emsi.dentagest.service.Session;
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

    public ContexteApplication() {
        UtilisateurDao utilisateurDao = new UtilisateurDaoJdbc();
        GestionnaireTransactions transactions = new GestionnaireTransactionsJdbc();

        this.authentification = new AuthentificationService(utilisateurDao, session);
        this.utilisateurs = new UtilisateurService(utilisateurDao, session, transactions);
    }

    /** Session de l'utilisateur connecté. */
    public Session session() {
        return session;
    }

    /** Service d'authentification (connexion, déconnexion, mot de passe). */
    public AuthentificationService authentification() {
        return authentification;
    }

    /** Service de gestion des comptes utilisateurs. */
    public UtilisateurService utilisateurs() {
        return utilisateurs;
    }
}
