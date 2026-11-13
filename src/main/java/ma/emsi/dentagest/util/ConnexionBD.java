package ma.emsi.dentagest.util;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.List;
import java.util.Properties;

import ma.emsi.dentagest.exception.DaoException;

/**
 * Point d'accès unique à la base MySQL : lit les paramètres de connexion et
 * ouvre les connexions JDBC.
 *
 * <p>Les paramètres sont lus une seule fois, dans cet ordre (le dernier
 * trouvé l'emporte) :</p>
 * <ol>
 *   <li>le fichier {@code db.properties} embarqué dans l'application ;</li>
 *   <li>un fichier {@code db.properties} placé dans le dossier de lancement ;</li>
 *   <li>les propriétés système {@code dentagest.db.url},
 *       {@code dentagest.db.user} et {@code dentagest.db.password}.</li>
 * </ol>
 *
 * <p>Chaque appel à {@link #ouvrir()} crée une nouvelle connexion ; c'est à
 * l'appelant de la fermer (try-with-resources). Pour une application de
 * bureau reliée à un serveur local, cela reste simple et suffisamment
 * rapide, sans pool de connexions.</p>
 */
public final class ConnexionBD {

    private static final String FICHIER = "db.properties";
    private static final String PREFIXE_SYSTEME = "dentagest.";
    private static final String CLE_URL = "db.url";
    private static final String CLE_UTILISATEUR = "db.user";
    private static final String CLE_MOT_DE_PASSE = "db.password";

    /** Délai maximal d'établissement d'une connexion, en secondes. */
    private static final int DELAI_CONNEXION_SECONDES = 5;

    private static Properties configuration;

    private ConnexionBD() {
        // classe utilitaire : pas d'instance
    }

    /**
     * Ouvre une nouvelle connexion à la base.
     *
     * @throws SQLException si le serveur est injoignable ou refuse la connexion
     * @throws DaoException si la configuration est absente ou incomplète
     */
    public static Connection ouvrir() throws SQLException {
        Properties config = configuration();
        return DriverManager.getConnection(
                config.getProperty(CLE_URL),
                config.getProperty(CLE_UTILISATEUR),
                config.getProperty(CLE_MOT_DE_PASSE, ""));
    }

    /** Charge la configuration au premier appel, puis la conserve. */
    private static synchronized Properties configuration() {
        if (configuration == null) {
            configuration = charger();
            DriverManager.setLoginTimeout(DELAI_CONNEXION_SECONDES);
        }
        return configuration;
    }

    private static Properties charger() {
        Properties config = new Properties();
        try {
            // 1. fichier embarqué dans le jar (src/main/resources)
            try (InputStream flux = ConnexionBD.class.getClassLoader().getResourceAsStream(FICHIER)) {
                if (flux != null) {
                    config.load(new InputStreamReader(flux, StandardCharsets.UTF_8));
                }
            }
            // 2. fichier externe, dans le dossier de lancement
            Path externe = Path.of(FICHIER);
            if (Files.isRegularFile(externe)) {
                try (Reader lecteur = Files.newBufferedReader(externe, StandardCharsets.UTF_8)) {
                    config.load(lecteur);
                }
            }
        } catch (IOException e) {
            throw new DaoException("Le fichier de configuration " + FICHIER + " est illisible.", e);
        }
        // 3. propriétés système (-Ddentagest.db.url=...)
        for (String cle : List.of(CLE_URL, CLE_UTILISATEUR, CLE_MOT_DE_PASSE)) {
            String valeur = System.getProperty(PREFIXE_SYSTEME + cle);
            if (valeur != null) {
                config.setProperty(cle, valeur);
            }
        }
        if (estVide(config.getProperty(CLE_URL)) || estVide(config.getProperty(CLE_UTILISATEUR))) {
            throw new DaoException("La configuration de la base de données est incomplète : renseignez "
                    + CLE_URL + " et " + CLE_UTILISATEUR + " dans " + FICHIER + ".");
        }
        return config;
    }

    private static boolean estVide(String valeur) {
        return valeur == null || valeur.isBlank();
    }
}
