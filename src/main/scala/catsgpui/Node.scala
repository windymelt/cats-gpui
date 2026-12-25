package catsgpui

import cats.effect.IO
import fs2.concurrent.Signal

/** A part of a window's UI: an immutable value, made with [[div]], [[text]], [[button]] or [[dynamic]]. */
sealed trait Node

/** A clickable button showing `label`. */
final case class Button private[catsgpui] (
    private[catsgpui] val label: String,
    private[catsgpui] val styles: Seq[Style],
    private[catsgpui] val click: Option[IO[Unit]]
) extends Node:
    /** This button running `action` on each click. A failure is printed on stderr. */
    def onClick(action: IO[Any]): Button = copy(click = Some(action.void))

    def style(added: Style*): Button = copy(styles = styles ++ added)
end Button

private[catsgpui] object Node:
    final case class Div(styles: Seq[Style], children: Seq[Node])      extends Node
    final case class Text(content: Either[String, Signal[IO, String]]) extends Node
    final case class Dynamic[A](signal: Signal[IO, A], render: A => Node) extends Node

/** A flex container, a column unless styled with [[Style.row]]. */
def div(styles: Style*)(children: Node*): Node = Node.Div(styles, children)

def text(content: String): Node = Node.Text(Left(content))

/** Text that follows `content`. */
def text(content: Signal[IO, String]): Node = Node.Text(Right(content))

def button(label: String): Button = Button(label, Nil, None)

/** The view of `signal`'s current value, rebuilt each time the value changes. */
def dynamic[A](signal: Signal[IO, A])(render: A => Node): Node = Node.Dynamic(signal, render)
