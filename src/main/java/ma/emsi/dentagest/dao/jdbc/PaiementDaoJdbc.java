package ma.emsi.dentagest.dao.jdbc;

import java.time.LocalDateTime;
import java.util.List;

import ma.emsi.dentagest.dao.PaiementDao;
import ma.emsi.dentagest.model.Consultation;
import ma.emsi.dentagest.model.Facture;
import ma.emsi.dentagest.model.Paiement;
import ma.emsi.dentagest.model.Patient;

/** Implémentation JDBC de {@link PaiementDao} sur la table {@code paiement}. */
public class PaiementDaoJdbc extends DaoJdbc implements PaiementDao {

    private static final String SQL_CREER = "INSERT INTO paiement (facture_id, date_paiement, montant, mode) "
            + "VALUES (?, ?, ?, ?)";
    private static final String SQL_PAR_FACTURE = "SELECT id, facture_id, date_paiement, montant, mode FROM paiement "
            + "WHERE facture_id = ? ORDER BY date_paiement, id";
    private static final String SQL_ENTRE = "SELECT pa.id, pa.facture_id, pa.date_paiement, pa.montant, pa.mode, "
            + "f.numero, f.montant_total, p.id AS p_id, p.numero_dossier, p.nom, p.prenom "
            + "FROM paiement pa JOIN facture f ON f.id = pa.facture_id JOIN consultation c ON c.id = f.consultation_id "
            + "JOIN patient p ON p.id = c.patient_id WHERE pa.date_paiement >= ? AND pa.date_paiement < ? "
            + "ORDER BY pa.date_paiement, pa.id";

    @Override
    public void creer(Paiement paiement) {
        int id = inserer("enregistrement d'un paiement", SQL_CREER, requete -> {
            requete.setInt(1, paiement.getFacture().getId());
            Correspondances.dateHeure(requete, 2, paiement.getDate());
            requete.setBigDecimal(3, paiement.getMontant());
            requete.setString(4, paiement.getMode().name());
        });
        paiement.setId(id);
    }

    @Override
    public List<Paiement> trouverParFacture(int factureId) {
        return liste("paiements d'une facture", SQL_PAR_FACTURE, requete -> requete.setInt(1, factureId),
                FactureDaoJdbc::lirePaiement);
    }

    @Override
    public List<Paiement> trouverEntre(LocalDateTime debut, LocalDateTime fin) {
        return liste("paiements de la période", SQL_ENTRE, requete -> {
            Correspondances.dateHeure(requete, 1, debut);
            Correspondances.dateHeure(requete, 2, fin);
        }, ligne -> {
            Paiement paiement = FactureDaoJdbc.lirePaiement(ligne);
            // facture et patient allégés : de quoi afficher la ligne de caisse
            Patient patient = new Patient();
            patient.setId(ligne.getInt("p_id"));
            patient.setNumeroDossier(ligne.getString("numero_dossier"));
            patient.setNom(ligne.getString("nom"));
            patient.setPrenom(ligne.getString("prenom"));
            Consultation consultation = new Consultation();
            consultation.setPatient(patient);
            Facture facture = new Facture();
            facture.setId(ligne.getInt("facture_id"));
            facture.setNumero(ligne.getString("numero"));
            facture.setMontantTotal(ligne.getBigDecimal("montant_total"));
            facture.setConsultation(consultation);
            paiement.setFacture(facture);
            return paiement;
        });
    }
}
