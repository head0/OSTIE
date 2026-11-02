# OSTIE — cahier des charges V0

*Open Source Tactical and Informational Equipment*

Version du 2 novembre 2026. Document vivant : la référence est le document de travail partagé ; cette copie est versionnée avec le code.

## Objet

OSTIE est une appli Android open source qui permet à un petit groupe (dimensionné pour 4 à 5 personnes) de savoir où chacun se trouve, de partager des points d'intérêt et de communiquer, sans serveur, sans compte et même sans réseau. Elle s'adresse à des gens qui ne sont pas des opérateurs : quelqu'un qui ne l'a jamais vue doit s'en servir sans formation. Elle remplace ATAK pour l'usage civil courant, pas pour l'usage militaire.

## Ce que ça fait

- Affiche une carte hors ligne (plan, relief, satellite) dès l'ouverture, sans rien télécharger.
- Range le travail dans des **sessions** : une zone, sa carte, ses points, notes, traces et mesures. On y revient quand on veut.
- Donne ma position, mon cap, la distance et la direction vers n'importe quel point.
- Enregistre des points d'intérêt avec une ligne de texte et une photo, chacun marqué perso ou partageable.
- Exporte et importe une session en un fichier, pour la transmettre sans réseau.
- Convertit une session en groupe et l'ouvre aux autres par QR code ou par lien (SMS, mail, n'importe quelle messagerie).
- Montre la position des membres du groupe et leurs points d'intérêt.
- Fait passer messages texte, alertes et SOS.
- Fait passer la voix : PTT en direct sur le mesh, messages vocaux ailleurs.
- Choisit seule le canal disponible : Wi-Fi local ou mesh OpenMANET, réseau mobile, Meshtastic, audio d'un talkie.
- Se pilote entièrement avec des boutons physiques ou une manette, sans toucher l'écran.
- Coupe toutes ses émissions d'un seul interrupteur (silence radio).

## Ce que ça ne fait pas

- **Pas de vidéo** dans les premières versions, y compris le flux d'un drone.
- **Pas de serveur** : rien à héberger, ni TAK Server, ni serveur maison.
- **Pas de compte** : ni e-mail, ni numéro de téléphone, ni inscription.
- **Pas de clone d'ATAK** : pas de compatibilité complète avec l'écosystème TAK, pas de fonctions de métier (balistique, médevac, appui feu).
- **Pas d'API de plugins publique** avant la V1 : les fonctions sont des modules internes, enregistrés dans un registre que l'on peut faire évoluer librement.
- **Pas de grand groupe** : pensé pour une poignée de personnes, pas pour coordonner une centaine.
- **Pas de radio intégrée** : l'appli utilise les radios existantes (nœud OpenMANET, Meshtastic, talkie), elle n'en fabrique pas.
- **Pas de contrôle du téléphone** : elle ne coupe pas la 4G ni le Wi-Fi du système, seulement ses propres émissions.
- **Pas de choix de fréquence à la place de l'utilisateur** : la radio et la bande utilisées relèvent de lui.

## Principes directeurs

Neuf règles tranchent les arbitrages ; une fonction qui en viole une ne rentre pas.

1. **Zéro serveur à nous.** Rien à héberger ni à maintenir. Sur internet, on passe par une infrastructure publique et interchangeable (voir Architecture).
2. **Pas de compte.** L'identité est une paire de clés générée sur le téléphone. Pas d'e-mail, pas de numéro.
3. **Open source, licence GPL-3.0**, comme Meshtastic et OpenMANET dont OSTIE utilise les formats. Le code Apache 2.0 d'OmniTAK peut y être repris.
4. **Hors ligne d'abord.** Tout ce qui est solo marche sans aucun réseau. Le réseau ne fait qu'ajouter le partage.
5. **Solo conçu comme déjà partagé.** Tout est enregistré comme un journal d'événements (« point créé », « note modifiée »), chaque objet a un identifiant unique, un auteur et une date. Partager, c'est envoyer les événements que l'autre n'a pas.
6. **Pilotable sans toucher l'écran.** Chaque écran se parcourt avec des flèches et des boutons, un élément sélectionné à la fois. Le tactile reste possible, jamais obligatoire.
7. **Un seul format de message, plusieurs transports.** Ajouter un canal ne touche pas au reste de l'appli.
8. **Des modules, un registre interne.** Chaque fonction (groupe, positions, chat, PTT) s'enregistre de la même façon : types d'objets, calques, actions, messages. Pas d'API publique avant la V1.
9. **Simple et maintenable longtemps.** Un langage officiel, peu de dépendances, un cœur testable seul.

