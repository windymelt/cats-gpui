package catsgpui

import cats.effect.IO
import cats.effect.Resource
import cats.effect.unsafe.implicits.global
import scala.concurrent.Await
import scala.concurrent.duration.*

/** A `main` that opens a window showing [[view]] and exits when the window is closed. */
abstract class GpuiApp:
    def title: String = "cats-gpui"
    def width: Int    = 800
    def height: Int   = 600

    /** The window's content. Fibers started in the resource are cancelled when the window closes. */
    def view: Resource[IO, Node]

    // GPUI owns the thread it runs on until the window closes, so the view runs on cats-effect's pool beside it.
    final def main(args: Array[String]): Unit =
        val (renderer, releaseRenderer) = Renderer.resource.allocated.unsafeRunSync()
        Ffi.onClick(renderer.click)
        val app = view
            .flatMap(renderer.show)
            .useForever
            .handleErrorWith(e => IO.consoleForIO.errorln(s"cats-gpui: view failed: $e"))
        val (_, cancel) = app.unsafeToFutureCancelable()
        val started     = Ffi.run(title, width.toFloat, height.toFloat)
        Await.ready(cancel(), 5.seconds)
        releaseRenderer.unsafeRunSync()
        sys.exit(if started then 0 else 1)
    end main
end GpuiApp
