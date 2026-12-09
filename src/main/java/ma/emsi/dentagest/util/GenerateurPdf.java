package ma.emsi.dentagest.util;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import com.lowagie.text.Chunk;
import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.lowagie.text.pdf.draw.LineSeparator;

import ma.emsi.dentagest.exception.DaoException;
import ma.emsi.dentagest.model.ActeRealise;
import ma.emsi.dentagest.model.Certificat;
import ma.emsi.dentagest.model.Consultation;
import ma.emsi.dentagest.model.Dentiste;
import ma.emsi.dentagest.model.EtatCaisse;
import ma.emsi.dentagest.model.Facture;
import ma.emsi.dentagest.model.ModePaiement;
import ma.emsi.dentagest.model.Ordonnance;
import ma.emsi.dentagest.model.Paiement;
import ma.emsi.dentagest.model.Patient;
import ma.emsi.dentagest.model.Sexe;

/**
 * Génération des documents PDF avec OpenPDF (EF-20, EF-21, EF-22, EF-23) :
 * facture, ordonnance, certificat médical et état de caisse.
 *
 * <p>Chaque méthode retourne le contenu du fichier sous forme d'octets ;
 * l'appelant l'enregistre où il veut. La génération peut prendre un peu de
 * temps : l'interface l'appelle depuis une tâche de fond.</p>
 */
public final class GenerateurPdf {

    private static final Color PRIMAIRE = new Color(0x0E7490);
    private static final Color GRIS = new Color(0x5B6B73);
    private static final Color FOND_ENTETE = new Color(0xE6F1F4);

    private static final Font TITRE = police(18, Font.BOLD, PRIMAIRE);
    private static final Font SOUS_TITRE = police(11, Font.BOLD, Color.BLACK);
    private static final Font NORMAL = police(10, Font.NORMAL, Color.BLACK);
    private static final Font GRAS = police(10, Font.BOLD, Color.BLACK);
    private static final Font DISCRET = police(9, Font.NORMAL, GRIS);
    private static final Font CABINET = police(14, Font.BOLD, PRIMAIRE);

    private GenerateurPdf() {
        // classe utilitaire : pas d'instance
    }

    /** Helvetica en encodage Windows-1252 : les lettres accentuées du français sont prises en charge. */
    private static Font police(float taille, int style, Color couleur) {
        return FontFactory.getFont(FontFactory.HELVETICA, BaseFont.CP1252, BaseFont.NOT_EMBEDDED, taille, style,
                couleur);
    }

    /** Contenu d'un document, écrit dans le {@link Document} ouvert. */
    @FunctionalInterface
    private interface Contenu {
        void ecrire(Document document) throws DocumentException;
    }

