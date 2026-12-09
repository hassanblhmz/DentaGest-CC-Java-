package ma.emsi.dentagest.ui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

import javax.swing.JComponent;
import javax.swing.ToolTipManager;

import ma.emsi.dentagest.model.Agenda;
import ma.emsi.dentagest.model.HorairesCabinet;
import ma.emsi.dentagest.model.RendezVous;
import ma.emsi.dentagest.model.StatutRendezVous;
import ma.emsi.dentagest.util.Formats;

/**
 * Grille d'agenda dessinée à la main (EF-10) : une colonne par jour, une
 * ligne par demi-heure, et un bloc coloré par rendez-vous selon son statut
 * (EF-12). Les heures de fermeture du cabinet sont grisées et un trait
 * rouge marque l'heure actuelle.
 *
 * <p>Un clic sélectionne un rendez-vous, un double-clic l'ouvre ; un
 * double-clic sur un créneau libre propose d'y planifier un rendez-vous.</p>
 */
final class VueAgenda extends JComponent {

    private static final long serialVersionUID = 1L;

    static final int HAUTEUR_HEURE = 56;
    static final int LARGEUR_MARGE = 54;
    static final int LARGEUR_JOUR_MIN = 120;
    static final int HAUTEUR_ENTETE = 34;
    private static final int PAS_MINUTES = 15;

    private static final Color FERME = new Color(0xEEF2F4);
    private static final Color LIGNE_HEURE = new Color(0xD3DCE1);
    private static final Color LIGNE_DEMI = new Color(0xEBEFF2);
    private static final Color MAINTENANT = new Color(0xD92D20);
    private static final Color AUJOURDHUI = new Color(0xF2FAFC);

    /** Couleurs de fond et de bordure de chaque statut. */
    private static final Map<StatutRendezVous, Color[]> COULEURS = Map.of(
            StatutRendezVous.PREVU, new Color[] {new Color(0xD5EEF4), Theme.PRIMAIRE},
            StatutRendezVous.HONORE, new Color[] {new Color(0xD9F2E3), Theme.SUCCES},
            StatutRendezVous.ABSENT, new Color[] {new Color(0xFDE7CF), new Color(0xB54708)},
            StatutRendezVous.ANNULE, new Color[] {new Color(0xEDEFF1), new Color(0x98A2B3)});

    private final transient HorairesCabinet horaires;
    private final LocalTime debutGrille;
    private final LocalTime finGrille;

    private transient List<LocalDate> jours = List.of(LocalDate.now());
    private transient Agenda agenda;
    private transient RendezVous selection;
    /** Blocs dessinés, pour retrouver le rendez-vous sous la souris. */
    private final transient List<Map.Entry<Rectangle, RendezVous>> blocs = new ArrayList<>();

    /** En-tête des jours, créé à la demande par {@link #enTete()} et redessiné avec la grille. */
    private JComponent enTete;

    private transient Consumer<RendezVous> surSelection = rdv -> { };
    private transient Consumer<RendezVous> surOuverture = rdv -> { };
    private transient Consumer<LocalDateTime> surCreneau = creneau -> { };

    VueAgenda(HorairesCabinet horaires) {
        this.horaires = horaires;
        this.debutGrille = horaires.premiereOuverture().minusHours(1);
        this.finGrille = horaires.derniereFermeture();
        setOpaque(true);
        setBackground(Theme.CARTE);
        ToolTipManager.sharedInstance().registerComponent(this);

        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent evenement) {
                requestFocusInWindow();
                RendezVous touche = rendezVousA(evenement.getX(), evenement.getY()).orElse(null);
                selectionner(touche);
                surSelection.accept(touche);
            }

