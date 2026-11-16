# OSTIE — specification V0

*Open Source Tactical and Informational Exchange*

Version of 2 November 2026. Living document: the reference is the shared working document; this copy is versioned with the code.

## Purpose

OSTIE is an open source Android app that lets a small group (sized for 4 to 5 people) know where everyone is, share points of interest and communicate, with no server, no account and even no network. It is meant for people who are not operators: someone who has never seen it must be able to use it without training. It replaces ATAK for everyday civilian use, not for military use.

## What it does

- Shows an offline map from the moment it opens: a light world map built in, and the detailed map of your region, downloaded once.
- Keeps work in **sessions**: an area, its map, its points, notes, tracks and measures. One can come back to it at any time.
- Gives my position, my heading, and the distance and direction to any point.
- Records points of interest with one line of text and a photo, each marked private or shared.
- Exports and imports a session as one file, to pass it on without a network.
- Turns a session into a group and opens it to others by QR code or link (SMS, email, any messaging app).
- Shows the position of group members and their points of interest.
- Carries text messages, alerts and SOS.
- Carries voice: live PTT on the mesh, voice messages elsewhere.
- Picks the available channel by itself: local Wi-Fi or OpenMANET mesh, mobile network, Meshtastic, walkie-talkie audio.
- Can be driven entirely with physical buttons or a gamepad, without touching the screen.
- Cuts all its transmissions with a single switch (radio silence).

## What it does not do

- **No video** in the first versions, including a drone feed.
- **No server**: nothing to host, neither TAK Server nor a home-made server.
- **No account**: no email, no phone number, no sign-up.
- **No ATAK clone**: no full compatibility with the TAK ecosystem, no trade-specific functions (ballistics, medevac, fire support).
- **No public plugin API** before V1: functions are internal modules, registered in a registry that can evolve freely.
- **No large group**: designed for a handful of people, not to coordinate a hundred.
- **No built-in radio**: the app uses existing radios (OpenMANET node, Meshtastic, MeshCore, walkie-talkie), it does not build any.
- **No control of the phone**: it does not turn off the system's 4G or Wi-Fi, only its own transmissions.
- **No choice of frequency on the user's behalf**: the radio and band used are the user's responsibility.

## Guiding principles

Nine rules settle trade-offs; a function that breaks one does not go in.

1. **No server of our own.** Nothing to host or maintain. Over the internet, traffic goes through public, interchangeable infrastructure (see Architecture).
2. **No account.** Identity is a key pair generated on the phone. No email, no number.
3. **Open source, GPL-3.0 licence**, like Meshtastic and OpenMANET, whose formats OSTIE uses. OmniTAK's Apache 2.0 code may be reused.
4. **Offline first.** Everything solo works without any network. The network only adds sharing.
5. **Solo designed as already shared.** Everything is recorded as an event journal ("point created", "note edited"), every object has a unique id, an author and a date. Sharing means sending the events the other side does not have.
6. **Usable without touching the screen.** Every screen can be navigated with arrows and buttons, one item selected at a time. Touch remains possible, never required.
7. **One message format, several transports.** Adding a channel touches nothing else in the app.
8. **Modules, an internal registry.** Every function (group, positions, chat, PTT) registers the same way: object kinds, layers, actions, messages. No public API before V1.
9. **Simple and maintainable for the long term.** An official language, few dependencies, a core testable on its own.

## Main functions

Each requirement has a number and a verifiable criterion: it is done when the criterion passes on an ordinary Android phone.

