package sh.cappyt.atrio.profiles

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import sh.cappyt.atrio.design.LegendCap
import sh.cappyt.atrio.design.LegendEntry
import sh.cappyt.atrio.design.Palette
import sh.cappyt.atrio.design.Sizes
import sh.cappyt.atrio.input.Action
import sh.cappyt.atrio.input.ButtonKind
import sh.cappyt.atrio.input.KeyMap

/**
 * Shows the profile editor over a stand-in game, with fake values in Italian. The int extra `atrio.case` picks the
 * start: 0 a profile, 1 no profile, 2 the custom fan mode with its slider, 3 the Overlay service off. The Options
 * button goes to the next case. Up, down, left, right and A work on the fake values, and B closes the activity.
 */
class ProfileEditorGalleryActivity : ComponentActivity() {
    private var case by mutableIntStateOf(0)
    private var values by mutableStateOf(startValues(0))
    private var focus by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
        select(intent.getIntExtra("atrio.case", 0))
        setContent {
            Box(Modifier.fillMaxSize()) {
                GameBackground()
                Box(Modifier.fillMaxSize().background(Palette.GameVeil.copy(alpha = Sizes.GameVeilAlpha)))
                ProfileEditorPanel(
                    state = state(),
                    legendEntry = { action, text -> legendEntry(action, text) },
                    onChange = ::change,
                    onConfirm = { focus = it },
                    modifier = Modifier.align(Alignment.BottomStart)
                        .padding(start = Sizes.ListPanelEdge, top = Sizes.BarEdge + Sizes.BarHeight + Sizes.BarEdge, bottom = Sizes.ListPanelEdge)
                        .fillMaxHeight(),
                )
            }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        val action = KeyMap.actionFor(keyCode) ?: return super.onKeyDown(keyCode, event)
        act(action)
        return true
    }

    private fun select(next: Int) {
        case = next % Cases
        values = startValues(case)
        focus = 0
    }

    private fun rows() = buildList {
        add(Id.Performance)
        add(Id.Fan)
        if (values[Id.Fan.ordinal] == CustomFan) add(Id.Speed)
        add(Id.Rate)
        add(Id.Style)
        add(Id.Triggers)
        add(Id.Save)
        if (case != 1) add(Id.Remove)
    }

    private fun act(action: Action) {
        val rows = rows()
        when (action) {
            Action.MoveUp -> focus = (focus - 1).coerceAtLeast(0)
            Action.MoveDown -> focus = (focus + 1).coerceAtMost(rows.lastIndex)
            Action.MoveLeft -> change(focus, -1)
            Action.MoveRight -> change(focus, 1)
            Action.Options -> select(case + 1)
            Action.Back -> finish()
            else -> Unit
        }
    }

    private fun change(row: Int, step: Int) {
        focus = row
        val id = rows()[row]
        val next = values.toMutableList()
        when (id) {
            Id.Speed -> next[id.ordinal] = (next[id.ordinal] + step).coerceIn(0, SpeedLast)
            Id.Save, Id.Remove -> return
            else -> next[id.ordinal] = (next[id.ordinal] + step).mod(id.choices.size)
        }
        values = next
    }

    private fun state(): ProfileEditorView {
        val rows = rows()
        val kept = Id.entries.filter { it.choices.isNotEmpty() }.all { values[it.ordinal] == it.choices.lastIndex }
        return ProfileEditorView(
            appLabel = "Dolphin",
            tag = "Profilo app",
            serviceOn = case != 3,
            serviceNotice = "I profili richiedono il servizio Overlay",
            rows = rows.map { id ->
                val kind = when (id) {
                    Id.Speed -> EditorRowKind.Slider(values[id.ordinal], SpeedLast, "${values[id.ordinal] * SpeedStep}%")
                    Id.Save -> EditorRowKind.Button(enabled = !kept)
                    Id.Remove -> EditorRowKind.Button(enabled = true)
                    else -> EditorRowKind.Segment(id.choices, values[id.ordinal], muted = values[id.ordinal] == id.choices.lastIndex)
                }
                EditorRowView(id.label, kind)
            },
            focused = focus,
            confirmText = "Conferma",
            backText = "Indietro",
        )
    }

    @Composable
    private fun legendEntry(action: Action, text: String): LegendEntry {
        val cap = when (KeyMap.kindFor(action)) {
            ButtonKind.LeftShoulder -> LegendCap.BumperLeft
            ButtonKind.RightShoulder -> LegendCap.BumperRight
            ButtonKind.Face, ButtonKind.Start, null -> LegendCap.Round
        }
        return LegendEntry(KeyMap.labelFor(action).orEmpty(), text, cap) { act(action) }
    }
}

private const val Cases = 4
private const val CustomFan = 3
private const val SpeedLast = 20
private const val SpeedStep = 5

// The value of a row is its choice, or its place on the slider. The last choice is "Non cambiare".
private enum class Id(val label: String, val choices: List<String> = emptyList()) {
    Performance("Prestazioni", listOf("Standard", "Performance", "Massima", "Non cambiare")),
    Fan("Ventola", listOf("Smart", "Sport", "Silenziosa", "Personalizzata", "Non cambiare")),
    Speed("Velocità manuale"),
    Rate("Frequenza", listOf("60 Hz", "120 Hz", "Non cambiare")),
    Style("Stile controller", listOf("Xbox", "Retro", "Non cambiare")),
    Triggers("Grilletti", listOf("Analogico", "Digitale", "Non cambiare")),
    Save("Salva profilo"),
    Remove("Rimuovi profilo"),
}

private fun startValues(case: Int): List<Int> = when (case) {
    1 -> listOf(1, 0, 8, 1, 0, 0, 0, 0)
    2, 3 -> listOf(2, CustomFan, 8, 2, 1, 1, 0, 0)
    else -> listOf(2, 0, 8, 1, 1, 1, 0, 0)
}

@Composable
private fun GameBackground() {
    Canvas(Modifier.fillMaxSize()) {
        drawRect(Brush.verticalGradient(listOf(Color(0xFF10252D), Color(0xFF1F4A48), Color(0xFF0C1519))))
        drawCircle(Color(0xFF6B6354), radius = size.height * 0.13f, center = Offset(size.width * 0.32f, size.height * 0.45f))
    }
}
