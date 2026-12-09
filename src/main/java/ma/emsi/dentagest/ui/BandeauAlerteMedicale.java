package ma.emsi.dentagest.ui;

import java.awt.BorderLayout;
import java.awt.Color;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;

import ma.emsi.dentagest.model.Patient;

/**
 * Bandeau affiché en tête d'un dossier ou d'une consultation quand le
 * patient a des antécédents ou des allergies à signaler (EF-06). Il reste
 * invisible quand il n'y a rien à signaler, ou quand l'utilisateur n'a pas
 * accès aux données médicales (le service les a alors retirées).
 */
final class BandeauAlerteMedicale extends JPanel {

    private static final long serialVersionUID = 1L;

    private static final Color FOND = new Color(0xFDECEA);
    private static final Color BORD = new Color(0xF5C2BC);

    private final JLabel texte = new JLabel();

    BandeauAlerteMedicale() {
        super(new BorderLayout());
        setBackground(FOND);
        setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(BORD),
                BorderFactory.createEmptyBorder(8, 12, 8, 12)));
        texte.setForeground(Theme.ERREUR);
        add(texte, BorderLayout.CENTER);
        setVisible(false);
    }

    /** Affiche les alertes du patient, ou masque le bandeau s'il n'y en a pas. */
    void afficher(Patient patient) {
        if (patient == null || !patient.aDesAlertesMedicales()) {
            setVisible(false);
            return;
        }
        StringBuilder html = new StringBuilder("<html>");
        if (patient.getAllergies() != null && !patient.getAllergies().isBlank()) {
            html.append("<b>Allergies :</b> ").append(Dialogues.echapper(patient.getAllergies()));
        }
        if (patient.getAntecedents() != null && !patient.getAntecedents().isBlank()) {
            if (html.length() > 6) {
                html.append("<br>");
            }
            html.append("<b>Antécédents :</b> ").append(Dialogues.echapper(patient.getAntecedents()));
        }
        texte.setText(html.append("</html>").toString().replace("\n", " "));
        setVisible(true);
    }
}
