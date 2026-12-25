package catsgpui

import cats.Eq
import cats.effect.IO
import cats.effect.Resource
import cats.effect.std.Dispatcher
import cats.effect.std.NonEmptyHotswap
import cats.syntax.all.*
import fs2.concurrent.Signal
import java.util.concurrent.ConcurrentHashMap

/** Builds [[Node]]s in the shim's retained tree, keeps them up to date and runs their click handlers. */
private[catsgpui] final class Renderer private (dispatcher: Dispatcher[IO]):
    import Renderer.*

    private val handlers = ConcurrentHashMap[Long, IO[Unit]]()

    /** Makes `node` the window's content, live until the resource is released. */
    def show(node: Node): Resource[IO, Unit] =
        Resource.eval(IO {
            val root = Ffi.nodeCreate(Element)
            rootStyle.foreach(style(root, _))
            root
        }).flatMap(root => render(node, root).evalTap(_ => IO { Ffi.setRoot(root); Ffi.commit() }))

    /** The shim's click callback. It is called on the GPUI thread, so it only starts the handler. */
    def click(node: Long): Unit =
        Option(handlers.get(node)).foreach(h => dispatcher.unsafeRunAndForget(report("event handler")(h)))

    private def render(node: Node, parent: Long): Resource[IO, Unit] =
        node match
            case Node.Div(styles, children) =>
                container(parent, styles).flatMap(id => renderAll(children, id))
            case Node.Text(Left(value)) =>
                Resource.eval(appendText(parent, value).void)
            case Node.Text(Right(signal)) =>
                Resource.eval(appendText(parent, "")).flatMap { id =>
                    follow(signal)(_.evalMap(value => IO { Ffi.setText(id, value); Ffi.commit() }))
                }
            case Button(label, styles, onClick) =>
                container(parent, buttonStyle ++ styles).flatMap { id =>
                    Resource.eval(appendText(id, label)) *> onClick.fold(Resource.unit[IO])(listen(id, _))
                }
            case d: Node.Dynamic[a] =>
                container(parent, Nil).flatMap { id =>
                    NonEmptyHotswap.empty[IO, Unit].flatMap { current =>
                        follow(d.signal)(_.evalMap(value => current.swap(replace(id, d.render(value)).map(Some(_)))))
                    }
                }

    private def renderAll(nodes: Seq[Node], parent: Long): Resource[IO, Unit] =
        nodes.foldLeft(Resource.unit[IO])((done, node) => done *> render(node, parent))

    // Renders into a detached node and swaps the result in at once, so a frame never shows it half-built.
    private def replace(target: Long, node: Node): Resource[IO, Unit] =
        Resource.make(IO(Ffi.nodeCreate(Element)))(staging => IO(Ffi.nodeFree(staging))).flatMap { staging =>
            render(node, staging).evalTap(_ => IO { Ffi.replaceChildren(target, staging); Ffi.commit() })
        }

    private def container(parent: Long, styles: Seq[Style]): Resource[IO, Long] =
        Resource.eval(IO {
            val id = Ffi.nodeCreate(Element)
            (containerStyle ++ styles).foreach(style(id, _))
            Ffi.appendChild(parent, id)
            id
        })

    private def appendText(parent: Long, value: String): IO[Long] =
        IO {
            val id = Ffi.nodeCreate(TextNode)
            Ffi.setText(id, value)
            Ffi.appendChild(parent, id)
            id
        }

    private def listen(id: Long, action: IO[Unit]): Resource[IO, Unit] =
        Resource.make(IO {
            handlers.put(id, action)
            Ffi.setListeners(id, ListenClick)
        })(_ => IO(handlers.remove(id)).void)

    /** Runs `use` over the distinct values of `signal` in the background. */
    private def follow[A](signal: Signal[IO, A])(use: fs2.Stream[IO, A] => fs2.Stream[IO, Unit]): Resource[IO, Unit] =
        report("update")(use(signal.discrete.changes(using Eq.fromUniversalEquals[A])).compile.drain).background.void

    private def style(id: Long, s: Style): Unit = Ffi.setStyle(id, BaseState, s.property, s.i, s.a, s.b, s.c, s.d)
end Renderer

private[catsgpui] object Renderer:

    def resource: Resource[IO, Renderer] = Dispatcher.parallel[IO].map(Renderer(_))

    // Codes of the shim.
    private val Element     = 0
    private val TextNode    = 1
    private val ListenClick = 1
    private val BaseState   = 0
    private val HoverState  = 1

    private def report(what: String)(io: IO[Unit]): IO[Unit] =
        io.handleErrorWith(e => IO.consoleForIO.errorln(s"cats-gpui: $what failed: $e"))

    private val containerStyle: Seq[Style] = Seq(Style.flex, Style.column)

    private val rootStyle: Seq[Style] =
        Seq(
            Style.flex,
            Style.column,
            Style.padding(8),
            Style.background(Color.rgb(255, 255, 255))
        )

    private val buttonStyle: Seq[Style] =
        Seq(Style.flex, Style.row, Style.alignCenter, Style.padding(6), Style.background(Color.rgb(226, 226, 232)))
end Renderer
