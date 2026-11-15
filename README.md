# StandBy Lite

Minimal StandBy-style widget screen. 8 widgets: Flip clock, Stopwatch, Stopwatch chart,
Countdown, Battery, Calendar, Music player, Next alarm.

## Build
1. Open this folder in Android Studio (Koala or newer), let Gradle sync.
2. Build > Build APK(s), or in a terminal: `./gradlew assembleRelease`
   (if `gradlew` is missing: `gradle wrapper --gradle-version 8.9` once).
3. APK: `app/build/outputs/apk/release/app-release.apk` (signed with the debug key, installs directly).

## Use
- Long-press a slot to change its widget. Settings is at the bottom right.
- Music widget: tap "Grant access" once (notification access is how Android exposes the current track).

## Add a widget later
1. Create a class implementing `StandbyWidget` (see `core/Widget.kt`, examples in `widgets/`).
2. Add it to the list in `Widgets.registerAll()`.
That is all: the picker, slots and settings pick it up automatically.

## Why it is light on battery
- Black background, no animations, no images.
- Clock/calendar/alarm refresh only on the system's once-a-minute tick (no polling, no wake locks).
- Stopwatch ticks once per second, and only while running.
- Battery and music update from system events, not timers.
- Optional "black screen after N minutes" with minimum brightness; tap to wake.
