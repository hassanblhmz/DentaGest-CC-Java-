package ma.emsi.dentagest.ui;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;
import java.awt.GridLayout;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Locale;
import java.util.Map;

import javax.swing.Box;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;

import org.jfree.chart.ChartFactory;
import org.jfree.chart.ChartPanel;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.axis.CategoryAxis;
import org.jfree.chart.axis.DateAxis;
import org.jfree.chart.axis.NumberAxis;
import org.jfree.chart.plot.CategoryPlot;
import org.jfree.chart.plot.PlotOrientation;
import org.jfree.chart.plot.XYPlot;
import org.jfree.chart.renderer.category.BarRenderer;
import org.jfree.chart.renderer.category.StandardBarPainter;
import org.jfree.chart.renderer.xy.XYLineAndShapeRenderer;
import org.jfree.chart.title.TextTitle;
import org.jfree.data.category.DefaultCategoryDataset;
import org.jfree.data.time.Day;
import org.jfree.data.time.TimeSeries;
import org.jfree.data.time.TimeSeriesCollection;

import ma.emsi.dentagest.ContexteApplication;
import ma.emsi.dentagest.model.NiveauAcces;
import ma.emsi.dentagest.service.TableauDeBord;
import ma.emsi.dentagest.service.TableauDeBord.ActeFrequent;
import ma.emsi.dentagest.service.TableauDeBord.ActiviteDentiste;
import ma.emsi.dentagest.util.Formats;

/**
 * Tableau de bord (module M7) : chiffre d'affaires par jour et par mois,
 * nombre de consultations et montant des impayés (EF-24), actes les plus
 * réalisés et activité de chaque dentiste (EF-25), représentés par des
 * graphiques JFreeChart (EF-26).
 *
 * <p>Les indicateurs sont calculés en tâche de fond : l'écran reste
 * réactif pendant le calcul. Le dentiste ne voit que son activité.</p>
 */
final class PanneauTableauDeBord extends JPanel {

    private static final long serialVersionUID = 1L;

    private static final String CE_MOIS = "Ce mois-ci";
    private static final String TRENTE_JOURS = "30 derniers jours";
    private static final String TROIS_MOIS = "3 derniers mois";
    private static final String DOUZE_MOIS = "12 derniers mois";
    private static final String CETTE_ANNEE = "Cette année";

    private static final Color[] PALETTE = {Theme.PRIMAIRE, new Color(0x7A5AF8), new Color(0xE8833A),
            new Color(0x2E90FA), new Color(0x12B76A)};

    private final transient ContexteApplication contexte;
    private final boolean personnel;

    private final JComboBox<String> listePeriodes = new JComboBox<>(new String[] {CE_MOIS, TRENTE_JOURS, TROIS_MOIS,
            DOUZE_MOIS, CETTE_ANNEE});
    private final JButton boutonActualiser = new JButton("Actualiser");
    private final JLabel sousTitre = Theme.texteDiscret(" ");
    private final JPanel cartes = new JPanel(new GridLayout(1, 0, 12, 0));
    private final JPanel graphiques = new JPanel(new GridLayout(2, 2, 12, 12));

    PanneauTableauDeBord(ContexteApplication contexte, NiveauAcces niveau) {
        super(new BorderLayout());
        this.contexte = contexte;
        this.personnel = niveau.estLimiteAuxDonneesPersonnelles();

        cartes.setOpaque(false);
        graphiques.setOpaque(false);
        JPanel haut = new JPanel(new BorderLayout(0, 12));
        haut.setOpaque(false);
        haut.add(Ecrans.entete(personnel ? "Mon activité" : "Tableau de bord du cabinet",
                Ecrans.ligne(listePeriodes, boutonActualiser, Box.createHorizontalStrut(10), sousTitre), null),
                BorderLayout.NORTH);
        haut.add(cartes, BorderLayout.CENTER);

        JPanel panneau = Ecrans.panneau();
        panneau.add(haut, BorderLayout.NORTH);
        panneau.add(graphiques, BorderLayout.CENTER);
        add(panneau, BorderLayout.CENTER);

        listePeriodes.addActionListener(e -> charger());
        boutonActualiser.addActionListener(e -> charger());
        charger();
    }

