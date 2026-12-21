# Atrio

Atrio is the home screen of a Retroid Pocket 6: it starts the apps the owner chose and controls the device hardware.

## Language

### Product

**Hub**:
The fullscreen home app of the device; Atrio is its product name. It shows the owner's chosen apps and the **Device Functions**, and it owns no game library.
_Avoid_: Frontend, dashboard

**Frontend**:
An app that owns a game library and starts emulators, such as ES-DE. The **Hub** starts a Frontend; a Frontend is never part of the **Hub**.
_Avoid_: Launcher

**Backdrop**:
The animated background of the **Hub**: the system wallpaper, or one that the **Hub** draws itself.
_Avoid_: Theme, background, skin

### Apps

**Pinned App**:
An app that the owner placed on the home screen of the **Hub**.
_Avoid_: Favourite, shortcut

**Library**:
The page of the **Hub** that lists every app that is neither a **Pinned App** nor a **Hidden App**.
_Avoid_: App drawer, all apps

**Hidden App**:
An app that the **Hub** never shows.

### Device

**Device Function**:
A hardware behaviour of the device that the owner can set: fan mode, performance mode, stick LEDs, charge limit, refresh rate, controller style, trigger mode.
_Avoid_: Tweak, toggle, quick setting

**Tuning**:
Limits on CPU frequency and GPU power that the owner sets. Tuning is separate from the **Device Functions**, because no **Vendor App** offers it.
_Avoid_: Overclock, TDP, governor

**Device Panel**:
The compact surface that sets the **Device Functions** the owner uses often. It is the same on the home screen and in the **Overlay**.
_Avoid_: Quick settings, control center

**Device Page**:
The page of the **Hub** that holds every **Device Function**, the **Tuning**, the **App Profiles** and the **Command Tiles**.
_Avoid_: Settings, handheld settings

**Overlay**:
The **Device Panel** drawn over a running app, plus live readings such as frame rate and temperature. The owner opens it with a long press of the Home button.
_Avoid_: Floating window, game assistant, HUD

**Performance bar**:
The bar of live readings at the top left of the **Overlay**: frame rate, CPU load, memory in use, temperature, power and clock. A switch keeps it over each app while the Overlay is closed.
_Avoid_: Readings bar, readings over apps, HUD

**App Profile**:
The **Device Function** and **Tuning** values that apply while one app is in the foreground. The previous values return when the app leaves it.
_Avoid_: Per-game config, scheme

**Touch Scheme**:
A map from the physical buttons and sticks to touches on the screen, made for one app that has no gamepad support.
_Avoid_: Gamepad config, key mapping, profile

**Command Tile**:
A tile that runs a shell command the owner wrote, as root, through the **Root Helper**.
_Avoid_: Script, macro, shortcut

**Vendor App**:
An app that the manufacturer preinstalls with system identity: Handheld Settings, Game Assistant, the stock launcher, the updater, and the **Controller Driver**.
_Avoid_: Stock app, system app

**Controller Driver**:
The **Vendor App** that talks to the built-in controller and turns a **Touch Scheme** into touches. It is the one **Vendor App** that the **Hub** leaves running.
_Avoid_: Mapping app, key mapper, MCU

**Root Helper**:
The firmware service that runs a shell command as root for any app that asks. The **Hub** uses it to set **Device Functions** and to tune the system.
_Avoid_: Backdoor, PServer, su