| No. | Function | Requirement | Acceptance criterion | Version |
| --- | --- | --- | --- | --- |
| F-01 | Map | Topographic map available offline. A light world map (zoom 5, about 1:10,000,000: countries, coasts, large cities, main roads) ships inside the app, so it never opens on an empty screen. At first launch, the user picks a region from the OSTIE catalogue (Luxembourg suggested) and downloads it once over Wi-Fi or mobile data; a map file received from someone else opens with "Open with OSTIE". Once on the phone, a map never expires and needs no network. Relief (hillshade, contours) is part of the region maps; satellite comes later through map sources (F-24) | Airplane mode on: the map shows in under 3 s after opening; getting a region map takes one choice and one button | V0.1 |
| F-02 | Position | My position, my heading, my track | Position shown outdoors in under 30 s after the GPS starts | V0.1 |
| F-03 | Point of interest | Drop a point here or at the centre of the map, with a type, one line of text and a photo. A light crosshair marks the centre of the map; its position (full MGRS, plus the short reference when unambiguous, F-15) is shown in a corner and follows the map. Altitude joins it once maps carry elevation data (D-19) | Point dropped with 1 button press, without touching the screen | V0.1 |
| F-04 | Navigation | To a chosen point (search result, own point or the crosshair): an arrow that turns with the phone, the bearing in magnetic degrees (the figure a hand compass shows; declination from the World Magnetic Model, computed offline), the straight-line distance; height gain and loss on the straight line once maps carry elevation (D-19). Degrees only. No route calculation (D-16): a line drawn with F-20 can be followed, with the distance along it | Distance and bearing update continuously while moving; the bearing matches a hand compass within 2° | V0.1 |
| F-05 | Controls | The whole app with buttons or a gamepad | Every screen can be navigated with arrows and buttons; no action requires touch | V0.1 |
| F-15 | Grid | MGRS always in the background. Adaptive display: wide view = full MGRS, 10 km lines; medium view = 1 km squares in short reference ("47 12"); close view = sub-squares numbered 1 to 9, Squad style ("47 12-7"). Full reference shown as soon as there is an ambiguity (change of 100 km square or of UTM zone) | A point given by voice ("47 12-7") is found by another member in under 10 s; the short reference converts to full MGRS without error | V0.1 |
| F-16 | Sessions | Create, name, resume several sessions (area, map, points, notes, tracks, measures); everything is recorded as an event journal | App killed then restarted: the session comes back identical | V0.1 |
| F-17 | Visibility | Every object is private or shared; private by default | A private object is never sent, whatever the channel | V0.1 |
| F-18 | Export / import | Session exported as one file (shared objects only), imported by someone else; GPX, KML, GeoJSON import | A file sent by messaging app recreates the session identically at the recipient's | V0.1 |
| F-19 | Measure | Distance and bearing between two points; range rings around a point | Distance within 1 % and bearing within 1° of a reference tool; done with buttons only | V0.1 |
| F-20 | Draw | A line or an area with a name and a colour (route, boundary, danger zone) | A 4-point area drawn in under 30 s; exported to KML and GPX without loss | V0.1 |
| F-21 | Search and go to | A magnifier opens a search that reads, typed or pasted: full MGRS, the short reference near the current view, decimal latitude/longitude, degrees-minutes-seconds; and names: the user's own points, then the places of the downloaded region (towns, villages, summits…) from a names file published with each region map. The same file holds the streets and house numbers of the region, so an address is found too ("31 route de Peppange à Bettembourg"; added 15/11/2026). Offline only: no online search, nothing leaves the phone. The chosen result centres the map under the crosshair | Map centred on the right point; an ambiguous short form lists its candidates; a place of the region is found by name in airplane mode; an address of the region is found in airplane mode, or its street when the house number is not in the data | V0.1 |
| F-22 | Session log | Timestamped, readable log of everything that happened: object changes (before → after, rebuilt from the event journal) and radio traffic (sent/received, type, channel, size, from whom). Shown in the session menu, exportable as text for debriefing. Stays on the device. Size-capped: when nearly full, a warning offers two choices: keep rolling (oldest entries overwritten) or save to a file and start fresh. Never rolls over silently. Clearing the log never touches the session itself (its event journal, points, notes) | Any change or packet appears in the log within 1 s; a full day of logging stays under 5 MB on the Galaxy S7 | V0.1 (changes), V0.2 (radio) |
| F-23 | Coordinate formats | Choose how positions are shown: MGRS (default), decimal latitude/longitude, degrees-minutes-seconds. From any point, copy or share its position in any of these formats. MGRS stays the reference grid (D-10): the setting only changes the text shown. Counts as 1 of the 5 V0.1 settings | A point's position is copied or shared in any of the three formats in two button presses; the three formats designate the same place within 1 m | V0.1 |
| F-06 | Group | Turn a session into a group, invite by QR code or link, assign leader and member roles | A new member joins in under 1 minute, without creating an account, and receives the shared history | V0.2 |
| F-07 | Positions | Members' positions live | A member's position visible to the others in under 10 s on local Wi-Fi | V0.2 |
| F-09 | SOS | Priority alert with position, sent on every channel at once | 1 long press on a button triggers the alert at every reachable member | V0.2 |
| F-11 | Encryption | Every message encrypted with the group key | A relay or a third party on the network reads neither position nor text | V0.2 |
| F-08 | Collaboration and chat | Live shared map (everyone's points, tracks, notes), text messages with read receipt | A point dropped by a member appears at the others'; two simultaneous edits do not overwrite each other | V0.3 |
| F-10 | Transports | Sending through the first available channel: local Wi-Fi or OpenMANET mesh, mobile network, Meshtastic or MeshCore (D-28) | Cutting a channel in use loses no message, which goes out through the next one | V0.3 |
| F-12 | PTT | Live voice on the OpenMANET mesh, voice messages over the internet | Speech heard by the group as long as the PTT button is held | V0.4 |
| F-13 | Radio silence | A switch cuts every transmission of the app | Switch on: no packet sent by the app | V0.4 |
| F-14 | Walkie-talkie | Text and positions through a walkie-talkie's audio, Rattlegram style | Message received between two phones each connected to a walkie-talkie | Later |
| F-24 | Map sources | Add a map source by its server address (satellite, other open data, a group's own server), ATAK style; the app ships with no hidden address, the OSTIE region catalogue is only the default source | A source added by address shows its regions or tiles; removing it leaves already downloaded maps in place | V0.1 (D-29) |
| F-25 | Cut an area | Draw a rectangle and download only that area from a source, up to the most detailed level the source has; or cut a piece of a map already on the phone to give to someone. Before downloading, show the estimated size and the warnings: the source sees the exact area, rights depend on the source, the source may disappear (what is downloaded stays) | A 10 km × 10 km area is cut and shown offline; the size estimate is within 20 % of the real size | V0.1 (D-29) |

## Limits

What physics, Android and regulation impose; none of them blocks the project.

| Topic | Limit | Consequence for OSTIE |
| --- | --- | --- |
| Internet without a server | Two phones on 4G cannot reach each other directly | Through public Nostr relays: no server of our own, messages unreadable by the relay. Alternative: peer-to-peer Tor, slower |
| Meshtastic throughput | A few hundred bytes per message, a few messages per minute | Positions and short text only, no voice or photo |
| HaLow EU | 25 mW, 1 MHz channels, 2.8 % transmit time per node | Positions, text and a little PTT; sparing traffic required |
| Voice | Live voice needs throughput and low latency | Live PTT on the mesh only; voice messages over the internet; nothing on Meshtastic |
| Android | An app cannot turn off the system's 4G or Wi-Fi | Radio silence limited to the app's own transmissions; true airplane mode only on a rooted phone |
| iPhone | Multicast needs a special authorisation from Apple | Android first; iPhone afterwards, if the authorisation is granted |
| Walkie-talkies | The choice of radio and band is the user's | The app shows a reminder (a Baofeng is not PMR446-approved) without imposing anything |
| Battery | GPS and radio running continuously drain a phone in a few hours | Adjustable position send rate; power-saving mode |

## Architecture

Every function produces the same short message, encrypted with the group key; the core sends it through the first available channel, in this order of preference:

1. Local Wi-Fi, MANET mesh: positions, chat, live PTT.
2. Mobile network, Nostr: positions, chat, voice messages.
3. Meshtastic or MeshCore LoRa (D-28): positions, short text.
4. Walkie-talkie audio: text and positions, slow.

Adding a channel touches nothing else. The group invitation (QR or link) carries the key and the channel settings.

**Event journal.** A session is a sequence of events signed by their author (create, edit, delete an object). The displayed state is rebuilt from the journal. Receiving the same event twice, or receiving events out of order, does not change the result: that is what makes synchronisation reliable over radio. Catching up on a full history goes through Wi-Fi or the internet; Meshtastic only carries live traffic.

**Module registry.** Every function registers at start-up with its object kinds, its layers, its button actions and its message types. An unknown event type is kept and relayed without being understood: a newer version can add some without breaking older ones.

## Technical choices

| Topic | Choice | Why |
| --- | --- | --- |
| Language | Kotlin, Android first | Official Android language, maintained for the long term; physical buttons, Bluetooth, USB and gamepads natively |
| Code base | Start from scratch; code from [OmniTAK-Android](https://github.com/engindearing-projects/OmniTAK-Android) (Apache 2.0) reused for the Meshtastic client | Assessed on 02/11: 83,000 lines, 18 screens, ATAK clone, no exchange without a server |
| Core | Common Kotlin module (Kotlin Multiplatform): event journal, sessions, grid, module registry | Testable on its own; reusable on iPhone |
| Map | MapLibre, single PMTiles file | Open source, offline, one file to copy |
| Base map | OpenStreetMap vector, extracted per region (Protomaps) | Free, covers everything |
| Relief | Most precise open elevation data: IGN RGE ALTI, Luxembourg LiDAR, Copernicus elsewhere; hillshade and contours generated once | Open data (D-19) |
| Satellite | Luxembourg orthophotos (open data) and IGN BD ORTHO (open data since 2021) | High resolution over Luxembourg, Lorraine, Marseille |
| Map style | Inspired by the IGN Plan Classique: BD TOPO data in France, OpenStreetMap elsewhere, one style for both | Clean, readable rendering; the border is invisible on screen; BD TOPO under the open Etalab 2.0 licence (SCAN 25 is not open) |
| Symbols | Short icon set (danger, rally point, resource, vehicle, person, water…), each mapped to its NATO APP-6 / MIL-STD-2525 equivalent | Simple on screen; an ATAK user receiving our points sees the right symbol |
| Interop format | CoT for import/export with ATAK; compact format over the radio | No invented exchange format; CoT is XML, too big for a Meshtastic packet |
| Rejected | Flutter, React Native | Plugin ecosystems that move too fast for a project maintained for years |

## EUD hardware

OSTIE runs on any recent Android phone with GPS and compass. The hardware below is an example of stepping up, not a requirement.

| Version | Hardware | Controls |
| --- | --- | --- |
| EUD V0.5 | Off-the-shelf Android phone (GPS, compass, 4G) | Volume keys + screen |
| EUD V0.8 | Same phone + a gamepad that clamps around it (Razer Kishi type, €80 to €150) | 2 sticks, A/B/X/Y |
| EUD V1 | Phone in a home-made rugged grip: Raspberry Pi Pico + GP2040-CE, Hall-effect sticks, IP67 push buttons, built-in battery | 2 sticks, A/B/X/Y, back, home, fn |

V1 shell: FDM prototypes (ASA, PETG, nylon, TPU seals), final version in MJF nylon. No resin (brittle, degrades under UV). Postponed.

## Versions

Each version is usable on its own; button navigation is there from the first one.

1. **V0.1 — Solo.** Sessions, offline map, position, private or shared points, notes, tracks, compass, distance, grid, file export and import. Button navigation. "I explore my area and take notes."
2. **V0.2 — Group.** Turning a session into a group, invitation by QR or link, roles, members' positions, SOS, encryption. "I share with my crew."
3. **V0.3 — Collaboration.** Live shared map, chat, channel choice: local Wi-Fi and OpenMANET mesh, Meshtastic, then Nostr for the mobile network.
4. **V0.4 — Voice and discretion.** Live PTT on MANET, voice messages over the internet, radio silence switch.
5. **Later.** Rattlegram-style audio modem, iPhone, video, public plugin API, commander mode (a group of leaders that sees the other groups through their leaders: each leader relays one unit per group, each group keeps its own key).

## Open questions

- [ ] Meshtastic-style QR invitation: include the group settings (channels, grid layer, etc.)? To revisit later.
- [ ] Nostr or Tor for the mobile network?
- [ ] Walkie-talkie ↔ phone cable: which connectors (Kenwood 2-pin, jack), and VOX or PTT driven by the app?
- [ ] Local session storage: one file per session (current skeleton) or an SQLite database?
- [ ] Getting the map file onto a phone without adb (Android 12 hides `Android/data` from file managers).

## Sources

- [OmniTAK-Android](https://github.com/engindearing-projects/OmniTAK-Android), [TAKAware](https://github.com/flighttactics/TAKAware)
- [Meshtastic on OpenWrt](https://meshtastic.org/docs/meshtasticd/openwrt/)
- [OpenMANET](https://openmanet.github.io/docs) and its repositories (openmanetd, firmware, enclosures), read on 02/11/2026
