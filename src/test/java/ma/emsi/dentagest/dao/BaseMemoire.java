package ma.emsi.dentagest.dao;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

import ma.emsi.dentagest.exception.ContrainteUniciteException;
import ma.emsi.dentagest.exception.DaoException;
import ma.emsi.dentagest.model.Acte;
import ma.emsi.dentagest.model.ActeRealise;
import ma.emsi.dentagest.model.Certificat;
import ma.emsi.dentagest.model.Consultation;
import ma.emsi.dentagest.model.Dentiste;
import ma.emsi.dentagest.model.Facture;
import ma.emsi.dentagest.model.Ordonnance;
import ma.emsi.dentagest.model.Paiement;
import ma.emsi.dentagest.model.Patient;
import ma.emsi.dentagest.model.RendezVous;
import ma.emsi.dentagest.model.StatutFacture;

/**
 * Base de données en mémoire pour tester les services des modules M2 à M7
 * sans MySQL. Elle regroupe une implémentation de chaque DAO.
 *
 * <p>Comme les DAO JDBC, chaque lecture retourne de nouveaux objets :
 * modifier un objet lu ne change rien tant que le service n'a pas appelé la
 * méthode d'écriture du DAO. Les tests vérifient ainsi que les services
 * enregistrent bien leurs modifications.</p>
 */
public class BaseMemoire {

    private final Map<Integer, Patient> tablePatients = new LinkedHashMap<>();
    private final Map<Integer, RendezVous> tableRendezVous = new LinkedHashMap<>();
    private final Map<String, Acte> tableActes = new LinkedHashMap<>();
    private final Map<Integer, Consultation> tableConsultations = new LinkedHashMap<>();
    private final Map<Integer, Facture> tableFactures = new LinkedHashMap<>();
    private final Map<Integer, Ordonnance> tableOrdonnances = new LinkedHashMap<>();
    private final Map<Integer, Certificat> tableCertificats = new LinkedHashMap<>();
    private final Map<String, Integer> tableSequences = new HashMap<>();
    private int prochainId = 1;

    private final PatientDao patients = new Patients();
    private final RendezVousDao rendezVous = new RendezVousMemoire();
    private final ActeDao actes = new Actes();
    private final ConsultationDao consultations = new Consultations();
    private final FactureDao factures = new Factures();
    private final PaiementDao paiements = new Paiements();
    private final SequenceDao sequences = cle -> tableSequences.merge(cle, 1, Integer::sum);
    private final OrdonnanceDao ordonnances = new Ordonnances();
    private final CertificatDao certificats = new Certificats();

    /** Nombre de verrous d'agenda posés, pour vérifier le contrôle des chevauchements. */
    private int verrousAgenda;

    public PatientDao patients() {
        return patients;
    }

    public RendezVousDao rendezVous() {
        return rendezVous;
    }

    public ActeDao actes() {
        return actes;
    }

    public ConsultationDao consultations() {
        return consultations;
    }

    public FactureDao factures() {
        return factures;
    }

    public PaiementDao paiements() {
        return paiements;
    }

    public SequenceDao sequences() {
        return sequences;
    }

    public OrdonnanceDao ordonnances() {
        return ordonnances;
    }

    public CertificatDao certificats() {
        return certificats;
    }

    public int getVerrousAgenda() {
        return verrousAgenda;
    }

    /** Fixe la valeur d'un compteur (pour reprendre la numérotation d'un jeu de données). */
    public void initialiserCompteur(String cle, int valeur) {
        tableSequences.put(cle, valeur);
    }

    // ------------------------------------------------------------------
    //  Copies
    // ------------------------------------------------------------------

    static Patient copier(Patient source) {
        if (source == null) {
            return null;
        }
        Patient copie = new Patient();
        copie.setId(source.getId());
        copie.setNumeroDossier(source.getNumeroDossier());
        copie.setNom(source.getNom());
        copie.setPrenom(source.getPrenom());
        copie.setCin(source.getCin());
        copie.setDateNaissance(source.getDateNaissance());
        copie.setSexe(source.getSexe());
        copie.setTelephone(source.getTelephone());
        copie.setAdresse(source.getAdresse());
        copie.setAntecedents(source.getAntecedents());
        copie.setAllergies(source.getAllergies());
        copie.setArchive(source.isArchive());
        return copie;
    }

