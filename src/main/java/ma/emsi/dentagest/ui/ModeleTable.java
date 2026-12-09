package ma.emsi.dentagest.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;

import javax.swing.table.AbstractTableModel;

/**
 * Modèle de table générique : les colonnes sont décrites par des lambdas qui
 * extraient la valeur à afficher de chaque objet. Les écrans des modules M2
 * à M7 l'utilisent tous, ce qui évite d'écrire un modèle par entité.
 *
 * <pre>{@code
 * ModeleTable<Patient> modele = new ModeleTable<>(List.of(
 *         ModeleTable.colonne("N° dossier", String.class, Patient::getNumeroDossier),
 *         ModeleTable.colonne("Nom", String.class, Patient::getNom)));
 * }</pre>
 *
 * @param <T> type des objets affichés, un par ligne
 */
final class ModeleTable<T> extends AbstractTableModel {

    private static final long serialVersionUID = 1L;

    /** Colonne : titre, type des valeurs (pour le tri et l'alignement) et fonction d'extraction. */
    record Colonne<T>(String titre, Class<?> type, Function<? super T, ?> valeur) {
    }

    private final transient List<Colonne<T>> colonnes;
    private final transient List<T> lignes = new ArrayList<>();

    ModeleTable(List<Colonne<T>> colonnes) {
        this.colonnes = List.copyOf(colonnes);
    }

    static <T> Colonne<T> colonne(String titre, Class<?> type, Function<? super T, ?> valeur) {
        return new Colonne<>(titre, type, valeur);
    }

    /** Remplace le contenu de la table. */
    void definir(List<? extends T> elements) {
        lignes.clear();
        lignes.addAll(elements);
        fireTableDataChanged();
    }

    List<T> elements() {
        return List.copyOf(lignes);
    }

    /** Objet affiché sur la ligne donnée (indice du modèle). */
    T elementA(int ligne) {
        return lignes.get(ligne);
    }

    /** Première ligne dont l'objet vérifie le critère, ou -1. */
    int ligneDe(Predicate<? super T> critere) {
        for (int ligne = 0; ligne < lignes.size(); ligne++) {
            if (critere.test(lignes.get(ligne))) {
                return ligne;
            }
        }
        return -1;
    }

    @Override
    public int getRowCount() {
        return lignes.size();
    }

    @Override
    public int getColumnCount() {
        return colonnes.size();
    }

    @Override
    public String getColumnName(int colonne) {
        return colonnes.get(colonne).titre();
    }

    @Override
    public Class<?> getColumnClass(int colonne) {
        return colonnes.get(colonne).type();
    }

    @Override
    public Object getValueAt(int ligne, int colonne) {
        return colonnes.get(colonne).valeur().apply(lignes.get(ligne));
    }
}
