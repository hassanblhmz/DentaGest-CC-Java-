package ma.emsi.dentagest.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import ma.emsi.dentagest.model.ActeRealise;
import ma.emsi.dentagest.model.Consultation;
import ma.emsi.dentagest.model.Dentiste;
import ma.emsi.dentagest.model.Facture;

/**
 * Indicateurs du tableau de bord (module M7, EF-24 et EF-25), calculés avec
 * l'API Stream : regroupements ({@code groupingBy}), sommes, comptages et
 * moyennes.
 *
 * <p>Le chiffre d'affaires est le montant facturé : une facture compte le
 * jour de son émission. Les impayés sont le reste à payer de toutes les
 * factures non soldées, quelle que soit leur date.</p>
 *
 * @param debut                premier jour de la période
 * @param fin                  dernier jour de la période
 * @param dentiste             dentiste concerné, ou {@code null} pour tout le cabinet
 * @param chiffreAffaires      total facturé sur la période
 * @param nombreConsultations  nombre de consultations de la période
 * @param nombreFactures       nombre de factures émises sur la période
 * @param montantImpayes       reste à payer des factures non soldées
 * @param nombreImpayes        nombre de factures non soldées
 * @param panierMoyen          montant moyen d'une facture de la période
 * @param caParJour            chiffre d'affaires de chaque jour de la période (zéro les jours sans facture)
 * @param caParMois            chiffre d'affaires de chaque mois de la période
 * @param actesLesPlusRealises actes les plus réalisés, du plus fréquent au moins fréquent
 * @param activiteParDentiste  activité de chaque dentiste sur la période
 */
