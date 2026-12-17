# Atrio

Atrio is the home app (the Hub) of one Retroid Pocket 6. Terms are in `GLOSSARY.md`, phases in `docs/roadmap.md`, device facts in `docs/device/`.

## Spec

- The change in progress is `openspec/changes/add-home-hub/`. `tasks.md` gives each task its Writes list and its Check. `design.md` holds every decision.
- Write only the paths of your task. An undecided point, or a needed change in another path, is a question for the orchestrator: stop and report it.

## Build

- Run Gradle through `./gw`. It runs one build at a time: a second build waits for the first.
- Scratch and temp files go in `.scratch/`, which git ignores. `/tmp` is RAM on this workstation.
- The version catalog is closed: tasks after group 1 add no dependency.

## Device

- One Retroid Pocket 6 over adb, shared by every agent.
- adb sees the device only with the Bash sandbox off (`dangerouslyDisableSandbox`).
- Hold the device lock for a whole device sequence: put install, start and screenshot in one script and run `tools/with-device bash <script>`. Run instrumented tests as `tools/with-device ./gw :app:connectedDebugAndroidTest`.
- Wake the screen first: `adb shell input keyevent KEYCODE_WAKEUP`, then `adb shell wm dismiss-keyguard`.
- Install with `adb install -r <apk>`.
- Save a screenshot with `adb exec-out screencap -p > .scratch/checks/<task>-<name>.png`, and look at it.
- The home role stays with its current holder, unless the task changes it.

## Sandbox

- In a linked worktree, run `./gw` with the sandbox off: the Gradle home is in the main checkout, which the sandbox of a worktree cannot write.
- In the main checkout, a sandboxed Gradle run needs these hosts in `allowed_domains`: `dl.google.com`, `repo.maven.apache.org`, `repo1.maven.org`, `plugins.gradle.org`, `plugins-artifacts.gradle.org`, `services.gradle.org`.
- Untracked dotfiles at the repository root (`.bashrc`, `.mcp.json`, `.idea`, and others) are sandbox placeholders. Stage files by name.