    private void charger() {
        LocalDate aujourdhui = LocalDate.now();
        String periode = (String) listePeriodes.getSelectedItem();
        LocalDate debut = switch (periode) {
            case TRENTE_JOURS -> aujourdhui.minusDays(29);
            case TROIS_MOIS -> aujourdhui.minusMonths(3).plusDays(1);
            case DOUZE_MOIS -> aujourdhui.minusMonths(12).plusDays(1);
            case CETTE_ANNEE -> aujourdhui.withDayOfYear(1);
            default -> aujourdhui.withDayOfMonth(1);
        };
        boutonActualiser.setEnabled(false);
        sousTitre.setText("Calcul en cours…");
        TacheFond.lancer(() -> contexte.tableauDeBord().indicateurs(debut, aujourdhui), tableau -> {
            boutonActualiser.setEnabled(true);
            afficher(tableau);
        }, erreur -> {
            boutonActualiser.setEnabled(true);
            sousTitre.setText(" ");
            Dialogues.erreur(this, erreur);
        });
    }

    private void afficher(TableauDeBord tableau) {
        sousTitre.setText("Du " + Formats.date(tableau.debut()) + " au " + Formats.date(tableau.fin())
                + (tableau.dentiste() == null ? "" : "  ·  " + tableau.dentiste().getNomComplet()));

        cartes.removeAll();
        cartes.add(PanneauFacturation.carte("CA de la période", tableau.chiffreAffaires(), Theme.PRIMAIRE));
        cartes.add(PanneauFacturation.carte("CA du jour", tableau.caDu(LocalDate.now()), Theme.TEXTE));
        cartes.add(PanneauFacturation.carte("Consultations", String.valueOf(tableau.nombreConsultations()), Theme.TEXTE));
        cartes.add(PanneauFacturation.carte("Facture moyenne", tableau.panierMoyen(), Theme.TEXTE));
        cartes.add(PanneauFacturation.carte("Impayés (" + tableau.nombreImpayes() + " fact.)",
                tableau.montantImpayes(), tableau.nombreImpayes() > 0 ? Theme.ERREUR : Theme.SUCCES));

        graphiques.removeAll();
        graphiques.add(graphiqueParJour(tableau));
        graphiques.add(graphiqueParMois(tableau));
        graphiques.add(graphiqueActes(tableau));
        graphiques.add(graphiqueDentistes(tableau));
        revalidate();
        repaint();
    }

    // ------------------------------------------------------------------
    //  Graphiques (EF-26)
    // ------------------------------------------------------------------

    private static ChartPanel graphiqueParJour(TableauDeBord tableau) {
        TimeSeries serie = new TimeSeries("Chiffre d'affaires");
        tableau.caParJour().forEach((jour, montant) -> serie.add(
                new Day(jour.getDayOfMonth(), jour.getMonthValue(), jour.getYear()), montant));
        JFreeChart graphique = ChartFactory.createTimeSeriesChart(null, null, "DH",
                new TimeSeriesCollection(serie), false, true, false);
        titre(graphique, "Chiffre d'affaires par jour");
        XYPlot plot = graphique.getXYPlot();
        plot.setBackgroundPaint(Color.WHITE);
        plot.setDomainGridlinePaint(Theme.BORDURE);
        plot.setRangeGridlinePaint(Theme.BORDURE);
        plot.setOutlineVisible(false);
        ((NumberAxis) plot.getRangeAxis()).setAutoRangeIncludesZero(true);
        ((NumberAxis) plot.getRangeAxis()).setNumberFormatOverride(NumberFormat.getIntegerInstance(Locale.FRANCE));
        ((DateAxis) plot.getDomainAxis()).setDateFormatOverride(new SimpleDateFormat("dd/MM", Locale.FRANCE));
        XYLineAndShapeRenderer rendu = new XYLineAndShapeRenderer(true, tableau.caParJour().size() <= 45);
        rendu.setSeriesPaint(0, Theme.PRIMAIRE);
        rendu.setSeriesStroke(0, new BasicStroke(2f));
        plot.setRenderer(rendu);
        return panneau(graphique);
    }

    private static ChartPanel graphiqueParMois(TableauDeBord tableau) {
        DefaultCategoryDataset donnees = new DefaultCategoryDataset();
        for (Map.Entry<YearMonth, BigDecimal> mois : tableau.caParMois().entrySet()) {
            donnees.addValue(mois.getValue(), "CA", Formats.majusculeInitiale(mois.getKey().format(
                    java.time.format.DateTimeFormatter.ofPattern("MMM yy", Locale.FRENCH))));
        }
        JFreeChart graphique = ChartFactory.createBarChart(null, null, "DH", donnees, PlotOrientation.VERTICAL,
                false, true, false);
        titre(graphique, "Chiffre d'affaires par mois");
        styliserBarres(graphique, PALETTE[0]);
        return panneau(graphique);
    }

