# Design brief: Surf for Light Phone III, a multi-spot board

## What this is

**Surf** is a surf-forecast tool for the Light Phone III (LightOS). It already works: you pick
favourite spots, and it shows today, the best day of the week, a 3-day surf curve and a page per
day. Screenshots of the current build are attached (1–5).

We want **design options for a new main screen: every favourite spot on one screen, as a
board.**

- **Scroll down** to reach spots that don't fit vertically.
- **Scroll sideways** to see days further ahead (up to 10 days).
- **Tap** a cell to open that day at that spot, or a spot name to open the spot page.

Please give **2–3 distinct options**, plus any improvements you'd make to the existing screens
while you're there.

## Who uses it and how

- One person, a regular surfer, checking a handful of local spots: usually 3–6, up to 14.
- The question is "where and when should I surf in the next few days?". It should be answered
  at a glance, then confirmed with a tap.
- Light Phone is about intentional use. A check takes seconds, so there is no infinite feed and
  nothing designed to make you check back.

## Hard constraints (the platform)

### Screen

| | |
|---|---|
| Display | 3.92", **1080 × 1240 px**, 420 dpi (≈ 411 × 472 dp) |
| Layout grid | **27 × 31 units; 1 unit = 40 px** (≈ 15 dp) |
| Top bar | 3 units (120 px): optional left icon (e.g. back), centred title, optional right icon |
| Bottom bar | 4 units (160 px): up to 5 icon buttons, or up to 3 items if any is a text button (e.g. `PREV`, `NEXT`) |
| Content area | 1080 × 960 px (24 units) between the bars |
| Scrolling | vertical scroll view with a thin scrollbar on the right edge |

### Colour

**Monochrome. There are exactly three colours, and no others are possible.**

| Token | Dark theme (default) | Light theme |
|---|---|---|
| background | `#000000` | `#FFFFFF` |
| content | `#FFFFFF` | `#000000` |
| contentSecondary | `#BBBBBB` | `#666666` |

There are no colour fills, gradients or photos. Shapes can be drawn freely (lines, rectangles,
dots, dashes, outlines vs fills), but only in these three colours. Designs must work in both
themes; dark is the default.

### Type

There's one typeface, the LightOS system font. These are the only sizes available (in sp; at
420 dpi, 1 sp ≈ 2.6 px):

| Variant | sp | Notes |
|---|---|---|
| Title | 115 | e.g. the "4–6 ft" headline on the day page |
| Subtitle | 52 | |
| Heading | 38 | |
| Subheading / Copy | 30 | standard body size |
| Button | 30 | uppercase, wide tracking (`PREV`, `NEXT`) |
| Fine | 25 | slightly tracked. **Note: Fine is bigger than Detail** |
| Paragraph | 24.5 | |
| Detail | 20 | |
| Superfine | 16 | smallest readable |

Text can also be "lightened" (drawn in contentSecondary), underlined, or set in monospace.

### Interaction

- Tap, vertical scroll, and horizontal swipe (which we implement ourselves). There's no hover,
  and long-press isn't discoverable.
- Make touch rows at least about 2 grid units (80 px) tall.
- Fixed icon set: back, settings, refresh, star / star-outline, select on/off (filled/hollow
  circle), list, large-list, arrow-right, up, down, add, close, accept, map, crosshair, search,
  circle, ellipses, among others. No custom brand icons, but simple drawn glyphs are fine.
- Data is one small file downloaded on open (and kept offline), so screens don't need loading
  skeletons beyond "Getting the forecast…".

## The data per spot (all available now)

