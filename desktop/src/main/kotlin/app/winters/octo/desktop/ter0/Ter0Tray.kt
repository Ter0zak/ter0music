package app.winters.octo.desktop.ter0

import app.winters.octo.design.ter0.ter0Words
import app.winters.octo.desktop.system.TrayAction
import app.winters.octo.desktop.system.TrayEntry
import app.winters.octo.desktop.system.TrayHost
import org.freedesktop.dbus.DBusPath
import org.freedesktop.dbus.Struct
import org.freedesktop.dbus.Tuple
import org.freedesktop.dbus.annotations.DBusInterfaceName
import org.freedesktop.dbus.annotations.Position
import org.freedesktop.dbus.connections.impl.DBusConnection
import org.freedesktop.dbus.connections.impl.DBusConnectionBuilder
import org.freedesktop.dbus.interfaces.DBus
import org.freedesktop.dbus.interfaces.DBusInterface
import org.freedesktop.dbus.interfaces.Properties
import org.freedesktop.dbus.messages.DBusSignal
import org.freedesktop.dbus.types.UInt32
import org.freedesktop.dbus.types.Variant
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.ImageInfo
import java.awt.EventQueue
import java.awt.Image
import java.io.File

// ter0music's tray icon on Linux: a StatusNotifierItem with a dbusmenu menu,
// the D-Bus tray that KDE Plasma (and GNOME's AppIndicator extension) show
// natively. Octo's AWT tray goes through XEmbed and xembedsniproxy on
// Wayland, which loses the right-click menu and the icon's transparency.
//
// Specs: freedesktop.org StatusNotifierItem, and libdbusmenu's
// com.canonical.dbusmenu (version 3).

// What KeptTray (system/Tray.kt) drives: Octo's AwtTray or this one.
interface ShownTray : TrayHost {
    // Passes on the system's word that its tray is there (true) or gone.
    fun listen(heard: (Boolean) -> Unit)

    // What the icon shows: Octo's picture, tooltip and menu.
    fun show(image: Image, tooltip: String, entries: List<TrayEntry>)
}

@DBusInterfaceName("org.kde.StatusNotifierItem")
@Suppress("FunctionName")
interface StatusNotifierItem : DBusInterface {
    fun Activate(x: Int, y: Int)

    fun SecondaryActivate(x: Int, y: Int)

    fun ContextMenu(x: Int, y: Int)

    fun Scroll(delta: Int, orientation: String)

    class NewIcon(path: String) : DBusSignal(path)

    class NewToolTip(path: String) : DBusSignal(path)

    class NewTitle(path: String) : DBusSignal(path)
}

@DBusInterfaceName("org.kde.StatusNotifierWatcher")
@Suppress("FunctionName")
interface StatusNotifierWatcher : DBusInterface {
    fun RegisterStatusNotifierItem(service: String)
}

@DBusInterfaceName("com.canonical.dbusmenu")
@Suppress("FunctionName")
interface DbusMenu : DBusInterface {
    fun GetLayout(parentId: Int, recursionDepth: Int, propertyNames: List<String>): Two<UInt32, MenuNode>

    fun GetGroupProperties(ids: List<Int>, propertyNames: List<String>): List<MenuProps>

    fun GetProperty(id: Int, name: String): Variant<*>

    fun Event(id: Int, eventId: String, data: Variant<*>, timestamp: UInt32)

    fun EventGroup(events: List<MenuEvent>): List<Int>

    fun AboutToShow(id: Int): Boolean

    fun AboutToShowGroup(ids: List<Int>): Two<List<Int>, List<Int>>

    class LayoutUpdated(path: String, val revision: UInt32, val parent: Int) : DBusSignal(path, revision, parent)
}

// D-Bus shapes: a two-value reply, a menu item with its children (ia{sv}av),
// an item's properties (ia{sv}), a menu event (isvu) and an icon (iiay).
class Two<A, B>(@field:Position(0) val first: A, @field:Position(1) val second: B) : Tuple()

