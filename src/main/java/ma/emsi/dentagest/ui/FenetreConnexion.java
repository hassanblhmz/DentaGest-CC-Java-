package ma.emsi.dentagest.ui;

import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.Arrays;

import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.Timer;

import ma.emsi.dentagest.ContexteApplication;
import ma.emsi.dentagest.exception.AuthentificationException;
import ma.emsi.dentagest.exception.CompteBloqueException;
import ma.emsi.dentagest.model.Utilisateur;

/**
 * Fenêtre de connexion (EF-01). L'utilisateur saisit son identifiant et son
 * mot de passe ; après trois échecs consécutifs, la saisie est bloquée
 * pendant une minute et un compte à rebours s'affiche.
 *
 * <p>La vérification (accès à la base et calcul BCrypt) est lancée en tâche
 * de fond : la fenêtre reste réactive pendant ce temps.</p>
 */
public final class FenetreConnexion extends JFrame {

    private static final long serialVersionUID = 1L;

    private final transient ContexteApplication contexte;

    private final JTextField champLogin = new JTextField(22);
    private final JPasswordField champMotDePasse = new JPasswordField(22);
    private final JTextArea message = Theme.zoneMessage(2, 22);
    private final JButton boutonConnexion = Theme.boutonPrincipal("Se connecter");

    /** Rafraîchit chaque seconde le compte à rebours pendant un blocage. */
    private final Timer compteARebours = new Timer(1000, evenement -> actualiserBlocage());

    public FenetreConnexion(ContexteApplication contexte) {
        super("DentaGest - Connexion");
        this.contexte = contexte;

        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setIconImage(Theme.icone());
        setContentPane(construireContenu());
        getRootPane().setDefaultButton(boutonConnexion); // la touche Entrée valide le formulaire
        pack();
        setResizable(false);
        setLocationRelativeTo(null);

        boutonConnexion.addActionListener(evenement -> seConnecter());
        // Si la fenêtre s'ouvre pendant un blocage (retour après une déconnexion), le compte à rebours reprend.
        actualiserBlocage();
    }

    private JPanel construireContenu() {
        JLabel titre = new JLabel("DentaGest", SwingConstants.CENTER);
        titre.setFont(Theme.police(Font.BOLD, 28f));
        titre.setForeground(Theme.PRIMAIRE);

        JLabel sousTitre = new JLabel("Gestion du cabinet dentaire", SwingConstants.CENTER);
        sousTitre.setForeground(Theme.TEXTE_DISCRET);

        JLabel etiquetteLogin = new JLabel("Identifiant");
        etiquetteLogin.setLabelFor(champLogin);
        JLabel etiquetteMotDePasse = new JLabel("Mot de passe");
        etiquetteMotDePasse.setLabelFor(champMotDePasse);

        JPanel carte = new JPanel(new GridBagLayout());
        carte.setBackground(Theme.CARTE);
        carte.setBorder(Theme.bordureCarte(28));

        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.weightx = 1;

        c.gridy = 0;
        c.insets = new Insets(0, 0, 2, 0);
        carte.add(titre, c);
        c.gridy++;
        c.insets = new Insets(0, 0, 22, 0);
        carte.add(sousTitre, c);
        c.gridy++;
        c.insets = new Insets(0, 0, 4, 0);
        carte.add(etiquetteLogin, c);
        c.gridy++;
        c.insets = new Insets(0, 0, 12, 0);
        carte.add(champLogin, c);
        c.gridy++;
        c.insets = new Insets(0, 0, 4, 0);
        carte.add(etiquetteMotDePasse, c);
        c.gridy++;
        c.insets = new Insets(0, 0, 10, 0);
        carte.add(champMotDePasse, c);
        c.gridy++;
        c.insets = new Insets(0, 0, 10, 0);
        carte.add(message, c);
        c.gridy++;
        c.insets = new Insets(0, 0, 0, 0);
        carte.add(boutonConnexion, c);

        JPanel fond = new JPanel(new GridBagLayout());
        fond.setBackground(Theme.FOND);
        GridBagConstraints marge = new GridBagConstraints();
        marge.insets = new Insets(36, 48, 36, 48);
        fond.add(carte, marge);
        return fond;
    }

    /** Lance la vérification des identifiants en arrière-plan. */
    private void seConnecter() {
        String login = champLogin.getText();
        char[] saisie = champMotDePasse.getPassword();
        String motDePasse = new String(saisie);
        Arrays.fill(saisie, '\0'); // on ne laisse pas traîner le mot de passe en mémoire

        afficherMessage("Connexion en cours…", false);
        activerSaisie(false);

        TacheFond.lancer(
                () -> contexte.authentification().connecter(login, motDePasse),
                this::ouvrirApplication,
                this::traiterEchec);
    }

    private void ouvrirApplication(Utilisateur utilisateur) {
        compteARebours.stop();
        new FenetrePrincipale(contexte, utilisateur).setVisible(true);
        dispose();
    }

    private void traiterEchec(Throwable erreur) {
        champMotDePasse.setText("");
        if (erreur instanceof CompteBloqueException) {
            actualiserBlocage();
        } else if (erreur instanceof AuthentificationException) {
            activerSaisie(true);
            afficherMessage(erreur.getMessage(), true);
            champMotDePasse.requestFocusInWindow();
        } else {
            // erreur technique (base injoignable…) : ce n'est pas une tentative ratée
            activerSaisie(true);
            afficherMessage("", false);
            Dialogues.erreur(this, erreur);
        }
    }

    /**
     * Met l'écran en accord avec l'état du blocage : saisie désactivée et
     * compte à rebours tant qu'il dure, saisie rétablie quand il se termine.
     */
    private void actualiserBlocage() {
        long secondes = contexte.authentification().secondesDeBlocageRestantes();
        if (secondes > 0) {
            activerSaisie(false);
            afficherMessage("Trop de tentatives infructueuses. Nouvel essai possible dans " + secondes
                    + (secondes > 1 ? " secondes." : " seconde."), true);
            if (!compteARebours.isRunning()) {
                compteARebours.start();
            }
        } else if (compteARebours.isRunning()) {
            compteARebours.stop();
            activerSaisie(true);
            afficherMessage("Vous pouvez réessayer.", false);
            champLogin.requestFocusInWindow();
        }
    }

    private void activerSaisie(boolean active) {
        champLogin.setEnabled(active);
        champMotDePasse.setEnabled(active);
        boutonConnexion.setEnabled(active);
    }

    private void afficherMessage(String texte, boolean erreur) {
        message.setForeground(erreur ? Theme.ERREUR : Theme.TEXTE_DISCRET);
        message.setText(texte);
    }

    @Override
    public void dispose() {
        compteARebours.stop(); // un Timer encore actif empêcherait la fenêtre d'être libérée
        super.dispose();
    }
}