**Per day, for 10 days:**
- size band in feet (`0-1` … `30-35`), with a `+` flag meaning sets may exceed it;
- rating 0–6 with words: very poor, poor, poor to fair, fair, fair to good, good, epic;
- confidence: high / medium / low (low means the wave models disagree or it's far out);
- ensemble odds: "% chance fair or better" and a likely size range;
- primary swell (height m, period s, direction), tides (times, high/low), sunrise and sunset,
  best time of day.

**Per session** (AM / Noon / PM): rating, size, wind (knots, compass, degrees, and a label such
as "light offshore" or "mod onshore").

**A 3-hourly series for the next 72 h:** size, rating, wind.

### Example data for mockups (real forecast, 13 Dec)

The format is `band rRating [AM/Noon/PM ratings]`, with `?` for low confidence.

| Spot | Mon 14 | Tue 15 | Wed 16 | Thu 17 | Fri 18 | Sat 19 | Sun 20 | Mon 21 | Tue 22 |
|---|---|---|---|---|---|---|---|---|---|
| Carcavelos | 0-1 r1 [1/0/0] | 5-7 r5 [5/4/5] | 4-6 r4 [2/2/4] | 3-4 r4 [4/4/3] | 3-4+ r4 [4/4/4]? | 4-5 r4 [3/3/4] | 15-20 r2 [1/1/2] | 6-8 r5 [5/4/4] | 4-5 r4 [4/3/3] |
| Santo Amaro de Oeiras | 0-1 r0 [0/0/0] | 3-4 r4 [1/2/4] | 3-4 r2 [1/1/2] | 2-3 r1 [1/1/1] | 2-3 r1 [1/1/1]? | 3-4 r2 [2/2/2] | 10-12+ r4 [3/4/4] | 4-5 r4 [4/4/3] | 2-3 r1 [1/1/1] |
| São Pedro do Estoril | 0-1 r0 [0/0/0] | 4-6 r4 [4/4/4] | 4-5 r4 [1/2/4] | 2-3+ r4 [2/2/4] | 3-4 r4 [3/4/4]? | 4-5 r4 [3/3/4] | 12-15+ r3 [2/2/3] | 5-7 r4 [4/3/4] | 3-4 r3 [3/3/2] |
| Guincho | 2-3 r5 [5/5/5] | 8-10 r6 [6/5/4] | 8-10 r3 [3/2/2] | 10-12+ r4 [4/2/3] | 10-12 r2 [2/2/2]? | 10-12+ r1 [1/1/1] | 20-25+ r0 [0/0/0] | 12-15 r1 [1/1/1] | 10-12 r1 [1/1/0] |
| Supertubos | 1-2+ r1 [1/1/1] | 8-10 r4 [4/3/4] | 8-10 r4 [4/3/3] | 6-8 r4 [4/4/3] | 8-10+ r4 [4/4/3]? | 10-12 r2 [1/1/2] | 25-30 r0 [0/0/0] | 10-12+ r3 [3/3/3] | 8-10+ r1 [1/1/0] |
| Fistral | 4-5 r3 [0/2/3] | 10-12+ r2 [2/2/2] | 8-10 r4 [2/3/4] | 4-5 r4 [4/3/3]? | 10-12 r1 [1/1/0] | 25-30 r0 [0/0/0] | 20-25 r0 [0/0/0] | 6-8 r2 [2/2/1] | 8-10 r0 [0/0/0]? |

Note that the biggest days are often the worst rated (too big, onshore wind). Size and quality
need to read separately.

## How the current build encodes quality without colour

See screenshots 1–4.

- **Rating meter:** six small squares, as many filled as the rating, always beside the word.
- **Session skyline:** three small bars for AM / Noon / PM, height = rating. A dashed stub means
  the session has passed.
- **Arrows:** point the way the wind blows and the swell travels.
- **Surf curve:** a line for size, a strip of rating bars underneath, dashed lines at midnight.
- **"?" plus greyed text** for low confidence.

These are a starting point, not a requirement. Better monochrome encodings are welcome.

## What we want from you

1. **2–3 options for the multi-spot board** at 1080 × 1240, in dark, plus one in light. For each:
   - how a cell encodes size and quality (and optionally sessions, confidence, odds) without colour;
   - how sideways overflow is signalled, and what stays fixed while scrolling (spot names?
     today's column? day headers?);
   - how many days are visible at once (we'd guess 3–4 at this width) and whether columns snap;
   - the screen scrolled down (more spots) and scrolled sideways (later days);
   - what the bars hold (e.g. settings and refresh today; maybe a toggle between board and list).
2. **Sizes and spacing in grid units,** and which type variant each text uses.
3. **Optional:** improvements to the spot page and day page (screens 2–4) so the set feels
   consistent with the new board.

**Questions to explore:** Spot names as a sticky left column or as a label above each row? One
glyph per cell, or a mini AM/Noon/PM skyline? Mark the "best" cell per spot? Show the
odds-of-fair, or leave that to the day page? How do 10 days fit without it becoming a feed?

## Out of scope

Colour, photos, maps, notifications, accounts, new data. Data and the rating scale are fixed;
presentation is open.

## Screenshots (current build, LightOS emulator, 1080 × 1240, dark)

1. `1-home.png`: home, the favourite spots list (today, best day of the week, AM/Noon/PM bars).
2. `2-spot.png`: spot page, the 3-day surf curve with rating strip, then a row per day.
3. `3-day.png`: day page, size, rating meter, confidence, odds, sessions with wind arrows.
4. `4-day-scrolled.png`: day page scrolled, swell with direction arrow, tide, daylight.
5. `5-picker.png`: spot picker, grouped by region, filled or hollow circle for shown or hidden.
