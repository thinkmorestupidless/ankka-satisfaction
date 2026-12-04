package satisfactory.models.dialaride;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.JsonNode;

import satisfactory.models.dialaride.domain.Location;
import satisfactory.models.dialaride.domain.Ride;
import satisfactory.models.dialaride.domain.RidePlan;
import satisfactory.models.dialaride.domain.Route;
import satisfactory.models.dialaride.domain.Stop;
import satisfactory.models.dialaride.domain.StopDetails;
import satisfactory.models.dialaride.domain.TravelTimes;
import satisfactory.models.dialaride.domain.Vehicle;
import satisfactory.spi.InvalidDataset;
import satisfactory.spi.Json;

/** The wire shape (input.schema.json) to and from the planning domain. */
final class DialARideCodecs {

    record RouteStopDto(String ride, Stop.Kind stop) {
    }

    record VehicleDto(String id, int seats, double[] depot, LocalDateTime shiftStart, LocalDateTime shiftEnd,
            List<RouteStopDto> route) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record StopDto(double[] location, LocalDateTime minStartTime, LocalDateTime maxEndTime, Duration serviceDuration,
            LocalDateTime preferredTime, LocalDateTime arrivalTime) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record RideDto(String id, int people, StopDto pickup, StopDto dropOff, Duration rideLimit, boolean committed,
            boolean pinned, String pinnedVehicle, @JsonInclude(JsonInclude.Include.ALWAYS) String vehicle) {
        RideDto(String id, int people, StopDto pickup, StopDto dropOff, Duration rideLimit) {
            this(id, people, pickup, dropOff, rideLimit, false, false, null, null);
        }
    }

    record TravelTimeDto(double[] from, double[] to, Duration duration) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record PlanDto(List<VehicleDto> vehicles, List<RideDto> rides, List<TravelTimeDto> travelTimes) {
        PlanDto(List<VehicleDto> vehicles, List<RideDto> rides) {
            this(vehicles, rides, null);
        }
    }

    /** What decoding found that validation should report. */
    static final class Problems {
        final List<String[]> unknownRides = new ArrayList<>();
        final Set<String> dropOffsBeforePickups = new java.util.LinkedHashSet<>();
        final Set<String> splitRides = new java.util.LinkedHashSet<>();
        final List<TravelTimes.Given> negativeTravelTimes = new ArrayList<>();
        final List<TravelTimes.Given> unknownTravelTimeLocations = new ArrayList<>();
        final List<TravelTimes.Given> duplicateTravelTimes = new ArrayList<>();
    }

    static final Map<RidePlan, Problems> PROBLEMS = Collections.synchronizedMap(new WeakHashMap<>());

    private DialARideCodecs() {
    }