    private static ChartPanel graphiqueActes(TableauDeBord tableau) {
        DefaultCategoryDataset donnees = new DefaultCategoryDataset();
        for (ActeFrequent acte : tableau.actesLesPlusRealises()) {
            donnees.addValue(acte.nombre(), "Nombre", tronquer(acte.libelle(), 28));
        }
        JFreeChart graphique = ChartFactory.createBarChart(null, null, "Nombre d'actes", donnees,
                PlotOrientation.HORIZONTAL, false, true, false);
        titre(graphique, "Actes les plus réalisés");
        styliserBarres(graphique, PALETTE[1]);
        ((NumberAxis) graphique.getCategoryPlot().getRangeAxis()).setStandardTickUnits(NumberAxis.createIntegerTickUnits());
        graphique.getCategoryPlot().setRangeAxisLocation(org.jfree.chart.axis.AxisLocation.BOTTOM_OR_LEFT);
        return panneau(graphique);
    }

    private static ChartPanel graphiqueDentistes(TableauDeBord tableau) {
        DefaultCategoryDataset donnees = new DefaultCategoryDataset();
        for (ActiviteDentiste activite : tableau.activiteParDentiste()) {
            donnees.addValue(activite.chiffreAffaires(), "CA", activite.dentiste().getNomComplet() + " ("
                    + activite.consultations() + " consult., " + activite.actes() + " actes)");
        }
        JFreeChart graphique = ChartFactory.createBarChart(null, null, "DH", donnees, PlotOrientation.VERTICAL,
                false, true, false);
        titre(graphique, "Activité par dentiste");
        styliserBarres(graphique, PALETTE[2]);
        return panneau(graphique);
    }

    // ------------------------------------------------------------------
    //  Mise en forme commune
    // ------------------------------------------------------------------

    private static void titre(JFreeChart graphique, String texte) {
        TextTitle titre = new TextTitle(texte, Theme.police(Font.BOLD, 13f));
        titre.setPaint(Theme.TEXTE);
        graphique.setTitle(titre);
        graphique.setBackgroundPaint(Color.WHITE);
        graphique.setPadding(new org.jfree.chart.ui.RectangleInsets(8, 8, 8, 12));
    }

    private static void styliserBarres(JFreeChart graphique, Color couleur) {
        CategoryPlot plot = graphique.getCategoryPlot();
        plot.setBackgroundPaint(Color.WHITE);
        plot.setRangeGridlinePaint(Theme.BORDURE);
        plot.setOutlineVisible(false);
        BarRenderer rendu = (BarRenderer) plot.getRenderer();
        rendu.setBarPainter(new StandardBarPainter());
        rendu.setShadowVisible(false);
        rendu.setSeriesPaint(0, couleur);
        rendu.setMaximumBarWidth(0.12);
        rendu.setItemMargin(0.05);
        CategoryAxis axe = plot.getDomainAxis();
        axe.setTickLabelFont(Theme.police(Font.PLAIN, 10f));
        axe.setMaximumCategoryLabelLines(2);
        NumberAxis valeurs = (NumberAxis) plot.getRangeAxis();
        valeurs.setNumberFormatOverride(NumberFormat.getIntegerInstance(Locale.FRANCE));
    }

    private static ChartPanel panneau(JFreeChart graphique) {
        ChartPanel panneau = new ChartPanel(graphique, false);
        panneau.setBorder(javax.swing.BorderFactory.createLineBorder(Theme.BORDURE));
        panneau.setMinimumDrawWidth(200);
        panneau.setMinimumDrawHeight(150);
        panneau.setMaximumDrawWidth(4000);
        panneau.setMaximumDrawHeight(3000);
        panneau.setPopupMenu(null);
        panneau.setDomainZoomable(false);
        panneau.setRangeZoomable(false);
        return panneau;
    }

    private static String tronquer(String texte, int longueur) {
        return texte.length() <= longueur ? texte : texte.substring(0, longueur - 1) + "…";
    }
}
