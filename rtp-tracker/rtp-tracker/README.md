# RTP Tracker (Fabric, Minecraft 26.3, client-side)

Logs every random teleport you do and plots them as red dots on a region map of a 225k x 225k world.

## Build
1. Install JDK 25.
2. Open this folder in IntelliJ IDEA (it sets up Gradle itself), then run the `build` task.
   Or from a terminal: `gradle wrapper` once, then `./gradlew build`.
3. Take `build/libs/rtp-tracker-1.0.0.jar` and drop it in your `mods` folder next to Fabric API.

## Use
- Just play. Any single-tick jump of 500+ blocks is logged as an RTP and you get a chat message with its region (A1..I9).
- `/rtpmap` rebuilds and opens the map in your browser. Press F5 after new RTPs.
- `/rtpmap undo` removes the last point (false positive). `/rtpmap add` logs where you stand.
- Data lives in `config/rtp-tracker/<server>.json`, settings in `config/rtp-tracker/config.json`
  (threshold, world size, region size).
