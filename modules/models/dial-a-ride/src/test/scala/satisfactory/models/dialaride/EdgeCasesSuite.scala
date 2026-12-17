package satisfactory.models.dialaride

import com.fasterxml.jackson.databind.JsonNode
import satisfactory.models.dialaride.Fixtures.*
import satisfactory.models.dialaride.domain.RidePlan

import java.time.Duration
import scala.concurrent.duration.DurationInt
import scala.jdk.CollectionConverters.*

/** The spec's edge cases that no scenario names. */
class EdgeCasesSuite extends munit.FunSuite:

  override val munitTimeout = 2.minutes

  private val a = (54.83, -1.75)
  private val b = (54.86, -1.70)

  private def vehicleOf(plan: RidePlan): Map[String, Option[String]] =
    encode(plan)
      .get("rides")
      .elements()
      .asScala
      .map(r =>
        r.get("id").asText() -> Option(r.get("vehicle")).filterNot(_.isNull).map(_.asText())
      )
      .toMap

  private def codes(input: JsonNode): List[String] =
    runtime.validate(problem(input)).issues().asScala.map(_.code()).toList

  private def solvedValid(input: JsonNode): (RidePlan, RouteCheck.Report) =
    val plan   = solveSteps(input)
    val report = check(input, plan)
    assertEquals(report.structure, Nil)
    assert(feasible(plan), runtime.score(plan).score())
    assertEquals(report.hard, Nil)
    (plan, report)

  test(
    "a ride whose pickup and drop-off are one location is valid, and the vehicle stays for both stops"
  ) {
    val input = dataset(
      Seq(V("bus-1")),
      Seq(
        R(
          "here",
          S(a, at(8), at(9), Duration.ofMinutes(3)),
          S(a, at(8), at(9), Duration.ofMinutes(2))
        )
      )
    )
    assertEquals(codes(input), Nil)
    val (plan, report) = solvedValid(input)
    assertEquals(vehicleOf(plan)("here"), Some("bus-1"))
    val stops = report.routes.flatMap(_.stops)
    assertEquals(stops.map(_.kind), List("PICKUP", "DROP_OFF"))
    assertEquals(stops(1).arrival, stops(0).end, "no driving between them")
    assertEquals(
      kpis(plan).get("totalExcessRideTimeSeconds").asLong(),
      0L,
      "the direct time is zero and so is the ride"
    )
  }

  test("two rides at one location with overlapping windows are made one after the other") {
    val input = dataset(
      Seq(V("bus-1")),
      Seq(
        R("r1", S(a, at(8), at(8, 30), Duration.ofMinutes(5)), S(b, at(8), at(9, 30))),
        R("r2", S(a, at(8), at(8, 30), Duration.ofMinutes(5)), S(b, at(8), at(9, 30)))
      )
    )
    val (_, report) = solvedValid(input)
    val pickups     = report.routes.flatMap(_.stops).filter(_.kind == "PICKUP").sortBy(_.start)
    assertEquals(pickups.size, 2)
    assert(pickups(1).start >= pickups(0).end, "each has its own time at the stop")
  }

  test("a pinned ride that is not committed is left unassigned when its vehicle is full") {
    val input = dataset(
      Seq(
        V(
          "bus-1",
          seats = 4,
          depot = a,
          route = List("pinned" -> "PICKUP", "pinned" -> "DROP_OFF")
        ),
        V("bus-2", seats = 4, depot = a)
      ),
      Seq(
        R("pinned", S(a, at(8), at(8, 5)), S(b, at(8), at(8, 20)), people = 2, pinned = true),
        R(
          "big",
          S(a, at(8), at(8, 5)),
          S(b, at(8), at(8, 20)),
          people = 4,
          pinned = true,
          pinnedVehicle = Some("bus-1")
        )
      )
    )
    val plan = continueSteps(input)
    assert(feasible(plan), runtime.score(plan).score())
    assertEquals(
      vehicleOf(plan),
      Map("big" -> Some("bus-1"), "pinned" -> None),
      "not moved to the empty bus-2"
    )
  }

  test(
    "a drop-off window that closes before the pickup can reach it leaves the ride unassigned, with no issue"
  ) {
    val input = dataset(
      Seq(V("bus-1")),
      Seq(
        R("late", S(a, at(9), at(9, 30)), S(b, at(8), at(8, 30))),
        R("ok", S(a, at(10), at(10, 30)), S(b, at(10), at(11)))
      )
    )
    assertEquals(codes(input), Nil)
    val (plan, _) = solvedValid(input)
    assertEquals(vehicleOf(plan), Map("late" -> None, "ok" -> Some("bus-1")))
  }

  test("a ride limit under the direct travel time is a warning, and the ride is left unassigned") {
    val input = dataset(
      Seq(V("bus-1")),
      Seq(R("rushed", S(a, at(8), at(9)), S(b, at(8), at(10)), limit = Some(Duration.ofMinutes(1))))
    )
    assertEquals(codes(input), List("RideLimitUnderDirect"))
    val (plan, _) = solvedValid(input)
    assertEquals(vehicleOf(plan)("rushed"), None)
  }

  test(
    "a ride of more people than any vehicle seats is a warning, and the ride is left unassigned"
  ) {
    val input = dataset(
      Seq(V("bus-1", seats = 4)),
      Seq(R("crowd", S(a, at(8), at(9)), S(b, at(8), at(10)), people = 5))
    )
    assertEquals(codes(input), List("DemandOverAnyCapacity"))
    val (plan, _) = solvedValid(input)
    assertEquals(vehicleOf(plan)("crowd"), None)
  }

  test("a route holding one stop twice is RideSplitAcrossRoutes") {
    val input = dataset(
      Seq(V("bus-1", route = List("r1" -> "PICKUP", "r1" -> "PICKUP", "r1" -> "DROP_OFF"))),
      Seq(R("r1", S(a), S(b)))
    )
    assertEquals(codes(input), List("RideSplitAcrossRoutes"))
  }

  test("vehicles and no rides is EmptyPlan") {
    assertEquals(codes(dataset(Seq(V("bus-1")), Nil)), List("EmptyPlan"))
  }

  test("a pinned ride naming an unknown vehicle is PinnedRideWithoutVehicle, even on a route") {
    val input = dataset(
      Seq(V("bus-1", route = List("r1" -> "PICKUP", "r1" -> "DROP_OFF"))),
      Seq(R("r1", S(a), S(b), pinned = true, pinnedVehicle = Some("bus-9")))
    )
    assertEquals(codes(input), List("PinnedRideWithoutVehicle"))
  }
