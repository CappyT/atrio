# Design

The measures behind this design are in `docs/device/clocks.md`.

## Decisions

### Channels

The vendor writes `scaling_max_freq` and `max_pwrlevel` again every 10 s. Atrio so writes `msm_performance/parameters/cpu_max_freq` and `kgsl-3d0/thermal_pwrlevel`, which hold.

### Values

| CPU value | Shown | Cores 0 to 2 | Cores 3 to 6 | Core 7 |
|---|---|---|---|---|
| 0 | None | 4294967295 | 4294967295 | 4294967295 |
| 1 | 2.5 GHz | 1785600 | 2323200 | 2476800 |
| 2 | 2.1 GHz | 1555200 | 1920000 | 2092800 |
| 3 | 1.6 GHz | 1344000 | 1536000 | 1593600 |

Each clock is a step of its policy. The GPU values are the power levels 0 (none), 2 (550 MHz), 3 (475), 4 (401) and 6 (295).

### Device Function

- `CpuLimit` and `GpuLimit` are entries of `DeviceFunctionTable`. The command writes the node, reads it back, and writes the key as `<value> <boot id>` only when the node holds the limit. A write that the kernel refuses so fails, and the key keeps its value.
- The read takes the value only when the boot id of the key is the one of this start. Another boot id, or no key, is 0: the kernel starts with no limit.
- The key exists because the kernel nodes give no event. The Device Page and the App Profiles follow keys.

### Profiles

`ProfileValue` gains `CpuLimit` and `GpuLimit`. In the write order they come after `Performance` and before the fan. The rows of the editor come after `Performance`.

### Not covered

`thermal-hal` can write `thermal_pwrlevel` on a hot console. Its value then replaces the limit of Atrio until the next write. The heat protection so wins, which is the safe side.

## Device checks

1. Each limit under load, in each performance mode, and after 20 s.
2. A profile with both limits: in the game, in the Hub, and with the Overlay open.
3. A restart with a limit set.

## Rollback

`none` on the Device Page, or a restart.
