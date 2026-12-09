package ma.emsi.dentagest.ui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.math.BigDecimal;
import java.util.List;

import javax.swing.Box;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;

import ma.emsi.dentagest.ContexteApplication;
import ma.emsi.dentagest.model.Acte;
import ma.emsi.dentagest.model.NiveauAcces;

/**
 * Catalogue des actes et des tarifs (EF-16) : géré par l'administrateur,
 * consulté par le dentiste. Un acte retiré du catalogue reste visible, en
 * gris, si l'on coche « afficher les actes retirés ».
 */
final class PanneauCatalogue extends JPanel {

    private static final long serialVersionUID = 1L;

    private final transient ContexteApplication contexte;
    private final boolean ecriture;

    private final ModeleTable<Acte> modele = new ModeleTable<>(List.of(
            ModeleTable.colonne("Code", String.class, Acte::getCode),
            ModeleTable.colonne("Libellé", String.class, Acte::getLibelle),
            ModeleTable.colonne("Tarif", BigDecimal.class, Acte::getTarif),
            ModeleTable.colonne("État", String.class, acte -> acte.isActif() ? "Proposé" : "Retiré")));
    private final JTable table = Ecrans.table(modele);
    private final JCheckBox afficherRetires = new JCheckBox("Afficher les actes retirés", true);
    private final JLabel compteur = Theme.texteDiscret(" ");

    private final JButton boutonNouveau = Theme.boutonPrincipal("Nouvel acte");
    private final JButton boutonModifier = new JButton("Modifier");
    private final JButton boutonRetirer = new JButton("Retirer du catalogue");
    private final JButton boutonActualiser = new JButton("Actualiser");

    PanneauCatalogue(ContexteApplication contexte, NiveauAcces niveau) {
        super(new BorderLayout());
        this.contexte = contexte;
        this.ecriture = niveau.permetEcriture();

        afficherRetires.setOpaque(false);
        JPanel panneau = Ecrans.panneau();
        panneau.add(Ecrans.entete("Catalogue des actes", Ecrans.ligne(afficherRetires), compteur), BorderLayout.NORTH);
        panneau.add(Ecrans.defilement(table), BorderLayout.CENTER);
        JPanel actions = Ecrans.ligne();
        if (ecriture) {
            actions.add(boutonNouveau);
            actions.add(Box.createHorizontalStrut(8));
            actions.add(boutonModifier);
            actions.add(boutonRetirer);
            actions.add(Box.createHorizontalStrut(8));
        }
        actions.add(boutonActualiser);
        panneau.add(actions, BorderLayout.SOUTH);
        add(panneau, BorderLayout.CENTER);
        Ecrans.largeurs(table, 80, 380, 120, 90);
        table.setDefaultRenderer(String.class, new RenduActe());

        afficherRetires.addActionListener(e -> charger(idSelectionne()));
        table.getSelectionModel().addListSelectionListener(e -> actualiserBoutons());
        if (ecriture) {
            Ecrans.surDoubleClic(table, this::modifier);
        }
        boutonNouveau.addActionListener(e -> new DialogueActe(this, contexte, null).afficher()
                .ifPresent(acte -> charger(acte.getCode())));
        boutonModifier.addActionListener(e -> modifier());
        boutonRetirer.addActionListener(e -> basculer());
        boutonActualiser.addActionListener(e -> charger(idSelectionne()));
        actualiserBoutons();
        charger(null);
    }

    private void charger(String codeASelectionner) {
        boolean retires = afficherRetires.isSelected();
        TacheFond.lancer(() -> contexte.catalogue().lister(retires), actes -> {
            modele.definir(actes);
            long proposes = actes.stream().filter(Acte::isActif).count();
            compteur.setText(proposes + " acte(s) proposé(s)" + (actes.size() > proposes
                    ? ", " + (actes.size() - proposes) + " retiré(s)" : ""));
            Ecrans.selectionner(table, modele, Acte::getCode, codeASelectionner);
            actualiserBoutons();
        }, erreur -> Dialogues.erreur(this, erreur));
    }

    private String idSelectionne() {
        Acte acte = Ecrans.selection(table, modele);
        return acte == null ? null : acte.getCode();
    }

    private void actualiserBoutons() {
        Acte acte = Ecrans.selection(table, modele);
        boutonModifier.setEnabled(acte != null);
        boutonRetirer.setEnabled(acte != null);
        boutonRetirer.setText(acte != null && !acte.isActif() ? "Remettre au catalogue" : "Retirer du catalogue");
    }

    private void modifier() {
        Acte acte = Ecrans.selection(table, modele);
        if (acte != null) {
            new DialogueActe(this, contexte, acte).afficher().ifPresent(modifie -> charger(modifie.getCode()));
        }
    }

    private void basculer() {
        Acte acte = Ecrans.selection(table, modele);
        if (acte == null) {
            return;
        }
        boolean activer = !acte.isActif();
        if (!activer && !Dialogues.confirmer(this, "Retirer « " + acte.getLibelle() + " » du catalogue ? Il ne sera "
                + "plus proposé pour les nouvelles consultations ; les actes déjà réalisés ne changent pas.")) {
            return;
        }
        String code = acte.getCode();
        TacheFond.lancer(() -> {
            contexte.catalogue().definirActif(code, activer);
            return code;
        }, this::charger, erreur -> Dialogues.erreur(this, erreur));
    }

    /** Actes retirés en gris. */
    private final class RenduActe extends Ecrans.RenduTexte {

        private static final long serialVersionUID = 1L;

        @Override
        public Component getTableCellRendererComponent(JTable tableau, Object valeur, boolean selectionnee,
                                                       boolean focus, int ligne, int colonne) {
            super.getTableCellRendererComponent(tableau, valeur, selectionnee, focus, ligne, colonne);
            if (!selectionnee && !modele.elementA(tableau.convertRowIndexToModel(ligne)).isActif()) {
                setForeground(Theme.TEXTE_DISCRET);
            }
            return this;
        }
    }
}
