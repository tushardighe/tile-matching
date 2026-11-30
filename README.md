# Tile Matching

A matching game for an 88-year-old with low vision. Twenty-four tiles lie face up, each with a bold dark shape. She taps two that are the same and they clear. There is no memory element, no timer and no way to lose.

Android tablet app in Kotlin and Jetpack Compose, single activity, `minSdk 30`, package `app.tilematching`. The full requirements are in [docs/tile-matching-prd.md](docs/tile-matching-prd.md).

## The two games

New game asks which game to start.

- **Matching game:** every tile is face up. She taps two that are the same.
- **Memory game:** the tiles are face down and one is turned up. Tapping another tile turns it up and the first one back down, unless the two are the same, in which case both clear and the app turns up another tile. The panel counts her turns (tiles she turned over), and the win card shows her fewest turns for that board size. Setup lists these best scores, and they can be changed or cleared there, for instance after testing. There is no Undo. Help me highlights the face-down partner of the tile that is up. The `rule` setting does not apply.

## Build and install

```
./gradlew testDebugUnitTest assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

The build uses the JDK named in `gradle.properties` and the SDK named in `local.properties`.

## Settings sheet

Options are changed in a Google Sheet, not in the app. Hold the flower for 2 seconds to open Setup, paste the sheet's link and tap Save.

- The tab must be named `Tiles`. The spreadsheet file can have any name.
- Share the spreadsheet as "Anyone with the link can view".
- Format the value column as plain text (Format, Number, Plain text), or Google can send the `pairs` number as an empty cell.

| setting | value | allowed values | takes effect |
|---|---|---|---|
| pairs | 12 | `12`, `8`, `6` | next new game |
| rule | any | `any`, `ends_of_rows` | next new game |
| help_button | yes | `yes`, `no` | immediately |
| colour | rose | `rose`, `plum`, `lavender` | immediately |
| sounds | yes | `yes`, `no` | immediately |

The first row of the tab is the header `setting`, `value`. A row that is left out uses its default, which is the value shown above.

## Screenshots

Taken on an emulator set to the tablet's resolution (3000 x 2120, Android 15). The files are in [docs/screenshots](docs/screenshots).

| | Landscape | Portrait |
|---|---|---|
| New game | <img src="docs/screenshots/01-new-game-landscape.png" width="420"> | <img src="docs/screenshots/01-new-game-portrait.png" width="260"> |
| A pair found | <img src="docs/screenshots/02-pair-found-landscape.png" width="420"> | <img src="docs/screenshots/02-pair-found-portrait.png" width="260"> |
| Two different tiles: the second stays selected | <img src="docs/screenshots/03-selected-then-different-landscape.png" width="420"> | <img src="docs/screenshots/03-selected-then-different-portrait.png" width="260"> |
| Help me | <img src="docs/screenshots/04-help-me-landscape.png" width="420"> | <img src="docs/screenshots/04-help-me-portrait.png" width="260"> |
| New game asks first (before the memory game was added) | <img src="docs/screenshots/05-new-game-card-landscape.png" width="420"> | <img src="docs/screenshots/05-new-game-card-portrait.png" width="260"> |
| Every pair found | <img src="docs/screenshots/06-well-done-landscape.png" width="420"> | <img src="docs/screenshots/06-well-done-portrait.png" width="260"> |
| `rule` = `ends_of_rows`, after tapping a blocked tile | <img src="docs/screenshots/07-ends-of-rows-blocked-landscape.png" width="420"> | <img src="docs/screenshots/07-ends-of-rows-blocked-portrait.png" width="260"> |
| `pairs` = `8` | <img src="docs/screenshots/08-8-pairs-landscape.png" width="420"> | <img src="docs/screenshots/08-8-pairs-portrait.png" width="260"> |
| `pairs` = `6` | <img src="docs/screenshots/09-6-pairs-landscape.png" width="420"> | <img src="docs/screenshots/09-6-pairs-portrait.png" width="260"> |
| Hindi | <img src="docs/screenshots/10-hindi-landscape.png" width="420"> | <img src="docs/screenshots/10-hindi-portrait.png" width="260"> |
| Setup | <img src="docs/screenshots/12-setup-landscape.png" width="420"> | <img src="docs/screenshots/12-setup-portrait.png" width="260"> |

The lower part of Setup as it is now, with her best memory-game scores (taken on the tablet; the Setup screenshots above predate this section):

<img src="docs/screenshots/17-setup-best-scores-landscape.png" width="420">

The memory game, taken on the tablet (2800 x 1980, Android 16):

| | Landscape | Portrait |
|---|---|---|
| Memory game | <img src="docs/screenshots/13-memory-game-landscape.png" width="420"> | <img src="docs/screenshots/13-memory-game-portrait.png" width="260"> |
| Help me in the memory game | <img src="docs/screenshots/14-memory-help-me-landscape.png" width="420"> | |
| New game asks which game | <img src="docs/screenshots/15-choose-game-landscape.png" width="420"> | |
| Memory game finished | <img src="docs/screenshots/16-memory-well-done-landscape.png" width="420"> | |

The ring that fills around the flower while it is held:

<img src="docs/screenshots/11-flower-hold-ring-portrait.png" width="260">

## Licences

Nunito is bundled under the SIL Open Font License; see [docs/Nunito-OFL.txt](docs/Nunito-OFL.txt).