public record TableauDeBord(LocalDate debut, LocalDate fin, Dentiste dentiste, BigDecimal chiffreAffaires,
                            long nombreConsultations, long nombreFactures, BigDecimal montantImpayes,
                            long nombreImpayes, BigDecimal panierMoyen, SortedMap<LocalDate, BigDecimal> caParJour,
                            SortedMap<YearMonth, BigDecimal> caParMois, List<ActeFrequent> actesLesPlusRealises,
                            List<ActiviteDentiste> activiteParDentiste) {

    /** Nombre d'actes retenus dans le classement des plus réalisés. */
    public static final int TAILLE_CLASSEMENT = 8;

    /** Acte du classement des plus réalisés. */
    public record ActeFrequent(String code, String libelle, long nombre, BigDecimal montant) {
    }

    /** Activité d'un dentiste sur la période (EF-25). */
    public record ActiviteDentiste(Dentiste dentiste, long consultations, long actes, BigDecimal chiffreAffaires) {
    }

    /**
     * Calcule les indicateurs à partir des données déjà filtrées sur la
     * période (et sur le dentiste le cas échéant).
     *
     * @param consultations consultations de la période
     * @param factures      factures émises pendant la période
     * @param nonSoldees    factures non soldées, toutes dates confondues
     */
    public static TableauDeBord calculer(LocalDate debut, LocalDate fin, Dentiste dentiste,
                                         List<Consultation> consultations, List<Facture> factures,
                                         List<Facture> nonSoldees) {
        BigDecimal chiffreAffaires = somme(factures.stream().map(Facture::getMontantTotal));
        BigDecimal impayes = somme(nonSoldees.stream().map(Facture::getResteAPayer));
        BigDecimal panierMoyen = factures.isEmpty() ? BigDecimal.ZERO
                : chiffreAffaires.divide(BigDecimal.valueOf(factures.size()), 2, RoundingMode.HALF_UP);

        // chiffre d'affaires par jour : regroupement des factures par date, puis jours vides à zéro
        SortedMap<LocalDate, BigDecimal> caParJour = new TreeMap<>(factures.stream().collect(Collectors.groupingBy(
                Facture::getDate, Collectors.reducing(BigDecimal.ZERO, Facture::getMontantTotal, BigDecimal::add))));
        debut.datesUntil(fin.plusDays(1)).forEach(jour -> caParJour.putIfAbsent(jour, BigDecimal.ZERO));

        // chiffre d'affaires par mois, à partir du regroupement par jour
        SortedMap<YearMonth, BigDecimal> caParMois = new TreeMap<>(caParJour.entrySet().stream().collect(
                Collectors.groupingBy(entree -> YearMonth.from(entree.getKey()),
                        Collectors.reducing(BigDecimal.ZERO, Map.Entry::getValue, BigDecimal::add))));

        return new TableauDeBord(debut, fin, dentiste, chiffreAffaires, consultations.size(), factures.size(),
                impayes, nonSoldees.size(), panierMoyen, Collections.unmodifiableSortedMap(caParJour),
                Collections.unmodifiableSortedMap(caParMois), actesLesPlusRealises(consultations),
                activiteParDentiste(consultations, factures));
    }

    /** Actes les plus réalisés (EF-25) : comptage par code, tri décroissant, limité au classement. */
    static List<ActeFrequent> actesLesPlusRealises(List<Consultation> consultations) {
        Map<String, List<ActeRealise>> parCode = consultations.stream()
                .flatMap(consultation -> consultation.getActes().stream())
                .collect(Collectors.groupingBy(acte -> acte.getActe().getCode()));
        return parCode.values().stream()
                .map(actes -> new ActeFrequent(actes.get(0).getActe().getCode(), actes.get(0).getActe().getLibelle(),
                        actes.size(), somme(actes.stream().map(ActeRealise::getPrixApplique))))
                .sorted(Comparator.comparingLong(ActeFrequent::nombre).reversed()
                        .thenComparing(ActeFrequent::libelle))
                .limit(TAILLE_CLASSEMENT)
                .toList();
    }

    /** Activité de chaque dentiste (EF-25) : consultations, actes et chiffre d'affaires facturé. */
    static List<ActiviteDentiste> activiteParDentiste(List<Consultation> consultations, List<Facture> factures) {
        Map<Integer, Dentiste> dentistes = Stream.concat(
                        consultations.stream().map(Consultation::getDentiste),
                        factures.stream().map(facture -> facture.getConsultation().getDentiste()))
                .filter(Objects::nonNull)
                .collect(Collectors.toMap(Dentiste::getId, Function.identity(), (premier, second) -> premier));

        Map<Integer, Long> consultationsParDentiste = consultations.stream()
                .collect(Collectors.groupingBy(consultation -> consultation.getDentiste().getId(), Collectors.counting()));
        Map<Integer, Integer> actesParDentiste = consultations.stream()
                .collect(Collectors.groupingBy(consultation -> consultation.getDentiste().getId(),
                        Collectors.summingInt(consultation -> consultation.getActes().size())));
        Map<Integer, BigDecimal> caParDentiste = factures.stream()
                .collect(Collectors.groupingBy(facture -> facture.getConsultation().getDentiste().getId(),
                        Collectors.reducing(BigDecimal.ZERO, Facture::getMontantTotal, BigDecimal::add)));

        return dentistes.values().stream()
                .map(dentiste -> new ActiviteDentiste(dentiste,
                        consultationsParDentiste.getOrDefault(dentiste.getId(), 0L),
                        actesParDentiste.getOrDefault(dentiste.getId(), 0),
                        caParDentiste.getOrDefault(dentiste.getId(), BigDecimal.ZERO)))
                .sorted(Comparator.comparing(ActiviteDentiste::chiffreAffaires).reversed()
                        .thenComparing(activite -> activite.dentiste().getNom()))
                .toList();
    }

    private static BigDecimal somme(Stream<BigDecimal> montants) {
        return montants.filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Chiffre d'affaires d'un jour de la période (zéro hors période). */
    public BigDecimal caDu(LocalDate jour) {
        return caParJour.getOrDefault(jour, BigDecimal.ZERO);
    }
}
