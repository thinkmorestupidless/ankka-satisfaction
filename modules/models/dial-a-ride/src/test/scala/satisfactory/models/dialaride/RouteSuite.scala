package satisfactory.models.dialaride

import satisfactory.models.dialaride.domain.*
import satisfactory.models.dialaride.domain.Stop.Kind.{DROP_OFF, PICKUP}

import java.time.{Duration, LocalDateTime}
import scala.jdk.CollectionConverters.*

/** The derived route: its five rules, and each figure it measures, on hand-built lists. */
class RouteSuite extends munit.FunSuite:

  private val day   = LocalDateTime.of(2026, 12, 7, 0, 0)
  private val depot = Location(54.80, -1.70)
  private val north = Location(54.90, -1.70)
  private val tt    = TravelTimes.of(List(depot, north).asJava)
  private val leg   = tt.seconds(depot, north)

  private def at(hh: Int, mm: Int, ss: Int = 0) = day.plusHours(hh).plusMinutes(mm).plusSeconds(ss)

  private def stop(
      location: Location = depot,
      open: LocalDateTime = day,
      close: LocalDateTime = day.plusDays(1),
      service: Long = 0,
      preferred: LocalDateTime = null
  ) =
    StopDetails(location, tt.indexOf(location), open, close, Duration.ofSeconds(service), preferred)

  private def ride(
      id: String,
      people: Int = 1,
      pickup: StopDetails = stop(),
      dropOff: StopDetails = stop(),
      limit: Duration = null
  ) =
    val r = Ride(
      id,
      people,
      pickup,
      dropOff,
      limit,
      false,
      false,
      null,
      null,
      tt.seconds(pickup.location(), dropOff.location())
    )
    (Stop(r, PICKUP), Stop(r, DROP_OFF))

  private def route(list: Stop*)(seats: Int = 8, shiftEnd: LocalDateTime = day.plusDays(1)) =
    Route.of(
      list.asJava,
      tt.indexOf(depot),
      StopDetails.seconds(day),
      StopDetails.seconds(shiftEnd),
      seats,
      tt
    )

  private def order(r: Route) = r.visits().asScala.toList.map(v => s"${v.ride()}:${v.kind()}")

  test("a stranded drop-off is ignored") {
    val (p1, d1) = ride("r1")
    val (_, d2)  = ride("r2")
    assertEquals(order(route(p1, d2, d1)()), List("r1:PICKUP", "r1:DROP_OFF"))
    val alone = route(d2)()
    assertEquals(order(alone), Nil)
    assert(!alone.used())
    assertEquals(alone.drivingSeconds(), 0L)
  }

  test("a drop-off before its pickup is placed after it") {
    val (p1, d1) = ride("r1")
    assertEquals(order(route(d1, p1)()), List("r1:PICKUP", "r1:DROP_OFF"))
  }

  test("a pickup alone gets its drop-off next") {
    val (p1, _)  = ride("r1")
    val (p2, d2) = ride("r2")
    assertEquals(
      order(route(p1, p2, d2)()),
      List("r1:PICKUP", "r1:DROP_OFF", "r2:PICKUP", "r2:DROP_OFF")
    )
  }

  test("a vehicle that arrives before a window opens waits") {
    val (p, d) =
      ride("r1", pickup = stop(location = north, open = at(8, 0)), dropOff = stop(location = north))
    val v = route(p, d)().visits().get(0)
    assertEquals(v.arrival(), StopDetails.seconds(day) + leg)
    assertEquals(v.start(), StopDetails.seconds(at(8, 0)))
  }

  test("late minutes are rounded up per stop") {
    // The pickup starts at 08:00 and ends 61 seconds after its window closes: 2 minutes.
    val (p, d) = ride("r1", pickup = stop(open = at(8, 0), close = at(8, 0), service = 61))
    assertEquals(route(p, d)().lateMinutes(), 2L)
  }

  test("minutes over the ride limit are rounded up per ride") {
    val (p, d) =
      ride("r1", pickup = stop(), dropOff = stop(location = north), limit = Duration.ZERO)
    assertEquals(route(p, d)().overLimitMinutes(), (leg + 59) / 60)
  }

  test("minutes over the shift are rounded up") {
    val (p, d) = ride("r1", pickup = stop(open = at(8, 0), service = 1))
    assertEquals(route(p, d)(shiftEnd = at(8, 0)).shiftOverrunMinutes(), 1L)
    assertEquals(route(p, d)(shiftEnd = at(8, 0, 1)).shiftOverrunMinutes(), 0L)
  }

  test("load is counted on every leg, and a seat freed at a drop-off is free again") {
    val (p1, d1) = ride("r1", people = 2)
    val (p2, d2) = ride("r2", people = 2)
    assertEquals(route(p1, p2, d1, d2)(seats = 2).peopleOverSeats(), 2L)
    assertEquals(route(p1, d1, p2, d2)(seats = 2).peopleOverSeats(), 0L)
  }

  test("ride time over the direct travel time is counted per person") {
    // r1 goes north and is carried round by r2's pickup at the depot: its ride is two legs, its direct time one.
    val (p1, d1) = ride("r1", people = 3, pickup = stop(), dropOff = stop(location = north))
    val (p2, d2) = ride("r2", pickup = stop(location = north), dropOff = stop(location = north))
    val r        = route(p1, p2, d1, d2)()
    assertEquals(order(r), List("r1:PICKUP", "r2:PICKUP", "r1:DROP_OFF", "r2:DROP_OFF"))
    assertEquals(r.excessPersonSeconds(), 0L, "r2's pickup is on the way north")
    val (q2, e2) = ride("q2", pickup = stop(location = north), dropOff = stop())
    val back     = route(p1, q2, e2, d1)()
    assertEquals(order(back), List("r1:PICKUP", "q2:PICKUP", "q2:DROP_OFF", "r1:DROP_OFF"))
    assertEquals(back.excessPersonSeconds(), 3 * 2 * leg)
  }

  test("deviation from a preferred time is counted per person, either side") {
    val (p, d) = ride(
      "r1",
      people = 2,
      pickup = stop(open = at(8, 0), preferred = at(8, 10)),
      dropOff = stop(preferred = at(7, 50))
    )
    assertEquals(route(p, d)().deviationPersonSeconds(), 2 * (600L + 600L))
  }

  test("driving and empty driving include the first leg and the return") {
    val (p, d) = ride("r1", pickup = stop(location = north), dropOff = stop())
    val r      = route(p, d)()
    assertEquals(r.drivingSeconds(), 2 * leg)
    assertEquals(r.emptyDrivingSeconds(), leg, "out empty, back aboard, then nothing left to drive")
    assertEquals(r.rides(), 1)
  }

  test("an empty route is not used") {
    val r = route()()
    assert(!r.used())
    assertEquals(r.drivingSeconds(), 0L)
    assertEquals(r.shiftOverrunMinutes(), 0L)
  }