    static RidePlan decode(JsonNode node, boolean rememberAssignments) throws InvalidDataset {
        PlanDto dto = Json.convert(node, PlanDto.class);
        List<VehicleDto> vehicleDtos = orEmpty(dto.vehicles());
        List<RideDto> rideDtos = orEmpty(dto.rides());

        List<Location> locations = new ArrayList<>();
        for (VehicleDto v : vehicleDtos) {
            locations.add(location(v.depot()));
        }
        for (RideDto r : rideDtos) {
            requireStops(r);
            locations.add(location(r.pickup().location()));
            locations.add(location(r.dropOff().location()));
        }
        Problems problems = new Problems();
        Set<Location> known = new HashSet<>(locations);
        Set<List<Location>> pairs = new HashSet<>();
        List<TravelTimes.Given> given = new ArrayList<>();
        for (TravelTimeDto t : orEmpty(dto.travelTimes())) {
            if (t.duration() == null) {
                throw new InvalidDataset("a travel time has a duration");
            }
            TravelTimes.Given g = new TravelTimes.Given(location(t.from()), location(t.to()), t.duration());
            given.add(g);
            if (g.duration().isNegative()) {
                problems.negativeTravelTimes.add(g);
            }
            if (!known.contains(g.from()) || !known.contains(g.to())) {
                problems.unknownTravelTimeLocations.add(g);
            }
            if (!pairs.add(List.of(g.from(), g.to()))) {
                problems.duplicateTravelTimes.add(g);
            }
        }
        TravelTimes travelTimes = TravelTimes.of(locations, given);

        Set<String> rideIds = new HashSet<>();
        for (RideDto r : rideDtos) {
            rideIds.add(r.id());
        }
        // The vehicle whose input route holds each ride's pickup: the vehicle a pinned ride naming none is
        // pinned to, and each ride's previous vehicle on a continuation.
        Map<String, String> holder = new HashMap<>();
        for (VehicleDto v : vehicleDtos) {
            for (RouteStopDto s : orEmpty(v.route())) {
                if (s.stop() == Stop.Kind.PICKUP && rideIds.contains(s.ride())) {
                    holder.putIfAbsent(s.ride(), v.id());
                }
            }
        }

        List<Ride> rides = new ArrayList<>();
        List<Stop> stops = new ArrayList<>();
        Map<String, Stop[]> stopsByRide = new LinkedHashMap<>();
        for (RideDto r : rideDtos) {
            StopDetails pickup = details(r.pickup(), travelTimes);
            StopDetails dropOff = details(r.dropOff(), travelTimes);
            String pinnedTo = !r.pinned() ? null : r.pinnedVehicle() != null ? r.pinnedVehicle() : holder.get(r.id());
            Ride ride = new Ride(r.id(), r.people(), pickup, dropOff, r.rideLimit(), r.committed(), r.pinned(), pinnedTo,
                    rememberAssignments ? holder.get(r.id()) : null,
                    travelTimes.seconds(pickup.locationIndex(), dropOff.locationIndex()));
            Stop p = new Stop(ride, Stop.Kind.PICKUP);
            Stop d = new Stop(ride, Stop.Kind.DROP_OFF);
            rides.add(ride);
            stops.add(p);
            stops.add(d);
            stopsByRide.putIfAbsent(r.id(), new Stop[] { p, d });
        }

        Set<Stop> placed = Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        List<Vehicle> vehicles = new ArrayList<>();
        for (VehicleDto v : vehicleDtos) {
            Location depot = location(v.depot());
            Vehicle vehicle = new Vehicle(v.id(), v.seats(), depot, travelTimes.indexOf(depot), v.shiftStart(), v.shiftEnd(),
                    travelTimes);
            Map<String, Integer> pickupAt = new HashMap<>();
            Map<String, Integer> dropOffAt = new HashMap<>();
            List<RouteStopDto> route = orEmpty(v.route());
            for (int i = 0; i < route.size(); i++) {
                RouteStopDto s = route.get(i);
                Stop[] pair = stopsByRide.get(s.ride());
                if (pair == null || s.stop() == null) {
                    problems.unknownRides.add(new String[] { v.id(), String.valueOf(s.ride()) });
                    continue;
                }
                Stop stop = s.stop() == Stop.Kind.PICKUP ? pair[0] : pair[1];
                if (!placed.add(stop)) {
                    problems.splitRides.add(s.ride());
                    continue;
                }
                (s.stop() == Stop.Kind.PICKUP ? pickupAt : dropOffAt).put(s.ride(), i);
                vehicle.getStops().add(stop);
            }
            for (String ride : union(pickupAt.keySet(), dropOffAt.keySet())) {
                Integer p = pickupAt.get(ride);
                Integer d = dropOffAt.get(ride);
                if (p == null || d == null) {
                    problems.splitRides.add(ride);
                } else if (d < p) {
                    problems.dropOffsBeforePickups.add(ride);
                }
            }
            vehicles.add(vehicle);
        }
        RidePlan plan = new RidePlan(vehicles, stops, rides, travelTimes);
        PROBLEMS.put(plan, problems);
        return plan;
    }

