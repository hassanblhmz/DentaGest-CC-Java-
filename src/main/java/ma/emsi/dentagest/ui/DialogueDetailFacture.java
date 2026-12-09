package ma.emsi.dentagest.ui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.math.BigDecimal;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

import ma.emsi.dentagest.ContexteApplication;
import ma.emsi.dentagest.model.ActeRealise;
import ma.emsi.dentagest.model.Facture;
import ma.emsi.dentagest.model.Paiement;
import ma.emsi.dentagest.util.Formats;

/** Détail d'une facture : actes facturés, paiements reçus et reste à payer, avec impression. */
final class DialogueDetailFacture extends JDialog {

    private static final long serialVersionUID = 1L;

    private DialogueDetailFacture(Component parent, ContexteApplication contexte, Facture facture) {
        super(parent instanceof Window fenetre ? fenetre : SwingUtilities.getWindowAncestor(parent),
                "Facture " + facture.getNumero(), ModalityType.APPLICATION_MODAL);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        JPanel infos = new JPanel(new GridLayout(0, 2, 12, 4));
        infos.setOpaque(false);
        ligne(infos, "Date", Formats.date(facture.getDate()));
        ligne(infos, "Patient", facture.getConsultation().getPatient().getNomComplet() + " ("
                + facture.getConsultation().getPatient().getNumeroDossier() + ")");
        ligne(infos, "Consultation", Formats.dateHeure(facture.getConsultation().getDate()) + "  ·  "
                + facture.getConsultation().getDentiste().getNomComplet());
        ligne(infos, "Statut", facture.getStatut().getLibelle());

        ModeleTable<ActeRealise> actes = new ModeleTable<>(List.of(
                ModeleTable.colonne("Code", String.class, acte -> acte.getActe().getCode()),
                ModeleTable.colonne("Acte", String.class, acte -> acte.getActe().getLibelle()),
                ModeleTable.colonne("Dent", Integer.class, ActeRealise::getDent),
                ModeleTable.colonne("Prix", BigDecimal.class, ActeRealise::getPrixApplique)));
        actes.definir(facture.getConsultation().getActes());
        ModeleTable<Paiement> paiements = new ModeleTable<>(List.of(
                ModeleTable.colonne("Date", String.class, paiement -> Formats.dateHeure(paiement.getDate())),
                ModeleTable.colonne("Mode", String.class, paiement -> paiement.getMode().getLibelle()),
                ModeleTable.colonne("Montant", BigDecimal.class, Paiement::getMontant)));
        paiements.definir(facture.getPaiements());

        JTable tableActes = Ecrans.table(actes);
        Ecrans.largeurs(tableActes, 60, 280, 50, 100);
        JPanel tables = new JPanel(new GridLayout(2, 1, 0, 10));
        tables.setOpaque(false);
        tables.add(bloc("Actes facturés · total " + Formats.montant(facture.getMontantTotal()), tableActes));
        tables.add(bloc("Paiements · payé " + Formats.montant(facture.getMontantPaye()) + " · reste "
                + Formats.montant(facture.getResteAPayer()), Ecrans.table(paiements)));

        JButton imprimer = new JButton("Imprimer");
        JButton pdf = new JButton("Exporter en PDF");
        JButton fermer = new JButton("Fermer");
        String nom = "facture-" + facture.getNumero() + ".pdf";
        imprimer.addActionListener(e -> Fichiers.produireEtImprimer(this, nom,
                () -> contexte.facturation().pdfFacture(facture.getId())));
        pdf.addActionListener(e -> Fichiers.produireEtEnregistrer(this, nom, "pdf",
                () -> contexte.facturation().pdfFacture(facture.getId())));
        fermer.addActionListener(e -> dispose());
        JPanel boutons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        boutons.setOpaque(false);
        boutons.add(imprimer);
        boutons.add(pdf);
        boutons.add(fermer);

        JPanel haut = new JPanel(new BorderLayout(0, 10));
        haut.setOpaque(false);
        haut.add(Theme.titre("Facture " + facture.getNumero()), BorderLayout.NORTH);
        haut.add(infos, BorderLayout.CENTER);

        JPanel contenu = new JPanel(new BorderLayout(0, 12));
        contenu.setBackground(Theme.FOND);
        contenu.setBorder(BorderFactory.createEmptyBorder(18, 20, 14, 20));
        contenu.add(haut, BorderLayout.NORTH);
        contenu.add(tables, BorderLayout.CENTER);
        contenu.add(boutons, BorderLayout.SOUTH);
        setContentPane(contenu);
        getRootPane().registerKeyboardAction(e -> dispose(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
        setSize(new Dimension(640, 560));
        setLocationRelativeTo(getOwner());
    }

    /** Charge le détail de la facture en arrière-plan, puis l'affiche. */
    static void ouvrir(Component parent, ContexteApplication contexte, int factureId) {
        TacheFond.lancer(() -> contexte.facturation().detail(factureId),
                facture -> new DialogueDetailFacture(parent, contexte, facture).setVisible(true),
                erreur -> Dialogues.erreur(parent, erreur));
    }

    private static void ligne(JPanel panneau, String libelle, String valeur) {
        panneau.add(Theme.texteDiscret(libelle));
        JLabel texte = new JLabel(valeur);
        texte.setFont(texte.getFont().deriveFont(java.awt.Font.BOLD));
        panneau.add(texte);
    }

    private static JPanel bloc(String titre, JTable table) {
        table.setAutoCreateRowSorter(false);
        JPanel bloc = new JPanel(new BorderLayout(0, 4));
        bloc.setOpaque(false);
        bloc.add(new JLabel(titre), BorderLayout.NORTH);
        bloc.add(Ecrans.defilement(table), BorderLayout.CENTER);
        return bloc;
    }
}
