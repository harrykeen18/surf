# Hand-off: multi-spot board (option A) and aligned spot/day pages

This is the brief for implementing the design picked from the canvas
"Surf board options" (https://claude.ai/artifact/BSUmmd45oeyXKNDh6cm7H2):
**Option A, the grid board**, and the row **"Existing screens, brought in line with the board"**
(spot page and day page). Options B and C are not being built.

Read `BRIEF.md` in this folder for the platform constraints (3 colours, fixed type variants,
27 × 31 grid, 1 unit = 40 px ≈ 15 dp). All sizes below are in **grid units (u)**; use
`gridUnitsAsDp()`. "content" / "secondary" mean `LightThemeTokens.colors.content` /
`contentSecondary`. Everything must work in dark and light themes.

Code lives in `tool/src/main/kotlin/com/harrykeen/surf/`. Reuse `RatingMeter`, `Skyline`,
`DirectionArrow`, `SurfCurve` in `Glyphs.kt` (add size parameters rather than new glyphs) and
`SurfFormat` for all strings.

## Shared visual rules (all three screens)

| Meaning | Encoding |
|---|---|
| Rating | `RatingMeter`: 6 squares, filled = content, empty = 1 dp secondary outline. Always next to a rating word. |
| Best day for a spot (board, spot page) / best session (day page) | **Outline**: ~1 dp (3 px) content-coloured rectangle round the cell/row. One per spot / per day. |
| Low confidence (`conf == "low"`) | Size and words in secondary, meter filled in secondary, `?` after the size (`SurfFormat.unsure`). |
| Passed session | Dashed stub in `Skyline` (already implemented). |

"Best day" = highest `r` among the spot's days that are **not** low confidence; ties go to the
earliest day. Use the same rule everywhere (update `SurfFormat.bestDay` if it differs, and make it
cover all available days, not just 7).

## 1. Home becomes the board (`SurfHomeScreen`)

Replace the current list with a grid: spots down, days across.

```
 ┌──────────────────────────────────────────────┐  0u
 │ [settings]          Surf          [refresh]  │  top bar 3u
 ├────────────┬───────┬───────┬───────┬───────┬─┤  3u
 │ Sizes in ft│ Today │ Tue   │ Wed   │ Thu   │F│  day header 2u (sticky)
 │ Mon 06:00  │ Mon 14│ 15    │ 16    │ 17    │r│
 ├────────────┼───────┼───────┼───────┼───────┼─┤  5u
 │ Carcavelos │ 0–1   │┏5–7━┓ │ 4–6   │ 3–4   │3│  row 4u
 │            │ ■□□□□□│┃■■■■■□│ ■■■■□□│ ■■■■□□│■│
 │            │ poor  │┗good┛ │fair–gd│fair–gd│ │
 ├────────────┼───────┼───────┼───────┼───────┼─┤
 │ Santo Amaro│  …                              │
 │ de Oeiras  │                                 │
 │    …  (5½ rows visible, scroll for more)     │
 ├──────────────────────────────────────────────┤ 27u
 │  PREV          [list]                 NEXT   │  bottom bar 4u
 └──────────────────────────────────────────────┘ 31u
```

**Bars**
- Top bar: left icon `SETTINGS` (opens the spot picker), centre text "Surf", right icon `REFRESH`
  (disabled while loading). These move up from the bottom bar.
- Bottom bar: `PREV` (text) · `LIST`-style icon (toggle board ↔ the old list view; optional, can
  ship later, keep the old list composable) · `NEXT` (text). PREV disabled on the first page,
  NEXT disabled on the last.

**Layout (content area 24u tall)**
- Left margin 1u. Right edge of the grid at 25u; the vertical scrollbar sits in the last 2u.
- **Corner cell** (top-left, 6u × 2u): two lines, Detail, secondary: "Sizes in ft" and the
  forecast time / freshness (`SurfFormat.freshness`, e.g. "Mon 06:00", or "Updating…" / "Offline · …").
- **Day header** (2u tall, sticky, does not scroll vertically): one column per day, 4u wide, text
  left-aligned with ~0.45u left padding. Line 1 Copy: "Today" for day 0, otherwise weekday
  ("Tue"). Line 2 Detail, secondary: date ("Mon 14" for today, then just the day number "15").
  1 dp secondary rule under the header.
- **Name column** (6u wide, sticky, does not scroll sideways): full `spot.name`, Copy, up to 2
  lines (wraps, e.g. "Santo Amaro / de Oeiras"), vertically centred in the 4u row, ~0.5u right
  padding. Tap → `SpotScreen`.
- **Day columns**: 4u wide. The viewport for days is 18u (from 7u to 25u, right after the 1u margin and 6u name column): **4 whole columns plus
  the left half of a 5th**, clipped at the right edge. The cut-off 5th column is the cue that
  there is more to the right; there is no other arrow/indicator.
- **Rows**: 4u tall, 1 dp secondary rule at the bottom of each row (across the name column too).
  With 6 spots, 5½ rows are visible; the half row is the cue to scroll.
- Vertical scroll moves names and cells together; the header and corner stay put. Use the
  standard thin scrollbar on the right of the rows area only.

**Cell (4u × 4u)**, tap → `DayScreen` for that spot at that day
- Inset ~0.15u. Inside, the best-day outline when it applies (reserve the outline's space in every
  cell so contents don't shift).
- Contents, left-aligned (~0.25u left padding), vertically centred, ~0.25u between lines:
  1. Size band, **Copy**, content (secondary if low confidence), with `+` and `?` as usual,
     no "ft" (the corner cell says ft). e.g. `5–7`, `10–12+`, `3–4+?`.
  2. `RatingMeter` with cells ~0.4u (6 dp) and gaps ~0.125u (2 dp).
  3. Rating word, **Detail**, secondary, one line, no wrap. Use short forms in the board only so
     they fit 4u: `poor to fair` → `poor–fair`, `fair to good` → `fair–good`; others unchanged.
     Add `SurfFormat.shortRatingWord(...)`.

**Sideways paging**
- Columns snap. Swipe left/right or PREV/NEXT moves **4 days at a time**: pages start at day 0, 4,
  8 (Today–Thu, Fri–Mon, Tue–Wed for 10 days). Last page may show fewer columns; that's fine.
- Header and cells move together; names stay.
- Don't auto-return to Today; reset to page 0 when the screen is reopened.

**States**: keep the existing "Getting the forecast…", "No spots chosen…" and error/offline text.

## 2. Spot page (`SpotScreen`)

Top bar: back · spot name · (unchanged otherwise). Content, top to bottom:

1. Meta line, Fine/Detail, secondary: "Lisbon, PT · beach · faces SSW" (as now).
2. **New answer line** (~1.6u tall, tap → DayScreen for that day): "Best" in secondary, then
   in Copy: `Tue 15 · 5–7 ft`, `RatingMeter`, `good`. Uses the shared best-day rule.
3. `SurfCurve` (as now, ~7.5u tall), with one change: the rating strip under the curve is
   **per session (3 bars a day, AM / Noon / PM)** rather than 3-hourly, so it matches the board's
   rating language. Passed sessions are dashed stubs. Keep the dashed midnight lines and day labels.
4. **Day rows**, one per day, **2u tall** (was ~3u), so all days fit with one short scroll.
   Columns: day label (Copy, ~4.75u: "Today", "Tue 15") · size (Copy, ~4.75u, with " ft",
   `+`, `?`) · `RatingMeter` (~3.75u) · rating word (Fine, secondary, full words, fills) ·
   a small `Skyline` of AM/Noon/PM at the right edge (~1.75u).
   The best day's row gets the outline. Low-confidence rows go secondary as above.
   **Remove the "% fair+" line**; odds live only on the day page.

## 3. Day page (`DayScreen`)

Top bar unchanged (back · date). Content, top to bottom:

1. Spot name, Detail/Fine, secondary.
2. Size band, **Title** (as now).
3. `RatingMeter` at a larger cell size (~0.7u / 11 dp) + rating word in **Subtitle**
   (currently Heading; bump it).
4. **New "when" line**, Copy, medium weight: `Go PM, best around 17:00`. Session = the
   highest-rated session of the day (tie → the one containing `day.best`); time = `day.best`.
   If every session is poor or worse, omit this line.
5. Confidence line (Fine, secondary) + odds line (Fine, content). Odds phrasing stays
   "x in 10 chance of fair or better · a–b ft likely" (this is now the only place odds appear).
6. "Sessions" heading (**Heading**), then one row per session, ~2.6u tall:
   label (Copy, 3u) · [meter + rating word in Copy, with `size · wind label` below in Fine,
   secondary] · right-aligned [`DirectionArrow` + "8 kn ENE" in Copy, wind label in Fine,
   **content colour** (not secondary), since offshore vs onshore decides the session].
   The best session (the one named in step 4) gets the outline.
7. Swell / Tide / Daylight sections unchanged below.

Bottom bar: replace `PREV` / `NEXT` with the target day: `‹ MON 14` and `WED 16 ›`
(Button text, uppercase, `LightBarButton.Text`). First/last day: show only the available side.
Swipe still works.

## Acceptance checklist

- [ ] Board shows all chosen spots × all feed days; 4 + ½ columns and 5½ rows visible at once.
- [ ] Names column and day header stay fixed while scrolling the other way.
- [ ] Swipe and PREV/NEXT page by 4 days and snap; PREV/NEXT disable at the ends.
- [ ] Best-day outline: one per spot on the board and spot page, same day in both.
- [ ] Low-confidence days are grey with `?` on board, spot page and day page.
- [ ] Tapping a cell opens that spot on that day; tapping a name opens the spot page.
- [ ] Spot page has the "Best …" line, session-level rating strip, 2u rows, no odds.
- [ ] Day page has "Go …, best around …", outlined best session, named PREV/NEXT.
- [ ] Every screen checked in dark and light themes on the emulator at 1080 × 1240.
- [ ] `./gradlew :tool:check` passes; add unit tests for best-day selection, short rating words
      and the "Go …" line in `SurfFormat`.
