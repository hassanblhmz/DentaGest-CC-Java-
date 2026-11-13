package ma.emsi.dentagest.dao.jdbc;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import ma.emsi.dentagest.dao.UtilisateurDao;
import ma.emsi.dentagest.exception.DaoException;
import ma.emsi.dentagest.model.Dentiste;
import ma.emsi.dentagest.model.Profil;
import ma.emsi.dentagest.model.Utilisateur;

/**
 * Implémentation JDBC de {@link UtilisateurDao} sur la table
 * {@code utilisateur}. Toutes les requêtes sont paramétrées
 * ({@link PreparedStatement}) : aucune valeur saisie n'est concaténée dans
 * le SQL, ce qui écarte l'injection SQL.
 */
public class UtilisateurDaoJdbc extends DaoJdbc implements UtilisateurDao {

    private static final String COLONNES =
            "id, login, empreinte_mot_de_passe, profil, nom, prenom, telephone, specialite, actif, date_creation";

    private static final String SQL_PAR_ID =
            "SELECT " + COLONNES + " FROM utilisateur WHERE id = ?";
    private static final String SQL_PAR_LOGIN =
            "SELECT " + COLONNES + " FROM utilisateur WHERE login = ?";
    private static final String SQL_TOUS =
            "SELECT " + COLONNES + " FROM utilisateur ORDER BY nom, prenom, id";
    private static final String SQL_CREER =
            "INSERT INTO utilisateur (login, empreinte_mot_de_passe, profil, nom, prenom, telephone, specialite, actif) "
            + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
    private static final String SQL_MODIFIER =
            "UPDATE utilisateur SET login = ?, profil = ?, nom = ?, prenom = ?, telephone = ?, specialite = ?, actif = ? "
            + "WHERE id = ?";
    private static final String SQL_MOT_DE_PASSE =
            "UPDATE utilisateur SET empreinte_mot_de_passe = ? WHERE id = ?";
    private static final String SQL_ACTIF =
            "UPDATE utilisateur SET actif = ? WHERE id = ?";
    private static final String SQL_ADMINISTRATEURS_ACTIFS =
            "SELECT id FROM utilisateur WHERE profil = ? AND actif = TRUE FOR UPDATE";
    private static final String SQL_ACTIVITE_DENTISTE =
            "SELECT EXISTS (SELECT 1 FROM rendez_vous WHERE dentiste_id = ?) "
            + "OR EXISTS (SELECT 1 FROM consultation WHERE dentiste_id = ?)";

    @Override
    public Optional<Utilisateur> trouverParId(Integer id) {
        if (id == null) {
            return Optional.empty();
        }
        return avecConnexion("lecture d'un utilisateur", connexion -> {
            try (PreparedStatement requete = connexion.prepareStatement(SQL_PAR_ID)) {
                requete.setInt(1, id);
                try (ResultSet resultat = requete.executeQuery()) {
                    return resultat.next() ? Optional.of(lire(resultat)) : Optional.empty();
                }
            }
        });
    }

    @Override
    public Optional<Utilisateur> trouverParLogin(String login) {
        if (login == null) {
            return Optional.empty();
        }
        return avecConnexion("recherche d'un utilisateur", connexion -> {
            try (PreparedStatement requete = connexion.prepareStatement(SQL_PAR_LOGIN)) {
                requete.setString(1, login);
                try (ResultSet resultat = requete.executeQuery()) {
                    return resultat.next() ? Optional.of(lire(resultat)) : Optional.empty();
                }
            }
        });
    }

    @Override
    public List<Utilisateur> trouverTous() {
        return avecConnexion("liste des utilisateurs", connexion -> {
            try (PreparedStatement requete = connexion.prepareStatement(SQL_TOUS);
                 ResultSet resultat = requete.executeQuery()) {
                List<Utilisateur> utilisateurs = new ArrayList<>();
                while (resultat.next()) {
                    utilisateurs.add(lire(resultat));
                }
                return utilisateurs;
            }
        });
    }

    @Override
    public void creer(Utilisateur utilisateur) {
        avecConnexion("création d'un utilisateur", connexion -> {
            try (PreparedStatement requete = connexion.prepareStatement(SQL_CREER, Statement.RETURN_GENERATED_KEYS)) {
                requete.setString(1, utilisateur.getLogin());
                requete.setString(2, utilisateur.getEmpreinteMotDePasse());
                requete.setString(3, utilisateur.getProfil().name());
                requete.setString(4, utilisateur.getNom());
                requete.setString(5, utilisateur.getPrenom());
                requete.setString(6, utilisateur.getTelephone());
                requete.setString(7, specialiteDe(utilisateur));
                requete.setBoolean(8, utilisateur.isActif());
                requete.executeUpdate();
                // la base attribue l'identifiant : on le reporte dans l'objet
                try (ResultSet cles = requete.getGeneratedKeys()) {
                    if (!cles.next()) {
                        throw new SQLException("Aucun identifiant généré pour le nouvel utilisateur.");
                    }
                    utilisateur.setId(cles.getInt(1));
                }
            }
            return null;
        });
    }

