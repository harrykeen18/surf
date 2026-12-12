# Surf

A surf forecast for the [Light Phone III](https://www.thelightphone.com/), built as a LightOS tool.
Pick your spots; for each one it shows today at a glance and the best day of the coming week, a
three-day surf curve, and a page per day with the morning / midday / afternoon sessions, swell,
wind, tide and daylight.

The forecasts come from [surfcast](https://github.com/harrykeen18/surfcast): open wave and wind
models (NOAA GFS-Wave, ECMWF IFS + AIFS + ensemble, DWD ICON-EU), checked against buoys and tuned
per spot. surfcast publishes them every ~6 hours as one static file,
[`feed.json`](https://harrykeen18.github.io/surfcast-feed/feed.json), on GitHub Pages.

## No colour, so shapes instead

LightOS is monochrome, so quality is drawn, never coloured, and always sits next to the word for it:

- **Rating meter** – six squares, as many filled as the rating: none = very poor … all six = epic.
- **Session skyline** – three bars for AM, Noon and PM; taller = better. A dotted stub means that
  session has already passed.
- **Arrows** – point the way the wind blows and the swell travels.
- **Surf curve** – the next three days of size, with a strip of rating bars under it and dashed
  lines at midnight.
- **"?" and greyed text** – a low-confidence day: the wave models disagree, or it's far out.
- **Ensemble odds** – "7 in 10 chance of fair or better": share of ECMWF's 50 ensemble members
  that rate the spot fair or better at midday.

## Privacy

The tool makes one kind of network request: an HTTPS GET of `feed.json` from GitHub Pages (GitHub
sees the request, as for any web page). It sends nothing about you, has no account or analytics,
and keeps the last forecast on the phone so it works offline. Its only declared permission is
`INTERNET`.

## Build and install

```bash
./gradlew :tool:check            # lint, unit tests, sandbox verification
./gradlew :tool:assembleDebug    # dev-signed APK
../lp3-upload.sh surf            # upload over Wi-Fi (open Settings > Tool Manager on the phone first)
```

All the Surf code is in [`tool/`](tool); the rest of the repo is a vendored copy of the Light SDK
so it builds standalone.

## Data licences

Waves: NOAA GFS-Wave (public domain). Wind and waves: contains modified ECMWF open data
(CC-BY-4.0); DWD ICON-EU (CC-BY-4.0, Source: Deutscher Wetterdienst). Tides: TICON-4 (CC-BY-4.0).
Buoys: Copernicus Marine, Marine Institute Ireland.
