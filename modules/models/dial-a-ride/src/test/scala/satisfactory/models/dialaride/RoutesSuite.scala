package satisfactory.models.dialaride

import satisfactory.models.dialaride.Fixtures.*
import satisfactory.spi.Json

import java.time.Duration
import scala.concurrent.duration.DurationInt
import scala.jdk.CollectionConverters.*

/** features/dial-a-ride/routes.feature: one test per scenario, named by its title. */
class RoutesSuite extends munit.FunSuite:

  override val munitTimeout = 3.minutes

  private def assertValid(
      input: com.fasterxml.jackson.databind.JsonNode,
      plan: domain.RidePlan
  ): RouteCheck.Report =
    val report = check(input, plan)
    assertEquals(report.structure, Nil)
    assert(feasible(plan), runtime.score(plan).score())
    assertEquals(report.hard, Nil)
    report

  private def unassigned(plan: domain.RidePlan): Set[String] =
    encode(plan)
      .get("rides")
      .elements()
      .asScala
      .filter(_.get("vehicle").isNull)
      .map(_.get("id").asText())
      .toSet

  test("a solved dataset puts each ride's pickup and drop-off on one vehicle, pickup first") {
    val (vs, rs) = generated(vehicles = 3, rides = 20, seed = 11L)
    val input    = dataset(vs, rs)
    val plan     = solveSteps(input, moves = 20000L)
    val report   = assertValid(input, plan)
    assertEquals(report.assigned, rs.map(_.id).toSet)
    report.routes.foreach { r =>
      val order = r.stops.map(s => (s.ride, s.kind))
      r.stops.map(_.ride).distinct.foreach { ride =>
        assert(
          order.indexOf((ride, "PICKUP")) < order.indexOf((ride, "DROP_OFF")),
          s"$ride on ${r.vehicle}"
        )
      }
    }
  }

  test("no vehicle carries more than its seats between any two stops") {
    val (a, b) = ((54.83, -1.75), (54.86, -1.70))
    val input = dataset(
      Seq(V("bus-1", seats = 4), V("bus-2", seats = 4)),
      (1 to 3).map(i => R(s"r$i", S(a, at(8), at(8, 30)), S(b, at(8), at(9, 30)), people = 3))
    )
    val plan   = solveSteps(input, moves = 20000L)
    val report = assertValid(input, plan)
    assertEquals(report.assigned, Set("r1", "r2", "r3"))
    report.routes.foreach(r =>
      r.stops.foreach(s =>
        assert(s.loadAfter <= 4, s"${r.vehicle} after ${s.ride} ${s.kind}: ${s.loadAfter}")
      )
    )
  }

  // docs:start seats
  test("a seat freed at a drop-off is used by a later pickup") {
    // One minibus of 4 seats, and two rides of 4 people: the second is collected after the first is set down.
    val input = Json.parse("""{
      "vehicles": [
        { "id": "bus-1", "seats": 4, "depot": [54.8215, -1.7445],
          "shiftStart": "2026-12-07T06:00", "shiftEnd": "2026-12-07T20:00" }
      ],
      "rides": [
        { "id": "r1", "people": 4,
          "pickup":  { "location": [54.83, -1.75], "minStartTime": "2026-12-07T08:00",
                       "maxEndTime": "2026-12-07T08:30", "serviceDuration": "PT1M" },
          "dropOff": { "location": [54.86, -1.70], "minStartTime": "2026-12-07T08:00",
                       "maxEndTime": "2026-12-07T09:30", "serviceDuration": "PT1M" } },
        { "id": "r2", "people": 4, "rideLimit": "PT20M",
          "pickup":  { "location": [54.86, -1.70], "minStartTime": "2026-12-07T11:00",
                       "maxEndTime": "2026-12-07T11:30", "serviceDuration": "PT1M",
                       "preferredTime": "2026-12-07T11:15" },
          "dropOff": { "location": [54.83, -1.75], "minStartTime": "2026-12-07T11:00",
                       "maxEndTime": "2026-12-07T12:30", "serviceDuration": "PT1M" } }
      ]
    }""")
    assertEquals(runtime.validateInput(input).asScala.toList, Nil)
    val plan   = solveSteps(input)
    val report = assertValid(input, plan)
    assertEquals(
      report.routes.find(_.vehicle == "bus-1").map(_.stops.map(_.ride).toSet),
      Some(Set("r1", "r2"))
    )
  }
  // docs:end seats

  test("every stop is made inside its time window") {
    val (vs, rs) = generated(vehicles = 3, rides = 15, seed = 12L)
    val input    = dataset(vs, rs)
    val plan     = solveSteps(input, moves = 20000L)
    val report   = assertValid(input, plan)
    val windows =
      rs.flatMap(r => Seq((r.id, "PICKUP") -> r.pickup, (r.id, "DROP_OFF") -> r.dropOff)).toMap
    report.routes.flatMap(_.stops).foreach { s =>
      val w = windows((s.ride, s.kind))
      assert(
        s.start >= w.open.toEpochSecond(java.time.ZoneOffset.UTC),
        s"${s.ride} ${s.kind} starts early"
      )
      assert(
        s.end <= w.close.toEpochSecond(java.time.ZoneOffset.UTC),
        s"${s.ride} ${s.kind} ends late"
      )
    }
  }

  test("a vehicle waits when it reaches a stop before its window opens") {
    val near = (54.825, -1.745)
    val input = dataset(
      Seq(V("bus-1")),
      Seq(R("r1", S(near, at(10), at(10, 30)), S(lanchester, at(10), at(11))))
    )
    val plan = solveSteps(input, moves = 20000L)
    val stop = assertValid(input, plan).routes.flatMap(_.stops).find(_.kind == "PICKUP").get
    assert(stop.arrival < stop.start, "the vehicle arrived early")
    assertEquals(stop.start, at(10).toEpochSecond(java.time.ZoneOffset.UTC))
  }

  test("no ride lasts longer than its ride limit") {
    val (vs, rs) = generated(vehicles = 3, rides = 15, seed = 13L)
    val limited = rs.map(r =>
      r.copy(limit =
        Some(
          Duration
            .ofMinutes(1)
            .plusSeconds(RouteCheck.estimate(r.pickup.location, r.dropOff.location))
        )
      )
    )
    val input  = dataset(vs, limited)
    val plan   = solveSteps(input, moves = 20000L)
    val report = assertValid(input, plan)
    report.routes.foreach { r =>
      r.stops.filter(_.kind == "DROP_OFF").foreach { d =>
        val p     = r.stops.find(s => s.ride == d.ride && s.kind == "PICKUP").get
        val limit = limited.find(_.id == d.ride).get.limit.get.getSeconds
        assert(d.start - p.end <= limit, s"${d.ride} lasts ${d.start - p.end}s, limit ${limit}s")
      }
    }
  }

  test("every route starts and ends at its vehicle's depot inside its shift") {
    val (vs, rs) = generated(vehicles = 4, rides = 12, seed = 14L, from = 9, to = 12)
    // Some rides end too near the end of the shift to be made; the shift, not the windows, forbids them.
    val shifts = vs.map(_.copy(shiftStart = at(8), shiftEnd = at(12)))
    val input  = dataset(shifts, rs)
    val plan   = solveSteps(input, moves = 20000L)
    val report = assertValid(input, plan)
    report.routes.filter(_.stops.nonEmpty).foreach { r =>
      assert(r.leave >= at(8).toEpochSecond(java.time.ZoneOffset.UTC), s"${r.vehicle} leaves early")
      assert(
        r.returned <= at(12).toEpochSecond(java.time.ZoneOffset.UTC),
        s"${r.vehicle} returns late"
      )
    }
  }

  test("a ride that fits no vehicle is left unassigned and the rest are planned") {
    val (vs, rs) = generated(vehicles = 2, rides = 8, seed = 15L)
    // Its pickup window closes before any shift starts.
    val never = R("never", S((54.85, -1.72), at(5), at(5, 10)), S(lanchester, at(5), at(5, 40)))
    val input = dataset(vs, rs :+ never)
    val plan  = solveSteps(input, moves = 20000L)
    assertValid(input, plan)
    assertEquals(unassigned(plan), Set("never"))
  }

  test("leaving a ride unassigned is worse than any amount of driving") {
    // Pickups far from the depot, each needing a long drive out and back.
    val far = (55.30, -1.60)
    val input = dataset(
      Seq(V("bus-1"), V("bus-2")),
      (1 to 4).map(i => R(s"r$i", S(far, at(9 + i), at(10 + i)), S(far, at(9 + i), at(12 + i))))
    )
    val plan = solveSteps(input, moves = 20000L)
    assertValid(input, plan)
    assertEquals(unassigned(plan), Set.empty[String])
  }

  test("the demo dataset solves feasibly in its recommended time") {
    val demo =
      model.demoData().asScala.find(_.id() == "LANCHESTER").getOrElse(fail("no LANCHESTER demo"))
    val input = demo.input().get()
    val plan  = solveFor(input, Duration.parse(demo.config().get("spentLimit")))
    assertValid(input, plan)
    assertEquals(unassigned(plan), Set.empty[String])
  }
