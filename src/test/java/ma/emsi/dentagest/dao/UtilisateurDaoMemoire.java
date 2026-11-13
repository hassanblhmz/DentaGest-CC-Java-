package ma.emsi.dentagest.dao;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import ma.emsi.dentagest.exception.ContrainteUniciteException;
import ma.emsi.dentagest.exception.DaoException;
import ma.emsi.dentagest.model.Dentiste;
import ma.emsi.dentagest.model.Profil;
import ma.emsi.dentagest.model.Utilisateur;

/**
 * Implémentation en mémoire de {@link UtilisateurDao}, pour tester la couche
 * service sans base de données. Comme le DAO JDBC, elle retourne à chaque
 * lecture un nouvel objet : modifier un objet lu ne modifie pas le « stock ».
 */
public class UtilisateurDaoMemoire implements UtilisateurDao {

    private final Map<Integer, Utilisateur> comptes = new LinkedHashMap<>();
    private final Set<Integer> dentistesAvecActivite = new HashSet<>();
    private int prochainId = 1;

    /** Déclare qu'un dentiste a des rendez-vous ou des consultations. */
    public void declarerActiviteDeDentiste(int id) {
        dentistesAvecActivite.add(id);
    }

    /** Nombre de comptes enregistrés. */
    public int taille() {
        return comptes.size();
    }

    @Override
    public Optional<Utilisateur> trouverParId(Integer id) {
        return Optional.ofNullable(comptes.get(id)).map(UtilisateurDaoMemoire::copier);
    }

    @Override
    public Optional<Utilisateur> trouverParLogin(String login) {
        // comme la colonne MySQL (collation insensible à la casse)
        return comptes.values().stream()
                .filter(compte -> compte.getLogin().equalsIgnoreCase(login))
                .findFirst()
                .map(UtilisateurDaoMemoire::copier);
    }

    @Override
    public List<Utilisateur> trouverTous() {
        return new ArrayList<>(comptes.values().stream().map(UtilisateurDaoMemoire::copier).toList());
    }

    @Override
    public void creer(Utilisateur utilisateur) {
        if (trouverParLogin(utilisateur.getLogin()).isPresent()) {
            throw new ContrainteUniciteException("login en double", null);
        }
        utilisateur.setId(prochainId++);
        comptes.put(utilisateur.getId(), copier(utilisateur));
    }

    @Override
    public void modifier(Utilisateur utilisateur) {
        Utilisateur existant = exiger(utilisateur.getId());
        Utilisateur copie = copier(utilisateur);
        // comme le DAO JDBC, la modification ne touche pas à l'empreinte du mot de passe
        copie.setEmpreinteMotDePasse(existant.getEmpreinteMotDePasse());
        comptes.put(copie.getId(), copie);
    }

    @Override
    public void modifierMotDePasse(int id, String empreinte) {
        exiger(id).setEmpreinteMotDePasse(empreinte);
    }

    @Override
    public void definirActif(int id, boolean actif) {
        exiger(id).setActif(actif);
    }

    @Override
    public int compterAdministrateursActifs() {
        return (int) comptes.values().stream()
                .filter(compte -> compte.getProfil() == Profil.ADMINISTRATEUR && compte.isActif())
                .count();
    }

    @Override
    public boolean aUneActiviteDeDentiste(int id) {
        return dentistesAvecActivite.contains(id);
    }

    private Utilisateur exiger(Integer id) {
        Utilisateur compte = comptes.get(id);
        if (compte == null) {
            throw new DaoException("Utilisateur introuvable : " + id);
        }
        return compte;
    }

    private static Utilisateur copier(Utilisateur source) {
        Utilisateur copie = Utilisateur.creer(source.getProfil());
        copie.setId(source.getId());
        copie.setLogin(source.getLogin());
        copie.setEmpreinteMotDePasse(source.getEmpreinteMotDePasse());
        copie.setNom(source.getNom());
        copie.setPrenom(source.getPrenom());
        copie.setTelephone(source.getTelephone());
        copie.setActif(source.isActif());
        copie.setDateCreation(source.getDateCreation());
        if (source instanceof Dentiste dentiste) {
            ((Dentiste) copie).setSpecialite(dentiste.getSpecialite());
        }
        return copie;
    }
}
