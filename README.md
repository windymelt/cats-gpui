# cats-gpui

Native desktop windows on [GPUI](https://gpui.rs/) for [cats-effect](https://typelevel.org/cats-effect/) and
[fs2](https://fs2.io/) applications, on the JVM. Tested on Linux x86_64.

It calls the GPUI shared library published inside [kyo-gpui](https://github.com/jamesward/kyo-gpui) 0.0.3
(Apache-2.0); no Rust toolchain or Kyo dependency is needed.

```scala
object Counter extends GpuiApp:
  def view: Resource[IO, Node] =
    SignallingRef[IO].of(0).toResource.map { count =>
      div(Style.padding(16), Style.gap(8))(
        text(count.map(n => s"Count: $n")),
        button("+").onClick(count.update(_ + 1))
      )
    }
```

- Nodes: `div`, `text`, `button`, and `dynamic(signal)(value => node)`, which rebuilds its content.
- Styles: `row`, `column`, `gap`, `padding`, `width`, `height`, `background`, `alignCenter`, `alignEnd`.
- A failing `onClick` action is printed on stderr. Closing the window cancels the view's fibers and exits.

## Examples

```bash
sbt 'examples/runMain catsgpui.examples.Counter'
sbt 'examples/runMain catsgpui.examples.SortApp'
```

## License

Apache-2.0, the same as kyo-gpui. See [LICENSE](LICENSE).
