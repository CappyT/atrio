package sh.cappyt.atrio.icons

import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserException

private val PACK_ACTIONS = listOf("org.adw.launcher.THEMES", "com.novalauncher.THEME")
private const val COMPONENT_INFO_PREFIX = "ComponentInfo{"

class IconPack(val packageName: String, val label: String)

/** The installed icon packs, sorted by label. */
fun installedIconPacks(packageManager: PackageManager): List<IconPack> =
    PACK_ACTIONS
        .flatMap { packageManager.queryIntentActivities(Intent(it), 0) }
        .distinctBy { it.activityInfo.packageName }
        .map { IconPack(it.activityInfo.packageName, it.loadLabel(packageManager).toString()) }
        .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.label })

/**
 * Maps launch components (`package/class`) to drawable names. An `item` writes its component as
 * `ComponentInfo{package/class}` or as plain `package/class`; any other `item` is skipped. The first
 * `item` of a component wins. A file that is not well-formed throws [XmlPullParserException].
 */
fun parseAppFilter(parser: XmlPullParser): Map<String, String> {
    val map = LinkedHashMap<String, String>()
    var open = 0
    while (parser.next() != XmlPullParser.END_DOCUMENT) {
        if (parser.eventType == XmlPullParser.END_TAG) open--
        if (parser.eventType == XmlPullParser.START_TAG) open++
        if (parser.eventType != XmlPullParser.START_TAG || parser.name != "item") continue
        val raw = parser.getAttributeValue(null, "component") ?: continue
        val drawable = parser.getAttributeValue(null, "drawable")?.takeIf { it.isNotEmpty() } ?: continue
        val component = raw.removeSurrounding(COMPONENT_INFO_PREFIX, "}").trim()
        normalizeComponent(component)?.let { map.putIfAbsent(it, drawable) }
    }
    if (open != 0) throw XmlPullParserException("the file ends inside an element")
    return map
}

/** `package/class` with a full class name, or null when [component] has no package or no class. */
fun normalizeComponent(component: String): String? {
    val packageName = component.substringBefore('/', "")
    val className = component.substringAfter('/', "")
    if (packageName.isEmpty() || className.isEmpty()) return null
    return if (className.startsWith('.')) "$packageName/$packageName$className" else component
}

/** Opens `appfilter.xml` from the assets of the pack, or from its `res/xml`. Null when it has neither. */
internal fun loadAppFilter(resources: Resources, packageName: String): Map<String, String>? {
    try {
        resources.assets.open("appfilter.xml").use { stream ->
            return parseAppFilter(Xml.newPullParser().apply { setInput(stream, null) })
        }
    } catch (_: java.io.FileNotFoundException) {
    }
    val id = resources.getIdentifier("appfilter", "xml", packageName)
    if (id == 0) return null
    return resources.getXml(id).use(::parseAppFilter)
}
