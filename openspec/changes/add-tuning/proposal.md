# Proposal

## Why

The performance modes of the console move only the lowest clocks and the fan. The owner cannot lower the highest clocks, which give heat, noise and battery drain in a game that does not need them. This change is phase 7 of `docs/roadmap.md`: Tuning. The owner chose upper limits only, never above the factory values, on 2026-12-23.

## What Changes

- Two Device Functions: a limit for the CPU clock and a limit for the GPU clock.
- The Device Page shows both in the section Performance.
- An App Profile can hold both. The profile editor is in the Overlay and in the Library, so both places set them for a game.
- A limit ends at a restart of the console.

Out of scope: lowest clocks, clocks above the factory values, a limit in watts, and a row in the Device Panel, which has no room.

## Capabilities

### New Capabilities

- `clock-limits`: the values, how they apply, and when they end.

## Impact

- `device`, `profiles` and `devicepage` gain two values. The profile text gains the fields `cpu_limit` and `gpu_limit`. An older build drops these two fields and keeps the rest.
- Two keys of Atrio in `Settings.System`: `atrio_cpu_limit` and `atrio_gpu_limit`.
