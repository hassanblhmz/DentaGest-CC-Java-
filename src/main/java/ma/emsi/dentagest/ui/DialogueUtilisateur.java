package ma.emsi.dentagest.ui;

import java.awt.Component;
import java.util.Arrays;

import javax.swing.JComboBox;
import javax.swing.JPasswordField;
import javax.swing.JTextField;

import ma.emsi.dentagest.ContexteApplication;
import ma.emsi.dentagest.model.Profil;
import ma.emsi.dentagest.model.Utilisateur;
import ma.emsi.dentagest.service.PolitiqueMotDePasse;
import ma.emsi.dentagest.service.SaisieUtilisateur;

/**
 * Boîte de dialogue de création ou de modification d'un compte (EF-02).
 * En création, elle demande aussi le mot de passe initial ; en
 * modification, le mot de passe se change par « Réinitialiser le mot de
 * passe ».
 */
final class DialogueUtilisateur extends DialogueFormulaire<Utilisateur> {

    private static final long serialVersionUID = 1L;

    private final transient ContexteApplication contexte;
    /** Compte modifié, ou {@code null} pour une création. */
    private final transient Utilisateur existant;

    private final JTextField champLogin = new JTextField(22);
    private final JTextField champNom = new JTextField(22);
    private final JTextField champPrenom = new JTextField(22);
    private final JComboBox<Profil> listeProfils = new JComboBox<>(Profil.values());
    private final JTextField champTelephone = new JTextField(22);
    private final JTextField champSpecialite = new JTextField(22);
    private final JPasswordField champMotDePasse = new JPasswordField(22);
    private final JPasswordField champConfirmation = new JPasswordField(22);

    /**
     * @param existant compte à modifier, ou {@code null} pour créer un compte
     */
    DialogueUtilisateur(Component parent, ContexteApplication contexte, Utilisateur existant) {
        super(parent, existant == null ? "Nouvel utilisateur" : "Modifier l'utilisateur",
                existant == null ? "Créer le compte" : "Enregistrer");
        this.contexte = contexte;
        this.existant = existant;

        formulaire.ajouter("login", "Login", true, champLogin);
        formulaire.ajouter("nom", "Nom", true, champNom);
        formulaire.ajouter("prenom", "Prénom", true, champPrenom);
        formulaire.ajouter("profil", "Profil", true, listeProfils);
        formulaire.ajouter("telephone", "Téléphone", false, champTelephone);
        formulaire.ajouter("specialite", "Spécialité", false, champSpecialite);

        if (existant == null) {
            formulaire.ajouter("motDePasse", "Mot de passe", true, champMotDePasse);
            formulaire.ajouterAide(PolitiqueMotDePasse.DESCRIPTION);
            formulaire.ajouter("confirmation", "Confirmation", true, champConfirmation);
            listeProfils.setSelectedItem(Profil.SECRETAIRE);
        } else {
            remplir(SaisieUtilisateur.depuis(existant));
            if (contexte.session().estUtilisateurConnecte(existant.getId())) {
                // un administrateur ne change pas son propre profil : il perdrait l'accès à cet écran
                listeProfils.setEnabled(false);
                listeProfils.setToolTipText("Vous ne pouvez pas changer votre propre profil.");
            }
        }

        // la spécialité ne concerne que les dentistes
        listeProfils.addActionListener(evenement -> actualiserSpecialite());
        actualiserSpecialite();

        terminerConstruction(true);
    }

    private void remplir(SaisieUtilisateur saisie) {
        champLogin.setText(saisie.login());
        champNom.setText(saisie.nom());
        champPrenom.setText(saisie.prenom());
        listeProfils.setSelectedItem(saisie.profil());
        champTelephone.setText(saisie.telephone());
        champSpecialite.setText(saisie.specialite());
    }

    private void actualiserSpecialite() {
        boolean dentiste = listeProfils.getSelectedItem() == Profil.DENTISTE;
        champSpecialite.setEnabled(dentiste);
        champSpecialite.setToolTipText(dentiste ? null : "La spécialité ne concerne que les dentistes.");
    }

    @Override
    protected TacheFond.Tache<Utilisateur> preparerEnregistrement() {
        SaisieUtilisateur saisie = new SaisieUtilisateur(
                champLogin.getText(),
                (Profil) listeProfils.getSelectedItem(),
                champNom.getText(),
                champPrenom.getText(),
                champTelephone.getText(),
                champSpecialite.getText());

        if (existant != null) {
            int id = existant.getId();
            return () -> contexte.utilisateurs().modifier(id, saisie);
        }
        String motDePasse = lire(champMotDePasse);
        String confirmation = lire(champConfirmation);
        return () -> contexte.utilisateurs().creer(saisie, motDePasse, confirmation);
    }

    /** Lit un champ mot de passe puis efface le tableau de caractères intermédiaire. */
    private static String lire(JPasswordField champ) {
        char[] caracteres = champ.getPassword();
        String texte = new String(caracteres);
        Arrays.fill(caracteres, '\0');
        return texte;
    }
}
