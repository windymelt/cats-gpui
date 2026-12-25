package catsgpui

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.nio.file.StandardCopyOption

/** The shared library in kyo-gpui's jar, copied to the cache directory because it can't be loaded from inside a jar.
  * Adapted from kyo-gpui (Apache-2.0).
  */
private[catsgpui] object NativeLibrary:

    lazy val path: Path =
        val os   = sys.props("os.name").toLowerCase
        val arch = sys.props("os.arch")
        val (platform, file) =
            if os.contains("linux") && arch == "amd64" then ("linux-x86_64", "libkyo_gpui.so")
            else if os.contains("mac") && arch == "aarch64" then ("macos-arm64", "libkyo_gpui.dylib")
            else throw UnsupportedOperationException(s"cats-gpui doesn't run on $os $arch")
        val resource = s"kyo-gpui-native/$platform/$file"
        val loader   = getClass.getClassLoader
        val checksum = loader.getResourceAsStream(s"$resource.sha256")
        val sha      =
            try String(checksum.readAllBytes(), "UTF-8").trim
            finally checksum.close()
        val cache  = sys.env.get("XDG_CACHE_HOME").filter(_.nonEmpty).map(Paths.get(_))
            .getOrElse(Paths.get(sys.props("user.home"), ".cache"))
        val dir    = cache.resolve("cats-gpui").resolve(sha)
        val target = dir.resolve(file)
        if !Files.exists(target) then
            Files.createDirectories(dir)
            val partial = Files.createTempFile(dir, file, ".partial")
            val in      = loader.getResourceAsStream(resource)
            try Files.copy(in, partial, StandardCopyOption.REPLACE_EXISTING)
            finally in.close()
            Files.move(partial, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        end if
        target
    end path
end NativeLibrary
