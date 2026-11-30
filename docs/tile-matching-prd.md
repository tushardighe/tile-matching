# Simple Tile Matching: Product Requirements

Version 1.1, 30 November 2026

Version 1.1 adds the memory game (section 5.11) and the choice between the two games (section 5.9).

A standalone app: it shares no code, data, settings or files with any other app, and this document contains everything needed to build it.

## 1. Purpose

Two matching games for an 88-year-old with low vision, played on the same board of twenty-four tiles, each with a bold shape in one dark colour.

- **Matching game:** the tiles lie face up. She taps two that are the same and they clear. It is a gentle looking-and-finding game with no memory element.
- **Memory game:** the tiles lie face down and one is turned up at a time. She looks for the partner of the tile that is up, and remembers the tiles she has seen on the way.

Neither game can be lost.

## 2. Design rules

These apply to every screen and override any other consideration.

1. **Nothing is communicated by colour alone.** Every state is also carried by a shape, a frame, a line or words. The player has low vision and difficulty telling some colours apart, green and purple in particular.
2. **Dark on light, high contrast.** Everything that matters is drawn in `#3D1029` on white, pale pink or yellow, at a contrast of at least 7:1.
3. **Large.** No control on her screen is smaller than 100 mockup pixels in either dimension.
4. **Tap only.** No dragging, swiping, long presses or double taps on her screen.
5. **Nothing is ever lost by accident.** The game saves itself after every move. Starting a new game asks first.
6. **No pressure.** No timer, no ranking, no streaks, no statistics. The one exception is the memory game's count of turns and her own best (section 5.11), which is never compared with anyone else's and never shown as a failure.
7. **No choices on her screen.** Every option lives in the settings sheet. Her screen has only the controls needed to play. The one exception is which of the two games to start, asked on the New game card and the finish card.

## 3. Target device and platform

- OnePlus 12.1 inch tablet, Android 15 (confirm with `adb shell getprop ro.product.model` and `adb shell getprop ro.build.version.release`).
- Tablet only. Portrait and landscape.
- Kotlin, Jetpack Compose, single activity. `minSdk 30`.
- `INTERNET` permission, used only to read the settings sheet.
- Sideloaded APK, installed and launched like any other app. Its own project, package name and repository. No shared modules or libraries with other apps beyond public open-source dependencies.

## 4. Reference mockup

Canvas page: https://claude.ai/artifact/1gV2MMd1LN9kVrYua8mxe2#page-tiles

Two playable artboards: Landscape (1260 x 890) and Portrait (890 x 1260). The "ends of rows only" tweak shows the optional harder rule. Pixel values in this document are mockup pixels. Convert with:

```
scale = min(screenWidthDp, screenHeightDp) / 890
dp = mockupPx * scale
```

The mockup omits the New game confirmation card, all animation and the memory game; all three are specified here.

## 5. The game screen

### Shared elements

- **Headline:** shows the game's name (accent colour, weight 900) until there is something to say, then a short message (27 to 28 px, `#3D1029`, up to two lines). A message stays until her next accepted tap.
- **Flower:** 76 px, beside the headline. Decorative on a short tap. A 2 second hold opens Setup (section 7).
- **White buttons** (Undo, Help me): white, 4 px `#3D1029` border, radius 28, 30 px label, weight 900.
- **Accent button** (New game): accent fill, white 30 px label, radius 28.
- **Pressed state:** scale to 97 percent. Soft click sound on every accepted tap if sounds are on.
- **Debounce:** ignore a second tap on the same control within 300 ms.

### 5.1 Layout

Padding 40 on all sides. Gaps 18 between rows.

**Landscape:** the board is a 770 square on the left. The right column (gap 36) holds:

| Row | Height | Content |
|---|---|---|
| 1 | 84 | Headline and flower |
| 2 | fills | Progress panel |
| 3 | 100 | Undo, Help me (equal, gap 12). If only one of the two is shown it takes the whole row; if neither is, the row is left out and the panel fills the space. |
| 4 | 100 | New game |

