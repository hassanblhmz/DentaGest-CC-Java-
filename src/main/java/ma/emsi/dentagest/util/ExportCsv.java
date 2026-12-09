package ma.emsi.dentagest.util;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Export d'une liste au format CSV (EF-27), lisible directement par Excel
 * ou LibreOffice : séparateur point-virgule (usage français), encodage
 * UTF-8 précédé de sa marque (BOM) pour que les accents s'affichent
 * correctement, une ligne d'en-tête.
 *
 * <p>Les colonnes sont décrites par des fonctions qui extraient la valeur de
 * chaque objet :</p>
 * <pre>{@code
 * byte[] csv = ExportCsv.exporter(patients, List.of(
 *         ExportCsv.colonne("N° dossier", Patient::getNumeroDossier),
 *         ExportCsv.colonne("Nom", Patient::getNom)));
 * }</pre>
 */
public final class ExportCsv {

    private static final String SEPARATEUR = ";";
    private static final String FIN_DE_LIGNE = "\r\n";
    private static final String BOM = "﻿";

    /** Colonne d'un export : son titre et la fonction qui calcule sa valeur. */
    public record Colonne<T>(String titre, Function<? super T, ?> valeur) {
    }

    private ExportCsv() {
        // classe utilitaire : pas d'instance
    }

    public static <T> Colonne<T> colonne(String titre, Function<? super T, ?> valeur) {
        return new Colonne<>(titre, valeur);
    }

    /** Produit le contenu du fichier CSV. */
    public static <T> byte[] exporter(List<T> elements, List<Colonne<T>> colonnes) {
        String entete = colonnes.stream().map(Colonne::titre).map(ExportCsv::echapper)
                .collect(Collectors.joining(SEPARATEUR));
        Stream<String> lignes = elements.stream().map(element -> colonnes.stream()
                .map(colonne -> colonne.valeur().apply(element))
                .map(valeur -> valeur == null ? "" : valeur.toString())
                .map(ExportCsv::echapper)
                .collect(Collectors.joining(SEPARATEUR)));
        String contenu = Stream.concat(Stream.of(entete), lignes)
                .collect(Collectors.joining(FIN_DE_LIGNE, BOM, FIN_DE_LIGNE));
        return contenu.getBytes(StandardCharsets.UTF_8);
    }

    /**
     * Met une valeur entre guillemets si elle contient un séparateur, un
     * guillemet ou un retour à la ligne ; les guillemets sont doublés.
     */
    static String echapper(String valeur) {
        if (valeur.contains(SEPARATEUR) || valeur.contains("\"") || valeur.contains("\n") || valeur.contains("\r")) {
            return "\"" + valeur.replace("\"", "\"\"") + "\"";
        }
        return valeur;
    }
}
