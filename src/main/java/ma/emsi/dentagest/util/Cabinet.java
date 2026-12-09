package ma.emsi.dentagest.util;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Coordonnées du cabinet imprimées en tête des documents (factures,
 * ordonnances, certificats). Elles sont lues dans le fichier
 * {@code cabinet.properties} embarqué ; des valeurs par défaut sont prévues
 * si le fichier est absent.
 *
 * @param nom       nom du cabinet
 * @param adresse   adresse postale
 * @param ville     ville, reprise dans « Fait à … le … »
 * @param telephone téléphone
 * @param mentions  mentions légales en pied de facture (ICE, IF…)
 */
public record Cabinet(String nom, String adresse, String ville, String telephone, String mentions) {

    private static final Logger JOURNAL = Logger.getLogger(Cabinet.class.getName());

    private static Cabinet courant;

    /** Coordonnées du cabinet, lues une seule fois. */
    public static synchronized Cabinet courant() {
        if (courant == null) {
            courant = charger();
        }
        return courant;
    }

    private static Cabinet charger() {
        Properties proprietes = new Properties();
        try (InputStream flux = Cabinet.class.getClassLoader().getResourceAsStream("cabinet.properties")) {
            if (flux != null) {
                proprietes.load(new InputStreamReader(flux, StandardCharsets.UTF_8));
            }
        } catch (IOException e) {
            JOURNAL.log(Level.WARNING, "cabinet.properties illisible, coordonnées par défaut utilisées", e);
        }
        return new Cabinet(
                proprietes.getProperty("cabinet.nom", "Cabinet dentaire DentaGest"),
                proprietes.getProperty("cabinet.adresse", ""),
                proprietes.getProperty("cabinet.ville", "Rabat"),
                proprietes.getProperty("cabinet.telephone", ""),
                proprietes.getProperty("cabinet.mentions", ""));
    }
}