**Portrait:** one column, 810 wide: headline (84), board (810 square), progress panel (fills, about 132), then one 100 high row with Undo and Help me on the left (three fifths) and New game on the right. If only one of Undo and Help me is shown, it and New game share the row equally; if neither is, New game takes the whole row.

### 5.2 Board and tiles

- Six columns by four rows in both orientations, 12 px gaps. Tiles are taller than wide (about 118 x 183).
- Tile: white, 4 px `#3D1029` border, radius 20, a solid shadow 6 px down in `#3D1029`.
- Shape: centred, 78 percent of the tile's width, filled `#3D1029`. Every shape is the same colour; they differ only in outline.
- Selected or suggested tile: `#FFD166`, 8 px `#3D1029` border, no shadow.
- A cleared tile leaves its place empty. Tiles never move or close up.

### 5.3 The twelve shapes

SVG paths on a 24 unit square, drawn with the even-odd fill rule:

| Shape | Path |
|---|---|
| Circle | `M12 3a9 9 0 1 0 0 18a9 9 0 0 0 0-18z` |
| Square | `M4 4h16v16H4z` |
| Triangle | `M12 3l10 18H2z` |
| Star | `M12 2l3 7h7l-5.5 4.5 2 7.5-6.5-4.5L5.5 21l2-7.5L2 9h7z` |
| Heart | `M12 21C5 15 2 11.5 2 8a5 5 0 0 1 10-1.5A5 5 0 0 1 22 8c0 3.5-3 7-10 13z` |
| Plus | `M9 3h6v6h6v6h-6v6H9v-6H3V9h6z` |
| Moon | `M15 3a9 9 0 1 0 6 15A8 8 0 0 1 15 3z` |
| Ring | `M12 3a9 9 0 1 0 0 18a9 9 0 0 0 0-18zm0 5a4 4 0 1 1 0 8a4 4 0 0 1 0-8z` |
| House | `M12 3l10 9h-3v9H5v-9H2z` |
| Arrow | `M12 2l9 10h-5v10H8V12H3z` |
| Two bars | `M3 4h18v6H3zM3 14h18v6H3z` |
| Cross | `M6 3l6 6 6-6 3 3-6 6 6 6-3 3-6-6-6 6-3-3 6-6-6-6z` |

Each shape appears on exactly two tiles. Positions are shuffled for every new game.

### 5.4 Playing

Sections 5.4 to 5.7 describe the matching game. Section 5.11 says how the memory game differs.

- Tapping a tile selects it.
- Tapping a second tile with the same shape clears both: they fade out over 300 ms and the headline reads "A pair! Well spotted."
- Tapping a second tile with a different shape: the headline reads "Those two are different. Try another." and the second tile becomes the selected one. Nothing is counted and nothing else happens.
- Tapping the selected tile again deselects it.

### 5.5 Progress panel

White, 4 px `#F3A9C4` border, radius 28. "n of 12" at 64 px, weight 900, with "pairs found" at 28 px below it. With fewer pairs in play (section 8), the total changes to match.

### 5.6 Help me

Two matching tiles take the selected appearance and the headline reads "These two match. Tap them both." She still taps them herself. No limit and no count.

### 5.7 Undo

Brings back the last pair she cleared. Unlimited steps back to the start of the game.

### 5.8 Finishing

When every tile is cleared, show a centred card: a large flower (140), "Well done!" (60 px, accent), "You found every pair." (30 px) and the two game buttons of section 5.9, **Matching game** and **Memory game**. There is no Keep playing button, and tapping outside the card does nothing. A short, gentle chime plays if sounds are on.

### 5.9 New game

