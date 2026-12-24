# Name Database Data

The Baby Name app utilizes names from these databases:

[nam_dict.txt](nam_dict.txt) with 40000+ entries is sourced from [heise.de](https://www.heise.de/ct/ftp/07/17/182/). Licensed as [GFDL-1.2-or-later](https://spdx.org/licenses/GFDL-1.2-or-later.html). The database quality is rather good and is from around 2008 and also contains detailed name frequencies.

Notes: Used by the Baby Name app. But the short forms of names are not used.

[common-forenames-by-country.csv](common-forenames-by-country.csv) with 2000+ entries is sourced from [sigpwned.com](https://sigpwned.com/2023/07/15/popular-names-by-country-dataset/). Licensed as [CC0-1.0](https://spdx.org/licenses/CC0-1.0). A list of the 5-20 popular names from different countries, regions, populations around the world. Data is from around 1990 until 2020.

Notes: Not in use by the Baby Name app (yet).

[Prenoms.txt](Prenoms.txt) with 10000+ entries is from from [lexique.org](http://www.lexique.org/public/prenoms.php) (link defunct). Licensed as "GNU" (we assume [GFDL-1.2-or-later](https://spdx.org/licenses/GFDL-1.2-or-later.html)). The data is from a big literature corpus from over 30 million books from 1950 to 2000 and contains also ancient and mythological names.

Notes: Only the uncommon names (ancient, mythological, astronomy, ..) names are used in the Baby Name app.

## Name meanings

`generate_name_meanings.py` builds the compact offline assets used by Flip Review. It pins `bluzi/name-db` to commit `6ee263a5d561ec8e585f85e44a9e6ae409c2ab56` (MIT) for meanings and aliases, and uses only `forename` `variant` edges from the Onomaverse Name Equivalence Graph release `v2026.10` (CC BY 4.0). The complete upstream graph is reduced to unique direct links to a canonical name-db meaning record; ambiguous links, indirect alias links, and `similar` or `cultural_equivalent` relationships are omitted.

Run `python tools/generate_name_meanings.py` to regenerate the app assets. The script uses only the Python standard library. The app includes the required attribution in its About screen, and the full name-db MIT license is bundled in its assets.

The pinned name-db snapshot contains a few non-strict JSON records. The generator removes trailing commas outside strings and reserializes the text so the distributed asset is valid JSON.
