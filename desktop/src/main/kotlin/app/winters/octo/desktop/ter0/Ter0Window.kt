package app.winters.octo.desktop.ter0

import java.awt.Frame
import java.awt.GraphicsEnvironment
import java.awt.Toolkit
import java.awt.Window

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

    // On X11 / XWayland (Plasma), Octo's maximize button sized the window to
    // the screen less its panels itself, but Java reads no panels there
    // (screen insets of 0), so the window went under the panel. Here the
    // window manager maximizes instead, as Meta+Shift+Up does, and keeps the
    // panels clear. False elsewhere: Octo's own fill stays.
    fun managerMaximizes(window: Window): Boolean =
        window is Frame && Toolkit.getDefaultToolkit().javaClass.name == "sun.awt.X11.XToolkit" &&
            Toolkit.getDefaultToolkit().isFrameStateSupported(Frame.MAXIMIZED_BOTH)

    // Asks the window manager to maximize `window` or bring it back.
    fun setMaximized(window: Window, on: Boolean) {
        val frame = window as? Frame ?: return
        frame.extendedState = if (on) frame.extendedState or Frame.MAXIMIZED_BOTH else frame.extendedState and Frame.MAXIMIZED_BOTH.inv()
    }

    // Calls `changed` when the window manager maximizes the window or
    // brings it back (the button, a shortcut, a double click, a drag).
    fun followMaximized(window: Window, changed: (Boolean) -> Unit) {
        window.addWindowStateListener { e -> changed(e.newState and Frame.MAXIMIZED_BOTH == Frame.MAXIMIZED_BOTH) }
    }
}