- Tapping New game shows a centred card over a dimmed screen: "Start a new game?" (50 px), "This game will be cleared." (30 px), then a row of two 110 px high accent buttons, **Matching game** on the left and **Memory game** on the right (white 34 px labels, radius 30, gap 16), and below it a full-width 110 px high **Keep playing** button (white, dark border).
- Tapping a game button starts that game at once with a fresh shuffle.
- Tapping outside the card or pressing system Back is the same as Keep playing.
- The first game after installing is a matching game.

### 5.10 Other behaviour

- Opening the app always resumes the game in progress. There is no title screen or menu.
- System Back on the game screen does nothing. Home leaves the app.
- The screen stays on while the game is in the foreground.
- Status bar hidden (immersive mode).
- Rotation relayouts in place and keeps the selection.

### 5.11 The memory game

The board, the shapes, the number of pairs, the headline, the flower, New game, saving and rotation are as in the matching game. The differences:

**Tiles**

- A face-down tile is filled with the accent colour, with the usual 4 px `#3D1029` border, radius and shadow, and a small flower (half the tile's width) in its centre drawn as in section 9 but with a white centre. Its shape is not shown, and a screen reader calls it "Face-down tile".
- The face-up tile looks like a tile of the matching game: white with its shape.
- Exactly one tile is face up at any time while the game is in progress. A new game starts with one tile, chosen at random, already face up.

**Playing**

- Tapping a face-down tile turns it up. That is one turn.
- If its shape differs from the tile that was up, the earlier tile turns face down and the new one stays up. The headline shows no message: a miss is the ordinary course of this game.
- If its shape is the same, the pair is made. Both tiles take the selected appearance, stay in view for 500 ms, then fade out over 300 ms, and the headline reads "A pair! Well spotted." At once the app turns up another remaining tile, chosen at random, so there is always one tile whose partner she is looking for. That tile is not counted as a turn.
- Tapping the tile that is already up does nothing.

**Progress panel**

Two figures in the style of section 5.5: "n of 12" over "pairs found", and the number of turns over "turns" ("turn" for one). In landscape the second sits below the first, 36 px apart; in portrait they sit side by side, each in half the panel.

**Help me**

The face-down partner of the tile that is up takes the selected colour and the 8 px border while staying face down, the face-up tile takes the selected appearance, and the headline reads "This one matches. Tap it." She still taps it herself, and that tap is a turn. Tapping any other tile drops the suggestion.

**Undo**

There is no Undo in the memory game, because a tile she has seen cannot be unseen. The button is not shown.

**Finishing**

The card of section 5.8, with "You found every pair in n turns." in place of "You found every pair.", and one more line below it:

- "That is your best yet!" (`#3D1029`) when she finished in fewer turns than her best before this game.
- Otherwise "Your best: n turns".

Her best is the fewest turns in which she has finished a memory game. It is kept separately for each number of pairs. Besides this card it is shown only on the Setup screen, where the admin can correct or clear it (section 7). The first game she finishes sets it without being called a best.

**Settings**

`pairs`, `help_button`, `colour` and `sounds` apply as in the matching game. `rule` does not apply: every tile can always be turned.

## 6. Options set from the sheet

### 6.1 Number of pairs

| `pairs` | Grid (columns x rows) | Shapes used |
|---|---|---|
| 12 (default) | 6 x 4 | All twelve |
| 8 | 4 x 4 | The first eight in the table |
| 6 | 4 x 3 | The first six in the table |

Fewer pairs give larger tiles. The board stays a square area and the tiles stretch to fill it.

### 6.2 Rule

- `any` (default): any two matching tiles can be cleared.
- `ends_of_rows`: a tile can be chosen only if the place to its left or to its right is empty or is the edge of the board. A tile that cannot be chosen is pale pink `#F8DCE7` with a 4 px dashed `#C99BB0` border, no shadow, and its shape at 35 percent opacity. Tapping one shows "That one is not free yet. Pick one at the end of a row." Under this rule the deal is built by placing pairs in reverse order of a valid solution, so every game can be finished, and Help me only suggests pairs that are free. The rule applies to the matching game only.

## 7. Setup screen

Reached by pressing and holding the flower for 2 seconds. A thin ring fills around the flower from the 0.5 second mark; releasing early cancels. No password. It is the only screen besides the game.

Contents:

1. **Settings sheet link:** a text field and a Save button.
2. **Refresh now:** fetches the sheet immediately.
3. **Status:** time of the last successful fetch, or the last error in plain words.
4. **Current settings:** a read-only list of every setting in section 8 with the value now in use and whether it came from the sheet or is the default.
5. **Memory game best:** her fewest turns (section 5.11) for each of the three board sizes, each in a number field, with a Save button. The admin can type a number or empty a field to clear it, for instance after his own test games. A number smaller than the number of pairs is not kept, since no game can be finished in fewer turns.
6. **Back to the game.**

There are no editable settings on this screen other than the link. The best scores are her record, not a setting.

## 8. Remote settings from a Google Sheet

The admin changes options by editing a Google Sheet shared as "anyone with the link can view". The app has its own sheet link, its own fetching and parsing code, and its own cache. It does not read any other app's link or settings.

The app reads only a tab named `Tiles`. The admin may keep that tab in a spreadsheet of its own or alongside tabs used for other purposes.

### 8.1 Sheet format

Two columns, a header row, then one setting per row:

| setting | value |
|---|---|
| pairs | 12 |
| rule | any |
| help_button | yes |
| colour | rose |
| sounds | yes |

### 8.2 Settings

| Setting | Allowed values | Default | Takes effect |
|---|---|---|---|
| pairs | `12`, `8`, `6` | `12` | Next new game |
| rule | `any`, `ends_of_rows` | `any` | Next new matching game |
| help_button | `yes`, `no` | `yes` | Immediately |
| colour | `rose`, `plum`, `lavender` | `rose` | Immediately |
| sounds | `yes`, `no` | `yes` | Immediately |

`colour` sets the accent (headline, New game button): rose `#A8245F`, plum `#6E2A7F`, lavender `#5B4A9E`.

A setting marked "next new game" never interrupts a game in progress.

### 8.3 Fetching

- Read the tab as CSV over HTTPS: `https://docs.google.com/spreadsheets/d/<sheet id>/gviz/tq?tqx=out:csv&sheet=Tiles`. Extract the sheet id from whatever link form the admin pastes.
- Fetch when the app comes to the foreground if the last successful fetch is more than 15 minutes old, and on Refresh now.
- Timeout 10 seconds. Fetching never blocks or delays the game.
- Cache the last good settings in the app's private storage. Offline, or on any error, keep using the cache; with no cache, use the defaults.
- Parsing is forgiving: names and values are trimmed and case-insensitive; `yes/no`, `true/false`, `on/off` and `1/0` are all accepted; unknown rows are ignored; an invalid value falls back to that setting's default and is reported on the Setup screen.
- She never sees an error, a loading indicator or any sign that a fetch happened.
- Only settings are read. The app sends nothing about her play anywhere.

## 9. Visual design

| Token | Value |
|---|---|
| Ground | `#FFF0F5` |
| Ink | `#3D1029` |
| Secondary text | `#5C2A44` |
| Accent, default (rose) | `#A8245F` |
| Soft line | `#C99BB0` |
| Pale pink | `#F8DCE7` |
| Selected or suggested | `#FFD166` |
| Soft border and shadow | `#F3A9C4` |
| Dimmed overlay | `#3D1029` at 60 percent |

- **Typeface:** Nunito 700 and 900, bundled (SIL Open Font License).
- **Flower:** drawn in code, no image assets. On a 24 unit square: five round petals of radius 4 in `#EE7FA8`, centred at (12, 6.5), (17.2, 10.3), (15.2, 16.4), (8.8, 16.4) and (6.8, 10.3), and a centre of radius 2.6 at (12, 12) in `#FFD166`.
- **Cards over the screen:** white, radius 40, padding 48, 640 wide, centred.

## 10. Language

- All text from string resources, English and Hindi, chosen by the device language.
- Numbers are always Western numerals.
- Strings to translate: Tile matching, Undo, Help me, n of 12, pairs found, A pair! Well spotted., Those two are different. Try another., These two match. Tap them both., That one is not free yet. Pick one at the end of a row., Well done!, You found every pair., Start a new game?, This game will be cleared., Keep playing, New game, and the Setup screen text.
- For the memory game: Matching game, Memory game, This one matches. Tap it., turn and turns, You found every pair in n turns., Your best: n turns, That is your best yet!, Face-down tile. In Hindi the two games are "मिलान का खेल" and "याद का खेल".

## 11. Saved state

Stored in the app's private storage and written after every move: which of the two games it is, the position and shape of every tile, which are cleared, the selected tile (in the memory game, the tile that is face up), the undo history and the number of turns. Also the sheet link, the cached settings, and her best number of turns for each board size. A corrupt save falls back to a fresh matching game without a crash or a message. A save written before version 1.1 opens as a matching game.

## 12. Out of scope

Stacked layers, timers, scores other than the memory game's turns, shuffling during a game, coloured or pictorial tiles, and any way to choose a game from the settings sheet. Also: adverts, accounts, sharing, achievements, daily challenges, themes, phone layout, and any in-app settings other than the sheet link.

## 13. Acceptance tests on the tablet

1. Tapping two tiles with the same shape clears both and the count goes up by one.
2. Tapping two different tiles shows the message, and the second tile is now the selected one.
3. Help me highlights two tiles that match and does not clear them.
4. Undo restores the last cleared pair to its original places.
5. Clearing the last pair shows "Well done!".
6. Setting `pairs` to 6 in the sheet gives a 4 x 3 board with larger tiles from the next new game, and the panel reads "n of 6".
7. With `rule` set to `ends_of_rows`, blocked tiles are dashed and faded, and 50 automated games played with Help me alone all finish.
8. Rotating keeps the selected tile selected.
9. Reopening the app after a reboot shows the same game exactly as she left it.
10. New game during a game asks first, and Keep playing returns with nothing changed. Each of the two game buttons starts that game.
11. Viewed in greyscale (Developer options, Simulate colour space, Monochromacy), every state is still distinguishable.
12. With Wi-Fi off, the app starts and plays normally using the last settings, with no visible error.
13. An invalid value in the sheet falls back to the default and is reported on the Setup screen.
14. Holding the flower for 2 seconds opens Setup, and a short tap does nothing.
15. Switching the device language to Hindi changes all text.
16. A memory game starts with one tile face up and the rest face down. Tapping a tile with a different shape turns it up and the earlier one down, and the turns go up by one.
17. In the memory game, tapping the partner of the face-up tile clears both, the count of pairs goes up by one, and another tile is turned up without adding a turn.
18. In the memory game, Help me highlights the partner without turning it up, and there is no Undo button.
19. Finishing a memory game shows the number of turns and her best. Finishing another in fewer turns shows "That is your best yet!".
20. Reopening the app during a memory game shows the same tile face up and the same turns.
21. Viewed in greyscale, face-down, face-up and suggested tiles are still distinguishable.
22. On the Setup screen, emptying a best score and saving clears it, and typing a number sets it; the next finished memory game is compared with that number.

## 14. Suggested build order

1. Board, tiles and matching, with unit tests.
2. Help me, Undo, saved state, the finish card.
3. Both orientations and the three board sizes.
4. The `ends_of_rows` rule and its solvable deal.
5. Setup screen and sheet settings.
6. Hindi strings, sounds, and the full acceptance pass.
7. The memory game: face-down tiles, turns, the two-game cards and her best.
