package ma.emsi.dentagest.service;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

import ma.emsi.dentagest.dao.ConsultationDao;
import ma.emsi.dentagest.dao.FactureDao;
import ma.emsi.dentagest.exception.MetierException;
import ma.emsi.dentagest.exception.ValidationException;
import ma.emsi.dentagest.model.Consultation;
import ma.emsi.dentagest.model.Dentiste;
import ma.emsi.dentagest.model.Facture;
import ma.emsi.dentagest.model.Fonctionnalite;
import ma.emsi.dentagest.model.NiveauAcces;
import ma.emsi.dentagest.model.Utilisateur;

/**
 * Tableau de bord (module M7) : l'administrateur voit l'activité de tout le
 * cabinet, le dentiste seulement la sienne (« son activité »).
 *
 * <p>Le service charge les consultations et les factures de la période ;
 * le calcul des indicateurs est fait en mémoire par
 * {@link TableauDeBord#calculer}, avec des streams.</p>
 */
public class TableauDeBordService {

    /** Période maximale analysée, en jours (deux ans). */
    private static final int DUREE_MAXIMALE_JOURS = 731;

    private final ConsultationDao consultationDao;
    private final FactureDao factureDao;
    private final Session session;

    public TableauDeBordService(ConsultationDao consultationDao, FactureDao factureDao, Session session) {
        this.consultationDao = Objects.requireNonNull(consultationDao, "consultationDao");
        this.factureDao = Objects.requireNonNull(factureDao, "factureDao");
        this.session = Objects.requireNonNull(session, "session");
    }

    /** Indicateurs des jours {@code debut} à {@code fin} inclus. */
    public TableauDeBord indicateurs(LocalDate debut, LocalDate fin) throws MetierException {
        Utilisateur utilisateur = session.exigerConnexion();
        NiveauAcces niveau = session.exigerAcces(Fonctionnalite.TABLEAU_DE_BORD);
        if (debut == null || fin == null || fin.isBefore(debut)) {
            throw new ValidationException("La période choisie est incorrecte.");
        }
        if (debut.plusDays(DUREE_MAXIMALE_JOURS).isBefore(fin)) {
            throw new ValidationException("La période ne peut pas dépasser deux ans.");
        }

        // un dentiste ne voit que son activité
        Dentiste dentiste = niveau.estLimiteAuxDonneesPersonnelles() && utilisateur instanceof Dentiste lui
                ? lui : null;

        List<Consultation> consultations = consultationDao
                .trouverEntre(debut.atStartOfDay(), fin.plusDays(1).atStartOfDay()).stream()
                .filter(consultation -> dentiste == null || consultation.getDentiste().equals(dentiste))
                .toList();
        List<Facture> factures = factureDao.trouverEntre(debut, fin).stream()
                .filter(facture -> dentiste == null || facture.getConsultation().getDentiste().equals(dentiste))
                .toList();
        List<Facture> nonSoldees = factureDao.trouverNonSoldees().stream()
                .filter(facture -> dentiste == null || facture.getConsultation().getDentiste().equals(dentiste))
                .toList();
        return TableauDeBord.calculer(debut, fin, dentiste, consultations, factures, nonSoldees);
    }
}
