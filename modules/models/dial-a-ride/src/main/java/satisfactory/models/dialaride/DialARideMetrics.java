package satisfactory.models.dialaride;

import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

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
                    "Seconds driven across every route, each return to the depot included.", "integer", 4, "41820"));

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
        for (Vehicle v : plan.getVehicles()) {
            Route r = v.route();
            used += r.used() ? 1 : 0;
            driving += r.drivingSeconds();
        }
        node.put("assignedRides", vehicleOf.size());
        node.put("unassignedRides", plan.getRides().size() - vehicleOf.size());
        node.put("vehiclesUsed", used);
        node.put("totalDrivingTimeSeconds", driving);
        return node;
    }
}
