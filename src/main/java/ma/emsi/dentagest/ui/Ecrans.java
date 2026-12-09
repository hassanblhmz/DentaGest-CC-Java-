package ma.emsi.dentagest.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.math.BigDecimal;
import java.util.function.Function;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableCellRenderer;

import ma.emsi.dentagest.util.Formats;

/**
 * Fabriques des éléments communs aux écrans : table, barre de boutons,
 * en-tête, recherche instantanée. Elles garantissent une présentation
 * identique d'un module à l'autre.
 */
final class Ecrans {

    private Ecrans() {
        // classe utilitaire : pas d'instance
    }

    /** Panneau d'écran : fond de la charte et marges. */
    static JPanel panneau() {
        JPanel panneau = new JPanel(new BorderLayout(0, 14));
        panneau.setBackground(Theme.FOND);
        panneau.setBorder(BorderFactory.createEmptyBorder(24, 28, 20, 28));
        return panneau;
    }

    /** En-tête d'écran : titre, puis filtres à gauche et compteur à droite. */
    static JPanel entete(String titre, JComponent filtres, JComponent droite) {
        JPanel entete = new JPanel(new BorderLayout(0, 14));
        entete.setOpaque(false);
        entete.add(Theme.titre(titre), BorderLayout.NORTH);
        if (filtres != null) {
            entete.add(filtres, BorderLayout.WEST);
        }
        if (droite != null) {
            entete.add(droite, BorderLayout.EAST);
        }
        return entete;
    }

    /** Ligne de composants alignés à gauche, sans fond. */
    static JPanel ligne(Component... composants) {
        JPanel ligne = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        ligne.setOpaque(false);
        for (Component composant : composants) {
            ligne.add(composant);
        }
        return ligne;
    }

    /** Table en lecture seule, sélection d'une seule ligne, triable par clic sur l'en-tête. */
    static JTable table(ModeleTable<?> modele) {
        JTable table = new JTable(modele);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setAutoCreateRowSorter(true);
        table.setRowHeight(26);
        table.setFillsViewportHeight(true);
        table.setShowVerticalLines(false);
        table.setGridColor(Theme.BORDURE);
        table.getTableHeader().setReorderingAllowed(false);
        table.setDefaultRenderer(Object.class, new RenduTexte());
        table.setDefaultRenderer(String.class, new RenduTexte());
        table.setDefaultRenderer(Integer.class, new RenduTexte());
        table.setDefaultRenderer(BigDecimal.class, new RenduMontant());
        return table;
    }

    /** Table dans un cadre défilant aux couleurs de la charte. */
    static JScrollPane defilement(JComponent contenu) {
        JScrollPane defilement = new JScrollPane(contenu);
        defilement.setBorder(BorderFactory.createLineBorder(Theme.BORDURE));
        defilement.getViewport().setBackground(Theme.CARTE);
        return defilement;
    }

    /** Fixe les largeurs préférées des colonnes, en pixels. */
    static void largeurs(JTable table, int... largeurs) {
        for (int colonne = 0; colonne < largeurs.length && colonne < table.getColumnCount(); colonne++) {
            table.getColumnModel().getColumn(colonne).setPreferredWidth(largeurs[colonne]);
        }
    }

    /** Exécute l'action à chaque frappe dans le champ (recherche instantanée). */
    static void surFrappe(JTextField champ, Runnable action) {
        champ.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent evenement) {
                action.run();
            }

            @Override
            public void removeUpdate(DocumentEvent evenement) {
                action.run();
            }

            @Override
            public void changedUpdate(DocumentEvent evenement) {
                action.run();
            }
        });
    }

    /** Exécute l'action lors d'un double-clic sur une ligne de la table. */
    static void surDoubleClic(JTable table, Runnable action) {
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent evenement) {
                if (evenement.getClickCount() == 2 && table.getSelectedRow() >= 0) {
                    action.run();
                }
            }
        });
    }

    /** Exécute l'action lors d'un double-clic sur un élément de la liste. */
    static void surDoubleClicListe(javax.swing.JList<?> liste, Runnable action) {
        liste.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent evenement) {
                if (evenement.getClickCount() == 2 && liste.getSelectedIndex() >= 0) {
                    action.run();
                }
            }
        });
    }

    /** Objet de la ligne sélectionnée, en tenant compte du tri de la table ; {@code null} sans sélection. */
    static <T> T selection(JTable table, ModeleTable<T> modele) {
        int ligneVue = table.getSelectedRow();
        return ligneVue < 0 ? null : modele.elementA(table.convertRowIndexToModel(ligneVue));
    }

    /** Sélectionne la ligne dont l'identifiant vaut {@code id} ; efface la sélection si elle n'est pas affichée. */
    static <T> void selectionner(JTable table, ModeleTable<T> modele, Function<T, Object> identifiant, Object id) {
        int ligneModele = id == null ? -1 : modele.ligneDe(element -> id.equals(identifiant.apply(element)));
        if (ligneModele >= 0) {
            int ligneVue = table.convertRowIndexToView(ligneModele);
            table.setRowSelectionInterval(ligneVue, ligneVue);
            table.scrollRectToVisible(table.getCellRect(ligneVue, 0, true));
        } else {
            table.clearSelection();
        }
    }

    /** Étiquette en gras de la couleur donnée (statuts, montants à signaler). */
    static JLabel etiquette(String texte, Color couleur, float taille) {
        JLabel etiquette = new JLabel(texte);
        etiquette.setFont(Theme.police(Font.BOLD, taille));
        etiquette.setForeground(couleur);
        return etiquette;
    }

    /** Rendu du texte : petite marge à gauche, valeurs nulles affichées vides. */
    static class RenduTexte extends DefaultTableCellRenderer {

        private static final long serialVersionUID = 1L;

        @Override
        public Component getTableCellRendererComponent(JTable table, Object valeur, boolean selectionnee,
                                                       boolean focus, int ligne, int colonne) {
            super.getTableCellRendererComponent(table, valeur == null ? "" : valeur, selectionnee, focus, ligne,
                    colonne);
            setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 8));
            setHorizontalAlignment(valeur instanceof Number ? SwingConstants.RIGHT : SwingConstants.LEFT);
            if (!selectionnee) {
                setForeground(Theme.TEXTE);
            }
            return this;
        }
    }

    /** Rendu des montants : aligné à droite, au format « 1 200,00 DH ». */
    static final class RenduMontant extends RenduTexte {

        private static final long serialVersionUID = 1L;

        @Override
        public Component getTableCellRendererComponent(JTable table, Object valeur, boolean selectionnee,
                                                       boolean focus, int ligne, int colonne) {
            Object texte = valeur instanceof BigDecimal montant ? Formats.montant(montant) : valeur;
            super.getTableCellRendererComponent(table, texte, selectionnee, focus, ligne, colonne);
            setHorizontalAlignment(SwingConstants.RIGHT);
            return this;
        }
    }
}
