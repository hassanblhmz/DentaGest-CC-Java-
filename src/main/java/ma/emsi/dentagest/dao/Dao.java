package ma.emsi.dentagest.dao;

import java.util.List;
import java.util.Optional;

/**
 * Contrat commun à tous les DAO (Data Access Object). Chaque entité a sa
 * propre interface, qui étend celle-ci, et une implémentation JDBC dans le
 * package {@code dao.jdbc}.
 *
 * <p>Les services ne dépendent que de ces interfaces : on peut ainsi les
 * tester avec une implémentation en mémoire, sans base de données.</p>
 *
 * <p>Une erreur technique (serveur injoignable, requête en échec) est
 * signalée par une {@link ma.emsi.dentagest.exception.DaoException}.</p>
 *
 * @param <T> type de l'entité
 * @param <K> type de sa clé
 */
public interface Dao<T, K> {

    /** Recherche une entité par sa clé. */
    Optional<T> trouverParId(K id);

    /** Retourne toutes les entités. */
    List<T> trouverTous();

    /** Enregistre une nouvelle entité ; la clé générée par la base est reportée dans l'objet. */
    void creer(T entite);

    /** Enregistre les modifications d'une entité existante. */
    void modifier(T entite);
}
