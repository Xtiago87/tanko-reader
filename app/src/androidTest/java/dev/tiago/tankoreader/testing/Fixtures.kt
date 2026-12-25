package dev.tiago.tankoreader.testing

import androidx.test.platform.app.InstrumentationRegistry
import java.io.File

/** Files of tools/fixtures, packaged as assets of the test APK. */
object Fixtures {
    private val assets get() = InstrumentationRegistry.getInstrumentation().context.assets

    /** Copies the file or folder at [path] (e.g. "Quadrinhos", "caminho.cbz") to [target]. */
    fun copy(path: String, target: File): File {
        val children = assets.list(path).orEmpty()
        if (children.isEmpty()) {
            target.parentFile!!.mkdirs()
            assets.open(path).use { input -> target.outputStream().use { input.copyTo(it) } }
        } else {
            children.forEach { copy("$path/$it", File(target, it)) }
        }
        return target
    }
}