## Fonctions principales

Chaque exigence porte un numéro et un critère vérifiable : elle est faite quand le critère passe sur un téléphone Android normal.

| N° | Fonction | Exigence | Critère d'acceptation | Version |
| --- | --- | --- | --- | --- |
| F-01 | Carte | Plan, relief et satellite hors ligne, depuis un fichier unique copié sur le téléphone | Mode avion activé : la carte s'affiche en moins de 3 s après l'ouverture, sans menu d'import | V0.1 |
| F-02 | Position | Ma position, mon cap, ma trace | Position affichée en extérieur en moins de 30 s après le démarrage du GPS | V0.1 |
| F-03 | Point d'intérêt | Poser un point ici ou au centre de la carte, avec type, une ligne de texte et une photo | Point posé en 1 appui de bouton, sans toucher l'écran | V0.1 |
| F-04 | Navigation | Distance et cap vers un point, boussole | Distance et cap mis à jour en continu pendant le déplacement | V0.1 |
| F-05 | Pilotage | Toute l'appli au bouton ou à la manette | Chaque écran se parcourt aux flèches et boutons ; aucune action ne demande le tactile | V0.1 |
| F-15 | Carroyage | MGRS en permanence en arrière-plan. Affichage adaptatif : vue large = MGRS complet, lignes 10 km ; vue moyenne = carrés de 1 km en référence courte (« 47 12 ») ; vue proche = sous-carrés numérotés 1 à 9 façon Squad (« 47 12-7 »). Référence complète affichée dès qu'il y a ambiguïté (changement de carré de 100 km ou de fuseau UTM) | Un point annoncé à la voix (« 47 12-7 ») est retrouvé par un autre membre en moins de 10 s ; la référence courte se convertit sans erreur en MGRS complet | V0.1 |
| F-16 | Sessions | Créer, nommer, reprendre plusieurs sessions (zone, carte, points, notes, traces, mesures) ; tout est enregistré en journal d'événements | Appli tuée puis relancée : la session revient à l'identique | V0.1 |
| F-17 | Visibilité | Chaque objet est perso ou partageable ; perso par défaut | Un objet perso n'est jamais envoyé, quel que soit le canal | V0.1 |
| F-18 | Export / import | Session exportée en un fichier (objets partageables seulement), importée chez un autre ; import GPX, KML, GeoJSON | Un fichier envoyé par messagerie recrée la session à l'identique chez le destinataire | V0.1 |
| F-19 | Measure | Distance and bearing between two points; range rings around a point | Distance within 1 % and bearing within 1° of a reference tool; done with buttons only | V0.1 |
| F-20 | Draw | A line or an area with a name and a colour (route, boundary, danger zone) | A 4-point area drawn in under 30 s; exported to KML and GPX without loss | V0.1 |
| F-21 | Go to coordinate | Type an MGRS grid (full, or short form near the current view) and centre the map on it | Map centred on the right point; ambiguous short form asks for the full grid | V0.1 |
| F-22 | Session log | Timestamped, readable log of everything that happened: object changes (before → after, rebuilt from the event journal) and radio traffic (sent/received, type, channel, size, from whom). Shown in the session menu, exportable as text for debriefing. Stays on the device. Size-capped: when nearly full, a warning offers two choices: keep rolling (oldest entries overwritten) or save to a file and start fresh. Never rolls over silently. Clearing the log never touches the session itself (its event journal, points, notes) | Any change or packet appears in the log within 1 s; a full day of logging stays under 5 MB on the Galaxy S7 | V0.1 (changes), V0.2 (radio) |
| F-06 | Groupe | Convertir une session en groupe, inviter par QR code ou lien, attribuer les rôles chef et membre | Un nouveau membre rejoint en moins d'1 minute, sans créer de compte, et reçoit l'historique partageable | V0.2 |
| F-07 | Positions | Positions des membres en direct | Position d'un membre visible chez les autres en moins de 10 s sur Wi-Fi local | V0.2 |
| F-09 | SOS | Alerte prioritaire avec position, envoyée sur tous les canaux à la fois | 1 appui long sur un bouton déclenche l'alerte chez tous les membres joignables | V0.2 |
| F-11 | Chiffrement | Tous les messages chiffrés avec la clé du groupe | Un relais ou un tiers sur le réseau ne lit ni position ni texte | V0.2 |
| F-08 | Collaboration et chat | Carte partagée en direct (points, traces, notes de tous), messages texte avec accusé de réception | Un point posé par un membre apparaît chez les autres ; deux modifications simultanées ne s'écrasent pas | V0.3 |
| F-10 | Transports | Envoi par le premier canal disponible : Wi-Fi local ou mesh OpenMANET, réseau mobile, Meshtastic | Couper un canal en cours d'usage ne perd aucun message, qui repart par le suivant | V0.3 |
| F-12 | PTT | Voix en direct sur le mesh OpenMANET, messages vocaux sur internet | Parole entendue par le groupe tant que le bouton PTT est maintenu | V0.4 |
| F-13 | Silence radio | Un interrupteur coupe toutes les émissions de l'appli | Interrupteur activé : aucun paquet émis par l'appli | V0.4 |
| F-14 | Talkie | Texte et positions par l'audio d'un talkie, façon Rattlegram | Message reçu entre deux téléphones reliés chacun à un talkie | Plus tard |

