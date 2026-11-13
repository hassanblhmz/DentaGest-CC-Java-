package ma.emsi.dentagest.ui;

import java.util.ArrayList;
import java.util.List;

import javax.swing.table.AbstractTableModel;

import ma.emsi.dentagest.model.Dentiste;
import ma.emsi.dentagest.model.Utilisateur;

/**
 * Modèle de la table des comptes : il présente une liste d'utilisateurs à
 * la {@code JTable}, une ligne par compte et une colonne par information.
 * La table n'est pas modifiable directement ; les modifications passent par
 * les boîtes de dialogue.
 */
final class ModeleTableUtilisateurs extends AbstractTableModel {

    private static final long serialVersionUID = 1L;

    private static final String[] COLONNES = {"Login", "Nom", "Prénom", "Profil", "Téléphone", "Spécialité", "État"};

    /** Position de la colonne « État », utilisée par l'affichage. */
    static final int COLONNE_ETAT = 6;

    private final transient List<Utilisateur> utilisateurs = new ArrayList<>();

    /** Remplace le contenu de la table. */
    void definir(List<Utilisateur> nouveaux) {
        utilisateurs.clear();
        utilisateurs.addAll(nouveaux);
        fireTableDataChanged();
    }

    /** Utilisateur affiché sur la ligne donnée (indice du modèle). */
    Utilisateur utilisateurA(int ligne) {
        return utilisateurs.get(ligne);
    }

    /** Ligne du compte portant cet identifiant, ou -1 s'il n'est pas affiché. */
    int ligneDe(Integer idUtilisateur) {
        for (int ligne = 0; ligne < utilisateurs.size(); ligne++) {
            if (utilisateurs.get(ligne).getId().equals(idUtilisateur)) {
                return ligne;
            }
        }
        return -1;
    }

    @Override
    public int getRowCount() {
        return utilisateurs.size();
    }

    @Override
    public int getColumnCount() {
        return COLONNES.length;
    }

    @Override
    public String getColumnName(int colonne) {
        return COLONNES[colonne];
    }

    @Override
    public Class<?> getColumnClass(int colonne) {
        return String.class;
    }

    @Override
    public Object getValueAt(int ligne, int colonne) {
        Utilisateur utilisateur = utilisateurs.get(ligne);
        return switch (colonne) {
            case 0 -> utilisateur.getLogin();
            case 1 -> utilisateur.getNom();
            case 2 -> utilisateur.getPrenom();
            case 3 -> utilisateur.getProfil().getLibelle();
            case 4 -> texte(utilisateur.getTelephone());
            case 5 -> utilisateur instanceof Dentiste dentiste ? texte(dentiste.getSpecialite()) : "";
            case COLONNE_ETAT -> utilisateur.isActif() ? "Actif" : "Désactivé";
            default -> "";
        };
    }

    private static String texte(String valeur) {
        return valeur == null ? "" : valeur;
    }
}
