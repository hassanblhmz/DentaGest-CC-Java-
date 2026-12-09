package ma.emsi.dentagest.dao.jdbc;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

import ma.emsi.dentagest.dao.ActeDao;
import ma.emsi.dentagest.model.Acte;

/** Implémentation JDBC de {@link ActeDao} sur la table {@code acte}. */
public class ActeDaoJdbc extends DaoJdbc implements ActeDao {

    private static final String SQL_PAR_CODE = "SELECT code, libelle, tarif, actif FROM acte WHERE code = ?";
    private static final String SQL_TOUS = "SELECT code, libelle, tarif, actif FROM acte ORDER BY libelle, code";
    private static final String SQL_CREER = "INSERT INTO acte (code, libelle, tarif, actif) VALUES (?, ?, ?, ?)";
    private static final String SQL_MODIFIER = "UPDATE acte SET libelle = ?, tarif = ?, actif = ? WHERE code = ?";

    @Override
    public Optional<Acte> trouverParId(String code) {
        if (code == null) {
            return Optional.empty();
        }
        return unique("lecture d'un acte", SQL_PAR_CODE, requete -> requete.setString(1, code), ActeDaoJdbc::lire);
    }

    @Override
    public List<Acte> trouverTous() {
        return liste("catalogue des actes", SQL_TOUS, Parametres.aucun(), ActeDaoJdbc::lire);
    }

    @Override
    public void creer(Acte acte) {
        executer("création d'un acte", SQL_CREER, requete -> {
            requete.setString(1, acte.getCode());
            requete.setString(2, acte.getLibelle());
            requete.setBigDecimal(3, acte.getTarif());
            requete.setBoolean(4, acte.isActif());
        });
    }

    @Override
    public void modifier(Acte acte) {
        int lignes = executer("modification d'un acte", SQL_MODIFIER, requete -> {
            requete.setString(1, acte.getLibelle());
            requete.setBigDecimal(2, acte.getTarif());
            requete.setBoolean(3, acte.isActif());
            requete.setString(4, acte.getCode());
        });
        exigerUneLigne(lignes, "L'acte");
    }

    static Acte lire(ResultSet ligne) throws SQLException {
        Acte acte = new Acte(ligne.getString("code"), ligne.getString("libelle"), ligne.getBigDecimal("tarif"));
        acte.setActif(ligne.getBoolean("actif"));
        return acte;
    }
}
