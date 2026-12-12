# Verification

## Inline category rename (2026-12-08, source only)

- Category operation dialogs now show a 48dp theme-colored pencil button beside the title. Activation replaces the title with a single-line editor in the same header, focuses/selects it and requests the keyboard. The footer contains Save Changes beside Delete; unchanged, whitespace-only, invalid and duplicate edits disable saving.
- A pure CategoryRenameState keeps draft input separate from the saved category identity. Saving gates repeated submissions; success updates the title in the same dialog and exits editing; failure preserves input. Consecutive renames can return to the previous name, including case-only changes under SQLite NOCASE. Delete always targets the saved name.
- Added 55 focused rename-state checks. All 384 core checks pass; application and instrumentation sources compile, and Android Lint passes. No APK generated or installed.
- Actual Android rendering/IME behavior has not been inspected. Device checks remain: pencil activation, title/editor alignment at large font scales, keyboard show/hide and resize, disabled button appearance, outside/back cancellation and in-dialog save/error recovery.

## Category dialog appearance (2026-12-08, source only)

- Category catalog and migration target controls reuse the existing ledger category palette and 10dp tag radius, with native Button semantics, press feedback, 48dp minimum touch height and a width-aware wrapping layout. Counts remain visible in the catalog. Migration selection has a checkmark, outline and accessibility state.
- Category dialogs now share an explicitly bold theme-colored title, secondary body text and equal-width adjacent surface buttons. Destructive labels retain the app's warning color. Save/cancel and migration confirmation expose disabled states; long content scrolls above the action area. Buttons can wrap their labels instead of truncating text.
- Application and instrumentation sources compile; Android Lint passes. Existing 329 core checks pass. No APK generated or installed. Actual Android rendering was not inspected; device checks remain for 320dp widths, long category names, enlarged fonts, keyboard resize, content scrolling, footer visibility and press/disabled/selected feedback.

## Category management (2026-12-08, source only)

- Added SQLite schema v2 with a durable category catalog. The v1 upgrade preserves ledger IDs, fields and draft/confirmed state, seeds default names once and includes categories already present in old records. Deleted defaults are not reseeded on reopen.
- Settings now supports add, rename, delete-to-unclassified and migration to an explicitly selected existing category. Rename/migration updates all matching ledger rows within the category transaction; system fallback cannot be renamed/deleted. Dynamic selectors and the active filter refresh without resetting sort direction.
- New database/category work runs on the Activity-owned executor, with a separate helper per task. Home refresh results have generation/lifecycle checks. The existing Java/View/SQLite architecture remains in place; no Room, networking or new lifecycle dependency was introduced for transient dialogs.
- Backups include unused categories as optional version-1 metadata and merge them on restore; old backups remain compatible. Duplicate skipped ledger IDs do not implicitly resurrect their previous category. Name comparisons match SQLite's ASCII NOCASE semantics without collapsing distinct non-ASCII names.
- Host checks: 329 core checks (including 26 category-name checks and 47 filter checks), 208 Excel checks and 23 category-backup checks passed. Seven native SQLite SQL-contract tests passed, including forced-write-failure transaction rollback and unchanged ledger fields.
- The SQLite host tests read production DDL/selection constants but replay operations in Python; they do not execute Android SQLiteOpenHelper or the dialogs. Added CategoryDatabaseInstrumentation for actual v1-to-v2 migration, CRUD, persistence, stable-ID merge, legacy backup and protected fallback. Android instrumentation sources compile, but these new device tests have not run because no emulator/device is connected.
- Application/test Java source compilation and Android Lint passed. No APK generated or installed. Device checks remain: upgrade with existing data, opening category management, cancel/save, duplicate names, both delete choices and selector/filter refresh.

Category backup host test uses an existing JVM `org.json` jar supplied explicitly:

```powershell
.\scripts\test-category-backup.ps1 -JsonJar <path-to-org-json.jar>
python .\tests\category_sql_test.py
```

## Quick Settings service connection (2026-11-02, source only)

- Separate the enabled accessibility setting from the live service connection in the tile and setup guide. A disconnected authorized service is no longer reported as permission disabled.
- A manual tile request immediately reports a disconnected service, without waiting or scheduling a deferred capture. The dialog offers accessibility settings and the app, with battery restriction recovery instructions and local diagnostic output.
- Application and Android test sources compile; Android Lint passes. No APK generated or installed.
- Device verification pending after the user builds: disabled permission, immediate authorized-but-disconnected guidance, settings/app recovery links, and normal draft-only capture. Long-idle reliability with Samsung battery restrictions removed remains to be observed.

## Manual directory backup (2026-10-27, source only)

