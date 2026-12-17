package satisfactory.models.dialaride

import java.nio.file.{Files, Path, Paths}
import scala.jdk.CollectionConverters.*

/**
 * Research R10: every scenario of `features/dial-a-ride/` has a test of its name in its feature's
 * suite (an outline: its title, a colon, and the first cell of each example), and every test of
 * those suites names a scenario.
 */
class ScenarioCoverageSuite extends munit.FunSuite:

  private val suites: Map[String, munit.FunSuite] = Map(
    "routes.feature"       -> RoutesSuite(),
    "commitments.feature"  -> CommitmentsSuite(),
    "weights.feature"      -> WeightsSuite(),
    "travel-times.feature" -> TravelTimesSuite(),
    "validation.feature"   -> ValidationSuite()
  )

  private lazy val features: Path =
    Iterator
      .iterate(Paths.get("").toAbsolutePath)(_.getParent)
      .takeWhile(_ != null)
      .map(_.resolve("features/dial-a-ride"))
      .find(Files.isDirectory(_))
      .getOrElse(fail("features/dial-a-ride not found above the working directory"))

  /** The test names a feature file asks for. */
  private def scenarios(file: Path): List[String] =
    val lines   = Files.readAllLines(file).asScala.toList.map(_.trim)
    val names   = List.newBuilder[String]
    var outline = Option.empty[String]
    var header  = false
    lines.foreach { line =>
      if line.startsWith("Scenario Outline:") then
        outline = Some(line.stripPrefix("Scenario Outline:").trim); header = false
      else if line.startsWith("Scenario:") then
        outline = None; names += line.stripPrefix("Scenario:").trim
      else if line.startsWith("Examples:") then header = true
      else if line.startsWith("|") && outline.isDefined then
        if header then header = false
        else names += s"${outline.get}: ${line.split('|').map(_.trim).filter(_.nonEmpty).head}"
    }
    names.result()

  test("every feature file of the model has a suite") {
    val files = Files
      .list(features)
      .iterator()
      .asScala
      .map(_.getFileName.toString)
      .filter(_.endsWith(".feature"))
      .toSet
    assertEquals(files, suites.keySet)
  }

  suites.foreach { (file, suite) =>
    test(s"$file: every scenario has a test of its name, and every test names a scenario") {
      val wanted = scenarios(features.resolve(file))
      assert(wanted.nonEmpty, s"$file has no scenarios")
      val tests = suite.munitTests().map(_.name).toList
      assertEquals(wanted.filterNot(tests.contains), Nil, s"scenarios of $file without a test")
      assertEquals(
        tests.filterNot(wanted.contains),
        Nil,
        s"tests of ${suite.getClass.getSimpleName} naming no scenario"
      )
    }
  }
