package ma.emsi.dentagest.ui;

import java.awt.Component;
import java.awt.Desktop;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;

import javax.swing.JFileChooser;
import javax.swing.filechooser.FileNameExtensionFilter;

/**
 * Enregistrement et ouverture des fichiers produits par l'application :
 * documents PDF (EF-23) et exports CSV (EF-27).
 *
 * <p>Le contenu est toujours produit à l'avance, dans une tâche de fond ;
 * les méthodes ci-dessous s'exécutent sur le thread graphique et se
 * contentent d'écrire les octets reçus.</p>
 */
final class Fichiers {

    private static final Logger JOURNAL = Logger.getLogger(Fichiers.class.getName());

    /** Dossier proposé par la boîte « Enregistrer », mémorisé d'un enregistrement à l'autre. */
    private static Path dernierDossier;

    private Fichiers() {
        // classe utilitaire : pas d'instance
    }

    /**
     * Demande où enregistrer le fichier, puis l'écrit.
     *
     * @param nomPropose nom de fichier proposé, sans chemin
     * @param extension  « pdf » ou « csv »
     */
    static void enregistrer(Component parent, String nomPropose, String extension, byte[] contenu) {
        JFileChooser choix = new JFileChooser(dernierDossier == null ? null : dernierDossier.toFile());
        choix.setDialogTitle("Enregistrer le fichier");
        choix.setFileFilter(new FileNameExtensionFilter("Fichier " + extension.toUpperCase(Locale.ROOT), extension));
        choix.setSelectedFile(new java.io.File(nettoyer(nomPropose)));
        if (choix.showSaveDialog(parent) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        Path fichier = choix.getSelectedFile().toPath();
        if (!fichier.getFileName().toString().toLowerCase(Locale.ROOT).endsWith("." + extension)) {
            fichier = fichier.resolveSibling(fichier.getFileName() + "." + extension);
        }
        if (Files.exists(fichier) && !Dialogues.confirmer(parent, "Le fichier " + fichier.getFileName()
                + " existe déjà. Voulez-vous le remplacer ?")) {
            return;
        }
        try {
            Files.write(fichier, contenu);
            dernierDossier = fichier.getParent();
            Dialogues.information(parent, "Le fichier a été enregistré :\n" + fichier);
        } catch (IOException e) {
            JOURNAL.log(Level.WARNING, "Écriture impossible : " + fichier, e);
            Dialogues.information(parent, "Le fichier n'a pas pu être enregistré à cet emplacement. "
                    + "Choisissez un autre dossier.");
        }
    }

    /**
     * Imprime un PDF : il est enregistré dans un fichier temporaire puis
     * envoyé à l'imprimante par défaut si le système le permet, sinon
     * ouvert dans la visionneuse PDF, d'où l'utilisateur l'imprime.
     */
    static void imprimer(Component parent, String nomPropose, byte[] pdf) {
        try {
            Path fichier = Files.createTempFile(nettoyer(nomPropose).replace(".pdf", "") + "-", ".pdf");
            Files.write(fichier, pdf);
            fichier.toFile().deleteOnExit();
            if (!Desktop.isDesktopSupported()) {
                Dialogues.information(parent, "L'ouverture automatique n'est pas disponible sur ce poste. "
                        + "Le document a été enregistré ici :\n" + fichier);
                return;
            }
            Desktop bureau = Desktop.getDesktop();
            if (bureau.isSupported(Desktop.Action.OPEN)) {
                // la visionneuse PDF permet de choisir l'imprimante et de vérifier l'aperçu
                bureau.open(fichier.toFile());
            } else if (bureau.isSupported(Desktop.Action.PRINT)) {
                bureau.print(fichier.toFile());
            } else {
                Dialogues.information(parent, "Le document a été enregistré ici :\n" + fichier);
            }
        } catch (IOException | UnsupportedOperationException | SecurityException e) {
            JOURNAL.log(Level.WARNING, "Impression impossible", e);
            Dialogues.information(parent, "Le document n'a pas pu être ouvert pour l'impression. "
                    + "Utilisez « Exporter en PDF », puis imprimez le fichier.");
        }
    }

    /**
     * Produit un fichier en tâche de fond (génération du PDF ou du CSV), puis
     * propose de l'enregistrer.
     */
    static void produireEtEnregistrer(Component parent, String nomPropose, String extension,
                                      TacheFond.Tache<byte[]> production) {
        occuper(parent, true);
        TacheFond.lancer(production,
                contenu -> {
                    occuper(parent, false);
                    enregistrer(parent, nomPropose, extension, contenu);
                },
                erreur -> {
                    occuper(parent, false);
                    Dialogues.erreur(parent, erreur);
                });
    }

    /** Produit un PDF en tâche de fond, puis l'envoie à l'impression. */
    static void produireEtImprimer(Component parent, String nomPropose, TacheFond.Tache<byte[]> production) {
        occuper(parent, true);
        TacheFond.lancer(production,
                contenu -> {
                    occuper(parent, false);
                    imprimer(parent, nomPropose, contenu);
                },
                erreur -> {
                    occuper(parent, false);
                    Dialogues.erreur(parent, erreur);
                });
    }

    private static void occuper(Component parent, boolean occupe) {
        if (parent != null) {
            parent.setCursor(occupe ? java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.WAIT_CURSOR) : null);
        }
    }

    /** Retire d'un nom de fichier les caractères interdits par Windows. */
    static String nettoyer(String nom) {
        return nom.replaceAll("[\\\\/:*?\"<>|]", "-").trim();
    }
}
