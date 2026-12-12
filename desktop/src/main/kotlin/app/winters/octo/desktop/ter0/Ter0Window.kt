package app.winters.octo.desktop.ter0

import javax.swing.SwingUtilities
import java.awt.event.MouseEvent
import java.awt.MouseInfo
import java.awt.EventQueue
import com.sun.jna.Pointer
import com.sun.jna.NativeLong
import com.sun.jna.Native
import com.sun.jna.Memory
import com.sun.jna.Library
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

    // _NET_WM_MOVERESIZE directions: the eight edges and corners, and a move.
    const val MOVE = 8

    // The direction for an edge or corner: `dx`/`dy` -1 the left or top, 1
    // the right or bottom, 0 neither.
    fun direction(dx: Int, dy: Int): Int = when {
        dx < 0 && dy < 0 -> 0
        dx == 0 && dy < 0 -> 1
        dx > 0 && dy < 0 -> 2
        dx > 0 && dy == 0 -> 3
        dx > 0 && dy > 0 -> 4
        dx == 0 && dy > 0 -> 5
        dx < 0 && dy > 0 -> 6
        else -> 7
    }

    // Hands a drag of the title bar (MOVE) or of an edge to the window
    // manager, as KDE and GTK apps do, so KWin moves or resizes the window
    // itself: quick tiling at the screen's sides, maximize at its top, its
    // snapping and previews. Octo moved the window by hand, which KWin can't
    // tell from a program moving it. False when it can't (not X11), so
    // Octo's own move goes on.
    fun startManagerMoveResize(window: Window, direction: Int): Boolean = runCatching {
        if (Toolkit.getDefaultToolkit().javaClass.name != "sun.awt.X11.XToolkit") return false
        val pointer = MouseInfo.getPointerInfo()?.location ?: return false
        val xid = clientWindow(window) ?: return false
        val sunToolkit = Class.forName("sun.awt.SunToolkit")
        val display = Pointer(Class.forName("sun.awt.X11.XToolkit").getMethod("getDisplay").invoke(null) as Long)
        sunToolkit.getMethod("awtLock").invoke(null)
        try {
            val x = Xlib.it
            val root = x.XDefaultRootWindow(display)
            val atom = x.XInternAtom(display, "_NET_WM_MOVERESIZE", false)
            // The button press's implicit grab goes, so the manager can take the pointer.
            x.XUngrabPointer(display, NativeLong(0))
            val event = Memory(192).apply { clear() }
            event.setInt(0, 33) // ClientMessage
            event.setInt(16, 1) // send_event
            event.setPointer(24, display)
            event.setNativeLong(32, NativeLong(xid))
            event.setNativeLong(40, atom)
            event.setInt(48, 32) // format
            event.setNativeLong(56, NativeLong(pointer.x.toLong()))
            event.setNativeLong(64, NativeLong(pointer.y.toLong()))
            event.setNativeLong(72, NativeLong(direction.toLong()))
            event.setNativeLong(80, NativeLong(1)) // the left button
            event.setNativeLong(88, NativeLong(1)) // from an application
            // SubstructureRedirectMask | SubstructureNotifyMask
            x.XSendEvent(display, root, false, NativeLong(0x180000), event)
            x.XFlush(display)
        } finally {
            sunToolkit.getMethod("awtUnlock").invoke(null)
        }
        releaseLater(window, pointer)
        true
    }.getOrElse {
        System.err.println("ter0music: could not hand the drag to the window manager: $it")
        false
    }

    // The window manager has the pointer now, so the app never hears the
    // button come up; it is told here, so nothing stays held.
    private fun releaseLater(window: Window, screen: java.awt.Point) {
        EventQueue.invokeLater {
            runCatching {
                val at = java.awt.Point(screen).also { SwingUtilities.convertPointFromScreen(it, window) }
                val target = SwingUtilities.getDeepestComponentAt(window, at.x, at.y) ?: window
                val local = SwingUtilities.convertPoint(window, at, target)
                target.dispatchEvent(
                    MouseEvent(target, MouseEvent.MOUSE_RELEASED, System.currentTimeMillis(), 0, local.x, local.y, screen.x, screen.y, 1, false, MouseEvent.BUTTON1),
                )
            }
        }
    }

    // The X window the window manager manages for `window` (its shell).
    private fun clientWindow(window: Window): Long? {
        val accessorType = Class.forName("sun.awt.AWTAccessor\$ComponentAccessor")
        val accessor = Class.forName("sun.awt.AWTAccessor").getMethod("getComponentAccessor").invoke(null)
        val peer = accessorType.getMethod("getPeer", java.awt.Component::class.java).invoke(accessor, window) ?: return null
        return (Class.forName("sun.awt.X11.XBaseWindow").getMethod("getWindow").invoke(peer) as Long).takeIf { it != 0L }
    }

    @Suppress("FunctionName")
    private interface Xlib : Library {
        fun XDefaultRootWindow(display: Pointer): NativeLong

        fun XInternAtom(display: Pointer, name: String, onlyIfExists: Boolean): NativeLong

        fun XUngrabPointer(display: Pointer, time: NativeLong): Int

        fun XSendEvent(display: Pointer, window: NativeLong, propagate: Boolean, mask: NativeLong, event: Pointer): Int

        fun XFlush(display: Pointer): Int

        companion object {
            val it: Xlib by lazy { Native.load("X11", Xlib::class.java) }
        }
    }
}
