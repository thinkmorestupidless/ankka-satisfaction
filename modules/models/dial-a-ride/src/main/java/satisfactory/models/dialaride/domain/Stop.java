package satisfactory.models.dialaride.domain;

import ai.timefold.solver.core.api.domain.common.PlanningId;
import ai.timefold.solver.core.api.domain.entity.PlanningEntity;
import ai.timefold.solver.core.api.domain.variable.InverseRelationShadowVariable;

/**
 * One of a ride's two stops: the value the solver places in a vehicle's list. Where the vehicle actually
 * stops is its {@link Route}, derived from the list; a stop in a list is not necessarily made there.
 */
@PlanningEntity
public class Stop {

    public enum Kind {
        PICKUP, DROP_OFF
    }

    @PlanningId
    private String id;
    private Ride ride;
    private Kind kind;

    @InverseRelationShadowVariable(sourceVariableName = "stops")
    private Vehicle vehicle;

    public Stop() {
    }

    public Stop(Ride ride, Kind kind) {
        this.id = ride.getId() + (kind == Kind.PICKUP ? "/pickup" : "/drop-off");
        this.ride = ride;
        this.kind = kind;
    }

    public String getId() {
        return id;
    }

    public Ride getRide() {
        return ride;
    }

    public Kind getKind() {
        return kind;
    }

    public boolean isPickup() {
        return kind == Kind.PICKUP;
    }

    public StopDetails details() {
        return ride.details(kind);
    }

    /** The vehicle whose list holds this stop; for a pickup, the vehicle that makes the ride. */
    public Vehicle getVehicle() {
        return vehicle;
    }

    public void setVehicle(Vehicle vehicle) {
        this.vehicle = vehicle;
    }

    @Override
    public String toString() {
        return id;
    }
}
