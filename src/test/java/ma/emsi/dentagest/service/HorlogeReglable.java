package ma.emsi.dentagest.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

/**
 * Horloge de test dont on avance l'heure à la main : elle permet de vérifier
 * le blocage d'une minute sans attendre réellement.
 */
final class HorlogeReglable extends Clock {

    private Instant maintenant = Instant.parse("2026-11-16T09:00:00Z");

    void avancer(Duration duree) {
        maintenant = maintenant.plus(duree);
    }

    @Override
    public Instant instant() {
        return maintenant;
    }

    @Override
    public ZoneId getZone() {
        return ZoneId.of("Africa/Casablanca");
    }

    @Override
    public Clock withZone(ZoneId zone) {
        return this;
    }
}