- Settings now retains a user-authorized document-tree directory, supports one-tap complete JSON backup and displays the latest successful backup time. First use can choose a directory and immediately back up; cancelling does not write a backup.
- Each write creates a timestamped English filename with a UUID suffix. Existing files are preserved. Write/close failures attempt to remove the partial file and do not change the success timestamp; directory/permission errors offer directory selection again.
- Existing stable-ID restore behavior remains unchanged. Added Android regression assertions for preserving locally edited amounts/notes and for importing a mix of existing and new draft IDs twice without duplicates or automatic confirmation.
- Application and Android test sources compile. Android Lint passes with 0 errors and 9 warnings. All 506 host checks pass (298 core and 208 Excel). The added Android assertions were compiled, not executed on a device.
- Device checks pending: choose/cancel/change directory, first-use backup, reopening the app and reusing persisted permission, repeated backups producing separate files, file content restoration, revoked permission, insufficient space, and failure cleanup. No APK was generated or installed.

## Five-column Excel items and colon splitting (2026-10-25, source only)

- Export now uses 日期 / 事项 / 类别 / 金额 / 备注, with numeric date/amount cells and the five-column filter range. Nonempty shops use the literal separator `: `, including shop-only records; product-only records have no added separator. Drafts remain excluded.
- Five-column imports split only at the first halfwidth or fullwidth colon, trim surrounding spaces and retain subsequent colons and internal newlines. Six-column imports keep their existing separate-field behavior.
- Original five-column item text remains the import identifier input, preserving the previous identifier for the same source-file row after the splitting-rule change.
- All 208 Excel host checks and 237 existing core checks passed (445 total). Covered actual OOXML read/write, shared strings, cached formula amounts, Unicode/XML escaping, invalid empty items, field round-trips, stable identifiers and no mutation of source records.
- Application/test Java source compilation and Android Lint passed. The host Excel test executes the production importer with a StAX-backed XmlPullParser adapter; Android device file-picker/import/export execution has not been rerun. No APK generated or installed.

## Sort arrow appearance (2026-10-25, source only)

- Date and price buttons now use the ⇋ glyph rotated clockwise by 90 degrees, clipped into independently colored halves. Ascending highlights the right/up half; descending highlights the left/down half; inactive halves are gray.
- Both inactive labels include 升/降序. Light button backgrounds keep blue and gray directions distinguishable; text and accessibility descriptions retain the selected order.
- Source compilation and Android Lint verified. Native glyph appearance, clipping, button fit and direction colors still need a device check after building in Android Studio; no APK generated or installed.

## Independent date / price sorting (2026-10-25, source only)

- Added 51 checks for independent date/price ascending/descending order, mutually exclusive active modes, numeric decimal comparison (including different decimal scales), date-descending tie breaks, stable same-date/same-price ordering and unchanged source records.
- Covered sorting after combined date/category/keyword filters, retaining sort order when filters change, unchanged count/total, draft exclusion, empty results and saved-state value restoration with backward-compatible defaults.
- Current core suite passed: 87 parser checks, 14 source-selection checks, 42 filter checks, 51 sort checks and 43 recognition-draft checks (237 total).
- Java source compilation and Android Lint passed (0 errors; warnings concern existing platform/resources/source-panel issues). No APK was generated or installed.
- Device checks pending: two separate button positions, active labels/highlights, tapping to toggle order, filter/reset interaction and returning from editing or activity recreation.

## Ledger filters (2026-10-23, source only)

- Updated 42 synthetic-data checks for confirmed-only lists, day/month filtering, combined category/keyword matching, custom/empty categories, literal search punctuation, English case folding, stable date ordering, nonmutation of source records, empty results and reset criteria.
- Covered exact decimal totals, drafts excluded from lists/search/counts/totals (including empty or invalid amounts), leap days and the transition from pending to explicitly confirmed.
- Added 43 recognition-draft checks for empty results, OCR failure details, blank user notes, stable/fresh record identifiers and current-attempt accessible-text fallback when screenshot parsing omits fields.
- Core suite: 89 business checks, 14 source-selection checks, 42 ledger-filter checks and 43 recognition-draft checks passed (188 total).
- Application and Android test Java source compilation and Android Lint passed. No APK was generated or installed for this change.
- Device checks pending: empty-image/failed-OCR notification and saved draft; screenshot-denial fallback; page-switch/own-app cancellation; manual completion and confirmation moving a draft into the confirmed-only ledger.
- Native wheel scrolling, dialog placement, keyboard interaction and state restoration still require emulator/device UI verification after the user builds the app in Android Studio.

Verified on 2026-10-22.

