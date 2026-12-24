# Baby Name Android Application

Baby Name helps you explore a collection of more than 40,000 names and save your favorites.

If you're thinking about changing your name — for a transition or any other reason — this app can also help you choose the name you want to reborn with ;)

## Features

### Create and manage runs

* Create a named run using gender, optional unisex inclusion, one or more origins with OR/AND matching, and a regular-expression pattern. Preview the matching name count before saving.
* Search saved runs by title or criteria, filter them by progress, and see their rating progress. Clone, edit, reset, or delete a run.
* Edit a run's criteria from the saved runs screen or either review view. Keep existing names and judgments, or rebuild the candidate list and reset them.

### Review names

* Use **Flip review** to examine names one at a time, or **Scroll review** to browse the list. Both show available meanings, origin and gender details, and a speaker button using the device's text-to-speech settings. Flip review offers a Wiktionary search when no meaning is available.
* Choose **star ratings** from 0 to 7 in half-star steps by tapping or dragging, or use **Pass**, **Maybe**, and **Love** quick reactions. Switch rating styles in Settings without losing either set of judgments.
* In Scroll review with quick reactions, swipe right for Love or left for Pass; swipe farther in either direction to remove a name. Removal can be undone or restored later from the review menu.
* Enable **Next Name on Rating** to advance after a rating or reaction in either review mode.
* Find an existing candidate or add a custom name to the current run. Scroll review also offers gender and origin filters, name matching, and sorting by relevance, name, or rating.
* Shuffle or jump through Flip review; drop unrated names or the lowest-rated 20%, restore removed names, and view or copy a run's top names.

### Manage data

* Add to or replace the name database from a text file, export it as CSV, or reset it to the bundled collection.
* Back up and restore saved runs, custom names, the current database, settings, and recovery data through the Android document picker. See [Backup and restore](#backup-and-restore) for limitations.
* The app follows the device's light or dark theme and includes English and French translations.

## Getting started

Install the app on Android 5.0 or later, then create a run from **New name run**. Choose criteria, save, and open **Flip review** or **Scroll review**. Use **Settings** to choose stars or quick reactions and optional automatic advancement.

To build locally, install JDK 17, Android SDK 35, and a compatible Gradle installation, then run `gradle :app:assembleDebug` from the repository root. The debug APK is written to `app/build/outputs/apk/debug/`.

## Backup and restore

Open **Settings → Backup and restore** to save a ZIP file with the Android document picker. The backup is not encrypted and may contain private choices and ratings; store it somewhere private. Database CSV export remains a separate feature.

Restore validates the selected backup and asks for confirmation before replacing all current runs, the database, and settings. It does not merge data. The versioned backup format is separate from the app's existing `.baby` files; older app versions may not be able to read newer backups. If an app version adds data that this backup format does not yet support, backup and restore are blocked rather than silently dropping it.

Backup format version 4 is a ZIP containing `manifest.json` (format and app version), `babynames.csv`, `custom_names.json`, `settings.json`, `projects.json`, and `recovery.json`. Runs include their IDs, filters, candidate order, position, independent ratings and reactions, removed-name history, and name ID layout version; settings include the rating style. Deferred name-ID recovery snapshots and recovery history are included. Recovery originals are preserved as validated project data and regenerated when restored, so their serialized bytes need not be identical. Versions 1–3 can also be restored using their legacy name ordering; versions 1 and 2 have no reactions and default to stars. Unknown formats and unexpected entries are rejected. The archive and total expanded contents are each limited to 64 MiB, with a 32 MiB limit per entry.

Names created in review are stored separately from the imported name database, without origin
or gender information. Database export and reset affect the imported collection, not these names.
After upgrading from an affected version, runs with custom names may need individual review:
check the proposed names and ratings before confirming, or defer if neither interpretation is
right. The app preserves the original run in its private recovery-backups directory.

[<img src="fdroid.png" alt="Get it on F-Droid" height="90">](https://f-droid.org/repository/browse/?fdid=fr.hnit.babyname)
[<img src="obtainium.png" alt="Get it on Obtainium" height="90">](https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/%7B%22id%22%3A%22fr.hnit.babyname%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2Fmdecorde%2FBABYNAME%22%2C%22author%22%3A%22mdecorde%22%2C%22name%22%3A%22BabyName%22%2C%22preferredApkIndex%22%3A0%2C%22additionalSettings%22%3A%22%7B%5C%22includePrereleases%5C%22%3Afalse%2C%5C%22fallbackToOlderReleases%5C%22%3Atrue%2C%5C%22filterReleaseTitlesByRegEx%5C%22%3A%5C%22%5C%22%2C%5C%22filterReleaseNotesByRegEx%5C%22%3A%5C%22%5C%22%2C%5C%22verifyLatestTag%5C%22%3Afalse%2C%5C%22sortMethodChoice%5C%22%3A%5C%22date%5C%22%2C%5C%22useLatestAssetDateAsReleaseDate%5C%22%3Afalse%2C%5C%22releaseTitleAsVersion%5C%22%3Afalse%2C%5C%22trackOnly%5C%22%3Afalse%2C%5C%22versionExtractionRegEx%5C%22%3A%5C%22%5C%22%2C%5C%22matchGroupToUse%5C%22%3A%5C%22%5C%22%2C%5C%22versionDetection%5C%22%3Atrue%2C%5C%22releaseDateAsVersion%5C%22%3Afalse%2C%5C%22useVersionCodeAsOSVersion%5C%22%3Afalse%2C%5C%22apkFilterRegEx%5C%22%3A%5C%22%5C%22%2C%5C%22invertAPKFilter%5C%22%3Afalse%2C%5C%22autoApkFilterByArch%5C%22%3Atrue%2C%5C%22appName%5C%22%3A%5C%22%5C%22%2C%5C%22appAuthor%5C%22%3A%5C%22%5C%22%2C%5C%22shizukuPretendToBeGooglePlay%5C%22%3Afalse%2C%5C%22allowInsecure%5C%22%3Afalse%2C%5C%22exemptFromBackgroundUpdates%5C%22%3Afalse%2C%5C%22skipUpdateNotifications%5C%22%3Afalse%2C%5C%22about%5C%22%3A%5C%22%5C%22%2C%5C%22refreshBeforeDownload%5C%22%3Afalse%7D%22%2C%22overrideSource%22%3Anull%7D)
[<img src="apk.png" alt="Get it on GitHub" height="90">](https://github.com/mdecorde/BABYNAME/releases)

## Screenshots

<p align="center">
<img src="metadata/en-US/images/phoneScreenshots/main_screen.png" alt="Saved runs" width="200"> <img src="metadata/en-US/images/phoneScreenshots/edit_screen.png" alt="Create a name run" width="200"> <img src="metadata/en-US/images/phoneScreenshots/flip_search_screen.png" alt="Flip review with quick reactions" width="200"> <img src="metadata/en-US/images/phoneScreenshots/scroll_search_screen.png" alt="Scroll review with quick reactions" width="200">
</p>

## Credits and license

The app is open source under [GPL-3.0-or-later](LICENSE). Name data includes Jörg Michael's database (GFDL-1.2-or-later); see [data sources](tools/README.md) for details. Name meanings and aliases use [bluzi/name-db](https://github.com/bluzi/name-db) (MIT), and variant relationships use [Onomaverse Names Datasets](https://onomaverse.com/datasets) (CC BY 4.0). Icons are from [Google Material Design](https://fonts.google.com/icons).
