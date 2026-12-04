package satisfactory.models.dialaride.domain;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import ai.timefold.solver.core.api.domain.common.PlanningId;
import ai.timefold.solver.core.api.domain.entity.PlanningEntity;
import ai.timefold.solver.core.api.domain.variable.PlanningListVariable;

/**
 * A vehicle and the list of stops the solver gives it. What it does is {@link #route()}, derived from that
 * list alone (research R1).
 */
@PlanningEntity
public class Vehicle {

    @PlanningId
    private String id;
    private int seats;
    private Location depot;
    private int depotIndex;
    private LocalDateTime shiftStart;
    private LocalDateTime shiftEnd;
    private TravelTimes travelTimes;

    @PlanningListVariable(allowsUnassignedValues = true)
    private List<Stop> stops;

    /**
     * The route last derived, and a copy of the list it was derived from. The route is a pure function of
     * the list's elements, so it is reused only while the list holds the same elements in the same order;
     * a clone whose list holds other stops derives its own.
     */
    private List<Stop> derivedFrom;
    private Route route;

    public Vehicle() {
    }

    public Vehicle(String id, int seats, Location depot, int depotIndex, LocalDateTime shiftStart, LocalDateTime shiftEnd,
            TravelTimes travelTimes) {
        this.id = id;
        this.seats = seats;
        this.depot = depot;
        this.depotIndex = depotIndex;
        this.shiftStart = shiftStart;
        this.shiftEnd = shiftEnd;
        this.travelTimes = travelTimes;
        this.stops = new ArrayList<>();
    }

    public String getId() {
        return id;
    }

    public int getSeats() {
        return seats;
    }

    public Location getDepot() {
        return depot;
    }

    public int getDepotIndex() {
        return depotIndex;
    }

    public LocalDateTime getShiftStart() {
        return shiftStart;
    }

    public LocalDateTime getShiftEnd() {
        return shiftEnd;
    }

    public TravelTimes getTravelTimes() {
        return travelTimes;
    }

    public List<Stop> getStops() {
        return stops;
    }

    public void setStops(List<Stop> stops) {
        this.stops = stops;
    }

    /** What this vehicle does: its list, derived into a route, and everything the route measures. */
    public Route route() {
        List<Stop> current = stops;
        Route memo = route;
        List<Stop> from = derivedFrom;
        if (memo != null && from != null && sameElements(from, current)) {
            return memo;
        }
        Route fresh = Route.of(this);
        derivedFrom = new ArrayList<>(current);
        route = fresh;
        return fresh;
    }

    private static boolean sameElements(List<Stop> a, List<Stop> b) {
        int n = a.size();
        if (n != b.size()) {
            return false;
        }
        for (int i = 0; i < n; i++) {
            if (a.get(i) != b.get(i)) {
                return false;
            }
        }
        return true;
    }

    @Override
    public String toString() {
        return id;
    }
}