    @Override
    public void modifier(Utilisateur utilisateur) {
        int lignes = avecConnexion("modification d'un utilisateur", connexion -> {
            try (PreparedStatement requete = connexion.prepareStatement(SQL_MODIFIER)) {
                requete.setString(1, utilisateur.getLogin());
                requete.setString(2, utilisateur.getProfil().name());
                requete.setString(3, utilisateur.getNom());
                requete.setString(4, utilisateur.getPrenom());
                requete.setString(5, utilisateur.getTelephone());
                requete.setString(6, specialiteDe(utilisateur));
                requete.setBoolean(7, utilisateur.isActif());
                requete.setInt(8, utilisateur.getId());
                return requete.executeUpdate();
            }
        });
        exigerUneLigne(lignes);
    }

    @Override
    public void modifierMotDePasse(int id, String empreinte) {
        int lignes = avecConnexion("changement de mot de passe", connexion -> {
            try (PreparedStatement requete = connexion.prepareStatement(SQL_MOT_DE_PASSE)) {
                requete.setString(1, empreinte);
                requete.setInt(2, id);
                return requete.executeUpdate();
            }
        });
        exigerUneLigne(lignes);
    }

    @Override
    public void definirActif(int id, boolean actif) {
        int lignes = avecConnexion("activation ou désactivation d'un utilisateur", connexion -> {
            try (PreparedStatement requete = connexion.prepareStatement(SQL_ACTIF)) {
                requete.setBoolean(1, actif);
                requete.setInt(2, id);
                return requete.executeUpdate();
            }
        });
        exigerUneLigne(lignes);
    }

    @Override
    public int compterAdministrateursActifs() {
        return avecConnexion("décompte des administrateurs", connexion -> {
            try (PreparedStatement requete = connexion.prepareStatement(SQL_ADMINISTRATEURS_ACTIFS)) {
                requete.setString(1, Profil.ADMINISTRATEUR.name());
                try (ResultSet resultat = requete.executeQuery()) {
                    int nombre = 0;
                    while (resultat.next()) {
                        nombre++;
                    }
                    return nombre;
                }
            }
        });
    }

    @Override
    public boolean aUneActiviteDeDentiste(int id) {
        return avecConnexion("recherche de l'activité d'un dentiste", connexion -> {
            try (PreparedStatement requete = connexion.prepareStatement(SQL_ACTIVITE_DENTISTE)) {
                requete.setInt(1, id);
                requete.setInt(2, id);
                try (ResultSet resultat = requete.executeQuery()) {
                    return resultat.next() && resultat.getBoolean(1);
                }
            }
        });
    }

    /** Construit l'objet métier (de la bonne sous-classe) à partir de la ligne courante. */
    private static Utilisateur lire(ResultSet ligne) throws SQLException {
        Utilisateur utilisateur = Utilisateur.creer(Profil.valueOf(ligne.getString("profil")));
        utilisateur.setId(ligne.getInt("id"));
        utilisateur.setLogin(ligne.getString("login"));
        utilisateur.setEmpreinteMotDePasse(ligne.getString("empreinte_mot_de_passe"));
        utilisateur.setNom(ligne.getString("nom"));
        utilisateur.setPrenom(ligne.getString("prenom"));
        utilisateur.setTelephone(ligne.getString("telephone"));
        utilisateur.setActif(ligne.getBoolean("actif"));
        utilisateur.setDateCreation(ligne.getObject("date_creation", LocalDateTime.class));
        if (utilisateur instanceof Dentiste dentiste) {
            dentiste.setSpecialite(ligne.getString("specialite"));
        }
        return utilisateur;
    }

    /** La spécialité n'existe que pour un dentiste ; elle vaut NULL pour les autres profils. */
    private static String specialiteDe(Utilisateur utilisateur) {
        return utilisateur instanceof Dentiste dentiste ? dentiste.getSpecialite() : null;
    }

    private static void exigerUneLigne(int lignesModifiees) {
        if (lignesModifiees == 0) {
            throw new DaoException("L'utilisateur à modifier n'existe plus dans la base de données.");
        }
    }
}
