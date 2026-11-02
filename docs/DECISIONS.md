# Décisions

Une fiche par décision structurante. On ne modifie pas une fiche acceptée : on en écrit une nouvelle qui la remplace.

Statuts : **acceptée**, **proposée** (à valider), **remplacée**.

---

### D-01 — Licence GPL-3.0 · acceptée · 02/11/2026
**Choix :** GPL-3.0.
**Pourquoi :** OSTIE utilise les formats Meshtastic (protobufs GPL-3.0) et vise OpenMANET (GPL-3.0). Tout dérivé reste ouvert.
**Écarté :** Apache 2.0 (incompatible avec les protobufs Meshtastic ; permettrait de fermer un dérivé).

### D-02 — Android d'abord, en Kotlin · acceptée · 02/11/2026
**Choix :** appli Android native en Kotlin ; cœur en Kotlin pur, réutilisable plus tard sur iPhone.
**Pourquoi :** langage officiel, maintenu longtemps ; boutons physiques, USB, Bluetooth et manettes en natif. Sur iPhone, le multicast demande une autorisation d'Apple.
**Écarté :** Flutter, React Native (écosystèmes de plugins trop mouvants pour un projet maintenu longtemps).

### D-03 — Départ de zéro · acceptée · 02/11/2026
**Choix :** nouveau code ; seul le client Meshtastic d'OmniTAK (Apache 2.0) peut être repris.
**Pourquoi :** OmniTAK compte 83 000 lignes et 18 écrans, reproduit ATAK et n'échange rien sans serveur TAK.
**Écarté :** fork d'OmniTAK, fork d'ATAK-CIV.

### D-04 — Zéro serveur, pas de compte · acceptée · 02/11/2026
**Choix :** aucune infrastructure à héberger ; identité = paire de clés générée sur le téléphone.
**Pourquoi :** rien à maintenir, rien à faire tomber, aucune donnée personnelle collectée.
**Conséquence :** sur internet, passage par des relais publics interchangeables (Nostr ou Tor, voir questions ouvertes).

### D-05 — Journal d'événements (local-first) · acceptée · 02/11/2026
**Choix :** une session est un journal d'événements ; l'état se recalcule. Chaque champ : la valeur la plus récente gagne (horloge logique hybride). Suppression définitive.
**Pourquoi :** le solo est conçu comme déjà partagé ; doublons et désordre sans effet, ce que la radio impose.
**Écarté :** base « état courant » synchronisée après coup (conversion solo → groupe = réécriture).

### D-06 — Perso par défaut · acceptée · 02/11/2026
**Choix :** chaque objet est perso ou partageable, perso par défaut. Un objet perso ne sort jamais de l'appareil.
**Pourquoi :** on explore et on note pour soi ; partager est un geste volontaire.

