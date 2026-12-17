package satisfactory.models.dialaride.domain;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

/**
 * What a stop is, apart from where it is planned: its location, its time window, the time the vehicle
 * stays and, optionally, the time the passenger would like. Immutable; times are also held as seconds so
 * a route is walked without allocating.
 */
public final class StopDetails {

    /** No preferred time. */
    public static final long NONE = Long.MIN_VALUE;

    private final Location location;
    private final int locationIndex;
    private final LocalDateTime minStartTime;
    private final LocalDateTime maxEndTime;
    private final Duration serviceDuration;
    private final LocalDateTime preferredTime;
    private final long minStart;
    private final long maxEnd;
    private final long service;
    private final long preferred;

    public StopDetails(Location location, int locationIndex, LocalDateTime minStartTime, LocalDateTime maxEndTime,
            Duration serviceDuration, LocalDateTime preferredTime) {
        this.location = location;
        this.locationIndex = locationIndex;
        this.minStartTime = minStartTime;
        this.maxEndTime = maxEndTime;
        this.serviceDuration = serviceDuration;
        this.preferredTime = preferredTime;
        this.minStart = seconds(minStartTime);
        this.maxEnd = seconds(maxEndTime);
        this.service = serviceDuration.getSeconds();
        this.preferred = preferredTime == null ? NONE : seconds(preferredTime);
    }

    public static long seconds(LocalDateTime time) {
        return time.toEpochSecond(ZoneOffset.UTC);
    }

    public static LocalDateTime time(long seconds) {
        return LocalDateTime.ofEpochSecond(seconds, 0, ZoneOffset.UTC);
    }

    public Location location() {
        return location;
    }

    public int locationIndex() {
        return locationIndex;
    }

    public LocalDateTime minStartTime() {
        return minStartTime;
    }

    public LocalDateTime maxEndTime() {
        return maxEndTime;
    }

    public Duration serviceDuration() {
        return serviceDuration;
    }

    public LocalDateTime preferredTime() {
        return preferredTime;
    }

    public long minStart() {
        return minStart;
    }

    public long maxEnd() {
        return maxEnd;
    }

    public long service() {
        return service;
    }

    /** The preferred time in seconds, or {@link #NONE}. */
    public long preferred() {
        return preferred;
    }
}