    static Dentiste copier(Dentiste source) {
        Dentiste copie = new Dentiste();
        copie.setId(source.getId());
        copie.setNom(source.getNom());
        copie.setPrenom(source.getPrenom());
        copie.setSpecialite(source.getSpecialite());
        copie.setActif(source.isActif());
        return copie;
    }

    private RendezVous copier(RendezVous source) {
        RendezVous copie = new RendezVous();
        copie.setId(source.getId());
        copie.setPatient(copier(tablePatients.get(source.getPatient().getId())));
        copie.setDentiste(copier(source.getDentiste()));
        copie.setDateHeure(source.getDateHeure());
        copie.setDureeMinutes(source.getDureeMinutes());
        copie.setMotif(source.getMotif());
        copie.setStatut(source.getStatut());
        return copie;
    }

    private static Acte copier(Acte source) {
        Acte copie = new Acte(source.getCode(), source.getLibelle(), source.getTarif());
        copie.setActif(source.isActif());
        return copie;
    }

    private Consultation copier(Consultation source) {
        Consultation copie = new Consultation();
        copie.setId(source.getId());
        copie.setPatient(copier(tablePatients.get(source.getPatient().getId())));
        copie.setDentiste(copier(source.getDentiste()));
        copie.setRendezVous(source.getRendezVous() == null ? null
                : copier(tableRendezVous.get(source.getRendezVous().getId())));
        copie.setDate(source.getDate());
        copie.setObservations(source.getObservations());
        List<ActeRealise> actesCopies = new ArrayList<>();
        for (ActeRealise acte : source.getActes()) {
            ActeRealise copieActe = new ActeRealise();
            copieActe.setId(acte.getId());
            copieActe.setActe(copier(tableActes.getOrDefault(acte.getActe().getCode(), acte.getActe())));
            copieActe.setDent(acte.getDent());
            copieActe.setPrixApplique(acte.getPrixApplique());
            actesCopies.add(copieActe);
        }
        copie.setActes(actesCopies);
        return copie;
    }

    private Facture copier(Facture source) {
        Facture copie = new Facture();
        copie.setId(source.getId());
        copie.setNumero(source.getNumero());
        copie.setDate(source.getDate());
        copie.setMontantTotal(source.getMontantTotal());
        // comme le DAO JDBC : la consultation est allégée, sans données médicales
        Consultation consultation = copier(tableConsultations.get(source.getConsultation().getId()));
        consultation.setObservations(null);
        consultation.getPatient().setAntecedents(null);
        consultation.getPatient().setAllergies(null);
        consultation.setActes(List.of());
        copie.setConsultation(consultation);
        copie.setPaiements(source.getPaiements().stream().map(BaseMemoire::copier).toList());
        copie.setStatut(source.getStatut());
        return copie;
    }

    private static Paiement copier(Paiement source) {
        Paiement copie = new Paiement(source.getDate(), source.getMontant(), source.getMode());
        copie.setId(source.getId());
        return copie;
    }

    private <D extends ma.emsi.dentagest.model.DocumentMedical> D completer(D copie, D source) {
        copie.setId(source.getId());
        copie.setConsultation(copier(tableConsultations.get(source.getConsultation().getId())));
        copie.setDate(source.getDate());
        copie.setContenu(source.getContenu());
        return copie;
    }

    private static DaoException introuvable() {
        return new DaoException("L'élément à modifier n'existe plus.");
    }

    // ------------------------------------------------------------------
    //  Implémentations
    // ------------------------------------------------------------------

    private final class Patients implements PatientDao {
        @Override
        public Optional<Patient> trouverParId(Integer id) {
            return Optional.ofNullable(tablePatients.get(id)).map(BaseMemoire::copier);
        }

        @Override
        public List<Patient> trouverTous(boolean inclureArchives) {
            return tablePatients.values().stream().filter(p -> inclureArchives || !p.isArchive())
                    .map(BaseMemoire::copier).toList();
        }

        @Override
        public Optional<Patient> trouverParNumeroDossier(String numeroDossier) {
            return tablePatients.values().stream().filter(p -> numeroDossier.equals(p.getNumeroDossier()))
                    .findFirst().map(BaseMemoire::copier);
        }

        @Override
        public Optional<Patient> trouverParCin(String cin) {
            return tablePatients.values().stream().filter(p -> cin.equals(p.getCin())).findFirst()
                    .map(BaseMemoire::copier);
        }

