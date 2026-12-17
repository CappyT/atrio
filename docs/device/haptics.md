# Haptics

Facts about the vibrator of the owner's Retroid Pocket 6, measured on 2026-12-17 from the instrumented test `FeedbackDeviceTest.deviceSupportsTheTickAndClickEffects`.

## Answer

- The device supports `VibrationEffect.EFFECT_TICK` and `VibrationEffect.EFFECT_CLICK`.
- `Vibrator.areAllEffectsSupported(EFFECT_TICK, EFFECT_CLICK)` returns `1` (`VIBRATION_EFFECT_SUPPORT_YES`).
- `Vibrator.areEffectsSupported(EFFECT_TICK, EFFECT_CLICK)` returns `[1, 1]`.
- `hasVibrator()` is true and `hasAmplitudeControl()` is true.
- `feedback` therefore uses `VibrationEffect.createPredefined` only: tick on a focus move, click on confirm. It has no one-shot fallback.

## Cross-check

- `adb shell dumpsys vibrator_manager` lists `mSupportedEffects=[CLICK, DOUBLE_CLICK, TICK, THUD, POP, HEAVY_CLICK]`.
- The same dump shows the calls of Atrio as `Prebaked{effect=TICK}` and `Prebaked{effect=CLICK}`, status `finished`, 43 ms and 48 ms.
