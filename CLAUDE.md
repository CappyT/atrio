# Atrio

Atrio is the home app (the Hub) of one Retroid Pocket 6. Terms are in `GLOSSARY.md`, phases in `docs/roadmap.md`, device facts in `docs/device/`.

## Spec

- Phases 1, 2 and 3 are archived: `openspec/changes/archive/2026-12-18-add-home-hub/`, `openspec/changes/archive/2026-12-18-add-device-panel/` and `openspec/changes/archive/2026-12-21-add-overlay/`. `openspec/specs/` holds the current requirements. A new phase starts with `openspec new change <name>`, and each brief names its change. `tasks.md` gives each task its Writes list and its Check. `design.md` holds every decision.
- Write only the paths of your task. An undecided point, or a needed change in another path, is a question for the orchestrator: stop and report it.

## Build

- Run Gradle through `./gw`. It runs one build at a time: a second build waits for the first.
- Scratch and temp files go in `.scratch/`, which git ignores. `/tmp` is RAM on this workstation.
- The version catalog is closed: tasks after group 1 add no dependency.

## Device

- One Retroid Pocket 6 over adb, shared by every agent.
- adb sees the device only with the Bash sandbox off (`dangerouslyDisableSandbox`).
- Hold the device lock for a whole device sequence: put install, start and screenshot in one script and run `tools/with-device bash <script>`.
- The screen is OLED: keep it off when a step does not need it. Wake it only for a sequence that needs the screen (a key event, a touch, a screenshot, a UI test): `adb shell input keyevent KEYCODE_WAKEUP`, then `adb shell wm dismiss-keyguard`. A read of a setting, an install and a test with no UI need no wake.
- Send a key or a touch only while the Hub is in front. Before each key or touch, read the top activity (`adb shell dumpsys activity activities | grep -m1 topResumedActivity`): when it is not `sh.cappyt.atrio/.HomeActivity`, or not the screen that the step expects, stop the script. A key that lands on another app changes the device of the owner.
- The one exception is a check of the Overlay: the app in front is the stand-in game of the test APK (`sh.cappyt.atrio.test`), and the focused window (`adb shell dumpsys window | grep -m1 mCurrentFocus`) is the stand-in game or a window of Atrio. Otherwise stop the script.
- After `adb install -r`, start the Hub and wait until it is the top activity. Then read `adb logcat -d -s AndroidRuntime:E`: when the Hub crashed, stop the script and send no key.
- Atrio is the home app, so a crash of the Hub makes Android clear the home preference, and the Home key then shows a chooser. Check at the end of each script that `adb shell cmd package resolve-activity -c android.intent.category.HOME -a android.intent.action.MAIN` names `sh.cappyt.atrio`. If it does not, run `adb shell cmd role add-role-holder android.app.role.HOME sh.cappyt.atrio`, check again, and report it.
- Leave no vendor screen in the background: a script that opens one closes it with the back key, and checks that the Hub is in front again.
- End each device script with the screen off: `adb shell input keyevent KEYCODE_SLEEP` as its last command, also when the script fails (use a `trap`). Do not hold the screen on during a build or a long wait.
- Install with `adb install -r <apk>`.
- Save a screenshot with `adb exec-out screencap -p > .scratch/checks/<task>-<name>.png`, and look at it.
- Atrio is the home app of the owner: the release build of `main` holds the home role, and its store holds the Pinned Apps of the owner. Read the holder with `adb shell dumpsys role`. The rollback command is in `README.md`.
- Both build types use one key, so `adb install -r` of the debug or the release APK keeps the store and the home role. Never run `pm clear sh.cappyt.atrio` or `adb uninstall sh.cappyt.atrio`.
- End each device script with the build of the owner installed, Atrio as the holder of the home role, and each device setting at the value it had before the script. The build of the owner is the release build of phase 5, which waits for the owner session of phases 4 and 5: `adb install -r <main checkout>/.scratch/keep/atrio-phase5-candidate.apk`. With it, the start state of a script has the Overlay service in `enabled_accessibility_services` and the vendor key `prevent_press_home_accidentally` at 0.
- The last accepted build is the one of phase 3, `.scratch/keep/atrio-phase3-candidate.apk`. It crashes once at a restart of the console and loses the home role. The accepted build of phase 2 is `.scratch/keep/atrio-phase2-candidate.apk`: it is the rollback, with the steps of `README.md` section "Roll back". The accepted build of phase 1 is `.scratch/keep/atrio-release.apk`. Only the orchestrator replaces a file of `.scratch/keep/`. A build of a branch never stays on the device.
- `connectedDebugAndroidTest` removes the app and its store at its end: only the orchestrator runs it. To run one instrumented test class, install the debug APK and the test APK with `adb install -r` and run `adb shell am instrument -w -e class <class> sh.cappyt.atrio.test/androidx.test.runner.AndroidJUnitRunner`.
- While the Overlay service of Atrio is on, `am force-stop sh.cappyt.atrio` and `am kill` do not end its process. To restart Atrio, write `enabled_accessibility_services` without `sh.cappyt.atrio/.OverlayService`, run `am force-stop sh.cappyt.atrio`, write the list with the entry again, then start the Hub.
- `input keyevent 3` skips the accessibility key filter of Atrio. A check of the Home button writes `KEY_HOME` into the controller node: `sendevent /dev/input/event7 1 102 1`, `sendevent /dev/input/event7 0 0 0`, then the same with the value 0.
- `adb reboot` only for a check that needs a restart, and only by the orchestrator (allowed by the owner on 2026-12-22). Wait 14 s after a `pm` command before it: Android writes the package state late. After the start, check the home role, the crash log and the fan.
- `com.rp.settings` drives the fan. Remove it only with `tools/handheld-settings`, only with the owner present, and run its `restore` before you install a build of phase 5 or lower.
- The cable makes Handheld Settings show the dialog "Use USB for" over the app in front. `usb_dialog` in `.scratch/checks/p5/lib.sh` closes it.
- A press that must go through the Controller Driver comes from a virtual pad: `.scratch/checks/p5/pad.sh`.

## Sandbox

- In a linked worktree, run `./gw` with the sandbox off: the Gradle home is in the main checkout, which the sandbox of a worktree cannot write.
- In the main checkout, a sandboxed Gradle run needs these hosts in `allowed_domains`: `dl.google.com`, `repo.maven.apache.org`, `repo1.maven.org`, `plugins.gradle.org`, `plugins-artifacts.gradle.org`, `services.gradle.org`.
- Untracked dotfiles at the repository root (`.bashrc`, `.mcp.json`, `.idea`, and others) are sandbox placeholders. Stage files by name.
