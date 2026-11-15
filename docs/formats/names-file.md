# Names file (`<region>.names`), version 1

The places, streets and house numbers of one region, for the offline search (F-21): "marseille", "31 route de Peppange à Bettembourg". Published next to each region map by the [OSTIE maps](https://github.com/head0/OSTIE-Maps) repository (`names.py`), listed in the map catalogue (`names` key), downloaded with the map. Nothing is searched online.

The file is an [SQLite](https://sqlite.org/fileformat2.html) database: every phone already reads it, and a search touches a few pages instead of loading the file.

## Tables

```sql
CREATE TABLE meta(key TEXT PRIMARY KEY, value TEXT) WITHOUT ROWID;
CREATE TABLE place(id INTEGER PRIMARY KEY, kind INTEGER, name TEXT, town TEXT, lat INTEGER, lon INTEGER);
CREATE VIRTUAL TABLE words USING fts4(content='', text, tokenize=simple, matchinfo=fts3);
CREATE TABLE house(street INTEGER, number TEXT, lat INTEGER, lon INTEGER, PRIMARY KEY(street, number)) WITHOUT ROWID;
```

| Table | Content |
| --- | --- |
| `meta` | `format` = `ostie-names`, `version` = `1`, `region` (catalogue id), `build` (`YYYYMMDD` of the data), `attribution`. |
| `place` | One row per place or street. `name` as written locally (D-25). `town` is empty for a place, and the town a street is in for a street. `lat`, `lon` in millionths of a degree (WGS84). |
| `words` | Full-text index: the row whose `docid` is a `place.id` holds the words that find it. For a place: its name and its French, German, English and Luxembourgish names. For a street: its name and its town. |
| `house` | House numbers of a street (`street` is a `place.id`). `number` is in plain words, glued: `31`, `12a`. |

`kind`: 0 city, 1 town, 2 village, 3 smaller place (hamlet, suburb, quarter, locality), 4 summit, 5 street.

## Plain words

The index and the search cut a text into the same words: lowercase; `àáâãäå`→`a`, `èéêë`→`e`, `ìíîï`→`i`, `òóôõö`→`o`, `ùúûü`→`u`, `ýÿ`→`y`, `ç`→`c`, `ñ`→`n`, `ß`→`ss`, `œ`→`oe`, `æ`→`ae`; every character other than `a`–`z` and `0`–`9` separates words. "Lëtzebuerg" is found by typing "letzebuerg".

## Searching

Each typed word must start a word of the row (`words MATCH 'route* peppange* bettembourg*'`). A word starting with a digit is taken as the house number and looked up in `house` for each street found; one-letter words are dropped. Results are ordered by `kind`, then nearest first.

## Rules

- Readers ignore `meta` keys, tables and `kind` values they do not know; any other change makes a new version number.
- Data: © OpenStreetMap contributors, ODbL. A street belongs to the nearest town centre, not to the commune's legal boundary; house numbers are only those present in OpenStreetMap.
