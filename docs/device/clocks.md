# CPU and GPU clocks

Measured on 2026-12-23 on firmware `RP6_V1.0.0.406`, with the scripts of `.scratch/checks/p7/` (`m1` to `m6`). `m4` is not valid: its stop of a service came too late.

## CPU

Nodes: `/sys/devices/system/cpu/cpufreq/policy<N>/`. The governor is `walt`.

| Policy | Cores | Highest step | `cpuinfo_max_freq` | Steps |
|---|---|---|---|---|
| 0 | 0 to 2 | 2016000 | 2016000 | 16, from 307200 |
| 3 | 3 to 6 | 2707200 | 2803200 | 19, from 499200 |
| 7 | 7 | 2956800 | 3187200 | 20, from 595200 |

- `scaling_max_freq` and `scaling_min_freq` belong to `system`, mode 0660. The shell can read only the maximum of the policies 3 and 7. The Root Helper reads and writes all.
- The maxima at rest are 2016000, 2803200 and 3187200. The last two are above the last step of the list: the list has no boost step.

## GPU

Node: `/sys/class/kgsl/kgsl-3d0/`, model Adreno740v2, governor `msm-adreno-tz`. The 9 power levels go from 0, the fastest: 680, 615, 550, 475, 401, 348, 295, 220 and 124.8 MHz. `max_pwrlevel` is the limit at the top, and `min_pwrlevel` the limit at the bottom.

## Performance modes

| `performance_mode` | Lowest CPU clocks, policies 0, 3 and 7 | Lowest GPU clock | `min_pwrlevel` | `fan_mode` after the change |
|---|---|---|---|---|
| 0 Standard | 902400, 1651200, 1843200 | 401 MHz | 4 | 1 Quiet |
| 1 Performance | 1228800, 2054400, 2476800 | 550 MHz | 2 | 4 Smart |
| 2 High Performance | 2016000, 2803200, 3187200 | 615 MHz | 1 | 4 Smart |

The highest clocks are the same in each mode. All 8 cores are online in each mode.

## Limits

- A vendor process writes `scaling_max_freq`, `scaling_min_freq` and `max_pwrlevel` again every 10 s, and at a change of the mode. So a limit in these nodes lasts 10 s at most (`m2`, `m5`).
- It is not `vendor.perfservice`: the writes go on with that service stopped (`m5`). Of the binaries in `/system/bin`, `/vendor/bin` and `/vendor/bin/hw`, only `/system/bin/pservice`, the Root Helper, holds the name `persist.vendor.debug.mode`. That it is the writer is a conclusion, not a measure.
- `max_pwrlevel` does not go below the speed of `min_pwrlevel`: a write of 4 gave 2 in mode 1.
- Two other channels held for 23 s, also under load, with no app start (`m6`):
  - CPU: `/sys/kernel/msm_performance/parameters/cpu_max_freq`, one write of `<core>:<kHz>` for each core. No limit is 2147483647, and a write of 4294967295 gives it.
  - GPU: `/sys/class/kgsl/kgsl-3d0/thermal_pwrlevel`, a power level. No limit is 0. The level 4 gave 401 MHz, below the lowest clock of mode 1.
- The vendor clears `cpu_max_freq` within some seconds after an app starts. `thermal_pwrlevel` stayed (`s1-limits.log`). The writer is not known.
- With both set, the clocks under load were 1344000, 1536000 and 1593600, and the GPU ran at 401 MHz.
- Both nodes belong to root, mode 0644: the app process can read them, and the Root Helper writes them.
- Not measured: a limit over hours, a restart (the kernel starts with no limit), and whether `thermal-hal` writes `thermal_pwrlevel` on a hot console. Such a write would replace the limit of Atrio.