class MenuNode(
    @field:Position(0) val id: Int,
    @field:Position(1) val props: Map<String, Variant<*>>,
    @field:Position(2) val children: List<Variant<*>>,
) : Struct()

class MenuProps(@field:Position(0) val id: Int, @field:Position(1) val props: Map<String, Variant<*>>) : Struct()

class MenuEvent(
    @field:Position(0) val id: Int,
    @field:Position(1) val eventId: String,
    @field:Position(2) val data: Variant<*>,
    @field:Position(3) val timestamp: UInt32,
) : Struct()

class Pixmap(@field:Position(0) val width: Int, @field:Position(1) val height: Int, @field:Position(2) val argb: ByteArray) : Struct()

class ToolTip(
    @field:Position(0) val iconName: String,
    @field:Position(1) val pixmaps: List<Pixmap>,
    @field:Position(2) val title: String,
    @field:Position(3) val text: String,
) : Struct()

// One line of ter0music's tray menu.
sealed interface TrayLine {
    data class Heading(val label: String) : TrayLine

    data class Act(val label: String, val icon: String, val enabled: Boolean, val action: TrayAction?) : TrayLine

    data object Divider : TrayLine
}

// Octo's tray entries as ter0music's menu: the song, the transport, Open
// ter0music, the mini player, then Restart and Quit. `canRestart` is false
// where there is no installed launcher to start again (a Gradle run).
fun ter0TrayMenu(entries: List<TrayEntry>, canRestart: Boolean): List<TrayLine> = entries.flatMap { entry ->
    when (entry) {
        is TrayEntry.Heading -> listOf(TrayLine.Heading(entry.text))
        TrayEntry.Divider -> listOf(TrayLine.Divider)
        is TrayEntry.Action -> when (entry.action) {
            TrayAction.PlayPause -> listOf(
                TrayLine.Act(entry.label, if (entry.label == "Pause") "media-playback-pause" else "media-playback-start", entry.enabled, entry.action),
            )
            TrayAction.Next -> listOf(TrayLine.Act(entry.label, "media-skip-forward", entry.enabled, entry.action))
            TrayAction.Previous -> listOf(TrayLine.Act(entry.label, "media-skip-backward", entry.enabled, entry.action))
            TrayAction.ShowWindow -> listOf(TrayLine.Act("Open ${Brand.NAME}", "window", entry.enabled, entry.action))
            TrayAction.MiniPlayer -> listOf(TrayLine.Act(entry.label, "view-restore", entry.enabled, entry.action))
            TrayAction.Quit -> listOf(
                TrayLine.Act("Restart", "view-refresh", canRestart, null),
                TrayLine.Act("Quit", "application-exit", entry.enabled, entry.action),
            )
        }
    }
}

// The tooltip's second line: what plays, or the library read, without the
// app name Octo puts in front.
fun trayToolTipText(tooltip: String): String = ter0Words(tooltip).replace(AppNameFirst, "").trim()

private val AppNameFirst = Regex("""^(Octo|ter0music)(:|$)""")

// Starting ter0music again: a small shell waits for this process to end, then
// runs the same launcher with the same environment (so a sandboxed run stays
// sandboxed). Only for an installed or built app, which jpackage names.
object Ter0Restart {
    fun launcher(path: String? = System.getProperty("jpackage.app-path")): String? =
        path?.takeIf { File(it).canExecute() }

    // Sets up the new start; the caller then quits. False when it can't.
    fun afterExit(): Boolean = runCatching {
        val app = launcher() ?: return false
        val pid = ProcessHandle.current().pid().toString()
        val wait = "while kill -0 \"\$0\" 2>/dev/null; do sleep 0.2; done; exec \"\$1\""
        val setsid = File("/usr/bin/setsid").takeIf { it.canExecute() }?.path
        ProcessBuilder(listOfNotNull(setsid, "sh", "-c", wait, pid, app)).inheritIO().start()
        true
    }.getOrElse {
        System.err.println("ter0music: could not restart: $it")
        false
    }
}

