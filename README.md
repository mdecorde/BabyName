# Baby Name Android Application

This app helps you to find out your baby name within from a lexicon of +40000 names.

If you're thinking about changing your name — for a transition or any other reason — this app can also help you choose the name you want to reborn with ;)

Features:

* filter names by gender (all, boy, girl, or unisex), select multiple origins, and choose OR/AND matching
* filter names with a regular-expression pattern and preview the number of matches
* edit a saved run's filters from the run list or either review mode, keeping its existing names and ratings or rebuilding the list and resetting ratings
* rate names with stars or quick reactions (Love, Maybe, Pass) in flip or scroll review; tap or drag the stars for half-star ratings, and use the global setting to switch between the separately preserved rating types
* in scroll review with quick reactions, swipe right for Love or left for Pass; swipe farther in either direction to remove a name, with Undo available
* enable **Next Name on Rating** to advance after a rating or reaction in either review mode
* inspect name origins and remove names with undo or restore them later from the review menu
* find a name in either review mode and add a missing name to the current run
* listen to names in either review mode using the device's text-to-speech voice and language
* sort names by similarity to highly rated names and view a run's top-rated names
* clone, edit, reset, or delete saved runs
* add to, replace, export, or reset the name database
* manually back up and restore saved runs, custom names, the current name database, and settings

## Backup and restore

Open **Settings → Backup and restore** to save a ZIP file with the Android document picker. The backup is not encrypted and may contain private choices and ratings; store it somewhere private. Database CSV export remains a separate feature.

Restore validates the selected backup and asks for confirmation before replacing all current runs, the database, and settings. It does not merge data. The versioned backup format is separate from the app's existing `.baby` files; older app versions may not be able to read newer backups. If an app version adds data that this backup format does not yet support, backup and restore are blocked rather than silently dropping it.

Backup format version 4 is a ZIP containing `manifest.json` (format and app version), `babynames.csv`, `custom_names.json`, `settings.json`, `projects.json`, and `recovery.json`. Runs include their IDs, filters, candidate order, position, independent ratings and reactions, removed-name history, and name ID layout version; settings include the review mode. Deferred name-ID recovery snapshots and recovery history are included. Recovery originals are preserved as validated project data and regenerated when restored, so their serialized bytes need not be identical. Versions 1–3 can also be restored using their legacy name ordering; versions 1 and 2 have no reactions and default to stars. Unknown formats and unexpected entries are rejected. The archive and total expanded contents are each limited to 64 MiB, with a 32 MiB limit per entry.

Names created in review are stored separately from the imported name database, without origin
or gender information. Database export and reset affect the imported collection, not these names.
After upgrading from an affected version, runs with custom names may need individual review:
check the proposed names and ratings before confirming, or defer if neither interpretation is
right. The app preserves the original run in its private recovery-backups directory.

[<img src="fdroid.png" alt="Get it on F-Droid" height="90">](https://f-droid.org/repository/browse/?fdid=fr.hnit.babyname)
[<img src="obtainium.png" alt="Get it on Obtainium" height="90">](https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/%7B%22id%22%3A%22fr.hnit.babyname%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2Fmdecorde%2FBABYNAME%22%2C%22author%22%3A%22mdecorde%22%2C%22name%22%3A%22BabyName%22%2C%22preferredApkIndex%22%3A0%2C%22additionalSettings%22%3A%22%7B%5C%22includePrereleases%5C%22%3Afalse%2C%5C%22fallbackToOlderReleases%5C%22%3Atrue%2C%5C%22filterReleaseTitlesByRegEx%5C%22%3A%5C%22%5C%22%2C%5C%22filterReleaseNotesByRegEx%5C%22%3A%5C%22%5C%22%2C%5C%22verifyLatestTag%5C%22%3Afalse%2C%5C%22sortMethodChoice%5C%22%3A%5C%22date%5C%22%2C%5C%22useLatestAssetDateAsReleaseDate%5C%22%3Afalse%2C%5C%22releaseTitleAsVersion%5C%22%3Afalse%2C%5C%22trackOnly%5C%22%3Afalse%2C%5C%22versionExtractionRegEx%5C%22%3A%5C%22%5C%22%2C%5C%22matchGroupToUse%5C%22%3A%5C%22%5C%22%2C%5C%22versionDetection%5C%22%3Atrue%2C%5C%22releaseDateAsVersion%5C%22%3Afalse%2C%5C%22useVersionCodeAsOSVersion%5C%22%3Afalse%2C%5C%22apkFilterRegEx%5C%22%3A%5C%22%5C%22%2C%5C%22invertAPKFilter%5C%22%3Afalse%2C%5C%22autoApkFilterByArch%5C%22%3Atrue%2C%5C%22appName%5C%22%3A%5C%22%5C%22%2C%5C%22appAuthor%5C%22%3A%5C%22%5C%22%2C%5C%22shizukuPretendToBeGooglePlay%5C%22%3Afalse%2C%5C%22allowInsecure%5C%22%3Afalse%2C%5C%22exemptFromBackgroundUpdates%5C%22%3Afalse%2C%5C%22skipUpdateNotifications%5C%22%3Afalse%2C%5C%22about%5C%22%3A%5C%22%5C%22%2C%5C%22refreshBeforeDownload%5C%22%3Afalse%7D%22%2C%22overrideSource%22%3Anull%7D)
[<img src="apk.png" alt="Get it on GitHub" height="90">](https://github.com/mdecorde/BABYNAME/releases)

<p align="center">
<img src="metadata/en-US/images/phoneScreenshots/main_screen.png" width="200"> <img src="metadata/en-US/images/phoneScreenshots/edit_screen.png" width="200"> <img src="metadata/en-US/images/phoneScreenshots/flip_search_screen.png" width="200"> <img src="metadata/en-US/images/phoneScreenshots/scroll_search_screen.png" width="200">
</p>

Icons from [Googles Material Design](https://fonts.google.com/icons).
