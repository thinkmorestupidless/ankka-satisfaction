package satisfactory.models.dialaride;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import satisfactory.models.dialaride.domain.Ride;
import satisfactory.models.dialaride.domain.RidePlan;
import satisfactory.models.dialaride.domain.StopDetails;
import satisfactory.models.dialaride.domain.TravelTimes;
import satisfactory.models.dialaride.domain.Vehicle;
import satisfactory.spi.Issue;
import satisfactory.spi.IssueType;
import satisfactory.spi.IssueType.Severity;
import satisfactory.spi.ValidationResult;

/** What the schema cannot catch: each a typed issue of the catalog, errors and warnings. */
final class DialARideValidation {

    static final List<IssueType> CATALOG = List.of(
            new IssueType("EmptyPlan", Severity.ERROR, "The plan has no rides to plan."),
            new IssueType("NoVehicles", Severity.ERROR, "The plan has rides but no vehicles."),
            new IssueType("DuplicateVehicleId", Severity.ERROR, "Two vehicles share an id."),
            new IssueType("DuplicateRideId", Severity.ERROR, "Two rides share an id."),
            new IssueType("TimeWindowInverted", Severity.ERROR, "A stop's time window closes before it opens."),
            new IssueType("ShiftInverted", Severity.ERROR, "A vehicle's shift ends before it starts."),
            new IssueType("RideWithoutDemand", Severity.ERROR, "A ride carries no people."),
            new IssueType("RideUnknownInRoute", Severity.ERROR, "A vehicle's route names a ride the plan does not contain."),
            new IssueType("DropoffBeforePickup", Severity.ERROR, "A vehicle's route has a ride's drop-off before its pickup."),
            new IssueType("RideSplitAcrossRoutes", Severity.ERROR,
                    "A vehicle's route has only one of a ride's two stops, or one stop twice."),
            new IssueType("PinnedRideWithoutVehicle", Severity.ERROR,
                    "A pinned ride names a vehicle the plan does not have, or names none and is on no route."),
            new IssueType("TravelTimeNegative", Severity.ERROR, "A travel time is below zero."),
            new IssueType("TravelTimeUnknownLocation", Severity.ERROR,
                    "A travel time names a location that no depot, pickup or drop-off has."),
            new IssueType("TravelTimeDuplicate", Severity.ERROR, "A travel time is given twice for one pair and direction."),
            new IssueType("DemandOverAnyCapacity", Severity.WARNING,
                    "A ride carries more people than any vehicle has seats, so it is left unassigned."),
            new IssueType("RideLimitUnderDirect", Severity.WARNING,
                    "A ride's limit is shorter than its direct travel time, so it is left unassigned."));

    private DialARideValidation() {
    }

    static ValidationResult validate(RidePlan plan) {
        List<Issue> issues = new ArrayList<>();
        if (plan.getRides().isEmpty()) {
            issues.add(new Issue("EmptyPlan", Severity.ERROR, Map.of()));
        } else if (plan.getVehicles().isEmpty()) {
            issues.add(new Issue("NoVehicles", Severity.ERROR, Map.of()));
        }
        Set<String> vehicleIds = new HashSet<>();
        int mostSeats = 0;
        for (Vehicle v : plan.getVehicles()) {
            if (!vehicleIds.add(v.getId())) {
                issues.add(new Issue("DuplicateVehicleId", Severity.ERROR, Map.of("vehicle", v.getId())));
            }
            if (v.getShiftEnd().isBefore(v.getShiftStart())) {
                issues.add(new Issue("ShiftInverted", Severity.ERROR, Map.of("vehicle", v.getId())));
            }
            mostSeats = Math.max(mostSeats, v.getSeats());
        }
        Set<String> rideIds = new HashSet<>();
        for (Ride r : plan.getRides()) {
            if (!rideIds.add(r.getId())) {
                issues.add(new Issue("DuplicateRideId", Severity.ERROR, ride(r)));
            }
            if (inverted(r.getPickup())) {
                issues.add(new Issue("TimeWindowInverted", Severity.ERROR, Map.of("ride", r.getId(), "stop", "PICKUP")));
            }
            if (inverted(r.getDropOff())) {
                issues.add(new Issue("TimeWindowInverted", Severity.ERROR, Map.of("ride", r.getId(), "stop", "DROP_OFF")));
            }
            if (r.getPeople() == 0) {
                issues.add(new Issue("RideWithoutDemand", Severity.ERROR, ride(r)));
            }
            if (r.isPinned() && (r.getPinnedVehicle() == null || !vehicleIds.contains(r.getPinnedVehicle()))) {
                issues.add(new Issue("PinnedRideWithoutVehicle", Severity.ERROR, ride(r)));
            }
            if (!plan.getVehicles().isEmpty() && r.getPeople() > mostSeats) {
                issues.add(new Issue("DemandOverAnyCapacity", Severity.WARNING, ride(r)));
            }
            if (r.getRideLimit() != null && r.getRideLimit().getSeconds() < r.getDirectSeconds()) {
                issues.add(new Issue("RideLimitUnderDirect", Severity.WARNING, ride(r)));
            }
        }
        DialARideCodecs.Problems problems = DialARideCodecs.PROBLEMS.get(plan);
        if (problems != null) {
            for (String[] unknown : problems.unknownRides) {
                issues.add(new Issue("RideUnknownInRoute", Severity.ERROR, Map.of("vehicle", unknown[0], "ride", unknown[1])));
            }
            for (String r : problems.dropOffsBeforePickups) {
                issues.add(new Issue("DropoffBeforePickup", Severity.ERROR, Map.of("ride", r)));
            }
            for (String r : problems.splitRides) {
                issues.add(new Issue("RideSplitAcrossRoutes", Severity.ERROR, Map.of("ride", r)));
            }
            for (TravelTimes.Given g : problems.negativeTravelTimes) {
                issues.add(new Issue("TravelTimeNegative", Severity.ERROR, pair(g)));
            }
            for (TravelTimes.Given g : problems.unknownTravelTimeLocations) {
                issues.add(new Issue("TravelTimeUnknownLocation", Severity.ERROR, pair(g)));
            }
            for (TravelTimes.Given g : problems.duplicateTravelTimes) {
                issues.add(new Issue("TravelTimeDuplicate", Severity.ERROR, pair(g)));
            }
        }
        return ValidationResult.of(issues);
    }

    private static boolean inverted(StopDetails d) {
        return d.maxEndTime().isBefore(d.minStartTime());
    }

    private static Map<String, String> pair(TravelTimes.Given g) {
        return Map.of("from", g.from().toString(), "to", g.to().toString());
    }

    private static Map<String, String> ride(Ride r) {
        return Map.of("ride", r.getId());
    }
}
