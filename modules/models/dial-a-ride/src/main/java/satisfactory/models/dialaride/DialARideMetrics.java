package satisfactory.models.dialaride;

import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import satisfactory.models.dialaride.domain.Ride;
import satisfactory.models.dialaride.domain.RidePlan;
import satisfactory.models.dialaride.domain.Route;
import satisfactory.models.dialaride.domain.Vehicle;
import satisfactory.spi.Json;
import satisfactory.spi.MetricInfo;

final class DialARideMetrics {

    static final List<MetricInfo> INPUT = List.of();

    static final List<MetricInfo> KPIS = List.of(
            new MetricInfo("assignedRides", "Assigned rides", "Rides on a route.", "integer", 1, "30"),
            new MetricInfo("unassignedRides", "Unassigned rides", "Rides on no route.", "integer", 2, "0"),
            new MetricInfo("vehiclesUsed", "Vehicles used", "Vehicles with at least one ride.", "integer", 3, "3"),
            new MetricInfo("totalDrivingTimeSeconds", "Total driving time",
                    "Seconds driven across every route, each return to the depot included.", "integer", 4, "41820"),
            new MetricInfo("totalExcessRideTimeSeconds", "Ride time over direct",
                    "Over every assigned ride, its time beyond its direct travel time, times its people: person-seconds.",
                    "integer", 6, "5400"),
            new MetricInfo("totalDeviationSeconds", "Deviation from preferred times",
                    "Over every stop with a preferred time, how far from it the stop starts, times its people: person-seconds.",
                    "integer", 7, "3600"),
            new MetricInfo("disruptionPercentage", "Disruption",
                    "Of the rides that had a vehicle in the plan this one continues, the percentage now on another or on none.",
                    "number", 8, "4.5"));

    private DialARideMetrics() {
    }

    static JsonNode input(RidePlan plan) {
        return Json.object();
    }

    static JsonNode kpis(RidePlan plan) {
        ObjectNode node = Json.object();
        Map<String, String> vehicleOf = DialARideCodecs.vehicleOfRide(plan);
        long used = 0;
        long driving = 0;
        long excess = 0;
        long deviation = 0;
        for (Vehicle v : plan.getVehicles()) {
            Route r = v.route();
            used += r.used() ? 1 : 0;
            driving += r.drivingSeconds();
            excess += r.excessPersonSeconds();
            deviation += r.deviationPersonSeconds();
        }
        node.put("assignedRides", vehicleOf.size());
        node.put("unassignedRides", plan.getRides().size() - vehicleOf.size());
        node.put("vehiclesUsed", used);
        node.put("totalDrivingTimeSeconds", driving);
        node.put("totalExcessRideTimeSeconds", excess);
        node.put("totalDeviationSeconds", deviation);
        long before = 0;
        long moved = 0;
        for (Ride r : plan.getRides()) {
            if (r.getPreviousVehicle() != null) {
                before++;
                if (!r.getPreviousVehicle().equals(vehicleOf.get(r.getId()))) {
                    moved++;
                }
            }
        }
        node.put("disruptionPercentage", before == 0 ? 0.0 : Math.round(10000.0 * moved / before) / 100.0);
        return node;
    }
}
