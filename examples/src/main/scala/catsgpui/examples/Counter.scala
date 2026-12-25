package catsgpui.examples

import catsgpui.*
import cats.effect.IO
import cats.effect.Resource
import cats.syntax.all.*
import fs2.concurrent.SignallingRef

object Counter extends GpuiApp:
    override def title  = "counter"
    override def width  = 360
    override def height = 240

    def view: Resource[IO, Node] =
        SignallingRef[IO].of(0).toResource.map { count =>
            div(Style.padding(16), Style.gap(8))(
                text(count.map(n => s"Count: $n")),
                button("+").onClick(count.update(_ + 1))
            )
        }
