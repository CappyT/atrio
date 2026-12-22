# Spec review of add-hardware-driver

Date: 2026-12-23. Two fresh reviewers read the change: design with a focus on hardware safety, and codebase details with readiness. The owner was away, so the main session took each decision. All 24 findings were accepted and fixed in the change files.

| Priority | Finding | Fix in `design.md` |
|---|---|---|
| Blocker | The heartbeat proved a live process, not a driven fan | "Watchdog": written after a read of the nodes |
| Blocker | A missing heartbeat ended the watchdog | "Watchdog": missing is old, and only the vendor process ends the loop |
| Blocker | The tool needs root that adb does not have | "Tool": the debug probe, and a restore that starts with adb only |
| Blocker | `remove` did not check that a driver exists | "Tool": the checks before and after, and the automatic restore |
| Blocker | A screen recording counted as an external display | "Video output": the DRM node decides |
| Blocker | The swap job stopped the fan ticks | "Structure": separate queues and root clients |
| Blocker | `SchemeParcel` has a fixed header | "Input settings": a header parameter |
| Major | A lock or heartbeat of an earlier start | "Watchdog": boot id, version, command line |
| Major | Suspend and wake | "Fan": wake lock. "Watchdog": two checks |
| Major | A docked or charging console with a dead Atrio | "Watchdog": awake, charge or DP |
| Major | The watchdog could lower the duty, and nothing covered a wrong duty | "Watchdog" and "Fan": the higher value, and the guard at 90 C |
| Major | No bound for the first apply after a start | "Fan": `FanBootReceiver` |
| Major | The write of `fan_mode` for the charge raced with the App Profiles and with its own observer | "Fan": the key does not change |
| Major | A second backup could replace the good one | "Tool": dated folders |
| Major | Defaults of absent keys, start of the loop, video keys, missing paths and checks, helpers to reuse | "Fan", "Watchdog", "Video output", `tasks.md`, "Structure" |
| Nit | Two references and the Home key | Fixed in place |