## Limites

Ce que la physique, Android et la réglementation imposent ; aucune limite ne bloque le projet.

| Sujet | Limite | Conséquence pour OSTIE |
| --- | --- | --- |
| Internet sans serveur | Deux téléphones en 4G ne se joignent pas directement | Passage par des relais Nostr publics : aucun serveur à nous, messages illisibles par le relais. Alternative : Tor en pair-à-pair, plus lent |
| Débit Meshtastic | Quelques centaines d'octets par message, quelques messages par minute | Positions et texte court seulement, pas de voix ni de photo |
| HaLow EU | 25 mW, canaux de 1 MHz, 2,8 % de temps d'émission par nœud | Positions, texte et un peu de PTT ; trafic sobre obligatoire |
| Voix | Le direct demande du débit et une faible latence | PTT direct sur le mesh seulement ; messages vocaux sur internet ; rien sur Meshtastic |
| Android | Une appli ne peut pas couper la 4G ou le Wi-Fi du système | Silence radio limité aux émissions de l'appli ; vrai mode avion seulement sur téléphone rooté |
| iPhone | Le multicast demande une autorisation spéciale d'Apple | Android d'abord ; iPhone après, si l'autorisation est obtenue |
| Talkies | Le choix de la radio et de la bande relève de l'utilisateur | L'appli affiche un rappel (un Baofeng n'est pas homologué PMR446) sans rien imposer |
| Batterie | GPS et radio en continu vident un téléphone en quelques heures | Fréquence d'envoi des positions réglable ; mode économie |

## Architecture

Toutes les fonctions produisent le même message court, chiffré avec la clé du groupe ; le cœur l'envoie par le premier canal disponible, dans l'ordre de préférence suivant :

1. Wi-Fi local, mesh MANET : positions, chat, PTT en direct.
2. Réseau mobile, Nostr : positions, chat, messages vocaux.
3. Meshtastic LoRa : positions, texte court.
4. Audio d'un talkie : texte et positions, lent.

Ajouter un canal ne touche pas au reste. L'invitation au groupe (QR ou lien) transporte la clé et les réglages des canaux.

**Journal d'événements.** Une session est une suite d'événements signés par leur auteur (créer, modifier, supprimer un objet). L'état affiché se recalcule à partir du journal. Recevoir deux fois le même événement ou les recevoir dans le désordre ne change pas le résultat : c'est ce qui rend la synchronisation fiable sur la radio. Le rattrapage d'un historique complet passe par le Wi-Fi ou internet ; Meshtastic ne porte que le direct.

**Registre de modules.** Chaque fonction s'enregistre au démarrage avec ses types d'objets, ses calques, ses actions aux boutons et ses types de messages. Un type d'événement inconnu est conservé et relayé sans être compris : une version plus récente peut en ajouter sans casser les anciennes.

## Choix techniques

| Sujet | Choix | Pourquoi |
| --- | --- | --- |
| Langage | Kotlin, Android d'abord | Langage officiel d'Android, maintenu longtemps ; boutons physiques, Bluetooth, USB et manettes en natif |
| Base de code | Départ de zéro ; code repris de [OmniTAK-Android](https://github.com/engindearing-projects/OmniTAK-Android) (Apache 2.0) pour le client Meshtastic | Évalué le 02/11 : 83 000 lignes, 18 écrans, clone d'ATAK, pas d'échange sans serveur |
| Cœur | Module Kotlin pur : journal d'événements, sessions, carroyage, registre de modules | Testable seul ; réutilisable sur iPhone avec Kotlin Multiplatform |
| Carte | MapLibre, fichier unique PMTiles | Open source, hors ligne, un seul fichier à copier |
| Fond de plan | OpenStreetMap vectoriel, extrait par région (Protomaps) | Gratuit, couvre tout |
| Relief | MNT Copernicus : ombrage et courbes générés une fois | Open data |
| Satellite | Orthophotos Luxembourg (open data) et BD ORTHO IGN (open data depuis 2021) | Haute résolution sur Luxembourg, Lorraine, Marseille |
| Style de carte | Inspiré du Plan IGN Classique : données BD TOPO côté France, OpenStreetMap ailleurs, un seul style pour les deux | Rendu propre et lisible ; frontière invisible à l'écran ; BD TOPO en licence ouverte Etalab 2.0 (le SCAN 25 n'est pas ouvert) |
| Symbols | Short icon set (danger, rally point, resource, vehicle, person, water…), each mapped to its NATO APP-6 / MIL-STD-2525 equivalent | Simple on screen; an ATAK user receiving our points sees the right symbol |
| Interop format | CoT for import/export with ATAK; compact format over the radio | No invented exchange format; CoT is XML, too big for a Meshtastic packet |
| Écartés | Flutter, React Native | Écosystèmes de plugins qui bougent trop vite pour un projet à maintenir longtemps |

## Matériel EUD

OSTIE tourne sur n'importe quel téléphone Android récent avec GPS et boussole. Le matériel ci-dessous est un exemple de montée en gamme, pas une exigence.

| Version | Matériel | Commandes |
| --- | --- | --- |
| EUD V0.5 | Téléphone Android du commerce (GPS, boussole, 4G) | Boutons de volume + écran |
| EUD V0.8 | Même téléphone + manette qui l'enserre (type Razer Kishi, 80 à 150 €) | 2 sticks, A/B/X/Y |
| EUD V1 | Téléphone dans une poignée durcie maison : Raspberry Pi Pico + GP2040-CE, sticks à effet Hall, poussoirs IP67, batterie intégrée | 2 sticks, A/B/X/Y, retour, accueil, fn |

Coque V1 : prototypes en FDM (ASA, PETG, nylon, joints TPU), version définitive en nylon MJF. Pas de résine (cassante, se dégrade aux UV). Reporté à plus tard.

## Découpage par versions

Chaque version est utilisable seule ; la navigation aux boutons est là dès la première.

1. **V0.1 — Solo.** Sessions, carte hors ligne, position, points perso ou partageables, notes, traces, boussole, distance, carroyage, export et import en fichier. Navigation aux boutons. « J'explore mon coin et je note. »
2. **V0.2 — Groupe.** Conversion d'une session en groupe, invitation par QR ou lien, rôles, positions des membres, SOS, chiffrement. « Je partage avec mon crew. »
3. **V0.3 — Collaboration.** Carte partagée en direct, chat, choix des canaux : Wi-Fi local et mesh OpenMANET, Meshtastic, puis Nostr pour le réseau mobile.
4. **V0.4 — Voix et discrétion.** PTT en direct sur MANET, messages vocaux sur internet, interrupteur silence radio.
5. **Plus tard.** Modem audio façon Rattlegram, iPhone, vidéo, API de plugins publique.

## Questions ouvertes

- [ ] Invitation QR façon Meshtastic : y joindre les réglages du groupe (canaux, couche de carroyage, etc.) ? À reprendre plus tard.
- [ ] Nostr ou Tor pour le réseau mobile ?
- [ ] Câble talkie ↔ téléphone : quels connecteurs (Kenwood 2 broches, jack) et réglage VOX ou PTT par l'appli ?
- [ ] Stockage local des sessions : fichier par session (squelette actuel) ou base SQLite ?

## Sources

- [OmniTAK-Android](https://github.com/engindearing-projects/OmniTAK-Android), [TAKAware](https://github.com/flighttactics/TAKAware)
- [Meshtastic sur OpenWrt](https://meshtastic.org/docs/meshtasticd/openwrt/)
- [OpenMANET](https://openmanet.github.io/docs) et ses dépôts (openmanetd, firmware, enclosures), lus le 02/11/2026