        @Override
        public void creer(Patient patient) {
            boolean doublon = tablePatients.values().stream().anyMatch(p -> p.getNumeroDossier().equals(
                    patient.getNumeroDossier()) || (patient.getCin() != null && patient.getCin().equals(p.getCin())));
            if (doublon) {
                throw new ContrainteUniciteException("doublon", null);
            }
            patient.setId(prochainId++);
            tablePatients.put(patient.getId(), copier(patient));
        }

        @Override
        public void modifier(Patient patient) {
            Patient existant = Optional.ofNullable(tablePatients.get(patient.getId())).orElseThrow(BaseMemoire::introuvable);
            Patient copie = copier(patient);
            copie.setArchive(existant.isArchive());
            tablePatients.put(copie.getId(), copie);
        }

        @Override
        public void definirArchive(int id, boolean archive) {
            Optional.ofNullable(tablePatients.get(id)).orElseThrow(BaseMemoire::introuvable).setArchive(archive);
        }

        @Override
        public boolean aUnHistorique(int id) {
            return tableRendezVous.values().stream().anyMatch(r -> r.getPatient().getId() == id)
                    || tableConsultations.values().stream().anyMatch(c -> c.getPatient().getId() == id);
        }

        @Override
        public void supprimer(int id) {
            if (tablePatients.remove(id) == null) {
                throw introuvable();
            }
        }
    }

    private final class RendezVousMemoire implements RendezVousDao {
        private List<RendezVous> selection(Predicate<RendezVous> critere, Comparator<RendezVous> tri) {
            return tableRendezVous.values().stream().filter(critere).sorted(tri).map(BaseMemoire.this::copier).toList();
        }

        @Override
        public Optional<RendezVous> trouverParId(Integer id) {
            return Optional.ofNullable(tableRendezVous.get(id)).map(BaseMemoire.this::copier);
        }

        @Override
        public List<RendezVous> trouverTous() {
            return selection(r -> true, Comparator.comparing(RendezVous::getDateHeure));
        }

        @Override
        public List<RendezVous> trouverEntre(LocalDateTime debut, LocalDateTime fin) {
            return selection(r -> !r.getDateHeure().isBefore(debut) && r.getDateHeure().isBefore(fin),
                    Comparator.comparing(RendezVous::getDateHeure));
        }

        @Override
        public List<RendezVous> trouverParDentisteEntre(int dentisteId, LocalDateTime debut, LocalDateTime fin) {
            return selection(r -> r.getDentiste().getId() == dentisteId && !r.getDateHeure().isBefore(debut)
                    && r.getDateHeure().isBefore(fin), Comparator.comparing(RendezVous::getDateHeure));
        }

        @Override
        public List<RendezVous> trouverParPatient(int patientId) {
            return selection(r -> r.getPatient().getId() == patientId,
                    Comparator.comparing(RendezVous::getDateHeure).reversed());
        }

        @Override
        public void creer(RendezVous rdv) {
            rdv.setId(prochainId++);
            tableRendezVous.put(rdv.getId(), copier(rdv));
        }

        @Override
        public void modifier(RendezVous rdv) {
            if (!tableRendezVous.containsKey(rdv.getId())) {
                throw introuvable();
            }
            tableRendezVous.put(rdv.getId(), copier(rdv));
        }

        @Override
        public void verrouillerAgenda(int dentisteId) {
            verrousAgenda++;
        }

        @Override
        public boolean aUneConsultation(int rendezVousId) {
            return tableConsultations.values().stream()
                    .anyMatch(c -> c.getRendezVous() != null && c.getRendezVous().getId() == rendezVousId);
        }
    }

    private final class Actes implements ActeDao {
        @Override
        public Optional<Acte> trouverParId(String code) {
            return Optional.ofNullable(tableActes.get(code)).map(BaseMemoire::copier);
        }

        @Override
        public List<Acte> trouverTous() {
            return tableActes.values().stream().map(BaseMemoire::copier).toList();
        }

        @Override
        public void creer(Acte acte) {
            if (tableActes.putIfAbsent(acte.getCode(), copier(acte)) != null) {
                throw new ContrainteUniciteException("code en double", null);
            }
        }

