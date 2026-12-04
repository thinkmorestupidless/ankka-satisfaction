package satisfactory.models.dialaride

import satisfactory.models.dialaride.Fixtures.*
import satisfactory.models.dialaride.domain.{RidePlan, Route}

import scala.concurrent.duration.DurationInt
import scala.jdk.CollectionConverters.*

/**
 * Research R1: Timefold accepts a list of stops whose route is derived, and no state it reaches
 * splits a ride.
 */
class SpikeSuite extends munit.FunSuite:

  override val munitTimeout = 2.minutes

  test(
    "three rides on two vehicles: every best solution is a valid route, and the memo is the route from scratch"
  ) {
    val a = (54.83, -1.75)
    val b = (54.87, -1.70)
    val c = (54.80, -1.66)
    val input = dataset(
      Seq(V("bus-1", seats = 3), V("bus-2", seats = 3)),
      Seq(
        R("r1", S(a, at(8), at(8, 10)), S(b), people = 2),
        R("r2", S(b, at(8), at(9)), S(c), people = 2),
        R("r3", S(c), S(a), people = 3)
      )
    )
    val bests = List.newBuilder[(RidePlan, String)]
    val best = solve(
      problem(input),
      moves = 20000L,
      seed = 7L,
      onBest = p => bests += p -> encode(p).toString
    )
    val all = bests.result() :+ (best -> encode(best).toString)
    assert(all.size > 1, "the solver improved at least once")
    all.foreach { (plan, encoded) =>
      val report = RouteCheck(input, satisfactory.spi.Json.parse(encoded))
      assertEquals(report.structure, Nil, encoded)
      plan.getVehicles.asScala.foreach { v =>
        assertEquals(
          v.route().visits(),
          Route.of(v).visits(),
          s"${v.getId}: the memo is the route from scratch"
        )
      }
    }
    assert(feasible(best), runtime.score(best).score())
    assertEquals(check(input, best).hard, Nil)
    assertEquals(kpis(best).get("unassignedRides").asInt(), 0)
  }