    /** Ouvre un document A4, y écrit le contenu, le ferme et retourne les octets du PDF. */
    private static byte[] produire(String titre, Contenu contenu) {
        ByteArrayOutputStream sortie = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4, 50, 50, 45, 50);
        try {
            PdfWriter.getInstance(document, sortie);
            document.addTitle(titre);
            document.addCreator("DentaGest");
            document.open();
            enteteCabinet(document, Cabinet.courant());
            contenu.ecrire(document);
        } catch (DocumentException e) {
            throw new DaoException("Le document PDF n'a pas pu être généré.", e);
        } finally {
            if (document.isOpen()) {
                document.close();
            }
        }
        return sortie.toByteArray();
    }

    // ------------------------------------------------------------------
    //  Facture (EF-17, EF-23)
    // ------------------------------------------------------------------

    /**
     * Facture détaillée : actes de la consultation, total, paiements reçus
     * et reste à payer.
     *
     * @param facture      facture avec ses paiements
     * @param consultation consultation facturée, avec ses actes
     */
    public static byte[] facture(Facture facture, Consultation consultation) {
        return produire("Facture " + facture.getNumero(), document -> {
            titre(document, "Facture n° " + facture.getNumero());
            PdfPTable infos = tableauInfos();
            ligneInfo(infos, "Date de la facture", Formats.date(facture.getDate()));
            ligneInfo(infos, "Patient", identite(consultation.getPatient()));
            ligneInfo(infos, "N° de dossier", consultation.getPatient().getNumeroDossier());
            ligneInfo(infos, "Consultation du", Formats.dateHeure(consultation.getDate()));
            ligneInfo(infos, "Praticien", consultation.getDentiste().getNomComplet());
            document.add(infos);

            PdfPTable actes = new PdfPTable(new float[] {1.2f, 5f, 1.2f, 2f});
            actes.setWidthPercentage(100);
            actes.setSpacingBefore(14);
            enTete(actes, "Code", "Acte", "Dent", "Prix");
            for (ActeRealise acte : consultation.getActes()) {
                cellule(actes, acte.getActe().getCode(), Element.ALIGN_LEFT);
                cellule(actes, acte.getActe().getLibelle(), Element.ALIGN_LEFT);
                cellule(actes, acte.getDent() == null ? "-" : String.valueOf(acte.getDent()), Element.ALIGN_CENTER);
                cellule(actes, Formats.montant(acte.getPrixApplique()), Element.ALIGN_RIGHT);
            }
            ligneTotal(actes, "Total", facture.getMontantTotal(), 3);
            document.add(actes);

            if (!facture.getPaiements().isEmpty()) {
                document.add(sousTitre("Paiements reçus"));
                PdfPTable paiements = new PdfPTable(new float[] {3f, 3f, 2f});
                paiements.setWidthPercentage(70);
                paiements.setHorizontalAlignment(Element.ALIGN_LEFT);
                enTete(paiements, "Date", "Mode", "Montant");
                for (Paiement paiement : facture.getPaiements()) {
                    cellule(paiements, Formats.dateHeure(paiement.getDate()), Element.ALIGN_LEFT);
                    cellule(paiements, paiement.getMode().getLibelle(), Element.ALIGN_LEFT);
                    cellule(paiements, Formats.montant(paiement.getMontant()), Element.ALIGN_RIGHT);
                }
                ligneTotal(paiements, "Total payé", facture.getMontantPaye(), 2);
                document.add(paiements);
            }

            Paragraph reste = new Paragraph();
            reste.setSpacingBefore(14);
            reste.add(new Chunk("Reste à payer : ", SOUS_TITRE));
            reste.add(new Chunk(Formats.montant(facture.getResteAPayer()), SOUS_TITRE));
            reste.add(new Chunk("    (" + facture.getStatut().getLibelle() + ")", NORMAL));
            document.add(reste);

            piedDePage(document, Cabinet.courant().mentions());
        });
    }

    // ------------------------------------------------------------------
    //  Ordonnance (EF-21) et certificat (EF-22)
    // ------------------------------------------------------------------

    public static byte[] ordonnance(Ordonnance ordonnance) {
        Consultation consultation = ordonnance.getConsultation();
        return produire("Ordonnance", document -> {
            enTeteDocumentMedical(document, ordonnance.getTitre(), consultation, ordonnance.getDate());
            Paragraph prescription = new Paragraph(ordonnance.getContenu(), police(11, Font.NORMAL, Color.BLACK));
            prescription.setSpacingBefore(18);
            prescription.setLeading(18);
            document.add(prescription);
            signature(document, consultation.getDentiste(), ordonnance.getDate());
        });
    }

    public static byte[] certificat(Certificat certificat) {
        Consultation consultation = certificat.getConsultation();
        Patient patient = consultation.getPatient();
        Dentiste dentiste = consultation.getDentiste();
        return produire("Certificat médical", document -> {
            enTeteDocumentMedical(document, certificat.getTitre(), consultation, certificat.getDate());

            String civilite = patient.getSexe() == Sexe.FEMININ ? "Mme" : "M.";
            String ne = patient.getSexe() == Sexe.FEMININ ? "née" : "né";
            StringBuilder texte = new StringBuilder()
                    .append("Je soussigné(e), ").append(dentiste.getNomComplet())
                    .append(", chirurgien-dentiste, certifie avoir examiné ce jour ")
                    .append(civilite).append(' ').append(patient.getNomComplet());
            if (patient.getDateNaissance() != null) {
                texte.append(", ").append(ne).append(" le ").append(Formats.date(patient.getDateNaissance()));
            }
            if (patient.getCin() != null) {
                texte.append(", titulaire de la CIN n° ").append(patient.getCin());
            }
            texte.append(".");
            if (certificat.getDureeReposJours() > 0) {
                LocalDate fin = certificat.getDate().plusDays(certificat.getDureeReposJours() - 1L);
                texte.append("\n\nSon état de santé nécessite un repos de ").append(certificat.getDureeReposJours())
                        .append(certificat.getDureeReposJours() > 1 ? " jours" : " jour")
                        .append(", du ").append(Formats.date(certificat.getDate()))
                        .append(" au ").append(Formats.date(fin)).append(" inclus, sauf complications.");
            }
            texte.append("\n\nMotif : ").append(certificat.getContenu());
            texte.append("\n\nCertificat établi à la demande de l'intéressé(e) et remis en main propre "
                    + "pour servir et valoir ce que de droit.");

            Paragraph corps = new Paragraph(texte.toString(), police(11, Font.NORMAL, Color.BLACK));
            corps.setSpacingBefore(18);
            corps.setLeading(18);
            corps.setAlignment(Element.ALIGN_JUSTIFIED);
            document.add(corps);
            signature(document, dentiste, certificat.getDate());
        });
    }

    private static void enTeteDocumentMedical(Document document, String titre, Consultation consultation,
                                              LocalDate date) throws DocumentException {
        titre(document, titre);
        Patient patient = consultation.getPatient();
        PdfPTable infos = tableauInfos();
        ligneInfo(infos, "Patient", identite(patient));
        if (patient.getDateNaissance() != null) {
            ligneInfo(infos, "Âge", patient.getAge(date) + " ans");
        }
        ligneInfo(infos, "Date", Formats.date(date));
        document.add(infos);
    }

    private static void signature(Document document, Dentiste dentiste, LocalDate date) throws DocumentException {
        Paragraph lieu = new Paragraph("Fait à " + Cabinet.courant().ville() + ", le " + Formats.date(date), NORMAL);
        lieu.setAlignment(Element.ALIGN_RIGHT);
        lieu.setSpacingBefore(36);
        document.add(lieu);
        Paragraph nom = new Paragraph(dentiste.getNomComplet(), GRAS);
        nom.setAlignment(Element.ALIGN_RIGHT);
        nom.setSpacingBefore(4);
        document.add(nom);
        if (dentiste.getSpecialite() != null) {
            Paragraph specialite = new Paragraph(dentiste.getSpecialite(), DISCRET);
            specialite.setAlignment(Element.ALIGN_RIGHT);
            document.add(specialite);
        }
        Paragraph cachet = new Paragraph("Signature et cachet", DISCRET);
        cachet.setAlignment(Element.ALIGN_RIGHT);
        cachet.setSpacingBefore(40);
        document.add(cachet);
    }

    // ------------------------------------------------------------------
    //  État de caisse (EF-20)
    // ------------------------------------------------------------------

    public static byte[] etatCaisse(EtatCaisse etat) {
        return produire("État de caisse du " + Formats.date(etat.jour()), document -> {
            titre(document, "État de caisse");
            Paragraph jour = new Paragraph(Formats.dateLongue(etat.jour()), SOUS_TITRE);
            jour.setSpacingAfter(12);
            document.add(jour);

            PdfPTable totaux = new PdfPTable(new float[] {3f, 1.4f, 2f});
            totaux.setWidthPercentage(60);
            totaux.setHorizontalAlignment(Element.ALIGN_LEFT);
            enTete(totaux, "Mode de paiement", "Nombre", "Total encaissé");
            Map<ModePaiement, Long> nombres = etat.paiements().stream()
                    .collect(java.util.stream.Collectors.groupingBy(Paiement::getMode,
                            java.util.stream.Collectors.counting()));
            for (Map.Entry<ModePaiement, BigDecimal> total : etat.parMode().entrySet()) {
                cellule(totaux, total.getKey().getLibelle(), Element.ALIGN_LEFT);
                cellule(totaux, String.valueOf(nombres.getOrDefault(total.getKey(), 0L)), Element.ALIGN_CENTER);
                cellule(totaux, Formats.montant(total.getValue()), Element.ALIGN_RIGHT);
            }
            ligneTotal(totaux, "Total de la journée", etat.total(), 2);
            document.add(totaux);

            document.add(sousTitre("Détail des encaissements"));
            List<Paiement> paiements = etat.paiements();
            if (paiements.isEmpty()) {
                document.add(new Paragraph("Aucun paiement encaissé ce jour.", NORMAL));
            } else {
                PdfPTable detail = new PdfPTable(new float[] {1.2f, 2.4f, 4f, 2f, 2f});
                detail.setWidthPercentage(100);
                enTete(detail, "Heure", "Facture", "Patient", "Mode", "Montant");
                for (Paiement paiement : paiements) {
                    cellule(detail, Formats.heure(paiement.getDate()), Element.ALIGN_LEFT);
                    cellule(detail, paiement.getFacture().getNumero(), Element.ALIGN_LEFT);
                    cellule(detail, paiement.getFacture().getConsultation().getPatient().getNomComplet(),
                            Element.ALIGN_LEFT);
                    cellule(detail, paiement.getMode().getLibelle(), Element.ALIGN_LEFT);
                    cellule(detail, Formats.montant(paiement.getMontant()), Element.ALIGN_RIGHT);
                }
                document.add(detail);
            }
            piedDePage(document, "Édité le " + Formats.dateHeure(java.time.LocalDateTime.now()) + " par DentaGest");
        });
    }

    // ------------------------------------------------------------------
    //  Éléments communs
    // ------------------------------------------------------------------

    private static void enteteCabinet(Document document, Cabinet cabinet) throws DocumentException {
        document.add(new Paragraph(cabinet.nom(), CABINET));
        StringBuilder coordonnees = new StringBuilder(cabinet.adresse());
        if (!cabinet.telephone().isBlank()) {
            coordonnees.append(coordonnees.isEmpty() ? "" : "  ·  ").append("Tél. ").append(cabinet.telephone());
        }
        document.add(new Paragraph(coordonnees.toString(), DISCRET));
        LineSeparator filet = new LineSeparator(0.8f, 100, PRIMAIRE, Element.ALIGN_CENTER, -6);
        document.add(new Chunk(filet));
    }

    private static void titre(Document document, String texte) throws DocumentException {
        Paragraph titre = new Paragraph(texte, TITRE);
        titre.setSpacingBefore(22);
        titre.setSpacingAfter(12);
        document.add(titre);
    }

    private static Paragraph sousTitre(String texte) {
        Paragraph sousTitre = new Paragraph(texte, SOUS_TITRE);
        sousTitre.setSpacingBefore(16);
        sousTitre.setSpacingAfter(6);
        return sousTitre;
    }

    private static PdfPTable tableauInfos() {
        PdfPTable infos = new PdfPTable(new float[] {1.6f, 4f});
        infos.setWidthPercentage(80);
        infos.setHorizontalAlignment(Element.ALIGN_LEFT);
        return infos;
    }

    private static void ligneInfo(PdfPTable tableau, String libelle, String valeur) {
        PdfPCell gauche = new PdfPCell(new Phrase(libelle, DISCRET));
        gauche.setBorder(Rectangle.NO_BORDER);
        gauche.setPaddingBottom(4);
        tableau.addCell(gauche);
        PdfPCell droite = new PdfPCell(new Phrase(valeur == null ? "" : valeur, GRAS));
        droite.setBorder(Rectangle.NO_BORDER);
        droite.setPaddingBottom(4);
        tableau.addCell(droite);
    }

    private static void enTete(PdfPTable tableau, String... titres) {
        for (String titre : titres) {
            PdfPCell cellule = new PdfPCell(new Phrase(titre, GRAS));
            cellule.setBackgroundColor(FOND_ENTETE);
            cellule.setBorderColor(new Color(0xD3DCE1));
            cellule.setPadding(5);
            tableau.addCell(cellule);
        }
        tableau.setHeaderRows(1);
    }

    private static void cellule(PdfPTable tableau, String texte, int alignement) {
        PdfPCell cellule = new PdfPCell(new Phrase(texte == null ? "" : texte, NORMAL));
        cellule.setHorizontalAlignment(alignement);
        cellule.setBorderColor(new Color(0xD3DCE1));
        cellule.setPadding(5);
        tableau.addCell(cellule);
    }

    private static void ligneTotal(PdfPTable tableau, String libelle, BigDecimal montant, int colonnesLibelle) {
        PdfPCell gauche = new PdfPCell(new Phrase(libelle, GRAS));
        gauche.setColspan(colonnesLibelle);
        gauche.setHorizontalAlignment(Element.ALIGN_RIGHT);
        gauche.setBorderColor(new Color(0xD3DCE1));
        gauche.setPadding(5);
        tableau.addCell(gauche);
        PdfPCell droite = new PdfPCell(new Phrase(Formats.montant(montant), GRAS));
        droite.setHorizontalAlignment(Element.ALIGN_RIGHT);
        droite.setBorderColor(new Color(0xD3DCE1));
        droite.setPadding(5);
        tableau.addCell(droite);
    }

    private static void piedDePage(Document document, String texte) throws DocumentException {
        if (texte == null || texte.isBlank()) {
            return;
        }
        Paragraph pied = new Paragraph(texte, DISCRET);
        pied.setSpacingBefore(30);
        pied.setAlignment(Element.ALIGN_CENTER);
        document.add(pied);
    }

    private static String identite(Patient patient) {
        return patient.getNomComplet();
    }
}
