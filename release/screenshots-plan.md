# Screenshots plan

Capture from a debug build with the sample puzzle below, so no real ad shows. Turn on airplane mode first: then the banner area stays empty and no "Test Ad" gets into a picture. Set the clock to 10:00, full battery, no notifications (Android demo mode).

Play Console accepts PNG or JPEG, 2 to 8 pictures per device type. Use 1080 × 1920 px portrait for phones and 2560 × 1600 px landscape for 10-inch tablets. The caption goes above the phone frame on a cream background, in Source Serif 4. Translate the captions together with the store listing.

## Phone (8)

| # | Caption | App state to capture |
| --- | --- | --- |
| 1 | Number fill-ins the way you know them | Play screen, 13 × 13 Medium, puzzle 12, about half filled in, one space selected, light theme |
| 2 | Large print for comfortable reading | Play screen, 9 × 9 Easy, Large print on, about a third filled in |
| 3 | Hints explain the logic first | Play screen, 13 × 13, hint panel open with "Only one open number has a 7 in the third position" |
| 4 | Used numbers are crossed out for you | Play screen, 13 × 13, list scrolled to the 5-digit group with about half crossed out |
| 5 | 4,800 puzzles, five sizes, four levels | Library, 15 × 15, Hard tab, two solved and two started |
| 6 | A new puzzle every day | Calendar, a past month with most days solved, streak of 12 |
| 7 | Easy on the eyes at night | Play screen, 15 × 15, dark theme, high contrast |
| 8 | Print one puzzle or a page of four | Android print preview of "Print a page of four" from the library |

## 10-inch tablet (4)

| # | Caption | App state to capture |
| --- | --- | --- |
| 1 | Grid and list side by side | Play screen, 15 × 15 Hard, half filled in, landscape |
| 2 | Room for the largest grids | Play screen, 17 × 17 Expert, Large print on |
| 3 | Everything on one tidy page | Home with the Continue card and the daily puzzle |
| 4 | Left-handed? So is the app | Play screen, 13 × 13, Left-handed on |

The same states exist as sample states in `app/src/test/kotlin/com/jodmdia/numberfillin/Screens.kt`, and reference pictures of most of them are in `app/src/test/screenshots`. Those pictures show the screen without status bar and are for tests. Take the store pictures from a device or emulator.
