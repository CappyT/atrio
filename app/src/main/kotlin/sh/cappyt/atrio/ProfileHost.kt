package sh.cappyt.atrio

import android.content.Context
import kotlin.math.roundToInt
import sh.cappyt.atrio.device.ClockLimits
import sh.cappyt.atrio.device.DeviceFunctionTable
import sh.cappyt.atrio.device.VendorModes
import sh.cappyt.atrio.device.cpuLimitText
import sh.cappyt.atrio.device.gpuLimitText
import sh.cappyt.atrio.profiles.AppProfile
import sh.cappyt.atrio.profiles.EditorRowId
import sh.cappyt.atrio.profiles.ProfileEditorTexts
import sh.cappyt.atrio.profiles.ProfileSummary
import sh.cappyt.atrio.profiles.ProfileValue

/** The choices, the texts and the summary of profiles, for the Overlay and the Hub. */
internal object ProfileHost {
    fun choices(context: Context): Map<ProfileValue, List<Int>> = mapOf(
        ProfileValue.Performance to listOf(0, 1, 2),
        ProfileValue.CpuLimit to ClockLimits.CpuValues,
        ProfileValue.GpuLimit to ClockLimits.GpuValues,
        ProfileValue.FanMode to listOf(0, 1, 4, 5, ProfileValue.CustomFanMode),
        ProfileValue.RefreshRate to listOf(60, highestRefreshRate(context)().roundToInt()).distinct(),
        ProfileValue.ControllerStyle to listOf(DeviceFunctionTable.XboxStyle, DeviceFunctionTable.RetroStyle),
        ProfileValue.TriggerMode to listOf(0, 1, 2),
    )

    fun valueText(context: Context): (ProfileValue, Int) -> String = { value, n ->
        when (value) {
            ProfileValue.Performance -> VendorModes.Performance.text(n)?.let(context::getString) ?: n.toString()
            ProfileValue.FanMode -> VendorModes.Fan.text(n)?.let(context::getString) ?: n.toString()
            ProfileValue.FanSpeed -> "$n%"
            ProfileValue.CpuLimit -> cpuLimitText(context, n)
            ProfileValue.GpuLimit -> gpuLimitText(context, n)
            ProfileValue.RefreshRate -> context.getString(R.string.devicepage_refresh_rate, n)
            ProfileValue.ControllerStyle -> context.getString(
                if (n == DeviceFunctionTable.XboxStyle) R.string.devicepage_style_xbox else R.string.devicepage_style_retro,
            )
            ProfileValue.TriggerMode -> context.getString(
                when (n) {
                    0 -> R.string.devicepage_trigger_analog
                    1 -> R.string.devicepage_trigger_digital
                    else -> R.string.devicepage_trigger_both
                },
            )
        }
    }

    /** The text of a value in the summary: "fan Sport", "triggers Digital", or the value text alone. */
    private fun summaryText(context: Context): (ProfileValue, Int) -> String {
        val plain = valueText(context)
        return { value, n ->
            when (value) {
                ProfileValue.FanMode, ProfileValue.FanSpeed -> context.getString(R.string.profile_fan, plain(value, n))
                ProfileValue.TriggerMode -> context.getString(R.string.profile_triggers, plain(value, n))
                ProfileValue.CpuLimit -> context.getString(R.string.profile_cpu, plain(value, n))
                ProfileValue.GpuLimit -> context.getString(R.string.profile_gpu, plain(value, n))
                else -> plain(value, n)
            }
        }
    }

    fun summary(context: Context, profile: AppProfile): String =
        ProfileSummary.text(profile, summaryText(context)) { context.getString(R.string.profile_summary, it) }

    fun texts(context: Context, appLabel: String): ProfileEditorTexts = ProfileEditorTexts(
        appLabel = appLabel,
        tag = context.getString(R.string.profile_app),
        serviceNotice = context.getString(R.string.profile_needs_service),
        keep = context.getString(R.string.profile_keep),
        save = context.getString(R.string.profile_save),
        remove = context.getString(R.string.profile_remove),
        confirm = context.getString(R.string.devicepage_legend_select),
        back = context.getString(R.string.devicepage_legend_back),
        rowLabel = { id ->
            context.getString(
                when (id) {
                    EditorRowId.Performance -> R.string.devicepage_section_performance
                    EditorRowId.CpuLimit -> R.string.devicepage_cpu_limit
                    EditorRowId.GpuLimit -> R.string.devicepage_gpu_limit
                    EditorRowId.FanMode -> R.string.devicepage_section_fan
                    EditorRowId.FanSpeed -> R.string.devicepage_custom_speed
                    EditorRowId.RefreshRate -> R.string.profile_refresh_rate
                    EditorRowId.ControllerStyle -> R.string.devicepage_style
                    EditorRowId.TriggerMode -> R.string.devicepage_triggers
                    EditorRowId.Save -> R.string.profile_save
                    EditorRowId.Remove -> R.string.profile_remove
                },
            )
        },
        valueText = valueText(context),
    )
}