### D-07 — Registre interne de modules, pas d'API publique avant la V1 · acceptée · 02/11/2026
**Choix :** chaque fonction est un module enregistré (types d'objets, actions, événements) ; les événements inconnus sont conservés et relayés.
**Pourquoi :** la structure d'un système de plugins sans le contrat à maintenir ; l'API publique viendra quand le registre aura fait ses preuves.
**Écarté :** API de plugins publique dès le départ (contrat figé trop tôt, sécurité des positions).

### D-08 — Un format de message, plusieurs transports · acceptée · 02/11/2026
**Choix :** le cœur produit des messages, les canaux ne voient que des octets ; envoi par le premier canal disponible.
**Pourquoi :** ajouter un canal ne touche pas au reste.

### D-09 — Carte MapLibre + PMTiles · acceptée · 02/11/2026
**Choix :** un fichier PMTiles par zone, posé sur le téléphone ; style inspiré du Plan IGN Classique ; BD TOPO côté France, OpenStreetMap ailleurs.
**Pourquoi :** hors ligne, un seul fichier, aucun menu d'import (contre-exemple : ATAK).

### D-10 — MGRS is the only reference system · accepted · 02/11/2026
**Choice:** MGRS is the one true grid. The short "47 12-7" grid (km square + 1–9 keypad) is only an optional display layer drawn on top, derived from MGRS, to make positions easy to say out loud. Full MGRS shown whenever the short form is ambiguous.
**Why:** one system underneath, nothing to keep in sync; the layer helps non-specialists without replacing the standard.

### D-11 — Everything in English · accepted · 02/11/2026
**Choice:** code, comments, docs and specification in English. Existing French files are translated when next edited.
**Why:** anyone can pick the project up.

### D-12 — Established libraries over custom code · accepted · 02/11/2026
**Choix :** kotlinx.serialization pour les formats, une bibliothèque MGRS maintenue (NGA mgrs-java, à vérifier) ; ne garder chez nous que ce qui est propre à OSTIE.
**Pourquoi :** moins de code à maintenir. Remplace le JSON et la conversion MGRS écrits à la main dans le squelette.

### D-13 — UI in Jetpack Compose · accepted · 02/11/2026
**Choix :** Compose plutôt que l'ancien système de vues Android.
**Pourquoi :** standard actuel, ce que connaît un développeur Android qui arrive sur le projet.

### D-14 — Standard symbols · accepted · 02/11/2026
**Choice:** a short set of map icons, each mapped to its NATO APP-6 / MIL-STD-2525 code.
**Why:** simple for non-specialists, correct for anyone using ATAK.

### D-15 — CoT for interop, compact format on the radio · accepted · 02/11/2026
**Choice:** Cursor on Target (CoT) for import/export with the TAK ecosystem; a compact binary format for radio messages.
**Why:** no invented exchange format; CoT XML does not fit a Meshtastic packet.

### D-16 — Scope = the common denominator of tactical map tools · accepted · 02/11/2026
**Choice:** offline map and layers, position and track, coordinates (show and type in), markers, measure, draw, navigate to, team positions, messages and alerts, standard import/export. Nothing else before V1.
**Rejected:** line of sight, elevation profiles, 3D, video, medevac forms, fire support, plugins.

### D-17 — Portable by design (Kotlin Multiplatform) · accepted · 02/11/2026
**Choice:** the core (events, sessions, MGRS, formats, module registry) is common Kotlin with no Android or Java APIs. Everything platform-specific (GPS, compass, buttons, storage, radios) sits behind small interfaces implemented once per platform. File and message formats are documented in `docs/formats/` so any other implementation can interoperate.
**Why:** an iOS version (solo mode first) reuses the core as is; only the platform layer and the UI are written again.
**Consequence:** exception to D-12 for MGRS: NGA mgrs-java is Java-only; unless a maintained multiplatform MGRS library turns up, our small, tested MGRS code stays in the common core.

### D-18 — Galaxy S7 is the performance floor · accepted · 02/11/2026
**Choice:** every performance budget is measured on a Samsung Galaxy S7 (2016, 4 GB RAM) running LineageOS 19.1 (Android 12L). Minimum supported Android version: 12 (API 31). Reference devices: Galaxy Tab Active5 (preparation tablet), Pixel 9a and iPhone 16e (field devices).
**Why:** if it is good enough on the S7, it is good on anything newer. Old-phone lag usually comes from rendering too much and loading over the network; OSTIE does neither.
**Consequences:** offline PMTiles only, never network tiles; a lean map style (few layers, no 3D, sparse labels); vector tiles capped at zoom 15 and over-zoomed beyond; satellite as pre-rendered raster tiles; Android baseline profiles for fast start-up; no decorative animation.

### D-19 — Map content: IGN-style topo, contours, hillshade · accepted · 02/11/2026
**Choice:** a topographic base in the style of the IGN map (BD TOPO in France, OpenStreetMap elsewhere, one style); contour lines as lightweight vector lines; hillshade as pre-rendered raster tiles. Elevation from the most precise open data available: IGN RGE ALTI in France, the Luxembourg LiDAR terrain model in Luxembourg, Copernicus 30 m elsewhere.
**Why:** enough to navigate on foot; contours as vectors and shading as images stay light on the Galaxy S7 (D-18).
**Missing features on the map** (a building, a track): the user draws them (F-20); they are ordinary session objects, private by default.

### D-20 — Privacy and security by design · accepted · 02/11/2026
**Choice:**
- *In transit:* every message is end-to-end encrypted with the group key using AES-256-GCM (encryption plus tamper detection) and signed by the sender's device key (Ed25519). An interceptor sees that data passes, its size and timing, but not its content or author. Applied on every channel, on top of whatever the channel already does (Meshtastic's own encryption is not authenticated).
- *At rest:* sessions live in the app's private storage, protected by the phone's own encryption. Exported `.ostie` files are encrypted (group key, or a passphrase in solo mode).
- *Private by default:* private objects never leave the device (D-06).
- *Keys:* the group key travels only in the invitation QR code or link; removing a member rotates the key.
- *No custom crypto:* standard primitives through maintained libraries (Google Tink on Android, CryptoKit on iOS); independent review before the first group release (V0.2).
**Limits:** traffic analysis (who talks when) is not hidden. Encryption is not allowed on amateur radio bands: the talkie transport (F-14) must be able to send in clear when the user is on a ham frequency, with a visible warning.
