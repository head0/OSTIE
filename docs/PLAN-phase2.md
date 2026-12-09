# Phase 2 plan: solo mode in the app

*Approved by Hugo on 08/12/2026 (D-46). One block is one session and one pull request, in this order, never two at once (D-41). The prompt of each block is written by the orchestrator session when the block starts; this page is the list.*

## Rules of a block

- It works in its own worktree and branch (`CLAUDE.md`).
- Test first. ktlint, core tests and app tests are green. The pull request carries the `docs/STATUS.md` update and, when the user sees a change, both guides.
- It ends with the CI APK, which Hugo installs on a real phone, and with the check written below. A block is done when Hugo says the check passed.
- Every new action is a menu line (D-44). Landscape first.
- What a block finds and does not do goes to `BACKLOG.md`, not into code.

## Blocks

| # | Repo | Block | What Hugo checks | State |
| --- | --- | --- | --- | --- |
| 0 | OSTIE | Contours on the map | Download Luxembourg again, zoom on the Kneiff: thin lines every 10 m, thicker ones every 50 m with their altitude | Done (#37); seen on the Galaxy S7 on 08/12/2026 |
| M1 | OSTIE-Maps | The release clean-up of *Publish maps* keeps the two most recent releases by date of publication | No phone. The pull request shows, on the real list of releases, which ones the old rule and the new rule would delete | Done (OSTIE-Maps #6) |
| M2 | OSTIE-Maps | Contours every 5 m in the finest tiles (zoom 14) for LiDAR and RGE ALTI regions (D-49); contours file version 2; then one run of *Publish maps*. The orchestrator updates `formats/contours-file.md` | In the viewer, then on the phone after downloading Luxembourg again: lines every 5 m in the close view, nothing changed from zoom 13 down; the size of the file is reported | Done (OSTIE-Maps #7); published in `maps-20261208-2148`, 25.5 MB for Luxembourg; phone check to do |
| 1 | OSTIE | MGRS grid lines on the map (F-15), from `GridLines` and `GridDisplay`. The menu lists every action (D-44): My position, Go to, Search and Maps are added. A stronger hillshade (D-49) | Wide view: 10 km lines. Medium view: 1 km squares, numbered like the short reference. Close view: the nine sub-squares. The numbers agree with the position written under the crosshair. A menu line hides and shows the grid. Every action is reachable from START. The relief stands out more than before, without hiding the map | Done (#44); seen on the Galaxy S7 on 09/12/2026; the junction line, added after, is to check |
| 2 | OSTIE | The track is recorded with the screen off (F-02) | Ten minutes of walking, phone locked in a pocket: the track has no hole. Stopping the track removes the notification | To do |
| 3 | OSTIE | Several maps on the phone at once: downloading or cutting no longer replaces a map; the Maps screen lists what is on the phone and deletes one map at a time; the map draws every installed region with its names, relief and contours. May take two sessions (the files and the list, then drawing several) | Luxembourg and Metz–Luxembourg both on the phone and both drawn; search finds a place in each; deleting one leaves the other | To do |
| 4 | OSTIE | Private or shared switch on a point (F-17, D-35, D-36), with the sentence on what taking a point back does | A point shows its state; the switch is in the point's panel; the state is still there after the app is killed | To do |
| 5 | OSTIE | Session log screen (F-22, D-37) | Drop, change and delete a point: each appears in the log within a second, in words one can read; the list of 8-hour pieces opens | To do |
| 6 | OSTIE | Lines and areas (F-20) | A 4-point area with a name and a colour, drawn in under 30 s with buttons only; still there after the app is killed | To do |
| 7 | OSTIE | Several sessions (F-16): create, name, open | Two sessions with different points; kill the app and open it again: the same session comes back identical | To do |
| 8 | OSTIE | Giving a session (D-47): the shared objects exported as one `.ostie` file and imported on another install. The delete action checks `Session.mayDecide` first | The file, sent to a second phone or to the emulator, recreates the shared points; the private ones are not in it | To do |
| 9 | OSTIE | GPX, KML and GeoJSON, in and out, lines and areas included (F-18, F-20) | A GPX made by another app shows on the map; an exported KML opens in another viewer | To do |

## Not in phase 2

- Backup of everything with the device identity (D-47): waits for the crypto envelope in the app.
- Contours for the French regions: wait for RGE ALTI tried on a whole region. BD TOPO regions: backlog.
- Measuring the budgets of D-18: no floor device chosen (D-46).
- A block of its own to split `MainActivity.kt` (backlog): a block that adds much to it moves its own feature out, as the Maps screen did with `MapsController`.
