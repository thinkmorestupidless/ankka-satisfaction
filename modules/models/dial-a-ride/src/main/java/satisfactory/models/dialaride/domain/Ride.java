package satisfactory.models.dialaride.domain;

import java.time.Duration;

/**
 * A problem fact: people to carry from a pickup to a drop-off. It refers to no planning entity, so the
 * solution cloner may share it between clones.
 */
public final class Ride {

    private final String id;
    private final int people;
    private final StopDetails pickup;
    private final StopDetails dropOff;
    private final Duration rideLimit;
    private final boolean committed;
    private final boolean pinned;
    private final String pinnedVehicle;
    private final String previousVehicle;
    private final long directSeconds;

    /**
     * @param pinnedVehicle   the vehicle a pinned ride is pinned to, resolved by the decoder; {@code null} when the ride is
     *                        not pinned or names no vehicle that could be resolved
     * @param previousVehicle the vehicle the ride had in the plan this one continues; what disruption is measured against
     * @param directSeconds   the travel time from the pickup's location to the drop-off's
     */
    public Ride(String id, int people, StopDetails pickup, StopDetails dropOff, Duration rideLimit, boolean committed,
            boolean pinned, String pinnedVehicle, String previousVehicle, long directSeconds) {
        this.id = id;
        this.people = people;
        this.pickup = pickup;
        this.dropOff = dropOff;
        this.rideLimit = rideLimit;
        this.committed = committed;
        this.pinned = pinned;
        this.pinnedVehicle = pinnedVehicle;
        this.previousVehicle = previousVehicle;
        this.directSeconds = directSeconds;
    }

    public String getId() {
        return id;
    }

    public int getPeople() {
        return people;
    }

    public StopDetails getPickup() {
        return pickup;
    }

    public StopDetails getDropOff() {
        return dropOff;
    }

    public StopDetails details(Stop.Kind kind) {
        return kind == Stop.Kind.PICKUP ? pickup : dropOff;
    }

    /** The longest time from the end of the pickup to the start of the drop-off, or {@code null} for none. */
    public Duration getRideLimit() {
        return rideLimit;
    }

    public boolean isCommitted() {
        return committed;
    }

    public boolean isPinned() {
        return pinned;
    }

    public String getPinnedVehicle() {
        return pinnedVehicle;
    }

    public String getPreviousVehicle() {
        return previousVehicle;
    }

    public long getDirectSeconds() {
        return directSeconds;
    }

    @Override
    public String toString() {
        return id;
    }
}
