package satisfactory.models.dialaride

import com.fasterxml.jackson.databind.JsonNode

import java.time.{Duration, LocalDateTime, ZoneOffset}
import scala.jdk.CollectionConverters.*

/**
 * The rules of a ride plan checked from the input and output JSON alone (research R11, SC-004): no
 * domain class, no constraint, and its own arithmetic and travel time rule. `structure` is what
 * must hold of every solution; `hard` is what must hold of a feasible one.
 */
object RouteCheck:

  final case class Made(
      ride: String,
      kind: String,
      arrival: Long,
      start: Long,
      end: Long,
      loadAfter: Int
  )
  final case class Walked(vehicle: String, stops: List[Made], leave: Long, returned: Long)
  final case class Report(structure: List[String], hard: List[String], routes: List[Walked]):
    def assigned: Set[String] = routes.flatMap(_.stops.map(_.ride)).toSet

  private def secs(t: String): Long = LocalDateTime.parse(t).toEpochSecond(ZoneOffset.UTC)
  private def dur(d: String): Long  = Duration.parse(d).getSeconds
  private def loc(n: JsonNode)      = (n.get(0).asDouble(), n.get(1).asDouble())
  private def arr(n: JsonNode) = if n == null || n.isNull then Nil else n.elements().asScala.toList
  private def text(n: JsonNode, f: String) = Option(n.get(f)).filterNot(_.isNull).map(_.asText())

  /** The estimate, written again: great circle at 50 km/h, whole seconds, nothing to itself. */
  def estimate(a: (Double, Double), b: (Double, Double)): Long =
    if a == b then 0L
    else
      def xyz(p: (Double, Double)) =
        val (la, lo) = (math.toRadians(p._1), math.toRadians(p._2))
        (0.5 * math.cos(la) * math.sin(lo), 0.5 * math.cos(la) * math.cos(lo), 0.5 * math.sin(la))
      val (ax, ay, az) = xyz(a)
      val (bx, by, bz) = xyz(b)
      val d      = math.sqrt((ax - bx) * (ax - bx) + (ay - by) * (ay - by) + (az - bz) * (az - bz))
      val meters = math.round(2 * 6371000 * math.asin(d))
      math.round(meters.toDouble / 50 * 3.6)

  /**
   * The travel time rule: the dataset's own time for exactly that ordered pair, else the estimate.
   */
  def travel(input: JsonNode): ((Double, Double), (Double, Double)) => Long =
    val table = arr(input.get("travelTimes"))
      .map(t => (loc(t.get("from")), loc(t.get("to"))) -> dur(t.get("duration").asText()))
      .toMap
    (a, b) => if a == b then 0L else table.getOrElse((a, b), estimate(a, b))

  def apply(input: JsonNode, output: JsonNode): Report =
    val tt        = travel(input)
    val rides     = arr(input.get("rides")).map(r => r.get("id").asText() -> r).toMap
    val outRides  = arr(output.get("rides")).map(r => r.get("id").asText() -> r).toMap
    val structure = List.newBuilder[String]
    val hard      = List.newBuilder[String]
    val seen      = collection.mutable.Map.empty[String, String]
    val walked = arr(output.get("vehicles")).map { v =>
      val id    = v.get("id").asText()
      val seats = v.get("seats").asInt()
      val depot = loc(v.get("depot"))
      val route = arr(v.get("route")).map(s => (s.get("ride").asText(), s.get("stop").asText()))
      route.groupBy(identity).collect {
        case (s, xs) if xs.size > 1 => structure += s"$id: $s twice"
      }
      route.map(_._1).distinct.foreach { r =>
        if !rides.contains(r) then structure += s"$id: unknown ride $r"
        seen.get(r).foreach(other => structure += s"ride $r on $other and $id")
        seen(r) = id
        val p = route.indexOf((r, "PICKUP"))
        val d = route.indexOf((r, "DROP_OFF"))
        if p < 0 || d < 0 then structure += s"$id: ride $r has one stop"
        else if d < p then structure += s"$id: ride $r dropped off before its pickup"
      }
      var t       = secs(v.get("shiftStart").asText())
      val leave   = t
      var at      = depot
      var load    = 0
      val pickEnd = collection.mutable.Map.empty[String, Long]
      val made = route.filter((r, _) => rides.contains(r)).map { (r, kind) =>
        val ride    = rides(r)
        val stop    = ride.get(if kind == "PICKUP" then "pickup" else "dropOff")
        val here    = loc(stop.get("location"))
        val arrival = t + tt(at, here)
        val start   = math.max(arrival, secs(stop.get("minStartTime").asText()))
        val end     = start + dur(stop.get("serviceDuration").asText())
        val people  = ride.get("people").asInt()
        if end > secs(stop.get("maxEndTime").asText()) then
          hard += s"$id: $r $kind ends after its window"
        if kind == "PICKUP" then
          load += people; pickEnd(r) = end
        else
          load -= people
          text(ride, "rideLimit").foreach { limit =>
            pickEnd
              .get(r)
              .foreach(pe => if start - pe > dur(limit) then hard += s"$id: ride $r over its limit")
          }
        if load > seats then hard += s"$id: $load aboard after $r $kind, $seats seats"
        val out = outRides.get(r).map(_.get(if kind == "PICKUP" then "pickup" else "dropOff"))
        out.flatMap(o => text(o, "arrivalTime")) match
          case Some(a) if secs(a) != arrival =>
            structure += s"$id: $r $kind arrives at $a, recomputed ${LocalDateTime.ofEpochSecond(arrival, 0, ZoneOffset.UTC)}"
          case None => structure += s"$id: $r $kind has no arrival time"
          case _    => ()
        t = end; at = here
        Made(r, kind, arrival, start, end, load)
      }
      val returned = if made.isEmpty then leave else t + tt(at, depot)
      if returned > secs(v.get("shiftEnd").asText()) then hard += s"$id: returns after its shift"
      Walked(id, made, leave, returned)
    }
    outRides.foreach { (r, ride) =>
      val vehicle = text(ride, "vehicle")
      if vehicle != seen.get(r) then
        structure += s"ride $r says vehicle $vehicle, routes say ${seen.get(r)}"
      if vehicle.isEmpty then
        Seq("pickup", "dropOff").foreach(k =>
          if text(ride.get(k), "arrivalTime").isDefined then
            structure += s"unassigned $r has an arrival"
        )
    }
    Report(structure.result(), hard.result(), walked)
