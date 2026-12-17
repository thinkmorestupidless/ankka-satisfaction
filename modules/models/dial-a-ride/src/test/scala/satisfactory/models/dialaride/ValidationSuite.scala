package satisfactory.models.dialaride

import com.fasterxml.jackson.databind.JsonNode
import satisfactory.models.dialaride.Fixtures.*

import java.time.Duration
import scala.concurrent.duration.DurationInt
import scala.jdk.CollectionConverters.*

/**
 * features/dial-a-ride/validation.feature: one test per scenario, and per example of an outline.
 */
class ValidationSuite extends munit.FunSuite:

  override val munitTimeout = 2.minutes

  private val a    = (54.83, -1.75)
  private val b    = (54.86, -1.70)
  private val ride = R("r1", S(a, at(8), at(8, 30)), S(b, at(8), at(9, 30)))
  private val bus  = V("bus-1")

  private def issues(input: JsonNode) =
    assertEquals(runtime.validateInput(input).asScala.toList, Nil, "the schema accepts it")
    runtime.validate(problem(input))

  private val invalid = "a dataset that cannot be planned is invalid"

  for (thatHas, issue, input) <- Seq[(String, String, () => JsonNode)](
      ("no vehicles", "NoVehicles", () => dataset(Nil, Seq(ride))),
      ("no rides and no vehicles", "EmptyPlan", () => dataset(Nil, Nil)),
      ("two vehicles with one id", "DuplicateVehicleId", () => dataset(Seq(bus, bus), Seq(ride))),
      ("two rides with one id", "DuplicateRideId", () => dataset(Seq(bus), Seq(ride, ride))),
      (
        "a time window that closes before it opens",
        "TimeWindowInverted",
        () => dataset(Seq(bus), Seq(ride.copy(pickup = S(a, at(9), at(8)))))
      ),
      (
        "a shift that ends before it starts",
        "ShiftInverted",
        () => dataset(Seq(bus.copy(shiftEnd = at(5))), Seq(ride))
      ),
      (
        "a ride with no people",
        "RideWithoutDemand",
        () => dataset(Seq(bus), Seq(ride.copy(people = 0)))
      ),
      (
        "a route naming a ride the dataset does not have",
        "RideUnknownInRoute",
        () => dataset(Seq(bus.copy(route = List("ghost" -> "PICKUP"))), Seq(ride))
      ),
      (
        "a route with a ride's drop-off before its pickup",
        "DropoffBeforePickup",
        () => dataset(Seq(bus.copy(route = List("r1" -> "DROP_OFF", "r1" -> "PICKUP"))), Seq(ride))
      ),
      (
        "a route with only one of a ride's two stops",
        "RideSplitAcrossRoutes",
        () => dataset(Seq(bus.copy(route = List("r1" -> "PICKUP"))), Seq(ride))
      )
    )
  do
    test(s"$invalid: $thatHas") {
      val result = issues(input())
      assertEquals(result.status(), "ERRORS")
      assertEquals(result.issues().asScala.map(_.code()).toList, List(issue))
    }

  private val warned = "a dataset that can be planned only in part is valid with a warning"

  for (thatHas, issue, input) <- Seq[(String, String, () => JsonNode)](
      (
        "a ride of more people than any vehicle has seats",
        "DemandOverAnyCapacity",
        () => dataset(Seq(bus.copy(seats = 2)), Seq(ride.copy(people = 3)))
      ),
      (
        "a ride whose direct travel time is over its ride limit",
        "RideLimitUnderDirect",
        () => dataset(Seq(bus), Seq(ride.copy(limit = Some(Duration.ofMinutes(1)))))
      )
    )
  do
    test(s"$warned: $thatHas") {
      val result = issues(input())
      assertEquals(result.status(), "WARNINGS")
      assertEquals(result.issues().asScala.map(_.code()).toList, List(issue))
    }

  test("a solution reports its KPIs") {
    val (vs, rs) = generated(vehicles = 3, rides = 12, seed = 51L)
    val k        = kpis(solveSteps(dataset(vs, rs)))
    val expected = List(
      "assignedRides",
      "unassignedRides",
      "vehiclesUsed",
      "totalDrivingTimeSeconds",
      "emptyDrivingTimeSeconds",
      "totalExcessRideTimeSeconds",
      "totalDeviationSeconds",
      "disruptionPercentage"
    )
    assertEquals(k.fieldNames().asScala.toList.sorted, expected.sorted)
    assertEquals(model.kpiDescriptors().asScala.map(_.id()).toList, expected)
    assertEquals(k.get("assignedRides").asInt() + k.get("unassignedRides").asInt(), 12)
  }

  test("a dataset reports its input metrics") {
    val (vs, rs) = generated(vehicles = 3, rides = 20, seed = 52L)
    val m        = runtime.inputMetrics(problem(dataset(vs, rs)))
    assertEquals(m.get("vehicles").asInt(), 3)
    assertEquals(m.get("rides").asInt(), 20)
    assertEquals(m.get("people").asInt(), rs.map(_.people).sum)
    assertEquals(m.get("seats").asInt(), vs.map(_.seats).sum)
    assertEquals(
      model.inputMetricDescriptors().asScala.map(_.id()).toList,
      List("vehicles", "rides", "people", "seats")
    )
  }
