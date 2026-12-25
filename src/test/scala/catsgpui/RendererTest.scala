package catsgpui

import cats.effect.IO
import cats.syntax.all.*
import fs2.concurrent.SignallingRef
import munit.CatsEffectSuite
import scala.concurrent.duration.*

// No window is opened: the shim's tree is built all the same, and its node count shows what is in it.
class RendererTest extends CatsEffectSuite:

    private val nodeCount = IO(Ffi.nodeCount())

    private def eventually(expected: Long): IO[Unit] =
        nodeCount.flatMap(n => if n == expected then IO.unit else IO.sleep(10.millis) >> eventually(expected))
            .timeout(2.seconds)

    test("rebuilding a dynamic region frees the nodes it replaces") {
        SignallingRef[IO].of(3).flatMap { items =>
            val view = dynamic(items)(n => div()(List.fill(n)(text("item"))*))
            Renderer.resource.flatMap(r => r.show(view)).surround {
                // root, region, div and its texts
                nodeCount.flatMap { start =>
                    val outside = start - start.min(6)
                    eventually(outside + 6) >> items.set(5) >> eventually(outside + 8) >> items.set(0) >> eventually(outside + 3)
                }
            }
        }
    }

    test("a click runs the button's action") {
        (SignallingRef[IO].of(0), Renderer.resource.allocated).flatMapN { case (clicks, (renderer, release)) =>
            val view = button("+").onClick(clicks.update(_ + 1))
            // Node ids are sequential: the node created after the root is the button.
            IO(Ffi.nodeCreate(0)).flatMap { before =>
                renderer.show(view).surround {
                    IO(renderer.click(before + 2)) >>
                        clicks.discrete.filter(_ == 1).head.compile.drain.timeout(2.seconds)
                }.guarantee(release)
            }
        }
    }
end RendererTest
