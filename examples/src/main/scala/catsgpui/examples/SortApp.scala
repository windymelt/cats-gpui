package catsgpui.examples

import catsgpui.*
import cats.effect.IO
import cats.effect.Resource
import cats.syntax.all.*
import fs2.concurrent.SignallingRef
import scala.concurrent.duration.*
import scala.util.Random

/** Five sorting algorithms racing over the same 1000 items. */
object SortApp extends GpuiApp:

    override def title  = "cats-gpui sort"
    override def width  = 1040
    override def height = 800

    private val itemCount     = 1000
    private val barAreaHeight = 110
    private val frame         = 1.second / 30

    private enum Speed(val label: String, val operationsPerSecond: Int):
        case Slow   extends Speed("遅い", 1_000)
        case Normal extends Speed("普通", 10_000)
        case Fast   extends Speed("速い", 100_000)

    private val idle     = Style.background(Color.rgb(100, 110, 130))
    private val active   = Style.background(Color.rgb(230, 40, 40))
    private val finished = Style.background(Color.rgb(40, 160, 90))
    private val selected = Style.background(Color.rgb(190, 215, 255))

    private val newRace: IO[Race] = IO(Race.of(IArray.from(Random.shuffle((1 to itemCount).toVector))))

    def view: Resource[IO, Node] =
        for
            race  <- Resource.eval(newRace.flatMap(SignallingRef[IO].of(_)))
            speed <- Resource.eval(SignallingRef[IO].of(Speed.Normal))
            _     <- play(race, speed).background
        yield
            val controls = dynamic(speed) { current =>
                val choices = Speed.values.toSeq.map { s =>
                    val choice = button(s.label).onClick(speed.set(s))
                    if s == current then choice.style(selected) else choice
                }
                div(Style.row, Style.gap(8))(
                    (Seq(
                        button("スタート").onClick(race.update(_.start)),
                        button("シャッフル").onClick(newRace.flatMap(race.set))
                    ) ++ choices)*
                )
            }
            val lanes = Algorithm.values.indices.map { index =>
                dynamic(race.map(r => (r.lanes(index), r.rank(r.lanes(index)))))(laneView)
            }
            div(Style.gap(4))((controls +: lanes)*)

    // Operations are budgeted by elapsed time, so a late frame doesn't slow the race down.
    private def play(race: SignallingRef[IO, Race], speed: SignallingRef[IO, Speed]): IO[Unit] =
        def loop(last: FiniteDuration, carried: Double): IO[Unit] =
            for
                _       <- IO.sleep(frame)
                now     <- IO.monotonic
                current <- speed.get
                budget = carried + current.operationsPerSecond * ((now - last).toNanos / 1e9)
                _ <- race.update(r => if r.running then r.advance(budget.toInt) else r)
                _ <- loop(now, budget - budget.toInt)
            yield ()
        IO.monotonic.flatMap(loop(_, 0.0))

    private def laneView(lane: Lane, rank: Int): Node =
        val place  = if lane.finished then s"  $rank 位" else ""
        val marked = lane.active
        div()(
            text(s"${lane.algorithm.label}  比較・読み取り ${lane.comparisons}  書き込み ${lane.writes}$place"),
            div(Style.row, Style.height(barAreaHeight), Style.alignEnd)(
                lane.values.toSeq.zipWithIndex.map { (value, i) =>
                    val color = if lane.finished then finished else if marked(i) then active else idle
                    div(Style.width(1), Style.height(value * barAreaHeight / itemCount.toDouble), color)()
                }*
            )
        )
    end laneView
end SortApp
