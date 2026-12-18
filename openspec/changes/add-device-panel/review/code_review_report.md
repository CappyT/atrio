# Code review report: add-device-panel

Task 5.2, 2026-12-18. Two reviewers that did not see the work read the specs, the design and the code of the range `175a51f..HEAD`. Reviewer A read `root`, `device`, `commands`, `setup`, `apps` and the base package. Reviewer B read `design`, `panel`, `devicepage`, `library` and `home`. Neither used the device. The main session wrote the decisions.

Review tests on `main`: commits c80e77d (A) and 2980ffb (B). A test that fails today has `@Ignore("review: <id>")`.

## Findings and decisions

| Id | Severity | Finding | Evidence | Decision |
|---|---|---|---|---|
| A1 | Medium | A tile that the owner removes during its run gives its id to the next new tile. The new tile shows the ring, and it gets the result and the output of the old run. | `commands/CommandTiles.kt:41`, `:59-63`, `:73-77`. Ignored test `CommandTilesReviewTest.aRunOfARemovedTileGivesNothingToANewTileWithTheSameId` | Fix. The store keeps the key `next`, which only grows. The design has the new key. |
| A2 | Medium | An end file that the watchdog of a dead process writes makes a later run of the new process report "took too long", with no output. | `root/RootShell.kt:187`, `:77-79`, `root/LimitScript.kt:19`. Ignored test `RootShellScriptReviewTest.anEndFileOfTheWatchdogOfADeadProcessDoesNotMakeTheNextRunATimeout` | Fix. The script file name starts with a token of the process. The command stays under 255 bytes. The design says so. |
| A3 | Low | The volume receiver can stay registered after another app covers the Hub with the Device Panel open. | `Hub.kt:167-174`, `panel/DevicePanel.kt:76`. Needs the device: `dumpsys activity broadcasts` | Fix. The class `Hub` gives the volume as a flow that follows the same gate as the Device Functions. Check on the device. |
| A4 | Low | The test `aValueThatTheFirmwareChangesAfterTheWriteIsAFailure` passes for the wrong reason. The code is correct. | Active test `DeviceFunctionsReviewTest.aPerformanceWriteWithTheRightOutputAndAnotherReadIsAFailure` | No change. The review test covers the case. |
| A5 | Low | The spec scenario "Root Helper is not available" says "does not answer". The design gives "took too long" for a helper that hangs. | `command-tiles` spec, design section "Command Tiles in `commands`" | No code change. The scenario now says "the Hub cannot reach the Root Helper". |
| B1 | Medium | A tap on another row of the editor during a text edit does nothing, and the text focus stays on a row with no field. A tap on "Save" saves nothing. | `devicepage/CommandsModel.kt:71-73`, `CommandsSection.kt:157`. Ignored tests `aTapOnSaveWhileTheCommandRowHasTheTextFocusSavesTheTile` and `aTapOnAnotherRowNeverLeavesTheTextFocusOnARowThatHasNoField`. The main session read the code and confirms it | Fix. A touch on another row ends the text focus first. |
| B2 | Low | On the Device Page, a drag on a slider gives the confirm feedback for each place. A tap on the selected segment or colour writes the same value again. | `devicepage/DevicePage.kt:235-244`, `:302` | Fix. A slider place gives the move feedback. A tap on the selected value changes nothing and is silent. |
| B3 | Low | A close and an open of the panel within the slide of 150 ms keep the old focus and scroll. | `panel/DevicePanel.kt:85`, `PanelOverlay.kt:29`. Needs the device | Fix. The focus starts on the performance row at each open. |
| B4 | Low | The remove question takes L1 and Start and does nothing. | `devicepage/CommandsModel.kt:88`. Ignored test `homeOnTheRemoveQuestionKeepsTheDefaultOfTheHub` | Fix for the Home action. Start stays with no effect while the question is open. |
| B5 | Low | A slider whose value the Hub cannot read shows "0%" and place 0. | `panel/DevicePanel.kt:82`, `devicepage/DevicePage.kt:119` | Fix. Such a slider shows "-" and no thumb, and a move on it is silent. |
| B6a | Low | The remove question opens with "Remove" in focus, so two confirms remove a tile. The spec asks only for a second confirm. | `devicepage/CommandsModel.kt` | Fix. The focus starts on "Keep". The owner can reverse it. |
| B6b | Low | The spec says that the commands section shows the output of the last run. The output is in the editor only. | `command-tiles` spec, design | No change. The editor is a part of the commands section, and the list row shows the result. |

No finding is open.

## Found correct by the reviewers

- The command text and the read rule of each Device Function, the failure conditions of a write, the one value that waits, and the gate of the observers and the readings.
- The client of the Root Helper: inline or script by the wrapped length, the limit script on a real shell, the removal of the files, the two clients with their own folders.
- The Command Tile store and runner: one run at a time, the result table, the cut of the output, the refused tiles.
- The routing: the panel layer, the defaults of each page, the close rules, the text focus, the reset of the stick drivers.
- The focus moves of the panel for 0 to 7 Command Tiles, the Device Page moves and legends, the Library options panel, the home screen, the Italian strings, and the width of the segmented labels.