    static JsonNode encode(RidePlan plan) {
        Map<String, String> vehicleOf = new HashMap<>();
        Map<String, Long> arrivals = new HashMap<>();
        List<VehicleDto> vehicles = new ArrayList<>();
        for (Vehicle v : plan.getVehicles()) {
            Route route = v.route();
            List<RouteStopDto> stops = new ArrayList<>();
            for (Route.Visit visit : route.visits()) {
                stops.add(new RouteStopDto(visit.ride(), visit.kind()));
                vehicleOf.put(visit.ride(), v.getId());
                arrivals.put(visit.ride() + "/" + visit.kind(), visit.arrival());
            }
            vehicles.add(new VehicleDto(v.getId(), v.getSeats(), coordinates(v.getDepot()), v.getShiftStart(), v.getShiftEnd(),
                    stops));
        }
        List<RideDto> rides = new ArrayList<>();
        for (Ride r : plan.getRides()) {
            rides.add(new RideDto(r.getId(), r.getPeople(),
                    stop(r.getPickup(), arrivals.get(r.getId() + "/" + Stop.Kind.PICKUP)),
                    stop(r.getDropOff(), arrivals.get(r.getId() + "/" + Stop.Kind.DROP_OFF)),
                    r.getRideLimit(), r.isCommitted(), r.isPinned(), r.isPinned() ? r.getPinnedVehicle() : null,
                    vehicleOf.get(r.getId())));
        }
        List<TravelTimeDto> travelTimes = plan.getTravelTimes().given().isEmpty() ? null
                : plan.getTravelTimes().given().stream()
                        .map(g -> new TravelTimeDto(coordinates(g.from()), coordinates(g.to()), g.duration()))
                        .toList();
        return Json.tree(new PlanDto(vehicles, rides, travelTimes));
    }

    /** Each ride's vehicle in the plan as it stands, from the derived routes; a ride on no route is absent. */
    static Map<String, String> vehicleOfRide(RidePlan plan) {
        Map<String, String> vehicleOf = new HashMap<>();
        for (Vehicle v : plan.getVehicles()) {
            for (Route.Visit visit : v.route().visits()) {
                vehicleOf.put(visit.ride(), v.getId());
            }
        }
        return vehicleOf;
    }

    private static StopDto stop(StopDetails d, Long arrival) {
        return new StopDto(coordinates(d.location()), d.minStartTime(), d.maxEndTime(), d.serviceDuration(),
                d.preferredTime(), arrival == null ? null : StopDetails.time(arrival));
    }

    private static StopDetails details(StopDto s, TravelTimes travelTimes) throws InvalidDataset {
        Location location = location(s.location());
        if (s.minStartTime() == null || s.maxEndTime() == null || s.serviceDuration() == null) {
            throw new InvalidDataset("a stop has a location, a time window and a service duration");
        }
        return new StopDetails(location, travelTimes.indexOf(location), s.minStartTime(), s.maxEndTime(), s.serviceDuration(),
                s.preferredTime());
    }

    private static void requireStops(RideDto r) throws InvalidDataset {
        if (r.pickup() == null || r.dropOff() == null) {
            throw new InvalidDataset("ride " + r.id() + " has a pickup and a drop-off");
        }
    }

    private static Location location(double[] coordinates) throws InvalidDataset {
        if (coordinates == null || coordinates.length != 2) {
            throw new InvalidDataset("a location is [latitude, longitude]");
        }
        return new Location(coordinates[0], coordinates[1]);
    }

    static double[] coordinates(Location location) {
        return new double[] { location.latitude(), location.longitude() };
    }

    private static Set<String> union(Set<String> a, Set<String> b) {
        Set<String> all = new java.util.TreeSet<>(a);
        all.addAll(b);
        return all;
    }

    private static <T> List<T> orEmpty(List<T> list) {
        return list == null ? List.of() : list;
    }
}
