package catsgpui

/** A color, as `0xRRGGBBAA`. */
final case class Color private (rgba: Int)

object Color:
    def rgb(red: Int, green: Int, blue: Int): Color =
        def channel(v: Int) = v.max(0).min(255)
        Color((channel(red) << 24) | (channel(green) << 16) | (channel(blue) << 8) | 0xff)

/** One style property of a `div` or a `button`. Lengths are in pixels. */
final case class Style private (
    private[catsgpui] val property: Int,
    private[catsgpui] val i: Int = 0,
    private[catsgpui] val a: Float = 0,
    private[catsgpui] val b: Float = 0,
    private[catsgpui] val c: Float = 0,
    private[catsgpui] val d: Float = 0
)

object Style:
    // Property codes of the shim's kg_style_set.
    private val Background    = 1
    private val Padding       = 3
    private val Gap           = 5
    private val Display       = 24
    private val FlexDirection = 6
    private val AlignItems    = 7
    private val Width         = 9
    private val Height        = 10

    // GPUI ignores direction, gap and alignment unless the element is a flex container.
    private[catsgpui] val flex: Style = Style(Display)

    val row: Style         = Style(FlexDirection, i = 0)
    val column: Style      = Style(FlexDirection, i = 1)
    val alignCenter: Style = Style(AlignItems, i = 1)
    val alignEnd: Style    = Style(AlignItems, i = 2)

    def gap(px: Double): Style             = Style(Gap, a = px.toFloat)
    def padding(px: Double): Style         = Style(Padding, a = px.toFloat, b = px.toFloat, c = px.toFloat, d = px.toFloat)
    def width(px: Double): Style           = Style(Width, a = px.toFloat)
    def height(px: Double): Style          = Style(Height, a = px.toFloat)
    def background(color: Color): Style    = Style(Background, i = color.rgba)
end Style
