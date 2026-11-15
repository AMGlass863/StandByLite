# StandBy Lite (v2)

Minimal StandBy-style widget screen. Widgets: Flip clock, Stopwatch, Stopwatch chart,
Countdown, Battery, Calendar, Music player, Next alarm.

## Build
GitHub: upload everything, then Actions > Build APK > download the `StandByLite-apk` artifact.
Android Studio: open the folder, Build > Build APK(s).

## Using it
- Up to 4 widget slots on screen (Layout tab chooses 1, 2, 3 or 4).
- Swipe up/down inside a slot to move between its widgets; the last page is "Add Widgets".
- Long-press a widget (or tap the pencil) for the edit panel: Layout, Yoga, Design, Border, Options, Help, X.
- Add Widgets > pick a widget > editor: + add more, pencil reorder (arrows, X to remove), Done.
- Music widget: tap "+" / "Apps" to choose media apps. Grant notification access once.
- Stopwatch: if the app is swiped away while running, it comes back paused at the last saved time. Only Reset zeroes it.

## Add a widget later
1. Create a class implementing `StandbyWidget` (`core/Widget.kt`).
2. Add it to `Widgets.registerAll()` (`widgets/Widgets.kt`).
The picker, slots and editor pick it up automatically.

## Battery
Black background, no animations, minute-tick updates only, 1 s ticks only while the stopwatch or a song is playing,
optional black screen after N minutes of no touch.