class Ter0Tray private constructor(
    private val bus: DBusConnection,
    private val onAction: (TrayAction) -> Unit,
    private val onClick: () -> Unit,
    private val onScroll: (Float) -> Unit,
    private val onRestart: () -> Unit,
) : ShownTray {
    companion object {
        private const val WATCHER = "org.kde.StatusNotifierWatcher"
        private const val ITEM_PATH = "/StatusNotifierItem"
        private const val MENU_PATH = "/MenuBar"
        private const val ITEM = "org.kde.StatusNotifierItem"
        private const val MENU = "com.canonical.dbusmenu"

        // Volume change for one notch of the wheel (Qt's 120).
        private const val VOLUME_STEP = 0.05f

        // ter0music's tray on the session bus, or null when there is no
        // StatusNotifierItem host (then Octo's AWT tray is used).
        fun forLinux(
            onAction: (TrayAction) -> Unit,
            onClick: () -> Unit,
            onScroll: (Float) -> Unit,
            onRestart: () -> Unit,
        ): Ter0Tray? = runCatching {
            val bus = DBusConnectionBuilder.forSessionBus().withShared(false).build()
            if (!watcherThere(bus)) {
                bus.close()
                null
            } else {
                Ter0Tray(bus, onAction, onClick, onScroll, onRestart)
            }
        }.onFailure { System.err.println("ter0music: no D-Bus tray, using the old one: $it") }.getOrNull()

        private fun watcherThere(bus: DBusConnection): Boolean =
            bus.getRemoteObject("org.freedesktop.DBus", "/org/freedesktop/DBus", DBus::class.java).NameHasOwner(WATCHER)

        // Octo's own tray picture as a pixmap, should ter0music's mark not draw.
        fun awtPixmap(image: Image): Pixmap? = runCatching {
            val w = image.getWidth(null).takeIf { it > 0 } ?: return@runCatching null
            val h = image.getHeight(null).takeIf { it > 0 } ?: return@runCatching null
            val copy = java.awt.image.BufferedImage(w, h, java.awt.image.BufferedImage.TYPE_INT_ARGB)
            copy.createGraphics().apply { drawImage(image, 0, 0, null); dispose() }
            val out = java.nio.ByteBuffer.allocate(w * h * 4)
            copy.getRGB(0, 0, w, h, null, 0, w).forEach(out::putInt)
            Pixmap(w, h, out.array())
        }.getOrNull()

        private fun onUi(call: () -> Unit) = EventQueue.invokeLater { runCatching(call).onFailure { System.err.println("ter0music tray: $it") } }

        // The icon's pixels as StatusNotifierItem wants them: ARGB, one byte
        // each, in network order, unpremultiplied. Drawn from ter0music's mark
        // so it stays sharp at each size the panel asks for.
        fun pixmaps(sizes: List<Int> = listOf(16, 22, 24, 32, 48, 64, 128)): List<Pixmap> = sizes.mapNotNull { size ->
            runCatching {
                val bitmap = Bitmap().apply { allocPixels(ImageInfo.makeN32Premul(size, size)) }
                bitmap.erase(0)
                if (!Ter0Icon.drawMark(Canvas(bitmap), size.toFloat(), 0.94f)) return@runCatching null
                val rgba = bitmap.readPixels(ImageInfo(size, size, ColorType.RGBA_8888, ColorAlphaType.UNPREMUL), size * 4, 0, 0) ?: return@runCatching null
                val argb = ByteArray(rgba.size)
                for (i in 0 until size * size) {
                    argb[i * 4] = rgba[i * 4 + 3]
                    argb[i * 4 + 1] = rgba[i * 4]
                    argb[i * 4 + 2] = rgba[i * 4 + 1]
                    argb[i * 4 + 3] = rgba[i * 4 + 2]
                }
                bitmap.close()
                Pixmap(size, size, argb)
            }.getOrNull()
        }
    }

    private val service = "org.kde.StatusNotifierItem-${ProcessHandle.current().pid()}-1"
    private val canRestart = Ter0Restart.launcher() != null
    @Volatile private var picture: Image? = null
    private val icons: List<Pixmap> by lazy { pixmaps().ifEmpty { listOfNotNull(picture?.let(::awtPixmap)) } }

    @Volatile private var lines: List<TrayLine> = emptyList()
    @Volatile private var tipText = ""
    @Volatile private var revision = 1
    private var exported = false
    private var named = false

    private val item = Item()
    private val menu = Menu()

    override fun listen(heard: (Boolean) -> Unit) {
        runCatching {
            bus.addSigHandler(DBus.NameOwnerChanged::class.java) { signal ->
                if (signal.name == WATCHER) heard(signal.newOwner.isNotEmpty())
            }
        }
    }

    override fun show(image: Image, tooltip: String, entries: List<TrayEntry>) {
        picture = image
        val newLines = ter0TrayMenu(entries, canRestart)
        val newTip = trayToolTipText(tooltip)
        if (newLines != lines) {
            lines = newLines
            revision++
            if (exported) runCatching { bus.sendMessage(DbusMenu.LayoutUpdated(MENU_PATH, UInt32(revision.toLong()), 0)) }
        }
        if (newTip != tipText) {
            tipText = newTip
            if (exported) runCatching { bus.sendMessage(StatusNotifierItem.NewToolTip(ITEM_PATH)) }
        }
    }

    override fun add(): Boolean {
        if (!exported) {
            bus.exportObject(ITEM_PATH, item)
            bus.exportObject(MENU_PATH, menu)
            exported = true
        }
        if (!named) {
            bus.requestBusName(service)
            named = true
        }
        bus.getRemoteObject(WATCHER, "/StatusNotifierWatcher", StatusNotifierWatcher::class.java).RegisterStatusNotifierItem(service)
        return true
    }

    // Letting go of the name takes the icon out: the watcher drops items
    // whose name has gone.
    override fun remove() {
        if (named) {
            named = false
            bus.releaseBusName(service)
        }
    }

    override fun present(): Boolean {
        if (!named) return false
        return runCatching {
            val watcher = bus.getRemoteObject(WATCHER, "/StatusNotifierWatcher", Properties::class.java)
            val items: Any? = watcher.Get<Any?>(WATCHER, "RegisteredStatusNotifierItems")
            val list = ((items as? Variant<*>)?.value ?: items) as? Collection<*>
            list == null || list.any { it.toString().startsWith(service) }
        }.getOrDefault(true)
    }

    private fun lineProps(line: TrayLine): Map<String, Variant<*>> = when (line) {
        is TrayLine.Heading -> mapOf("label" to Variant(line.label.replace("_", "__")), "enabled" to Variant(false))
        is TrayLine.Act -> mapOf(
            "label" to Variant(line.label.replace("_", "__")),
            "enabled" to Variant(line.enabled),
            "icon-name" to Variant(line.icon),
        )
        TrayLine.Divider -> mapOf("type" to Variant("separator"))
    }

    // Item ids: 0 is the root, then 1, 2, ... in menu order.
    private fun node(id: Int, current: List<TrayLine>): MenuNode =
        if (id == 0) {
            MenuNode(
                0,
                mapOf("children-display" to Variant("submenu")),
                current.mapIndexed { i, line -> Variant(MenuNode(i + 1, lineProps(line), emptyList()), "(ia{sv}av)") },
            )
        } else {
            MenuNode(id, current.getOrNull(id - 1)?.let(::lineProps) ?: emptyMap(), emptyList())
        }

    private fun clicked(id: Int) {
        val line = lines.getOrNull(id - 1) as? TrayLine.Act ?: return
        if (!line.enabled) return
        onUi { if (line.action == null) onRestart() else onAction(line.action) }
    }

    private inner class Item : StatusNotifierItem, Properties {
        override fun getObjectPath(): String = ITEM_PATH

        override fun Activate(x: Int, y: Int) = onUi(onClick)

        // A middle click plays or pauses.
        override fun SecondaryActivate(x: Int, y: Int) = onUi { onAction(TrayAction.PlayPause) }

        override fun ContextMenu(x: Int, y: Int) {}

        override fun Scroll(delta: Int, orientation: String) {
            if (orientation.lowercase() != "vertical") return
            onUi { onScroll(delta / 120f * VOLUME_STEP) }
        }

        private fun all(): Map<String, Variant<*>> = mapOf(
            "Category" to Variant("ApplicationStatus"),
            "Id" to Variant(Brand.ID),
            "Title" to Variant(Brand.NAME),
            "Status" to Variant("Active"),
            "WindowId" to Variant(0),
            "IconName" to Variant(""),
            "IconPixmap" to Variant(icons, "a(iiay)"),
            "OverlayIconName" to Variant(""),
            "AttentionIconName" to Variant(""),
            "IconThemePath" to Variant(""),
            "ToolTip" to Variant(ToolTip("", emptyList(), Brand.NAME, tipText), "(sa(iiay)ss)"),
            "ItemIsMenu" to Variant(false),
            "Menu" to Variant(DBusPath(MENU_PATH)),
        )

        @Suppress("UNCHECKED_CAST")
        override fun <A : Any?> Get(interfaceName: String, propertyName: String): A = all()[propertyName] as A

        override fun <A : Any?> Set(interfaceName: String, propertyName: String, value: A) {}

        override fun GetAll(interfaceName: String): Map<String, Variant<*>> = if (interfaceName == ITEM) all() else emptyMap()
    }

    private inner class Menu : DbusMenu, Properties {
        override fun getObjectPath(): String = MENU_PATH

        override fun GetLayout(parentId: Int, recursionDepth: Int, propertyNames: List<String>): Two<UInt32, MenuNode> =
            Two(UInt32(revision.toLong()), node(parentId, lines))

        override fun GetGroupProperties(ids: List<Int>, propertyNames: List<String>): List<MenuProps> {
            val current = lines
            val wanted = ids.ifEmpty { (0..current.size).toList() }
            return wanted.map { id -> MenuProps(id, node(id, current).props) }
        }

        override fun GetProperty(id: Int, name: String): Variant<*> = node(id, lines).props[name] ?: Variant("")

        override fun Event(id: Int, eventId: String, data: Variant<*>, timestamp: UInt32) {
            if (eventId == "clicked") clicked(id)
        }

        override fun EventGroup(events: List<MenuEvent>): List<Int> {
            events.forEach { Event(it.id, it.eventId, it.data, it.timestamp) }
            return emptyList()
        }

        override fun AboutToShow(id: Int): Boolean = false

        override fun AboutToShowGroup(ids: List<Int>): Two<List<Int>, List<Int>> = Two(emptyList(), emptyList())

        private fun all(): Map<String, Variant<*>> = mapOf(
            "Version" to Variant(UInt32(3)),
            "TextDirection" to Variant("ltr"),
            "Status" to Variant("normal"),
            "IconThemePath" to Variant(emptyList<String>(), "as"),
        )

        @Suppress("UNCHECKED_CAST")
        override fun <A : Any?> Get(interfaceName: String, propertyName: String): A = all()[propertyName] as A

        override fun <A : Any?> Set(interfaceName: String, propertyName: String, value: A) {}

        override fun GetAll(interfaceName: String): Map<String, Variant<*>> = if (interfaceName == MENU) all() else emptyMap()
    }
}
