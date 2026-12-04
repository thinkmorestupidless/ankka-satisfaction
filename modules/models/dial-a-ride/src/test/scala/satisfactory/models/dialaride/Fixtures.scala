package satisfactory.models.dialaride

import ai.timefold.solver.core.api.solver.SolverFactory
import ai.timefold.solver.core.api.solver.event.BestSolutionChangedEvent
import ai.timefold.solver.core.config.solver.EnvironmentMode
import ai.timefold.solver.core.config.solver.termination.TerminationConfig
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.node.{ArrayNode, ObjectNode}
import satisfactory.models.dialaride.domain.RidePlan
import satisfactory.spi.{Json, ModelRuntime}

import java.time.{Duration, LocalDateTime}
import scala.jdk.CollectionConverters.*
import scala.util.Random

/**
 * Datasets by builder, and solving that ends on a count of moves evaluated with a fixed seed
 * (research R9). Not a step count: under the model's value tabu a small dataset can reach steps
 * that accept no move, and those are not counted.
 */
object Fixtures:

  val model   = DialARide.V1
  val runtime = ModelRuntime.of(model)
  val day     = LocalDateTime.of(2026, 12, 7, 0, 0)

  def at(hh: Int, mm: Int = 0): LocalDateTime = day.plusHours(hh).plusMinutes(mm)

  /**
   * One minibus of 4 seats and two rides of 4 people: the second is collected after the first is
   * set down.
   */
  val seatsInput: String = """{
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
    }"""

  // ── Builders ──────────────────────────────────────────────────────────────────────────────────

  type Loc = (Double, Double)
  val lanchester: Loc = (54.8215, -1.7445)

  final case class V(
      id: String,
      seats: Int = 8,
      depot: Loc = lanchester,
      shiftStart: LocalDateTime = at(6),
      shiftEnd: LocalDateTime = at(20),
      route: List[(String, String)] = Nil
  )
  final case class S(
      location: Loc,
      open: LocalDateTime = at(6),
      close: LocalDateTime = at(20),
      service: Duration = Duration.ofMinutes(1),
      preferred: Option[LocalDateTime] = None
  )
  final case class R(
      id: String,
      pickup: S,
      dropOff: S,
      people: Int = 1,
      limit: Option[Duration] = None,
      committed: Boolean = false,
      pinned: Boolean = false,
      pinnedVehicle: Option[String] = None
  )
  final case class TT(from: Loc, to: Loc, duration: Duration)

  private def loc(l: Loc): ArrayNode = Json.MAPPER.createArrayNode().add(l._1).add(l._2)

  private def stop(s: S): ObjectNode =
    val n = Json.`object`()
    n.set[JsonNode]("location", loc(s.location))
    n.put("minStartTime", s.open.toString)
    n.put("maxEndTime", s.close.toString)
    n.put("serviceDuration", s.service.toString)
    s.preferred.foreach(p => n.put("preferredTime", p.toString))
    n

  def dataset(vehicles: Seq[V], rides: Seq[R], travelTimes: Seq[TT] = Nil): JsonNode =
    val root = Json.`object`()
    val vs   = root.putArray("vehicles")
    vehicles.foreach { v =>
      val n = vs.addObject()
      n.put("id", v.id).put("seats", v.seats)
      n.set[JsonNode]("depot", loc(v.depot))
      n.put("shiftStart", v.shiftStart.toString).put("shiftEnd", v.shiftEnd.toString)
      val route = n.putArray("route")
      v.route.foreach((r, s) => route.addObject().put("ride", r).put("stop", s))
    }
    val rs = root.putArray("rides")
    rides.foreach { r =>
      val n = rs.addObject()
      n.put("id", r.id).put("people", r.people)
      n.set[JsonNode]("pickup", stop(r.pickup))
      n.set[JsonNode]("dropOff", stop(r.dropOff))
      r.limit.foreach(l => n.put("rideLimit", l.toString))
      if r.committed then n.put("committed", true)
      if r.pinned then n.put("pinned", true)
      r.pinnedVehicle.foreach(p => n.put("pinnedVehicle", p))
    }
    if travelTimes.nonEmpty then
      val ts = root.putArray("travelTimes")
      travelTimes.foreach { t =>
        val n = ts.addObject()
        n.set[JsonNode]("from", loc(t.from))
        n.set[JsonNode]("to", loc(t.to))
        n.put("duration", t.duration.toString)
      }
    root

  /**
   * Rides that all fit: places within a few kilometres of Lanchester, a pickup window of 30 minutes
   * in the day, a drop-off window an hour wider, shifts of fourteen hours.
   */
  def generated(
      vehicles: Int,
      rides: Int,
      seed: Long,
      idPrefix: String = "r",
      from: Int = 7,
      to: Int = 17
  ): (Seq[V], Seq[R]) =
    val random       = Random(seed)
    def place(): Loc = (54.78 + random.nextDouble() * 0.10, -1.82 + random.nextDouble() * 0.16)
    val vs           = (1 to vehicles).map(i => V(s"bus-$i"))
    val rs = (1 to rides).map { i =>
      val open = at(from).plusMinutes(random.nextInt((to - from) * 60))
      R(
        s"$idPrefix$i",
        pickup = S(place(), open, open.plusMinutes(30)),
        dropOff = S(place(), open, open.plusMinutes(90)),
        people = 1 + random.nextInt(3)
      )
    }
    (vs, rs)

  // ── Solving ───────────────────────────────────────────────────────────────────────────────────

  def weightsOf(weights: Map[String, Long]): java.util.Map[String, java.lang.Long] =
    weights.map((k, v) => k -> java.lang.Long.valueOf(v)).asJava

  def problem(input: JsonNode, weights: Map[String, Long] = Map.empty): RidePlan =
    runtime.problem(input, weightsOf(weights)).asInstanceOf[RidePlan]

  /** A first solve: `runtime.problem`, then a solver of its own that stops after `moves` moves. */
  def solveSteps(
      input: JsonNode,
      weights: Map[String, Long] = Map.empty,
      moves: Long = 20000L,
      seed: Long = 1L
  ): RidePlan =
    solve(problem(input, weights), moves, seed)

  /**
   * A continuation: `runtime.solution`, so each ride remembers its vehicle, then as `solveSteps`.
   */
  def continueSteps(
      output: JsonNode,
      weights: Map[String, Long] = Map.empty,
      moves: Long = 20000L,
      seed: Long = 1L
  ): RidePlan =
    solve(runtime.solution(output, weightsOf(weights)).asInstanceOf[RidePlan], moves, seed)

  def solve(
      problem: RidePlan,
      moves: Long,
      seed: Long,
      mode: EnvironmentMode = EnvironmentMode.FULL_ASSERT,
      onBest: RidePlan => Unit = _ => ()
  ): RidePlan =
    val config = model
      .baseConfig()
      .withRandomSeed(seed)
      .withEnvironmentMode(mode)
      .withTerminationConfig(TerminationConfig().withMoveCountLimit(moves))
    val solver = SolverFactory.create[RidePlan](config).buildSolver()
    solver.addEventListener((e: BestSolutionChangedEvent[RidePlan]) => onBest(e.getNewBestSolution))
    solver.solve(problem)

  /**
   * A solve for a wall-clock time, as a request would ask: only the scenarios and measures about
   * time use it.
   */
  def solveFor(
      input: JsonNode,
      limit: Duration,
      weights: Map[String, Long] = Map.empty,
      seed: Long = 0L,
      continuation: Boolean = false
  ): RidePlan =
    val config = model
      .baseConfig()
      .withRandomSeed(seed)
      .withTerminationConfig(TerminationConfig().withSpentLimit(limit))
    val start =
      if continuation then runtime.solution(input, weightsOf(weights)).asInstanceOf[RidePlan]
      else problem(input, weights)
    SolverFactory.create[RidePlan](config).buildSolver().solve(start)

  // ── Reading a solution ────────────────────────────────────────────────────────────────────────

  def encode(plan: RidePlan): JsonNode = model.encodeSolution(plan)
  def kpis(plan: RidePlan): JsonNode   = model.kpis(plan)
  def feasible(plan: RidePlan): Boolean =
    runtime.score(plan).feasible()
  def check(input: JsonNode, plan: RidePlan): RouteCheck.Report = RouteCheck(input, encode(plan))
