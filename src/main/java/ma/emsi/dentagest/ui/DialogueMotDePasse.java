package ma.emsi.dentagest.ui;

import java.awt.Component;
import java.util.Arrays;

import javax.swing.JPasswordField;

import ma.emsi.dentagest.ContexteApplication;
import ma.emsi.dentagest.exception.AuthentificationException;
import ma.emsi.dentagest.exception.MetierException;
import ma.emsi.dentagest.model.Utilisateur;
import ma.emsi.dentagest.service.PolitiqueMotDePasse;

/**
 * Boîte de dialogue de mot de passe, dans ses deux usages :
 * <ul>
 *   <li>l'utilisateur connecté change son propre mot de passe (EF-03) : son
 *       mot de passe actuel lui est redemandé ;</li>
 *   <li>l'administrateur attribue un nouveau mot de passe à un compte
 *       (EF-02), sans connaître l'ancien.</li>
 * </ul>
 * Le résultat est {@code TRUE} quand le mot de passe a été modifié.
 */
final class DialogueMotDePasse extends DialogueFormulaire<Boolean> {

    private static final long serialVersionUID = 1L;

    private final transient ContexteApplication contexte;
    /** Compte dont l'administrateur réinitialise le mot de passe, ou {@code null} pour un changement personnel. */
    private final transient Utilisateur cible;

    private final JPasswordField champActuel = new JPasswordField(20);
    private final JPasswordField champNouveau = new JPasswordField(20);
    private final JPasswordField champConfirmation = new JPasswordField(20);

    private DialogueMotDePasse(Component parent, ContexteApplication contexte, Utilisateur cible) {
        super(parent,
                cible == null ? "Changer de mot de passe" : "Réinitialiser le mot de passe de " + cible.getLogin(),
                "Enregistrer");
        this.contexte = contexte;
        this.cible = cible;

        if (cible == null) {
            formulaire.ajouter("actuel", "Mot de passe actuel", true, champActuel);
        }
        formulaire.ajouter("motDePasse", "Nouveau mot de passe", true, champNouveau);
        formulaire.ajouterAide(PolitiqueMotDePasse.DESCRIPTION);
        formulaire.ajouter("confirmation", "Confirmation", true, champConfirmation);

        terminerConstruction(false);
    }

    /** L'utilisateur connecté change son propre mot de passe. */
    static DialogueMotDePasse pourChangement(Component parent, ContexteApplication contexte) {
        return new DialogueMotDePasse(parent, contexte, null);
    }

    /** L'administrateur attribue un nouveau mot de passe au compte donné. */
    static DialogueMotDePasse pourReinitialisation(Component parent, ContexteApplication contexte, Utilisateur cible) {
        return new DialogueMotDePasse(parent, contexte, cible);
    }

    @Override
    protected TacheFond.Tache<Boolean> preparerEnregistrement() {
        String nouveau = lire(champNouveau);
        String confirmation = lire(champConfirmation);

        if (cible != null) {
            int id = cible.getId();
            return () -> {
                contexte.utilisateurs().reinitialiserMotDePasse(id, nouveau, confirmation);
                return Boolean.TRUE;
            };
        }
        String actuel = lire(champActuel);
        return () -> {
            contexte.authentification().changerMotDePasse(actuel, nouveau, confirmation);
            return Boolean.TRUE;
        };
    }

    /** Un mot de passe actuel refusé concerne le premier champ. */
    @Override
    protected String champEnErreur(MetierException erreur) {
        if (erreur instanceof AuthentificationException) {
            return "actuel";
        }
        return super.champEnErreur(erreur);
    }

    /** Lit un champ mot de passe puis efface le tableau de caractères intermédiaire. */
    private static String lire(JPasswordField champ) {
        char[] caracteres = champ.getPassword();
        String texte = new String(caracteres);
        Arrays.fill(caracteres, '\0');
        return texte;
    }
}
