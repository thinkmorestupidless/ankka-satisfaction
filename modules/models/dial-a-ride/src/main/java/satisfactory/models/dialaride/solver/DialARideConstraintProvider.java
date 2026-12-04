package satisfactory.models.dialaride.solver;

import ai.timefold.solver.core.api.score.HardMediumSoftScore;
import ai.timefold.solver.core.api.score.stream.Constraint;
import ai.timefold.solver.core.api.score.stream.ConstraintFactory;
import ai.timefold.solver.core.api.score.stream.ConstraintProvider;
import satisfactory.models.dialaride.domain.Stop;
import satisfactory.models.dialaride.domain.Vehicle;

/**
 * Every vehicle constraint reads one figure of the vehicle's derived route; every ride constraint reads a
 * ride's pickup, whose vehicle is the vehicle that makes the ride. Pickup before drop-off on one vehicle
 * is not a constraint: the derived route makes it so (research R1).
 */
public class DialARideConstraintProvider implements ConstraintProvider {

    public static final String VEHICLE_SEATS = "vehicleSeats";
    public static final String STOP_ENDS_AFTER_TIME_WINDOW = "stopEndsAfterTimeWindow";
    public static final String RIDE_LONGER_THAN_LIMIT = "rideLongerThanLimit";
    public static final String ROUTE_ENDS_AFTER_SHIFT = "routeEndsAfterShift";
    public static final String COMMITTED_RIDE_UNASSIGNED = "committedRideUnassigned";
    public static final String PINNED_RIDE_MOVED = "pinnedRideMoved";
    public static final String UNASSIGNED_RIDE = "unassignedRide";
    public static final String MINIMIZE_VEHICLES_USED = "minimizeVehiclesUsed";
    public static final String MINIMIZE_TRAVEL_TIME = "minimizeTravelTime";
    public static final String MINIMIZE_RIDE_TIME_OVER_DIRECT = "minimizeRideTimeOverDirect";
    public static final String MINIMIZE_DEVIATION_FROM_PREFERRED_TIME = "minimizeDeviationFromPreferredTime";

    @Override
    public Constraint[] defineConstraints(ConstraintFactory factory) {
        return new Constraint[] {
                vehicleSeats(factory),
                stopEndsAfterTimeWindow(factory),
                rideLongerThanLimit(factory),
                routeEndsAfterShift(factory),
                committedRideUnassigned(factory),
                pinnedRideMoved(factory),
                unassignedRide(factory),
                minimizeVehiclesUsed(factory),
                minimizeTravelTime(factory),
                minimizeRideTimeOverDirect(factory),
                minimizeDeviationFromPreferredTime(factory)
        };
    }

    Constraint vehicleSeats(ConstraintFactory factory) {
        return factory.forEach(Vehicle.class)
                .filter(v -> v.route().peopleOverSeats() > 0)
                .penalize(HardMediumSoftScore.ONE_HARD, v -> v.route().peopleOverSeats())
                .asConstraint(VEHICLE_SEATS);
    }

    Constraint stopEndsAfterTimeWindow(ConstraintFactory factory) {
        return factory.forEach(Vehicle.class)
                .filter(v -> v.route().lateMinutes() > 0)
                .penalize(HardMediumSoftScore.ONE_HARD, v -> v.route().lateMinutes())
                .asConstraint(STOP_ENDS_AFTER_TIME_WINDOW);
    }

    Constraint rideLongerThanLimit(ConstraintFactory factory) {
        return factory.forEach(Vehicle.class)
                .filter(v -> v.route().overLimitMinutes() > 0)
                .penalize(HardMediumSoftScore.ONE_HARD, v -> v.route().overLimitMinutes())
                .asConstraint(RIDE_LONGER_THAN_LIMIT);
    }

    Constraint routeEndsAfterShift(ConstraintFactory factory) {
        return factory.forEach(Vehicle.class)
                .filter(v -> v.route().shiftOverrunMinutes() > 0)
                .penalize(HardMediumSoftScore.ONE_HARD, v -> v.route().shiftOverrunMinutes())
                .asConstraint(ROUTE_ENDS_AFTER_SHIFT);
    }

    Constraint committedRideUnassigned(ConstraintFactory factory) {
        return factory.forEachIncludingUnassigned(Stop.class)
                .filter(s -> s.isPickup() && s.getVehicle() == null && s.getRide().isCommitted())
                .penalize(HardMediumSoftScore.ONE_HARD)
                .asConstraint(COMMITTED_RIDE_UNASSIGNED);
    }

    /** An unassigned pinned ride is not this constraint's: it may be left out unless it is also committed. */
    Constraint pinnedRideMoved(ConstraintFactory factory) {
        return factory.forEach(Stop.class)
                .filter(s -> s.isPickup() && s.getRide().isPinned() && s.getVehicle() != null
                        && !s.getVehicle().getId().equals(s.getRide().getPinnedVehicle()))
                .penalize(HardMediumSoftScore.ONE_HARD)
                .asConstraint(PINNED_RIDE_MOVED);
    }

    Constraint unassignedRide(ConstraintFactory factory) {
        return factory.forEachIncludingUnassigned(Stop.class)
                .filter(s -> s.isPickup() && s.getVehicle() == null && !s.getRide().isCommitted())
                .penalize(HardMediumSoftScore.ONE_MEDIUM, s -> s.getRide().getPeople())
                .asConstraint(UNASSIGNED_RIDE);
    }

    Constraint minimizeVehiclesUsed(ConstraintFactory factory) {
        return factory.forEach(Vehicle.class)
                .filter(v -> v.route().used())
                .penalize(HardMediumSoftScore.ONE_SOFT)
                .asConstraint(MINIMIZE_VEHICLES_USED);
    }

    Constraint minimizeTravelTime(ConstraintFactory factory) {
        return factory.forEach(Vehicle.class)
                .filter(v -> v.route().drivingSeconds() > 0)
                .penalize(HardMediumSoftScore.ONE_SOFT, v -> v.route().drivingSeconds())
                .asConstraint(MINIMIZE_TRAVEL_TIME);
    }

    Constraint minimizeRideTimeOverDirect(ConstraintFactory factory) {
        return factory.forEach(Vehicle.class)
                .filter(v -> v.route().excessPersonSeconds() > 0)
                .penalize(HardMediumSoftScore.ONE_SOFT, v -> v.route().excessPersonSeconds())
                .asConstraint(MINIMIZE_RIDE_TIME_OVER_DIRECT);
    }

    Constraint minimizeDeviationFromPreferredTime(ConstraintFactory factory) {
        return factory.forEach(Vehicle.class)
                .filter(v -> v.route().deviationPersonSeconds() > 0)
                .penalize(HardMediumSoftScore.ONE_SOFT, v -> v.route().deviationPersonSeconds())
                .asConstraint(MINIMIZE_DEVIATION_FROM_PREFERRED_TIME);
    }
}