        @Override
        public void modifier(Acte acte) {
            if (!tableActes.containsKey(acte.getCode())) {
                throw introuvable();
            }
            tableActes.put(acte.getCode(), copier(acte));
        }
    }

    private final class Consultations implements ConsultationDao {
        private List<Consultation> selection(Predicate<Consultation> critere) {
            return tableConsultations.values().stream().filter(critere)
                    .sorted(Comparator.comparing(Consultation::getDate).reversed())
                    .map(BaseMemoire.this::copier).toList();
        }

        @Override
        public Optional<Consultation> trouverParId(Integer id) {
            return Optional.ofNullable(tableConsultations.get(id)).map(BaseMemoire.this::copier);
        }

        @Override
        public List<Consultation> trouverTous() {
            return selection(c -> true);
        }

        @Override
        public List<Consultation> trouverEntre(LocalDateTime debut, LocalDateTime fin) {
            return selection(c -> !c.getDate().isBefore(debut) && c.getDate().isBefore(fin));
        }

        @Override
        public List<Consultation> trouverParPatient(int patientId) {
            return selection(c -> c.getPatient().getId() == patientId);
        }

        @Override
        public List<Consultation> trouverSansFacture() {
            return selection(c -> !c.getActes().isEmpty() && !aUneFacture(c.getId()));
        }

        @Override
        public boolean aUneFacture(int consultationId) {
            return tableFactures.values().stream().anyMatch(f -> f.getConsultation().getId() == consultationId);
        }

        @Override
        public void creer(Consultation consultation) {
            if (consultation.getRendezVous() != null && tableConsultations.values().stream().anyMatch(c ->
                    c.getRendezVous() != null && c.getRendezVous().getId().equals(consultation.getRendezVous().getId()))) {
                throw new ContrainteUniciteException("rendez-vous déjà utilisé", null);
            }
            consultation.setId(prochainId++);
            consultation.getActes().forEach(acte -> acte.setId(prochainId++));
            tableConsultations.put(consultation.getId(), copier(consultation));
        }

        @Override
        public void modifier(Consultation consultation) {
            if (!tableConsultations.containsKey(consultation.getId())) {
                throw introuvable();
            }
            consultation.getActes().forEach(acte -> acte.setId(prochainId++));
            tableConsultations.put(consultation.getId(), copier(consultation));
        }
    }

    private final class Factures implements FactureDao {
        private List<Facture> selection(Predicate<Facture> critere, Comparator<Facture> tri) {
            return tableFactures.values().stream().filter(critere).sorted(tri).map(BaseMemoire.this::copier).toList();
        }

        private final Comparator<Facture> recentes = Comparator.comparing(Facture::getDate)
                .thenComparing(Facture::getId).reversed();

        @Override
        public Optional<Facture> trouverParId(Integer id) {
            return Optional.ofNullable(tableFactures.get(id)).map(BaseMemoire.this::copier);
        }

        @Override
        public List<Facture> trouverTous() {
            return selection(f -> true, recentes);
        }

        @Override
        public Optional<Facture> trouverParConsultation(int consultationId) {
            return selection(f -> f.getConsultation().getId() == consultationId, recentes).stream().findFirst();
        }

        @Override
        public List<Facture> trouverEntre(LocalDate debut, LocalDate fin) {
            return selection(f -> !f.getDate().isBefore(debut) && !f.getDate().isAfter(fin), recentes);
        }

        @Override
        public List<Facture> trouverNonSoldees() {
            return selection(f -> f.getStatut() != StatutFacture.SOLDEE, Comparator.comparing(Facture::getDate));
        }

        @Override
        public List<Facture> trouverParPatient(int patientId) {
            return selection(f -> tableConsultations.get(f.getConsultation().getId()).getPatient().getId() == patientId,
                    recentes);
        }

        @Override
        public void creer(Facture facture) {
            if (consultations.aUneFacture(facture.getConsultation().getId())) {
                throw new ContrainteUniciteException("consultation déjà facturée", null);
            }
            facture.setId(prochainId++);
            Facture stockee = new Facture();
            stockee.setId(facture.getId());
            stockee.setNumero(facture.getNumero());
            stockee.setDate(facture.getDate());
            stockee.setMontantTotal(facture.getMontantTotal());
            stockee.setConsultation(facture.getConsultation());
            stockee.setStatut(facture.getStatut());
            tableFactures.put(facture.getId(), stockee);
        }

