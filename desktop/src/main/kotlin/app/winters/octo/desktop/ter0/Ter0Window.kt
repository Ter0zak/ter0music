package app.winters.octo.desktop.ter0

import java.awt.GraphicsEnvironment
import java.awt.Toolkit

// ter0music: the window class KDE matches windows to apps by.
//
// Under X11 / XWayland, Java names the window class after whatever code first
// started the graphics toolkit. Octo starts it from a background thread, so the
// class came out as "java-util-concurrent-ForkJoinWorkerThread" and Plasma's task
// manager could not place the window. Setting it here, before any window opens,
// makes it "ter0music", matching StartupWMClass in ter0music's desktop entry.
//
// Needs the JVM option --add-opens=java.desktop/sun.awt.X11=ALL-UNNAMED
// (desktop/build.gradle.kts). Does nothing headless or on other toolkits.
object Ter0Window {
    fun setClassName(name: String = Brand.ID) {
        if (GraphicsEnvironment.isHeadless()) return
        runCatching {
            val toolkit = Toolkit.getDefaultToolkit()
            if (toolkit.javaClass.name != "sun.awt.X11.XToolkit") return
            val field = toolkit.javaClass.getDeclaredField("awtAppClassName")
            field.isAccessible = true
            field.set(toolkit, name)
        }.onFailure { System.err.println("ter0music: could not set the window class: $it") }
    }
}
