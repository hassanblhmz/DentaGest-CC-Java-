package ma.emsi.dentagest.dao.jdbc;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import ma.emsi.dentagest.exception.DaoException;
import ma.emsi.dentagest.util.ConnexionBD;

/**
 * Classe de base des DAO JDBC. Elle fournit la connexion à utiliser et
 * convertit les {@link SQLException} en {@link DaoException}.
 *
 * <p>Si le thread courant est dans une transaction (ouverte par
 * {@link GestionnaireTransactionsJdbc}), la requête utilise la connexion de
 * cette transaction, sans la fermer. Sinon, une connexion est ouverte pour
 * la requête puis refermée aussitôt (mode auto-commit).</p>
 *
 * <p>Les méthodes {@link #liste}, {@link #unique}, {@link #executer} et
 * {@link #inserer} regroupent le code répétitif d'une requête paramétrée :
 * préparation, passage des paramètres, lecture des lignes et fermeture des
 * ressources. Chaque DAO ne décrit plus que son SQL, ses paramètres et la
 * conversion d'une ligne en objet, sous forme de lambdas.</p>
 */
abstract class DaoJdbc {

    /** Requête à exécuter sur une connexion fournie par la classe de base. */
    @FunctionalInterface
    protected interface OperationSql<T> {
        T executer(Connection connexion) throws SQLException;
    }

    /** Renseigne les paramètres ({@code ?}) d'une requête préparée. */
    @FunctionalInterface
    protected interface Parametres {
        void appliquer(PreparedStatement requete) throws SQLException;

        /** Requête sans paramètre. */
        static Parametres aucun() {
            return requete -> { };
        }
    }

    /** Convertit la ligne courante d'un résultat en objet. */
    @FunctionalInterface
    protected interface Lecteur<T> {
        T lire(ResultSet ligne) throws SQLException;
    }

    /**
     * Exécute une opération JDBC sur la bonne connexion.
     *
     * @param description description courte de l'opération, reprise dans le message d'erreur
     */
    protected <T> T avecConnexion(String description, OperationSql<T> operation) {
        Connection transaction = GestionnaireTransactionsJdbc.connexionCourante();
        try {
            if (transaction != null) {
                return operation.executer(transaction);
            }
            try (Connection connexion = ConnexionBD.ouvrir()) {
                return operation.executer(connexion);
            }
        } catch (SQLException e) {
            throw ErreursSql.traduire(description, e);
        }
    }

    /** Exécute une requête de lecture et convertit toutes les lignes du résultat. */
    protected <T> List<T> liste(String description, String sql, Parametres parametres, Lecteur<T> lecteur) {
        return avecConnexion(description, connexion -> {
            try (PreparedStatement requete = connexion.prepareStatement(sql)) {
                parametres.appliquer(requete);
                try (ResultSet resultat = requete.executeQuery()) {
                    List<T> objets = new ArrayList<>();
                    while (resultat.next()) {
                        objets.add(lecteur.lire(resultat));
                    }
                    return objets;
                }
            }
        });
    }

    /** Exécute une requête qui retourne au plus une ligne. */
    protected <T> Optional<T> unique(String description, String sql, Parametres parametres, Lecteur<T> lecteur) {
        List<T> objets = liste(description, sql, parametres, lecteur);
        return objets.isEmpty() ? Optional.empty() : Optional.of(objets.get(0));
    }

    /** Exécute une requête d'écriture (UPDATE, DELETE) et retourne le nombre de lignes touchées. */
    protected int executer(String description, String sql, Parametres parametres) {
        return avecConnexion(description, connexion -> {
            try (PreparedStatement requete = connexion.prepareStatement(sql)) {
                parametres.appliquer(requete);
                return requete.executeUpdate();
            }
        });
    }

    /** Exécute un INSERT et retourne l'identifiant auto-incrémenté attribué par la base. */
    protected int inserer(String description, String sql, Parametres parametres) {
        return avecConnexion(description, connexion -> {
            try (PreparedStatement requete = connexion.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                parametres.appliquer(requete);
                requete.executeUpdate();
                try (ResultSet cles = requete.getGeneratedKeys()) {
                    if (!cles.next()) {
                        throw new SQLException("Aucun identifiant généré (" + description + ").");
                    }
                    return cles.getInt(1);
                }
            }
        });
    }

    /** Vrai si la requête (de la forme {@code SELECT EXISTS (...)}) retourne vrai. */
    protected boolean existe(String description, String sql, Parametres parametres) {
        return unique(description, sql, parametres, ligne -> ligne.getBoolean(1)).orElse(false);
    }

    /**
     * Marques {@code ?, ?, ?} pour une clause {@code IN} : la requête reste
     * paramétrée quel que soit le nombre de valeurs.
     */
    protected static String marques(int nombre) {
        return String.join(", ", Collections.nCopies(Math.max(nombre, 1), "?"));
    }

    /** Renseigne, à partir de la position {@code debut}, une suite de paramètres entiers. */
    protected static void entiers(PreparedStatement requete, int debut, Collection<Integer> valeurs)
            throws SQLException {
        int position = debut;
        for (Integer valeur : valeurs) {
            requete.setInt(position++, valeur);
        }
    }

    /** Signale qu'une ligne à modifier n'existe plus. */
    protected static void exigerUneLigne(int lignesModifiees, String element) {
        if (lignesModifiees == 0) {
            throw new DaoException(element + " à modifier n'existe plus dans la base de données.");
        }
    }
}
