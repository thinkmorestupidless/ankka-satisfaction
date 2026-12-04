package satisfactory.models.dialaride

import ai.timefold.solver.core.api.score.HardMediumSoftScore
import satisfactory.models.dialaride.Fixtures.*
import satisfactory.models.dialaride.domain.RidePlan

import scala.concurrent.duration.DurationInt
import scala.jdk.CollectionConverters.*

/**
 * features/dial-a-ride/weights.feature: one test per scenario, and per example of an outline (its
 * title, then its first cell). The background's dataset is the LANCHESTER demo: 4 vehicles and 30
 * rides that all fit.
 */
class WeightsSuite extends munit.FunSuite:

  override val munitTimeout = 10.minutes

  private val moves = 5000L
  private def demo  = model.demoData().asScala.find(_.id() == "LANCHESTER").get.input().get()

  /** SC-006: whatever the weights, the constraints' parts of the analysis add up to the score. */
  private def analysed(plan: RidePlan, weights: Map[String, Long]) =
    val analysis = runtime.analyze(plan, weightsOf(weights))
    val sum = analysis
      .constraints()
      .asScala
      .map(c => HardMediumSoftScore.parseScore(c.score()))
      .foldLeft(HardMediumSoftScore.ZERO)(_.add(_))
    assertEquals(
      sum,
      HardMediumSoftScore.parseScore(analysis.score()),
      s"the parts add up, weights $weights"
    )
    analysis

  private def solved(weights: Map[String, Long], seed: Long): RidePlan =
    val plan = solveSteps(demo, weights, moves, seed)
    analysed(plan, weights)
    plan

  private val outline = "raising a soft constraint's weight does not make what it penalises worse"

  for (constraint, kpi) <- Seq(
      "minimizeVehiclesUsed"               -> "vehiclesUsed",
      "minimizeTravelTime"                 -> "totalDrivingTimeSeconds",
      "minimizeRideTimeOverDirect"         -> "totalExcessRideTimeSeconds",
      "minimizeDeviationFromPreferredTime" -> "totalDeviationSeconds"
    )
  do
    test(s"$outline: $constraint") {
      val default = model
        .constraints()
        .asScala
        .find(_.name() == constraint)
        .map(_.defaultWeight())
        .getOrElse(fail(s"no constraint $constraint"))
      val raised = Map(s"${constraint}Weight" -> 10 * default)
      (1L to 10L).foreach { seed =>
        val before = kpis(solved(Map.empty, seed))
        val after  = kpis(solved(raised, seed))
        assert(before.has(kpi), s"no KPI $kpi: $before")
        assert(
          after.get(kpi).asLong() <= before.get(kpi).asLong(),
          s"seed $seed: $kpi ${after.get(kpi)} raised against ${before.get(kpi)}"
        )
      }
    }

  test("a weight of zero disables its constraint") {
    val weights  = Map("minimizeVehiclesUsedWeight" -> 0L)
    val analysis = analysed(solveSteps(demo, weights, moves), weights)
    val part     = analysis.constraints().asScala.find(_.name() == "minimizeVehiclesUsed").get
    assertEquals(HardMediumSoftScore.parseScore(part.score()), HardMediumSoftScore.ZERO)
  }

  test("the parts of a score analysis add up to the score") {
    analysed(solveSteps(demo, Map.empty, moves), Map.empty)
  }

  test("no weight makes a hard constraint worth breaking") {
    val raised = model
      .constraints()
      .asScala
      .filter(_.level().name() == "SOFT")
      .map(c => c.weightField() -> c.defaultWeight() * 1000)
      .toMap
    val plan = solveSteps(demo, raised, moves)
    analysed(plan, raised)
    assert(feasible(plan), runtime.score(plan).score())
  }

  test("a ride with no preferred time is not penalised for when it is made") {
    val (vs, rs) = generated(vehicles = 3, rides = 12, seed = 41L)
    assert(rs.forall(r => r.pickup.preferred.isEmpty && r.dropOff.preferred.isEmpty))
    val plan = solveSteps(dataset(vs, rs), Map.empty, moves)
    val k    = kpis(plan)
    assert(k.has("totalDeviationSeconds"), k.toString)
    assertEquals(k.get("totalDeviationSeconds").asLong(), 0L)
  }
