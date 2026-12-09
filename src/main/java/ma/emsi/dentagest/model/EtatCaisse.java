package ma.emsi.dentagest.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * État de caisse d'une journée (EF-20) : les paiements encaissés ce jour-là
 * et le total par mode de paiement.
 *
 * @param jour      journée concernée
 * @param paiements paiements du jour, dans l'ordre chronologique
 * @param parMode   total encaissé pour chaque mode (tous les modes sont présents, éventuellement à zéro)
 * @param total     total encaissé dans la journée
 */
public record EtatCaisse(LocalDate jour, List<Paiement> paiements, Map<ModePaiement, BigDecimal> parMode,
                         BigDecimal total) {

    /** Calcule l'état de caisse à partir des paiements de la journée. */
    public static EtatCaisse calculer(LocalDate jour, List<Paiement> paiements) {
        Objects.requireNonNull(jour, "jour");
        List<Paiement> tries = paiements.stream()
                .sorted(Comparator.comparing(Paiement::getDate))
                .toList();

        // regroupement par mode et somme des montants (Collectors.groupingBy + reducing)
        Map<ModePaiement, BigDecimal> parMode = new EnumMap<>(ModePaiement.class);
        for (ModePaiement mode : ModePaiement.values()) {
            parMode.put(mode, BigDecimal.ZERO);
        }
        parMode.putAll(tries.stream().collect(Collectors.groupingBy(Paiement::getMode,
                () -> new EnumMap<>(ModePaiement.class),
                Collectors.reducing(BigDecimal.ZERO, Paiement::getMontant, BigDecimal::add))));

        BigDecimal total = parMode.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        return new EtatCaisse(jour, tries, Collections.unmodifiableMap(parMode), total);
    }

    /** Nombre de paiements encaissés dans la journée. */
    public int nombre() {
        return paiements.size();
    }
}
