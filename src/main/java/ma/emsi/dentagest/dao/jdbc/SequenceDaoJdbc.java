package ma.emsi.dentagest.dao.jdbc;

import java.util.Optional;

import ma.emsi.dentagest.dao.SequenceDao;
import ma.emsi.dentagest.exception.DaoException;

/**
 * Implémentation JDBC des compteurs de numérotation. La ligne du compteur
 * est lue avec {@code SELECT ... FOR UPDATE} : elle reste verrouillée jusqu'à
 * la fin de la transaction, ce qui empêche deux postes d'obtenir le même
 * numéro.
 */
public class SequenceDaoJdbc extends DaoJdbc implements SequenceDao {

    private static final String SQL_LIRE =
            "SELECT derniere_valeur FROM sequence_numero WHERE cle = ? FOR UPDATE";
    private static final String SQL_INCREMENTER =
            "UPDATE sequence_numero SET derniere_valeur = ? WHERE cle = ?";
    private static final String SQL_CREER =
            "INSERT INTO sequence_numero (cle, derniere_valeur) VALUES (?, 1)";

    @Override
    public int prochaineValeur(String cle) {
        if (GestionnaireTransactionsJdbc.connexionCourante() == null) {
            // hors transaction, le verrou serait relâché aussitôt : c'est une erreur de programmation
            throw new DaoException("La numérotation doit être appelée dans une transaction.");
        }
        Optional<Integer> actuelle = unique("lecture d'un compteur", SQL_LIRE,
                requete -> requete.setString(1, cle), ligne -> ligne.getInt(1));
        if (actuelle.isEmpty()) {
            executer("création d'un compteur", SQL_CREER, requete -> requete.setString(1, cle));
            return 1;
        }
        int suivante = actuelle.get() + 1;
        executer("incrémentation d'un compteur", SQL_INCREMENTER, requete -> {
            requete.setInt(1, suivante);
            requete.setString(2, cle);
        });
        return suivante;
    }
}
