package ma.emsi.dentagest.model;

import java.time.LocalDate;

/**
 * Document remis au patient à l'issue d'une consultation. Classe abstraite
 * commune à l'{@link Ordonnance} et au {@link Certificat} : les deux sont
 * liés à une consultation, datés et exportables en PDF.
 */
public abstract class DocumentMedical extends Entite {

    private Consultation consultation;
    private LocalDate date;
    private String contenu;

    /** Titre imprimé en tête du document. */
    public abstract String getTitre();

    public Consultation getConsultation() {
        return consultation;
    }

    public void setConsultation(Consultation consultation) {
        this.consultation = consultation;
    }

    public LocalDate getDate() {
        return date;
    }

    public void setDate(LocalDate date) {
        this.date = date;
    }

    /** Texte du document : prescription pour une ordonnance, motif pour un certificat. */
    public String getContenu() {
        return contenu;
    }

    public void setContenu(String contenu) {
        this.contenu = contenu;
    }
}
