package satisfactory.models.dialaride;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

import com.fasterxml.jackson.databind.JsonNode;

import satisfactory.models.dialaride.DialARideCodecs.PlanDto;
import satisfactory.models.dialaride.DialARideCodecs.RideDto;
import satisfactory.models.dialaride.DialARideCodecs.StopDto;
import satisfactory.models.dialaride.DialARideCodecs.VehicleDto;
import satisfactory.models.dialaride.domain.Location;
import satisfactory.models.dialaride.domain.TravelTimes;
import satisfactory.spi.DemoDataset;
import satisfactory.spi.InvalidDataset;
import satisfactory.spi.Json;

/**
 * One deterministic dataset: rides among Lanchester and the villages around it on a fixed day, sized so
 * every ride is assignable with a vehicle to spare (research R8).
 */
final class DemoData {

    static final LocalDate DAY = LocalDate.of(2026, 12, 7);
    static final long SEED = 7L;

    record Place(String name, double latitude, double longitude) {
        Location location() {
            return new Location(latitude, longitude);
        }
    }

    static final List<Place> PLACES = List.of(
            new Place("Lanchester", 54.8215, -1.7445),
            new Place("Burnhope", 54.8237, -1.7108),
            new Place("Maiden Law", 54.8410, -1.7255),
            new Place("Annfield Plain", 54.8565, -1.7390),
            new Place("Iveston", 54.8605, -1.7775),
            new Place("Consett", 54.8530, -1.8320),
            new Place("Satley", 54.7905, -1.8155),
            new Place("Cornsay", 54.7735, -1.7700),
            new Place("Quebec", 54.7850, -1.7300),
            new Place("Esh", 54.7970, -1.6940),
            new Place("Esh Winning", 54.7710, -1.7020));

    /** Pairs with a road time of their own, each direction given apart: the rest are estimated. */
    static final List<String[]> ROADS = List.of(
            new String[] { "Lanchester", "Consett" },
            new String[] { "Consett", "Lanchester" },
            new String[] { "Lanchester", "Esh Winning" },
            new String[] { "Satley", "Lanchester" },
            new String[] { "Cornsay", "Esh Winning" },
            new String[] { "Esh Winning", "Cornsay" },
            new String[] { "Annfield Plain", "Burnhope" });

    static final int RIDES = 30;
    static final int VEHICLES = 4;
    static final int SEATS = 8;

    static final List<DemoDataset> ALL = List.of(
            new DemoDataset("LANCHESTER", "30 rides, 4 vehicles",
                    "Rides on request among Lanchester and the villages around it in County Durham, on one day: pickup "
                            + "and drop-off windows of 30 minutes, ride limits of twice the direct time, half the rides with a preferred pickup time, road times for some pairs of places, minibuses of 8 seats.",
                    List.of("small", "rural"), Map.of("spentLimit", "PT5S"), DemoData::lanchester));

    private DemoData() {
    }

    static JsonNode lanchester() {
        Random random = new Random(SEED);
        Place depot = PLACES.get(0);
        List<VehicleDto> vehicles = new ArrayList<>();
        for (int i = 1; i <= VEHICLES; i++) {
            vehicles.add(new VehicleDto("bus-" + i, SEATS, coordinates(depot), DAY.atTime(6, 30), DAY.atTime(19, 30), List.of()));
        }
        List<RideDto> rides = new ArrayList<>();
        for (int i = 1; i <= RIDES; i++) {
            Place from = PLACES.get(random.nextInt(PLACES.size()));
            Place to;
            do {
                to = PLACES.get(random.nextInt(PLACES.size()));
            } while (to == from);
            long direct = TravelTimes.estimate(from.location(), to.location());
            LocalDateTime open = DAY.atTime(LocalTime.of(7, 0)).plusMinutes(5L * random.nextInt(11 * 12));
            LocalDateTime dropOpen = open.plusSeconds(direct);
            int people = 1 + random.nextInt(3);
            // Every other ride would like to be collected a quarter of an hour into its window.
            LocalDateTime preferred = i % 2 == 0 ? open.plusMinutes(15) : null;
            rides.add(new RideDto(String.format("ride-%02d", i), people,
                    stop(from, open, open.plusMinutes(30), preferred),
                    stop(to, dropOpen, dropOpen.plusMinutes(30), null),
                    Duration.ofSeconds(2 * direct)));
        }
        // A road is two fifths longer than the straight line, to the whole minute above.
        List<DialARideCodecs.TravelTimeDto> roads = new ArrayList<>();
        for (String[] road : ROADS) {
            Place from = place(road[0]);
            Place to = place(road[1]);
            long minutes = (long) Math.ceil(1.4 * TravelTimes.estimate(from.location(), to.location()) / 60.0);
            roads.add(new DialARideCodecs.TravelTimeDto(coordinates(from), coordinates(to), Duration.ofMinutes(minutes)));
        }
        try {
            // Through the codec, so the demo is exactly what the model writes.
            return DialARideCodecs.encode(DialARideCodecs.decode(Json.tree(new PlanDto(vehicles, rides, roads)), false));
        } catch (InvalidDataset e) {
            throw new IllegalStateException(e);
        }
    }

    private static Place place(String name) {
        return PLACES.stream().filter(p -> p.name().equals(name)).findFirst().orElseThrow();
    }

    private static StopDto stop(Place place, LocalDateTime open, LocalDateTime close, LocalDateTime preferred) {
        return new StopDto(coordinates(place), open, close, Duration.ofMinutes(1), preferred, null);
    }

    private static double[] coordinates(Place place) {
        return new double[] { place.latitude(), place.longitude() };
    }
}
