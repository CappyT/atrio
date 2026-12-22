package sh.cappyt.atrio.schemes

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** The JSON of the vendor app, with one field of Atrio. The store and the built-in schemes use the same reader. */
object SchemeJson {
    private const val ON = "atrioOn"
    private const val KEYS = "keyConfigs"
    private const val STICKS = "joystickConfigs"
    private const val PLACE = SchemeElement.Max + 1

    class VendorFile(val packageName: String?, val title: String?, val scheme: TouchScheme)

    /** The scheme of [text], or null when it is not a JSON object. */
    fun scheme(text: String): TouchScheme? = parse(text)?.let(::scheme)

    fun vendorFile(text: String): VendorFile? = parse(text)?.let {
        VendorFile(it.text("packageName"), it.optJSONObject("titles")?.text("default"), scheme(it))
    }

    fun text(scheme: TouchScheme): String = JSONObject()
        .put(ON, scheme.on)
        .put(STICKS, JSONArray(scheme.elements.filter { it.isStick }.map(::write)))
        .put(KEYS, JSONArray(scheme.elements.filterNot { it.isStick }.map(::write)))
        .toString()

    private fun parse(text: String): JSONObject? = try {
        JSONObject(text.removePrefix("\uFEFF"))
    } catch (_: JSONException) {
        null
    }

    private fun scheme(json: JSONObject) = TouchScheme(
        elements = elements(json, STICKS, isStick = true) + elements(json, KEYS, isStick = false),
        on = json.optBoolean(ON, true),
    )

    private fun elements(json: JSONObject, list: String, isStick: Boolean): List<SchemeElement> {
        val items = json.optJSONArray(list) ?: return emptyList()
        return (0 until items.length()).mapNotNull { index -> items.optJSONObject(index)?.let { read(it, isStick) } }
    }

    private fun read(json: JSONObject, isStick: Boolean): SchemeElement? {
        val name = json.text("name") ?: return null
        val type = json.optInt("type").takeIf { it > 0 } ?: return null
        val centre = json.optInt("touchCenter").coerceAtLeast(0)
        return SchemeElement(
            isStick = isStick,
            name = name,
            type = type,
            radius = json.optInt("touchRadius").coerceIn(0, SchemeElement.Max),
            sensitivity = json.optInt("sensitivity", SchemeElement.FullSensitivity),
            hidden = json.optBoolean("hideFromUi"),
            targetCode = json.optInt("targetCode"),
            speed = json.optInt("speed"),
            width = json.optInt("width"),
            duration = json.optInt("duration"),
            combType = json.optInt("combType"),
            exclusiveJoystick = json.optBoolean("exclusiveJoystick"),
            reverseX = json.optBoolean("reverseJoystick"),
            reverseY = json.optBoolean("reverseJoystick1"),
            followIndicator = json.optBoolean("followTouchIndicatorPosition"),
            minRadius = json.optDouble("minEffectiveRadiusPercentage", 0.0).toFloat(),
            macroName = json.text("macroName"),
            macroCancellationKey = json.text("macroCancellationKey"),
            mouseMode = json.optInt("mouseMode"),
            swipeUpOut = json.optInt("swipeUpOut"),
            swipeUpScale = json.optInt("swipeUpScale"),
            swipeUpPercentage = json.optInt("swipeUpPercentage"),
        ).at(centre / PLACE, centre % PLACE)
    }

    private fun write(element: SchemeElement): JSONObject = with(element) {
        val json = JSONObject()
            .put("name", name)
            .put("type", type)
            .put("touchCenter", touchCenter)
            .put("touchRadius", radius)
            .put("sensitivity", sensitivity)
            .put("hideFromUi", hidden)
            .put("speed", speed)
            .put("duration", duration)
            .put("reverseJoystick", reverseX)
            .put("reverseJoystick1", reverseY)
            .put("followTouchIndicatorPosition", followIndicator)
            .put("minEffectiveRadiusPercentage", minRadius.toDouble())
        if (isStick) {
            json.put("mouseMode", mouseMode)
                .put("swipeUpOut", swipeUpOut)
                .put("swipeUpScale", swipeUpScale)
                .put("swipeUpPercentage", swipeUpPercentage)
        } else {
            json.put("targetCode", targetCode)
                .put("width", width)
                .put("combType", combType)
                .put("exclusiveJoystick", exclusiveJoystick)
                .putOpt("macroName", macroName)
                .putOpt("macroCancellationKey", macroCancellationKey)
        }
        json
    }

    // `optString` of Android gives the text "null" for a JSON null.
    private fun JSONObject.text(key: String): String? = if (isNull(key)) null else optString(key).ifEmpty { null }
}
