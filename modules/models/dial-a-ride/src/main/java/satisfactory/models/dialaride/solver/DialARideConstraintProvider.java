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
    public static final String UNASSIGNED_RIDE = "unassignedRide";
    public static final String MINIMIZE_TRAVEL_TIME = "minimizeTravelTime";

    @Override
    public Constraint[] defineConstraints(ConstraintFactory factory) {
        return new Constraint[] {
                vehicleSeats(factory),
                stopEndsAfterTimeWindow(factory),
                unassignedRide(factory),
                minimizeTravelTime(factory)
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

    Constraint unassignedRide(ConstraintFactory factory) {
        return factory.forEachIncludingUnassigned(Stop.class)
                .filter(s -> s.isPickup() && s.getVehicle() == null)
                .penalize(HardMediumSoftScore.ONE_MEDIUM, s -> s.getRide().getPeople())
                .asConstraint(UNASSIGNED_RIDE);
    }

    Constraint minimizeTravelTime(ConstraintFactory factory) {
        return factory.forEach(Vehicle.class)
                .filter(v -> v.route().drivingSeconds() > 0)
                .penalize(HardMediumSoftScore.ONE_SOFT, v -> v.route().drivingSeconds())
                .asConstraint(MINIMIZE_TRAVEL_TIME);
    }
}