- JDK business tests: 60 checks passed, including explicit payment amounts, standalone amount candidates, conflicting amounts, missing merchant/product, manual notes and amount-only mode.
- APK compilation: Android Gradle Plugin 9.4.1 / Gradle 9.6.0 / SDK 37, target API 35.
- Android Lint passed with no errors. Remaining warnings include compatibility/styling suggestions for the chosen target API, API-specific backup/accessibility metadata, the native Switch widget and a newer available Gradle version.
- Android API 37 emulator integration passed: bundled Chinese OCR, draft/confirmed state, repeated confirmation, stable-ID backup merge, JSON round-trip and Excel round-trip.
- Original workbook read-only test: 533 valid rows; skipped row numbers 5, 36, 242 and 299. The original file was never modified. Valid entries survived an in-memory Excel export/import with identical dates, items, amounts and notes.
- Independent openpyxl read of a synthetic Excel test fixture verified typed dates, numeric amounts, Unicode, XML special characters and multiline notes.
- Final merged application manifest contains no INTERNET permission.
- Emulator home screen launched successfully and was inspected for clipping.

## Not yet verified

- Actual S24 Ultra / One UI 8.5 shortcut capture timing, system restrictions and heads-up notification behavior.
- OCR accuracy or field extraction accuracy on the user's actual payment screenshots.
- Samsung restricted-settings consent flow for a sideloaded accessibility service.

Start with the in-app image picker or image share flow to test OCR without enabling accessibility. The amount-only switch affects future recognition tasks; every result still requires manual confirmation.

## Version 0.1.2 receipt recognition

- Actual user-provided WeChat JPEG (1080 x 2340) ran through the bundled Chinese model and spatial parser in an isolated emulator. Result: amount 192.50, date 2026-10-22, merchant cdf中免, product 雪肌精谧雅臻活乳液盈润型140ml, empty note and draft status. Amount-only mode also passed.
- Original-image tests do not insert ledger records. The 60 business checks include WeChat/Alipay field variants, Taobao/Pinduoduo item-price versus paid-amount cases, label OCR typos, column coordinates, refunds and unpaid status.
- Online references and limits are listed in RECOGNITION.md. Cross-platform tests are representative rule cases, not a claim that every remote screenshot or app version has been tested.
- Fixed the previous onCreate/finish/onStop capture scheduling bug and renamed the action tile to 识别当前账单, with non-toggleable tile metadata.

## Version 0.2.0 blue UI

- Reference inspected: local FocusBuddy Ui.java, MainActivity.java and AppDialog.java. Applied its 18dp rounded cards, compact top tabs and spacious controls with a blue palette. The reference project was not modified.
- Overview, draft editor and settings rendered and visually inspected in the emulator. The actual provided-image draft appears with 192.50, cdf中免 and the recognized product.
- Final APK manifest verified as versionName 0.2.0 / versionCode 4. Build and Android Lint passed; 60 parser checks passed; original-image offline OCR and amount-only extraction passed against the final target APK.
- Draft UI flow was exercised by sharing the original image into the emulator app. No draft was confirmed.

## Quick Settings correction (source-only)

- Official Android documentation rechecked: onClick can directly trigger background work; startActivityAndCollapse explicitly starts an Activity.
- Removed CaptureActivity and the normal click path that launched it. An already-connected accessibility service now dismisses the shade with GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE and schedules screenshot recognition directly.
- A missing service shows a Quick Settings dialog; only the user's explicit choice opens system accessibility settings. No silent redirect to MainActivity.
- Added the official requestAddTileService entry in app settings and accurate already-added / not-added feedback.
- This correction has not been installed or verified on the user's Android 16 phone. Previous OCR tests do not establish Quick Settings behavior. No APK is generated for this source-only change.

## Category dropdown tags (source-only)

- Entry editing and ledger filtering share a category selector. Its popup reuses the settings category flow: tags sit side by side and wrap, show names without counts, outline the current choice and close on selection. Placeholder and all-category options use the neutral palette; the collapsed control shows the selected tag.
- Category index mappings remain in place. The popup scrolls for many categories and dismisses on outside taps or view detachment. Category management keeps its counts.
- Java source compilation, Android test source compilation, Android Lint and 384 core checks passed. No APK was generated or installed.
- Device checks pending: tag wrapping, long category names, popup scrolling, selection and dismissal, filtering and TalkBack announcements.

## Home tab swipe navigation (source-only)

- Added four persistent ViewPager pages in overview, all entries, drafts and settings order. Tab clicks and swipes share the selected state; page ends do not wrap.
- Each page retains its vertical scroll position during tab changes; all-entry filter controls retain their input. Overview and settings recognition switches stay synchronized.
- The entry editor remains outside the pager.
- Device checks pending: slow drag and snap-back; fast fling; first/last boundaries; vertical scrolling and card taps; horizontal tag scrolling; search selection and keyboard; draft editor isolation; filter retention and recognition switch synchronization.

## Compose UI migration — 2026-12-09