            @Override
            public void mouseClicked(MouseEvent evenement) {
                if (evenement.getClickCount() != 2) {
                    return;
                }
                Optional<RendezVous> touche = rendezVousA(evenement.getX(), evenement.getY());
                if (touche.isPresent()) {
                    surOuverture.accept(touche.get());
                } else {
                    creneauA(evenement.getX(), evenement.getY()).ifPresent(surCreneau);
                }
            }
        });
    }

    void surSelection(Consumer<RendezVous> action) {
        this.surSelection = action;
    }

    void surOuverture(Consumer<RendezVous> action) {
        this.surOuverture = action;
    }

    void surCreneau(Consumer<LocalDateTime> action) {
        this.surCreneau = action;
    }

    /** Affiche les jours donnés ; l'agenda peut être {@code null} pendant le chargement. */
    void afficher(List<LocalDate> joursAffiches, Agenda nouvelAgenda) {
        this.jours = List.copyOf(joursAffiches);
        this.agenda = nouvelAgenda;
        if (selection != null && nouvelAgenda != null) {
            // garde la sélection si le rendez-vous est toujours affiché
            Integer id = selection.getId();
            selection = nouvelAgenda.getParJour().values().stream().flatMap(List::stream)
                    .filter(rdv -> rdv.getId().equals(id)).findFirst().orElse(null);
        }
        revalidate();
        repaint();
        if (enTete != null) {
            enTete.revalidate();
            enTete.repaint();
        }
    }

    RendezVous getSelection() {
        return selection;
    }

    void selectionner(RendezVous rendezVous) {
        selection = rendezVous;
        repaint();
    }

    List<LocalDate> getJours() {
        return jours;
    }

    // ------------------------------------------------------------------
    //  Géométrie
    // ------------------------------------------------------------------

    private int minutesGrille() {
        return (int) Duration.between(debutGrille, finGrille).toMinutes();
    }

    int largeurJour() {
        return Math.max(LARGEUR_JOUR_MIN, (getWidth() - LARGEUR_MARGE) / Math.max(1, jours.size()));
    }

    private int yDe(LocalTime heure) {
        return (int) Math.round(Duration.between(debutGrille, heure).toMinutes() * HAUTEUR_HEURE / 60.0);
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(LARGEUR_MARGE + jours.size() * LARGEUR_JOUR_MIN, minutesGrille() * HAUTEUR_HEURE / 60 + 1);
    }

    private Optional<RendezVous> rendezVousA(int x, int y) {
        // on parcourt du dernier dessiné au premier : le bloc du dessus l'emporte
        for (int i = blocs.size() - 1; i >= 0; i--) {
            if (blocs.get(i).getKey().contains(x, y)) {
                return Optional.of(blocs.get(i).getValue());
            }
        }
        return Optional.empty();
    }

    /** Créneau de 15 minutes sous le point, s'il tombe dans un jour affiché. */
    private Optional<LocalDateTime> creneauA(int x, int y) {
        int colonne = (x - LARGEUR_MARGE) / largeurJour();
        if (x < LARGEUR_MARGE || colonne < 0 || colonne >= jours.size()) {
            return Optional.empty();
        }
        int minutes = (int) (y * 60.0 / HAUTEUR_HEURE);
        minutes = minutes / PAS_MINUTES * PAS_MINUTES;
        LocalTime heure = debutGrille.plusMinutes(minutes);
        if (minutes < 0 || minutes >= minutesGrille()) {
            return Optional.empty();
        }
        return Optional.of(jours.get(colonne).atTime(heure));
    }

    @Override
    public String getToolTipText(MouseEvent evenement) {
        return rendezVousA(evenement.getX(), evenement.getY()).map(rdv -> "<html><b>"
                + Formats.heure(rdv.getDateHeure()) + " - " + Formats.heure(rdv.getFin()) + "</b>  "
                + Dialogues.echapper(rdv.getPatient().getNomComplet()) + "<br>" + Dialogues.echapper(rdv.getMotif())
                + "<br><i>" + rdv.getStatut().getLibelle() + "</i></html>").orElse(null);
    }

    // ------------------------------------------------------------------
    //  Dessin
    // ------------------------------------------------------------------

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            Theme.lisser(g);
            g.setColor(getBackground());
            g.fillRect(0, 0, getWidth(), getHeight());
            int largeur = largeurJour();
            int hauteur = minutesGrille() * HAUTEUR_HEURE / 60;

            // fond de chaque jour : aujourd'hui en surbrillance, heures de fermeture grisées
            for (int colonne = 0; colonne < jours.size(); colonne++) {
                LocalDate jour = jours.get(colonne);
                int x = LARGEUR_MARGE + colonne * largeur;
                g.setColor(jour.equals(LocalDate.now()) ? AUJOURDHUI : Theme.CARTE);
                g.fillRect(x, 0, largeur, hauteur);
                g.setColor(FERME);
                Optional<HorairesCabinet.Plage> plage = horaires.plage(jour);
                if (plage.isEmpty()) {
                    g.fillRect(x, 0, largeur, hauteur);
                } else {
                    g.fillRect(x, 0, largeur, yDe(plage.get().ouverture()));
                    int fermeture = yDe(plage.get().fermeture());
                    g.fillRect(x, fermeture, largeur, hauteur - fermeture);
                }
            }

            // lignes des heures et demi-heures, libellés de la marge
            g.setFont(Theme.police(Font.PLAIN, 11f));
            FontMetrics metriques = g.getFontMetrics();
            for (LocalTime heure = debutGrille; !heure.isAfter(finGrille); heure = heure.plusMinutes(30)) {
                int y = yDe(heure);
                boolean pleine = heure.getMinute() == 0;
                g.setColor(pleine ? LIGNE_HEURE : LIGNE_DEMI);
                g.drawLine(LARGEUR_MARGE, y, LARGEUR_MARGE + jours.size() * largeur, y);
                if (pleine) {
                    g.setColor(Theme.TEXTE_DISCRET);
                    String texte = heure.format(Formats.HEURE);
                    g.drawString(texte, LARGEUR_MARGE - 8 - metriques.stringWidth(texte), y + metriques.getAscent() / 2);
                }
                if (heure.equals(LocalTime.of(23, 30))) {
                    break; // évite de boucler au passage de minuit
                }
            }
            g.setColor(LIGNE_HEURE);
            for (int colonne = 0; colonne <= jours.size(); colonne++) {
                int x = LARGEUR_MARGE + colonne * largeur;
                g.drawLine(x, 0, x, hauteur);
            }

            dessinerRendezVous(g, largeur);
            dessinerMaintenant(g, largeur);
        } finally {
            g.dispose();
        }
    }

    private void dessinerRendezVous(Graphics2D g, int largeur) {
        blocs.clear();
        if (agenda == null) {
            return;
        }
        for (int colonne = 0; colonne < jours.size(); colonne++) {
            List<RendezVous> duJour = new ArrayList<>(agenda.du(jours.get(colonne)));
            // les annulés d'abord : un rendez-vous actif reste visible par-dessus
            duJour.sort((a, b) -> Boolean.compare(a.getStatut().occupeLeCreneau(), b.getStatut().occupeLeCreneau()));
            for (RendezVous rdv : duJour) {
                int x = LARGEUR_MARGE + colonne * largeur + 3;
                int y = yDe(rdv.getDateHeure().toLocalTime());
                int h = Math.max(18, rdv.getDureeMinutes() * HAUTEUR_HEURE / 60 - 2);
                int l = largeur - 7;
                if (!rdv.getStatut().occupeLeCreneau()) {
                    // un annulé est rétréci à droite pour ne pas masquer un rendez-vous pris sur le même créneau
                    x += l / 2;
                    l = l - l / 2;
                }
                Rectangle zone = new Rectangle(x, y + 1, l, h);
                blocs.add(Map.entry(zone, rdv));
                dessinerBloc(g, zone, rdv, rdv.equals(selection));
            }
        }
    }

    private static void dessinerBloc(Graphics2D g, Rectangle zone, RendezVous rdv, boolean selectionne) {
        Color[] couleurs = COULEURS.get(rdv.getStatut());
        g.setColor(couleurs[0]);
        g.fillRoundRect(zone.x, zone.y, zone.width, zone.height, 8, 8);
        g.setColor(couleurs[1]);
        g.fillRect(zone.x, zone.y + 2, 4, zone.height - 4);
        g.setStroke(new BasicStroke(selectionne ? 2.2f : 1f));
        g.drawRoundRect(zone.x, zone.y, zone.width, zone.height, 8, 8);
        g.setStroke(new BasicStroke(1f));

        Shape ancien = g.getClip();
        g.clipRect(zone.x + 6, zone.y, zone.width - 8, zone.height);
        g.setColor(Theme.TEXTE);
        g.setFont(Theme.police(Font.BOLD, 11f));
        FontMetrics metriques = g.getFontMetrics();
        int ligne = zone.y + metriques.getAscent() + 2;
        String titre = Formats.heure(rdv.getDateHeure()) + "  " + rdv.getPatient().getNomComplet();
        g.drawString(titre, zone.x + 9, ligne);
        if (rdv.getStatut() == StatutRendezVous.ANNULE) {
            g.drawLine(zone.x + 9, ligne - metriques.getAscent() / 3, zone.x + 9 + metriques.stringWidth(titre),
                    ligne - metriques.getAscent() / 3);
        }
        if (zone.height > 2 * metriques.getHeight()) {
            g.setFont(Theme.police(Font.PLAIN, 11f));
            g.setColor(Theme.TEXTE_DISCRET);
            g.drawString(rdv.getMotif(), zone.x + 9, ligne + metriques.getHeight());
        }
        g.setClip(ancien);
    }

    private void dessinerMaintenant(Graphics2D g, int largeur) {
        LocalDateTime maintenant = LocalDateTime.now();
        int colonne = jours.indexOf(maintenant.toLocalDate());
        LocalTime heure = maintenant.toLocalTime();
        if (colonne < 0 || heure.isBefore(debutGrille) || heure.isAfter(finGrille)) {
            return;
        }
        int y = yDe(heure);
        int x = LARGEUR_MARGE + colonne * largeur;
        g.setColor(MAINTENANT);
        g.setStroke(new BasicStroke(2f));
        g.drawLine(x, y, x + largeur, y);
        g.fillOval(x - 4, y - 4, 8, 8);
    }

    /** En-tête des colonnes (noms des jours), placé dans l'en-tête du cadre défilant. */
    JComponent enTete() {
        if (enTete == null) {
            enTete = creerEnTete();
        }
        return enTete;
    }

    private JComponent creerEnTete() {
        return new JComponent() {
            private static final long serialVersionUID = 1L;

            @Override
            public Dimension getPreferredSize() {
                return new Dimension(VueAgenda.this.getPreferredSize().width, HAUTEUR_ENTETE);
            }

            @Override
            protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                try {
                    Theme.lisser(g);
                    g.setColor(Theme.CARTE);
                    g.fillRect(0, 0, getWidth(), getHeight());
                    int largeur = largeurJour();
                    for (int colonne = 0; colonne < jours.size(); colonne++) {
                        LocalDate jour = jours.get(colonne);
                        boolean aujourdhui = jour.equals(LocalDate.now());
                        String texte = Formats.majusculeInitiale(jour.format(Formats.JOUR_COURT));
                        if (agenda != null) {
                            long nombre = agenda.du(jour).stream().filter(r -> r.getStatut().occupeLeCreneau()).count();
                            texte += nombre > 0 ? "  (" + nombre + ")" : "";
                        }
                        g.setFont(Theme.police(aujourdhui ? Font.BOLD : Font.PLAIN, 12f));
                        g.setColor(aujourdhui ? Theme.PRIMAIRE : Theme.TEXTE);
                        FontMetrics metriques = g.getFontMetrics();
                        int x = LARGEUR_MARGE + colonne * largeur + (largeur - metriques.stringWidth(texte)) / 2;
                        g.drawString(texte, x, (HAUTEUR_ENTETE + metriques.getAscent()) / 2 - 2);
                    }
                    g.setColor(LIGNE_HEURE);
                    g.drawLine(0, getHeight() - 1, getWidth(), getHeight() - 1);
                } finally {
                    g.dispose();
                }
            }
        };
    }

    /** Légende des couleurs de statut. */
    static JComponent legende() {
        javax.swing.JPanel legende = Ecrans.ligne();
        for (StatutRendezVous statut : StatutRendezVous.values()) {
            Color[] couleurs = COULEURS.get(statut);
            javax.swing.JLabel pastille = new javax.swing.JLabel(statut.getLibelle());
            pastille.setIcon(new javax.swing.Icon() {
                @Override
                public void paintIcon(java.awt.Component composant, Graphics graphics, int x, int y) {
                    graphics.setColor(couleurs[0]);
                    graphics.fillRect(x, y, 12, 12);
                    graphics.setColor(couleurs[1]);
                    graphics.drawRect(x, y, 11, 11);
                }

                @Override
                public int getIconWidth() {
                    return 12;
                }

                @Override
                public int getIconHeight() {
                    return 12;
                }
            });
            pastille.setForeground(Theme.TEXTE_DISCRET);
            legende.add(pastille);
        }
        return legende;
    }
}
