package ma.emsi.dentagest.ui;

import java.awt.Component;
import java.time.LocalDate;

import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;

import ma.emsi.dentagest.ContexteApplication;
import ma.emsi.dentagest.model.Patient;
import ma.emsi.dentagest.model.Sexe;
import ma.emsi.dentagest.service.SaisiePatient;
import ma.emsi.dentagest.util.Formats;

/**
 * Boîte de création ou de modification de la fiche d'un patient (EF-04).
 * Les antécédents et allergies (EF-06) ne sont proposés qu'au dentiste ;
 * le numéro de dossier est attribué à la création et affiché en lecture
 * seule ensuite (RG-01).
 */
final class DialoguePatient extends DialogueFormulaire<Patient> {

    private static final long serialVersionUID = 1L;

    private final transient ContexteApplication contexte;
    private final transient Patient existant;
    private final boolean donneesMedicales;

    private final JTextField champNom = new JTextField(24);
    private final JTextField champPrenom = new JTextField(24);
    private final JTextField champCin = new JTextField(24);
    private final JTextField champNaissance = new JTextField(24);
    private final JComboBox<Sexe> listeSexe = new JComboBox<>(Sexe.values());
    private final JTextField champTelephone = new JTextField(24);
    private final JTextField champAdresse = new JTextField(24);
    private final JTextArea champAntecedents = zoneTexte();
    private final JTextArea champAllergies = zoneTexte();

    /** @param existant patient à modifier, ou {@code null} pour un nouveau dossier */
    DialoguePatient(Component parent, ContexteApplication contexte, Patient existant) {
        super(parent, existant == null ? "Nouveau patient" : "Modifier le dossier " + existant.getNumeroDossier(),
                existant == null ? "Créer le dossier" : "Enregistrer");
        this.contexte = contexte;
        this.existant = existant;
        this.donneesMedicales = contexte.patients().peutModifierDonneesMedicales();

        if (existant != null) {
            JLabel numero = new JLabel(existant.getNumeroDossier());
            numero.setFont(numero.getFont().deriveFont(java.awt.Font.BOLD));
            formulaire.ajouter("numero", "N° de dossier", false, numero);
        }
        formulaire.ajouter("nom", "Nom", true, champNom);
        formulaire.ajouter("prenom", "Prénom", true, champPrenom);
        formulaire.ajouter("cin", "CIN", false, champCin);
        formulaire.ajouterAide("Facultative pour un mineur. Exemple : BE123456");
        formulaire.ajouter("dateNaissance", "Date de naissance", true, champNaissance);
        formulaire.ajouterAide("Format jj/mm/aaaa");
        formulaire.ajouter("sexe", "Sexe", true, listeSexe);
        formulaire.ajouter("telephone", "Téléphone", false, champTelephone);
        formulaire.ajouter("adresse", "Adresse", false, champAdresse);
        if (donneesMedicales) {
            formulaire.ajouter("antecedents", "Antécédents médicaux", false, new JScrollPane(champAntecedents));
            formulaire.ajouter("allergies", "Allergies", false, new JScrollPane(champAllergies));
            formulaire.ajouterAide("Affichés en tête du dossier et de chaque consultation.");
        }

        if (existant != null) {
            remplir(SaisiePatient.depuis(existant));
        } else {
            listeSexe.setSelectedIndex(-1);
        }
        terminerConstruction(true);
    }

    private static JTextArea zoneTexte() {
        JTextArea zone = new JTextArea(2, 24);
        zone.setLineWrap(true);
        zone.setWrapStyleWord(true);
        return zone;
    }

    private void remplir(SaisiePatient saisie) {
        champNom.setText(saisie.nom());
        champPrenom.setText(saisie.prenom());
        champCin.setText(saisie.cin());
        champNaissance.setText(Formats.date(saisie.dateNaissance()));
        listeSexe.setSelectedItem(saisie.sexe());
        champTelephone.setText(saisie.telephone());
        champAdresse.setText(saisie.adresse());
        champAntecedents.setText(saisie.antecedents());
        champAllergies.setText(saisie.allergies());
    }

    @Override
    protected TacheFond.Tache<Patient> preparerEnregistrement() {
        // lecture des champs sur le thread graphique ; le contrôle et l'enregistrement se font en arrière-plan
        String nom = champNom.getText();
        String prenom = champPrenom.getText();
        String cin = champCin.getText();
        String naissance = champNaissance.getText();
        Sexe sexe = (Sexe) listeSexe.getSelectedItem();
        String telephone = champTelephone.getText();
        String adresse = champAdresse.getText();
        String antecedents = donneesMedicales ? champAntecedents.getText() : null;
        String allergies = donneesMedicales ? champAllergies.getText() : null;
        Integer id = existant == null ? null : existant.getId();

        return () -> {
            LocalDate dateNaissance = Formats.lireDate("dateNaissance", "La date de naissance", naissance, true);
            SaisiePatient saisie = new SaisiePatient(nom, prenom, cin, dateNaissance, sexe, telephone, adresse,
                    antecedents, allergies);
            return id == null ? contexte.patients().creer(saisie) : contexte.patients().modifier(id, saisie);
        };
    }
}
