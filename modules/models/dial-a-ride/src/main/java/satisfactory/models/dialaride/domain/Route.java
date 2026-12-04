package satisfactory.models.dialaride.domain;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * One vehicle's route as derived from its list of stops (research R1), and everything it measures. An
 * immutable value of ids and figures: it holds no {@link Stop}, so it never refers into another clone.
 *
 * <p>The derivation walks the list in order: a pickup is kept where it stands; a drop-off is kept where it
 * stands when its ride's pickup is earlier in this list, and is ignored otherwise; a pickup whose drop-off
 * was not kept gets its drop-off immediately after it. A ride is therefore made by the vehicle whose list
 * holds its pickup, pickup first, whatever the list.
 *
 * <p>The walk then starts from the depot at the start of the shift. At each stop the vehicle arrives after
 * the travel time, starts no earlier than the window opens (it waits), and leaves after the time at the
 * stop. Minutes over a limit are rounded up per stop, per ride or per route.
 */
public final class Route {

    /** A stop the vehicle makes: whose, which of the two, and when it arrives and starts, in epoch seconds (UTC). */
    public record Visit(String ride, Stop.Kind kind, long arrival, long start) {
    }

    private static final Route EMPTY = new Route(List.of(), 0, 0, 0, 0, 0, 0, 0, 0);

    private final List<Visit> visits;
    private final long drivingSeconds;
    private final long emptyDrivingSeconds;
    private final long peopleOverSeats;
    private final long lateMinutes;
    private final long overLimitMinutes;
    private final long shiftOverrunMinutes;
    private final long excessPersonSeconds;
    private final long deviationPersonSeconds;

    private Route(List<Visit> visits, long drivingSeconds, long emptyDrivingSeconds, long peopleOverSeats, long lateMinutes,
            long overLimitMinutes, long shiftOverrunMinutes, long excessPersonSeconds, long deviationPersonSeconds) {
        this.visits = visits;
        this.drivingSeconds = drivingSeconds;
        this.emptyDrivingSeconds = emptyDrivingSeconds;
        this.peopleOverSeats = peopleOverSeats;
        this.lateMinutes = lateMinutes;
        this.overLimitMinutes = overLimitMinutes;
        this.shiftOverrunMinutes = shiftOverrunMinutes;
        this.excessPersonSeconds = excessPersonSeconds;
        this.deviationPersonSeconds = deviationPersonSeconds;
    }

    public static Route of(Vehicle vehicle) {
        return of(vehicle.getStops(), vehicle.getDepotIndex(), StopDetails.seconds(vehicle.getShiftStart()),
                StopDetails.seconds(vehicle.getShiftEnd()), vehicle.getSeats(), vehicle.getTravelTimes());
    }

    public static Route of(List<Stop> list, int depot, long shiftStart, long shiftEnd, int seats, TravelTimes travelTimes) {
        if (list.isEmpty()) {
            return EMPTY;
        }
        // Rules 2 to 5: which drop-offs stand where they are.
        Map<Ride, Integer> pickupAt = new IdentityHashMap<>();
        for (int i = 0; i < list.size(); i++) {
            Stop s = list.get(i);
            if (s.isPickup()) {
                pickupAt.putIfAbsent(s.getRide(), i);
            }
        }
        if (pickupAt.isEmpty()) {
            return EMPTY;
        }
        Set<Ride> dropOffKept = Collections.newSetFromMap(new IdentityHashMap<>());
        for (int i = 0; i < list.size(); i++) {
            Stop s = list.get(i);
            if (!s.isPickup()) {
                Integer p = pickupAt.get(s.getRide());
                if (p != null && p < i) {
                    dropOffKept.add(s.getRide());
                }
            }
        }

        List<Visit> visits = new ArrayList<>(2 * pickupAt.size());
        Map<Ride, Long> pickupEnd = new IdentityHashMap<>();
        long t = shiftStart;
        int at = depot;
        int load = 0;
        long driving = 0;
        long empty = 0;
        long over = 0;
        long late = 0;
        long overLimit = 0;
        long excess = 0;
        long deviation = 0;
        for (Stop s : list) {
            Ride ride = s.getRide();
            boolean made = s.isPickup() || dropOffKept.contains(ride);
            if (!made) {
                continue;
            }
            int steps = s.isPickup() && !dropOffKept.contains(ride) ? 2 : 1;
            for (int k = 0; k < steps; k++) {
                Stop.Kind kind = k == 0 ? s.getKind() : Stop.Kind.DROP_OFF;
                StopDetails d = ride.details(kind);
                long leg = travelTimes.seconds(at, d.locationIndex());
                driving += leg;
                if (load == 0) {
                    empty += leg;
                }
                long arrival = t + leg;
                long start = Math.max(arrival, d.minStart());
                long end = start + d.service();
                if (end > d.maxEnd()) {
                    late += minutesUp(end - d.maxEnd());
                }
                if (d.preferred() != StopDetails.NONE) {
                    deviation += Math.abs(start - d.preferred()) * ride.getPeople();
                }
                if (kind == Stop.Kind.PICKUP) {
                    load += ride.getPeople();
                    pickupEnd.put(ride, end);
                } else {
                    load -= ride.getPeople();
                    long rideTime = start - pickupEnd.get(ride);
                    if (ride.getRideLimit() != null) {
                        long limit = ride.getRideLimit().getSeconds();
                        if (rideTime > limit) {
                            overLimit += minutesUp(rideTime - limit);
                        }
                    }
                    excess += Math.max(0, rideTime - ride.getDirectSeconds()) * ride.getPeople();
                }
                if (load > seats) {
                    over += load - seats;
                }
                visits.add(new Visit(ride.getId(), kind, arrival, start));
                t = end;
                at = d.locationIndex();
            }
        }
        long back = travelTimes.seconds(at, depot);
        driving += back;
        empty += back;
        long returned = t + back;
        long overrun = returned > shiftEnd ? minutesUp(returned - shiftEnd) : 0;
        return new Route(List.copyOf(visits), driving, empty, over, late, overLimit, overrun, excess, deviation);
    }

    private static long minutesUp(long seconds) {
        return (seconds + 59) / 60;
    }

    /** The stops made, in order. */
    public List<Visit> visits() {
        return visits;
    }

    /** At least one ride: the vehicle leaves its depot. */
    public boolean used() {
        return !visits.isEmpty();
    }

    public int rides() {
        return visits.size() / 2;
    }

    /** Every leg, the return to the depot included. */
    public long drivingSeconds() {
        return drivingSeconds;
    }

    /** The legs driven with nobody aboard, the first and the return included. */
    public long emptyDrivingSeconds() {
        return emptyDrivingSeconds;
    }

    /** Over every leg, the people aboard beyond the seats. */
    public long peopleOverSeats() {
        return peopleOverSeats;
    }

    /** Over every stop, the minutes it ends after its window closes. */
    public long lateMinutes() {
        return lateMinutes;
    }

    /** Over every ride, the minutes it lasts beyond its ride limit. */
    public long overLimitMinutes() {
        return overLimitMinutes;
    }

    /** The minutes the vehicle returns to its depot after its shift ends. */
    public long shiftOverrunMinutes() {
        return shiftOverrunMinutes;
    }

    /** Over every ride, its time beyond the direct travel time, times its people. */
    public long excessPersonSeconds() {
        return excessPersonSeconds;
    }

    /** Over every stop with a preferred time, how far from it the stop starts, times its people. */
    public long deviationPersonSeconds() {
        return deviationPersonSeconds;
    }
}