        @Override
        public void verrouiller(int id) {
            if (!tableFactures.containsKey(id)) {
                throw introuvable();
            }
        }

        @Override
        public void modifierStatut(int id, StatutFacture statut) {
            Optional.ofNullable(tableFactures.get(id)).orElseThrow(BaseMemoire::introuvable).setStatut(statut);
        }
    }

    private final class Paiements implements PaiementDao {
        @Override
        public void creer(Paiement paiement) {
            Facture stockee = Optional.ofNullable(tableFactures.get(paiement.getFacture().getId()))
                    .orElseThrow(BaseMemoire::introuvable);
            paiement.setId(prochainId++);
            StatutFacture statut = stockee.getStatut();
            List<Paiement> liste = new ArrayList<>(stockee.getPaiements());
            liste.add(copier(paiement));
            stockee.setPaiements(liste);
            stockee.setStatut(statut); // le statut n'évolue que par modifierStatut, comme en base
        }

        @Override
        public List<Paiement> trouverParFacture(int factureId) {
            return tableFactures.get(factureId).getPaiements().stream().map(BaseMemoire::copier).toList();
        }

        @Override
        public List<Paiement> trouverEntre(LocalDateTime debut, LocalDateTime fin) {
            List<Paiement> resultat = new ArrayList<>();
            for (Facture facture : tableFactures.values()) {
                for (Paiement paiement : facture.getPaiements()) {
                    if (!paiement.getDate().isBefore(debut) && paiement.getDate().isBefore(fin)) {
                        Paiement copie = copier(paiement);
                        copie.setFacture(copier(facture));
                        resultat.add(copie);
                    }
                }
            }
            return resultat;
        }
    }

    private final class Ordonnances implements OrdonnanceDao {
        private Ordonnance copierOrdonnance(Ordonnance source) {
            return completer(new Ordonnance(), source);
        }

        @Override
        public Optional<Ordonnance> trouverParId(Integer id) {
            return Optional.ofNullable(tableOrdonnances.get(id)).map(this::copierOrdonnance);
        }

        @Override
        public List<Ordonnance> trouverTous() {
            return tableOrdonnances.values().stream().map(this::copierOrdonnance).toList();
        }

        @Override
        public List<Ordonnance> trouverParPatient(int patientId) {
            return trouverTous().stream().filter(o -> o.getConsultation().getPatient().getId() == patientId).toList();
        }

        @Override
        public List<Ordonnance> trouverRecentes(int nombreMax) {
            return trouverTous().stream().limit(nombreMax).toList();
        }

        @Override
        public void creer(Ordonnance ordonnance) {
            ordonnance.setId(prochainId++);
            tableOrdonnances.put(ordonnance.getId(), completer(new Ordonnance(), ordonnance));
        }

        @Override
        public void modifier(Ordonnance ordonnance) {
            if (!tableOrdonnances.containsKey(ordonnance.getId())) {
                throw introuvable();
            }
            tableOrdonnances.put(ordonnance.getId(), completer(new Ordonnance(), ordonnance));
        }
    }

    private final class Certificats implements CertificatDao {
        private Certificat copierCertificat(Certificat source) {
            Certificat copie = completer(new Certificat(), source);
            copie.setDureeReposJours(source.getDureeReposJours());
            return copie;
        }

        @Override
        public Optional<Certificat> trouverParId(Integer id) {
            return Optional.ofNullable(tableCertificats.get(id)).map(this::copierCertificat);
        }

        @Override
        public List<Certificat> trouverTous() {
            return tableCertificats.values().stream().map(this::copierCertificat).toList();
        }

        @Override
        public List<Certificat> trouverParPatient(int patientId) {
            return trouverTous().stream().filter(c -> c.getConsultation().getPatient().getId() == patientId).toList();
        }

        @Override
        public List<Certificat> trouverRecents(int nombreMax) {
            return trouverTous().stream().limit(nombreMax).toList();
        }

        @Override
        public void creer(Certificat certificat) {
            certificat.setId(prochainId++);
            tableCertificats.put(certificat.getId(), copierCertificat(certificat));
        }

        @Override
        public void modifier(Certificat certificat) {
            if (!tableCertificats.containsKey(certificat.getId())) {
                throw introuvable();
            }
            tableCertificats.put(certificat.getId(), copierCertificat(certificat));
        }
    }
}
