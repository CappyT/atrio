# CPU and GPU clocks

Measured on 2026-12-23 on firmware `RP6_V1.0.0.406`, with `.scratch/checks/p7/m1-clocks.sh`. The script wrote only `performance_mode`. No CPU or GPU node was written, so the effect of a write is not known.

## CPU

Nodes: `/sys/devices/system/cpu/cpufreq/policy<N>/`. The governor is `walt`.

| Policy | Cores | Highest step | `cpuinfo_max_freq` | Steps |
|---|---|---|---|---|
| 0 | 0 to 2 | 2016000 | 2016000 | 16, from 307200 |
| 3 | 3 to 6 | 2707200 | 2803200 | 19, from 499200 |
| 7 | 7 | 2956800 | 3187200 | 20, from 595200 |

- `scaling_max_freq` and `scaling_min_freq` belong to `system`, mode 0660. The shell can read only the maximum of the policies 3 and 7. Their values were 2803200 and 3187200, which is above the last step of the list: the list has no boost step.
- Policy 0 and each minimum need the Root Helper for a read. They are not measured.

## GPU

Node: `/sys/class/kgsl/kgsl-3d0/`, model Adreno740v2, governor `msm-adreno-tz`. The 9 power levels go from 0, the fastest: 680, 615, 550, 475, 401, 348, 295, 220 and 124.8 MHz. `max_pwrlevel` is the limit at the top, and `min_pwrlevel` the limit at the bottom.

## Performance modes

| `performance_mode` | Lowest GPU clock | `min_pwrlevel` | `fan_mode` after the change |
|---|---|---|---|
| 0 Standard | 401 MHz | 4 | 1 Quiet |
| 1 Performance | 550 MHz | 2 | 4 Smart |
| 2 High Performance | 615 MHz | 1 | 4 Smart |

- The highest GPU clock stays at 680 MHz, and the maximum of the policies 3 and 7 does not change. All 8 cores are online in each mode.
- Not measured: the minimum of the CPU policies, the limits under load, and whether `perf-hal-2-3`, `vendor.perfservice` or `thermal-hal` write a limit again after another writer.