Source validation:

- Main UI migrated to Kotlin / Jetpack Compose / Material 3. Kept the Java database, models, OCR, import/export and backup formats.
- Kept the confirmed page order (overview, all entries, drafts, settings), purple/blue/green/gray palettes, category colors and swipe navigation.
- Replaced the editor, category picker/manager and operation dialogs with shared Compose components. Reused only SourceSelectionView through AndroidView for source-text gestures.
- 384 existing JDK regression checks passed (97 parser, 17 source selection, 47 filtering, 51 sorting, 50 draft, 41 shopping extraction, 26 category rules, 55 rename-state checks).
- 8 Compose-state JUnit tests passed, covering uncommitted editing, selected-text insertion/cursor preservation, empty selection, multiline content, confirmed/draft separation, page/color mapping, amounts and filtered summaries.
- Kotlin and Java compilation, unit tests, Android lint and project DEX generation passed. Lint has no errors; remaining warnings concern target API, API-specific manifest metadata, an unused legacy icon and dialog window sizing.
- Added 9 @Preview sources: four home pages, editor, narrow/large-font empty state, recoverable error, category selection and destructive dialog. Preview sources compiled; actual preview rendering and font-scale appearance have not been inspected.

Device diagnosis and remaining checks:

- Read crash logs from the connected Samsung S24 Ultra. The installed package reported ClassNotFoundException for cn.local.jiyibi.MainActivity.
- Read-only DEX inspection of that installed APK found LedgerUiHost but no MainActivity definition. A concurrent local build had also failed while deleting Java output. These observations are consistent with a partial/racing build; they do not prove all possible causes.
- Rebuilt sequentially and verified MainActivity is defined in the new project DEX. No APK was packaged or installed by this validation, and no user ledger records were modified.
- User should run a single Android Studio build/deploy, then verify startup, all four tabs and swipes, filters/sort order, draft edits, original-text insertion, keyboard handling, category management, and file-picker return paths. Do not uninstall or clear app data to refresh a build.

Local test runner note:

- This Windows session had quotation marks embedded in PATH; these broke Gradle's inherited java.library.path argument when launching the test worker.
- Tests were run with quotes removed from the current PowerShell process PATH only. No persistent environment setting was changed. If the same worker-launch issue occurs locally, run `$env:Path=$env:Path.Replace('"','')` in that shell before the Gradle test command.

## Compose UI migration — 2026-12-09

Source validation:

- Main UI migrated to Kotlin / Jetpack Compose / Material 3. Kept the Java database, models, OCR, import/export and backup formats.
- Kept the confirmed page order (overview, all entries, drafts, settings), purple/blue/green/gray palettes, category colors and swipe navigation.
- Replaced the editor, category picker/manager and operation dialogs with shared Compose components. Reused only SourceSelectionView through AndroidView for source-text gestures.
- 384 existing JDK regression checks passed (97 parser, 17 source selection, 47 filtering, 51 sorting, 50 draft, 41 shopping extraction, 26 category rules, 55 rename-state checks).
- 8 Compose-state JUnit tests passed, covering uncommitted editing, selected-text insertion/cursor preservation, empty selection, multiline content, confirmed/draft separation, page/color mapping, amounts and filtered summaries.
- Kotlin and Java compilation, unit tests, Android lint and project DEX generation passed. Lint has no errors; remaining warnings concern target API, API-specific manifest metadata, an unused legacy icon and dialog window sizing.
- Added 9 @Preview sources: four home pages, editor, narrow/large-font empty state, recoverable error, category selection and destructive dialog. Preview sources compiled; actual preview rendering and font-scale appearance have not been inspected.

Device diagnosis and remaining checks:

- Read crash logs from the connected Samsung S24 Ultra. The installed package reported ClassNotFoundException for cn.local.jiyibi.MainActivity.
- Read-only DEX inspection of that installed APK found LedgerUiHost but no MainActivity definition. A concurrent local build had also failed while deleting Java output. These observations are consistent with a partial/racing build; they do not prove all possible causes.
- Rebuilt sequentially and verified MainActivity is defined in the new project DEX. No APK was packaged or installed by this validation, and no user ledger records were modified.
- User should run a single Android Studio build/deploy, then verify startup, all four tabs and swipes, filters/sort order, draft edits, original-text insertion, keyboard handling, category management, and file-picker return paths. Do not uninstall or clear app data to refresh a build.

Local test runner note:

- This Windows session had quotation marks embedded in PATH; these broke Gradle's inherited java.library.path argument when launching the test worker.
- Tests were run with quotes removed from the current PowerShell process PATH only. No persistent environment setting was changed. If the same worker-launch issue occurs locally, run `$env:Path=$env:Path.Replace('"','')` in that shell before the Gradle test command.