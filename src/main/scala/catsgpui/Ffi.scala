package catsgpui

import java.lang.foreign.*
import java.lang.foreign.ValueLayout.*
import java.lang.invoke.MethodHandle
import java.lang.invoke.MethodHandles
import java.lang.invoke.MethodType

/** The `kg_*` C functions of kyo-gpui's shim. */
private[catsgpui] object Ffi:

    private val linker      = Linker.nativeLinker()
    private lazy val lookup = SymbolLookup.libraryLookup(NativeLibrary.path, Arena.global())

    private def fn(name: String, result: Option[MemoryLayout], args: MemoryLayout*): MethodHandle =
        val symbol     = lookup.find(name).orElseThrow(() => IllegalStateException(s"the shim has no $name"))
        val descriptor = result.fold(FunctionDescriptor.ofVoid(args*))(r => FunctionDescriptor.of(r, args*))
        linker.downcallHandle(symbol, descriptor)

    private lazy val createH    = fn("kg_node_create", Some(JAVA_LONG), JAVA_INT)
    private lazy val textH      = fn("kg_node_set_text", None, JAVA_LONG, ADDRESS)
    private lazy val appendH    = fn("kg_node_append_child", None, JAVA_LONG, JAVA_LONG)
    private lazy val replaceH   = fn("kg_node_replace_children", None, JAVA_LONG, JAVA_LONG)
    private lazy val freeH      = fn("kg_node_free", None, JAVA_LONG)
    private lazy val listenersH = fn("kg_node_set_listeners", None, JAVA_LONG, JAVA_INT)
    private lazy val countH     = fn("kg_node_count", Some(JAVA_LONG))
    private lazy val rootH      = fn("kg_set_root", None, JAVA_LONG)
    private lazy val styleH     =
        fn("kg_style_set", None, JAVA_LONG, JAVA_INT, JAVA_INT, JAVA_INT, JAVA_FLOAT, JAVA_FLOAT, JAVA_FLOAT, JAVA_FLOAT)
    private lazy val commitH    = fn("kg_commit", None)
    private lazy val callbackH  = fn("kg_set_event_callback", None, ADDRESS)
    private lazy val runH       = fn("kg_run", Some(JAVA_BOOLEAN), ADDRESS, JAVA_FLOAT, JAVA_FLOAT)

    def nodeCreate(kind: Int): Long                       = (createH.invokeExact(kind): Long)
    def appendChild(parent: Long, child: Long): Unit      = (appendH.invokeExact(parent, child): Unit)
    def replaceChildren(target: Long, source: Long): Unit = (replaceH.invokeExact(target, source): Unit)
    def nodeFree(id: Long): Unit                          = (freeH.invokeExact(id): Unit)
    def setListeners(id: Long, mask: Int): Unit           = (listenersH.invokeExact(id, mask): Unit)
    def nodeCount(): Long                                 = (countH.invokeExact(): Long)
    def setRoot(id: Long): Unit                           = (rootH.invokeExact(id): Unit)
    def commit(): Unit                                    = (commitH.invokeExact(): Unit)

    def setStyle(id: Long, state: Int, property: Int, i: Int, a: Float, b: Float, c: Float, d: Float): Unit =
        (styleH.invokeExact(id, state, property, i, a, b, c, d): Unit)

    def setText(id: Long, text: String): Unit =
        val arena = Arena.ofConfined()
        try
            val string = arena.allocateFrom(text)
            (textH.invokeExact(id, string): Unit)
        finally arena.close()

    /** Runs the window on the calling thread until it is closed. Returns false when GPUI fails to start. */
    def run(title: String, width: Float, height: Float): Boolean =
        val string = Arena.global().allocateFrom(title)
        (runH.invokeExact(string, width, height): Boolean)

    @volatile private var clickListener: Long => Unit = _ => ()

    /** The upcall target. An exception escaping it would crash the JVM. */
    def event(node: Long, kind: Int): Unit =
        try if kind == 0 then clickListener(node)
        catch case e: Throwable => System.err.println(s"cats-gpui: event callback failed: $e")

    def onClick(listener: Long => Unit): Unit =
        clickListener = listener
        val target = MethodHandles.lookup().bind(this, "event", MethodType.methodType(classOf[Unit], classOf[Long], classOf[Int]))
        val stub   = linker.upcallStub(target, FunctionDescriptor.ofVoid(JAVA_LONG, JAVA_INT), Arena.global())
        (callbackH.invokeExact(stub): Unit)
end Ffi
