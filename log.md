# AndroidVPS fork change log

## AndroidVPS 0.8.8 signed build (2026-12-19 UTC)

- Package the File Manager improvements and live two-column Home metrics as versionCode 19. Preserve the stable application ID and permanent signing certificate.
- Produce a signed CI artifact without public release. Device installation and UI checks are not included in package verification.

## 2026-12-19 · Two-column Home metrics grid

- Show CPU and RAM together, then Storage and Network, in equal-width pairs on normal phone widths. Stack the full cards when the available width or font scale calls for it. The original sampling and 60-second chart history are unchanged.
- Source-only verification; no APK, package ID, version or signing changes.

## 2026-12-19 · File Manager and live metrics

- Replace boxed File Manager controls with quiet icons, flat breadcrumbs, grouped list rows and a separate empty-folder state. Keep read-only access, sorting, search and project-folder navigation.
- Split Home metrics into CPU, RAM, Storage and Network cards with genuine rolling charts, known measurement scopes, and explicit missing readings. Receive and send share one labeled network scale.
- Add synthetic File Manager previews and source regression checks. No APK, app ID, version or signing change.

## AndroidVPS 0.8.7 signed build (2026-12-19 UTC)

- Package the nine-screenshot UI audit as versionCode 18. Keep the stable application ID and permanent signing certificate unchanged.
- Produce a signed CI artifact only. Installation, update, and appearance on a phone are separate from build verification.

## 2026-12-19 · Screenshot-driven UI audit

- Keep the title in the navbar without repeating it verbatim in the page body. Make navbar and card borders quieter while preserving bordered buttons, accessible labels, and existing screen insets.
- Use width-aware pairs in Home, Processes, Projects, Database, Updates and Tunnel, compact wrapping actions elsewhere, and a deliberate adaptive three-column backup group. Separate the main API form action from token utilities and remove the repeated manifest heading.
- Keep log controls on the heading row, use a paged Terminal shortcut strip, and simplify File Manager folder chrome. Keep existing navigation, PTY, listeners, confirmation behavior, APK version, application ID and signer unchanged.

## AndroidVPS 0.8.6 signed build (2026-12-18 UTC)

- Package the latest full layout audit and two-row terminal toolbar as versionCode 17. Keep the application ID and permanent certificate unchanged.
- Verified the packaged APK bytes. Clean installation and in-place upgrade were not verified because emulator setup failed before either APK was installed. No public release or phone data changes.

## 2026-12-18 · Full UI layout audit

- Dashboard status and metrics give labels room to wrap. Service action cards, port editors, and job metadata have clearer grouping; database record labels are separated and operation notices use a polite accessibility announcement.
- Navigation accounts for horizontal safe insets and large system type. Review Settings and Tunnel with the keyboard open; port errors appear next to their own input.
- Project paths stay selectable, import selectors get consistent wrap spacing, and the local HTTP badge distinguishes web errors from successful responses. File Manager previews use one vertical scroll and folder controls and tiles have visible boundaries.
- Retain 24 dp top spacing, responsive action grids, log copy placement and the two-row Terminal toolbar. Key labels retain room at enlarged font size. Reviewed dialog framing without changing actions or confirmations.
- Host and compile-only verification; no APK or device validation.

## 2026-12-18 · Bordered controls, log cards and Terminal toolbar

- Standardized labeled actions and visible button borders on the Dashboard, Services, Projects, Files, Tunnel, Database and Settings, including modal actions. Related actions use adaptive three-, two-, or one-column layout; the accessibility target remains at least 48 dp.
- Moved compact log actions to the card header with localized labels and accessible names. Copy retains the existing buffered content.
- Grouped Shell Debian, two toolbar rows, terminal viewport and key strip inside one surface. The native PTY, keyboard controls and separate terminal theme stay unchanged.
- Source and compile checks only; no APK, package ID, signing, or device changes.

## AndroidVPS 0.8.5 update build (2026-12-13 UTC)

- Set versionCode 16 for in-place updates from the permanently signed 0.8.4 APK, keeping the application ID and signing configuration unchanged.
- Include compact project and folder navigation, responsive Services/MariaDB screens, transient database notices, and clearer modal controls. Signed GitHub Actions artifact only; no public release.

## Compact layouts and visible modal actions (2026-12-13 UTC)

- Separate project status, files, and management controls; give scoped folders one breadcrumb path and a consistent Back action. Keep the shared 24 dp top inset and project-specific read-only file access.
- Reflow Processes, Runtimes, PHP Extensions, Ports, Schedules, and MariaDB panels for small widths and enlarged type. MariaDB uses record cards on compact layouts, with a table view available, and uses transient success notices with dismissible errors.
- Standardize visible borders for confirm, cancel, and destructive modal actions. Reduce visual padding in wrapped project selectors while retaining 48 dp touch targets and explicit row gaps.
- Document Android acceptance checks and add host regressions. No APK, app ID, version, or signing change.

## AndroidVPS 0.8.4 update build (2026-12-13 UTC)

- Set versionCode 15 for in-place upgrades from the permanently signed 0.8.3 build (code 14); package ID and signing configuration stay unchanged.
- Include consistent page spacing, appearance themes, full-page MariaDB navigation, and project details with ZIP and public GitHub imports. Signed Actions artifact only, no public release.

## Project detail pages and safe source imports (2026-12-13 UTC)

- Add a compact projects list and dedicated project detail pages with local HTTP links, logs, and read-only folder shortcuts with a project-specific root.
- Add full-page ZIP and public GitHub snapshot imports. Enforce file/size boundaries, publish to a separate app-storage folder with no overwrite, and never run imported code automatically.
- Keep imports in a foreground-service work lease, add host checks for archive safety and public GitHub source restrictions, and update both language resources. No APK or signing change.

## Toolbar spacing and breadcrumb clarity (2026-12-13 UTC)

- Increase the shared space below the navbar to 24 dp across primary pages and subpages. Keep breadcrumbs only for the nested File Manager path; other pages use headings and a back action where relevant.
- Add a source guard covering all seven destinations, and keep the terminal viewport and horizontal database sample independent. No APK built.

## MariaDB list and table navigation (2026-12-13 UTC)

- Replace the database management and table-browser popups with full-screen database, table, create, and recovery pages using the shared spacing. Preserve list scroll and provide a toolbar back path.
- Render samples in a horizontally scrollable table with aligned columns. Keep existing read-only limits, credentials handling, loopback settings, and drop/restore confirmations. No APK build.

## Consistent layout and saved appearance (2026-12-13 UTC)

- Align all six Services detail pages and the seven main destinations with shared gutters, titles, panels and spacing. Preserve scrolling for detail pages, the file browser and the terminal viewport.
- Standardize popup dialogs (including help, logs, confirmations and forms) and use a scrollable body with the action area kept separate.
- Add Settings → Appearance with Follow system, Light, Dark and AMOLED, saved separately from Terminal. Add English/Indonesian labels and contrast/navigation regression checks.
- No APK, package ID, versionCode or signing change.

## AndroidVPS 0.8.3 update build (2026-12-13 UTC)

- Set versionCode 14 to update the permanently signed 0.8.2 APK (code 13), leaving the package and signing configuration unchanged.
- Include the seven-page UI redesign and refreshed File Manager layout in the signed Actions artifact; no public release.

## App-wide adaptive UI and accessibility (2026-12-13 UTC)

- Apply UI UX Pro Max guidance to the seven destinations: shared light/dark tones, typography and action hierarchy; wide-screen layouts for Services and Settings; dedicated terminal chrome; and readable dialogs.
- Promote the main Home/Projects/Tunnel actions; keep all existing service and data operations. Preserve File Manager scroll when its parent folder is loading again.
- Document design decisions and add palette contrast and navigation checks. No APK, package, or signing change.

## File Manager mobile redesign (2026-12-13 UTC)

- Add tappable path breadcrumbs, a compact list and adaptive grid, on-demand search, and sorting by name, modification time, or size.
- Open text previews on a dedicated page and preserve folder scroll on return. Use a concise toolbar with TalkBack labels and at least 48 dp button targets.
- Keep the Debian root and preview read-only, with the previous link and size limits. No APK build or signing change.

## AndroidVPS 0.8.2 update build (2026-12-13 UTC)

- Set versionCode 13 for upgrades from the signed 0.8.1 artifact (code 12). Keep the ordinary app ID and existing signing configuration.
- This build includes the Services subpages, Tunnel layout, and read-only Debian File Manager; it is an Actions artifact, not a GitHub Release.

## Tunnel layout and Debian File Manager (2026-12-13 UTC)

- Reorganize Tunnel around connector status, Cloudflare account management, and routes. Collapse the token editor after setup, permission instructions, and route logs until needed.
- Add File Manager to the sidebar: view the app-private Debian root, filter and refresh its folders, copy paths, and preview UTF-8 files up to 64 KiB.
- Preserve a read-only boundary: descriptor-relative opens do not follow symlinks, and virtual mounts or shared files are not presented as private Debian files. No APK build or signing changes.

## Services subpages and visible port actions (2026-12-13 UTC)

- Replace the Services tabs with separate screens. The toolbar and system Back return to the parent and preserve list scroll, including PHP Extensions → Runtimes.
- Put a filled Manage ports action on the Services index. Show each listener on a dedicated page with an outlined Edit port button and a filled Save port action; keep existing validations.
- Update English and Indonesian navigation text, docs, and source regression checks. No APK build or signing changes.

## Mobile controls build fix (2026-12-13 UTC)

- Remove obsolete overlapping service-card actions so the current wrapped actions compile.

## Mobile controls and Settings scroll (2026-12-12 UTC)

- Restore the Settings list position after toolbar or Android Back; preserve separate detail scroll positions.
- Wrap action groups across Projects, Services, MariaDB, Schedules, Tunnel, and Settings. Add icons with text to frequent actions, 48 dp targets for shared actions and terminal keys, and font-aware Services tabs.
- Hide the unusable New Project action until Debian is ready. Match update-button availability to the existing operation guards, and make Settings web server rows and applicable toggles tappable as a whole.
- Added source regressions and a mobile verification checklist. Package IDs, signing configuration, and build workflows are unchanged; no APK was built.

## APK compile fix (2026-12-12 UTC)

- Keep the AndroidVPS and AndroidVPS Preview brand labels identical in both languages without disabling translation lint.
- Resolve the localized MCP token label from the Android context when the button is pressed, so Compose compilation succeeds.

## Interactive Debian terminal (2026-12-12 UTC)

- Replaced the line renderer and command bar with the vendored Termux screen engine, view, and native PTY. Nano and other cursor-addressed apps can redraw the screen without a separate Termux install.
- Added direct keyboard input, mobile key row, pinch zoom, and remembered System, Dark, and Light terminal themes.
- Preserved shell state across navigation. Added multiline paste confirmation, and blocked shell output from writing to the Android clipboard.
- Added a Linux nano/emulator smoke test and documented Android verification. No APK was built.

## Languages, copy logs and Settings navigation (2026-12-12 UTC)

- Added English and Bahasa Indonesia resources and a persistent language setting. Raw process output remains unchanged.
- Added Copy logs to buffered log views and Server diagnostics. Sensitive clipboard previews are hidden; unusually large logs copy only their newest portion and show a warning.
- Settings subpages now show their title and a back arrow in the shared toolbar. System Back also returns to the Settings index.
- Added source checks. No APK build or on-device verification was performed.

## Background setup and resumable Debian download (2026-12-12 UTC)

- Added pause/resume for the Debian archive, including partial retention across app reopen, checked HTTP byte ranges, and full pinned Git blob verification before extraction.
- Added foreground protection for Debian setup, the stack, runtime packages and PHP extension installs. Stopping web services no longer stops active install protection. Terminal offers a keep-in-background option.
- Added a download and background guide. Android can still interrupt work after force-stop or reboot; only the download can be resumed.

## Service ports and MariaDB startup (2026-12-12 UTC)

- Added a central service-port manager and per-process port controls. Updated service commands, project reservations, web links, database connection details, and PostgreSQL backup/restore to follow configuration.
- Retained loopback binding for databases and refused conflicting ports. Preserved custom web settings and rolled back managed file edits if configuration validation failed.
- Unified MariaDB app-login bootstrap and added a repair action that does not remove existing databases. Startup failures no longer retry indefinitely, and process cards expose the latest useful error.

## Stable fork updates and Debian preservation (2026-12-12 UTC)

- Added a manual-only signed release channel that rejects missing or changed signing keys, reused tags, and non-increasing Android version codes. Preview APKs use a separate application ID and have stable updates disabled.
- Settings now reads fork releases; the app validates the download checksum, package name, version and installed signing certificate before asking Android to update.
- Debian install now refuses to replace an existing rootfs. Routine refresh no longer reapplies provisioning to existing configuration files.
- Used Android's public read-only file-open flag for MariaDB recovery directory syncing.
- Documented secure signing setup and the limits of migrating old, differently signed APKs. No APK was built for this change.

## PHP Extensions and MariaDB recovery (2026-12-12 UTC)

- Added a PHP Extensions subpage with installed version selection, separate CLI and FPM inventory, and package or configuration actions for supported optional extensions.
- Added a bounded read-only MariaDB table browser and manual recovery points. Before a panel drop, a database dump must be written and synced; database users and grants are kept.
- Restore checks the recovery checksum and recreates the original schema only if its name is free. A failed import is reported without deleting the recovery point.
- Documented the local storage, external-writer, and FPM restart limits. APK build workflow remains unchanged.

## Settings and Terminal cleanup (2026-12-12 UTC)

- Replaced the long Settings scroll with nine focused subpages. Backup, restore and manifest import/export share one data page; SSH, MCP, updates and Debian removal have separate destinations.
- Reworked Terminal with visible shell state, a command bar, two shortcut groups and an overflow menu. Added manual scrollback resume, restart/clear confirmation, and draft retention when a shell write fails.
- Kept UTF-8 decoding and CRLF handling across stream reads; output from an old reader no longer changes the new session.
- Updated README and the in-app and Markdown guides. APK workflow and build settings are unchanged.

## Bottom navigation (2026-12-12 UTC)

- Added a compact-screen bottom bar for Home, Services, Projects, and Terminal. It shares the selected screen with the sidebar and hides while the keyboard is open. Tunnel and Settings remain available through the menu.
- Kept a permanent sidebar on wide screens; updated the page guide and navigation checks. APK builds remain opt-in.

## Sidebar and page guides (2026-12-12 UTC)

- [Manual APK builds only](https://github.com/cp-1/android-vps/commit/bc47b9cca24747afffc9304eba6ccb9d81af4e6f): removed the push trigger from Android APK verification.
- Replaced the bottom bar with a compact sidebar drawer and a persistent sidebar on wide screens. Home shortcuts still open their target pages.
- Added contextual in-app help and a separate Indonesian Markdown guide for each of the six screens.
- Added source-level navigation, documentation-link, and manual-workflow checks. No APK was built for the sidebar changes.

## Integration: upstream v0.8.0 (2026-12-12 UTC)

- Upstream [v0.7.0](https://github.com/bayurifkialghifari/android-vps/releases/tag/v0.7.0) supplies shared-storage projects and the updated terminal. [v0.8.0](https://github.com/bayurifkialghifari/android-vps/releases/tag/v0.8.0) adds the optional MCP server.
- Integrated the fork's full/project-only backups, PostgreSQL dumps, restore confirmation, manifest preflight, APK checksum requirement, and Debian download checks.
- Archive format v3 stores shared project files separately. The restore path also handles older layout v1 and v2 archives.
- Added regression simulations for shared projects and configured this branch's CI to verify and attach the debug APK. See [Actions](https://github.com/cp-1/android-vps/actions/workflows/verify-androidvps.yml?query=branch%3Aintegrate%2Fupstream-v0.8.0).

## Previous branch: v0.6.0 base

Development history for `cp-1/android-vps`, branch `improve/backup-and-downloads`.
Base: [upstream v0.6.0](https://github.com/bayurifkialghifari/android-vps/releases/tag/v0.6.0).
See [CHANGELOG.md](CHANGELOG.md) for upstream releases and the
[GitHub comparison](https://github.com/cp-1/android-vps/compare/main...improve/backup-and-downloads)
for diffs. Dates below are UTC, newest first.

## Changes

| Date | Commit | Area | Change |
| --- | --- | --- | --- |
| 2026-12-12 | [6cef4b6](https://github.com/cp-1/android-vps/commit/6cef4b69bbef83c9c71a7aafbeb44c36ab3c03e3) | CI | Added a downloadable debug APK and SHA-256 checksum to successful verification runs. CI checks the APK signature before upload; it does not create a GitHub Release. |
| 2026-12-12 | This entry | Docs | Created this fork log with per-commit notes and test evidence. |
| 2026-12-12 | [b22bd96](https://github.com/cp-1/android-vps/commit/b22bd96fea1eda91d28076b65739dd03992e5820) | Docs | Updated README with fork status, backup and restore instructions, and local build and validation commands. |
| 2026-12-12 | [69382b3](https://github.com/cp-1/android-vps/commit/69382b36755b39b57510788c2709ebbf716b7407) | Compose | Replaced direct StateFlow reads in the Projects dialog with lifecycle-aware collection; the follow-up run passed compilation and lint. |
| 2026-12-11 | [6d8aa88](https://github.com/cp-1/android-vps/commit/6d8aa8859ce8a9c59e06f77f0c54d9e8d3c4500a) | CI | Added GitHub Actions verification for the simulation suite, debug compilation and Android lint. No APK release is published by this workflow. |
| 2026-12-11 | [a2870af](https://github.com/cp-1/android-vps/commit/a2870afbe40bb85cbe108815dc9c9b1e03a52a13) | Tests | Added a round-trip regression for projects named `db` and `pg`, raising the suite to 13 cases. |
| 2026-12-11 | [5129fa0](https://github.com/cp-1/android-vps/commit/5129fa09172a23dbd9011ab991bcfd2061a15471) | Backup format | Separated project files from database dumps in the archive so project folders cannot collide with dump directories. |
| 2026-12-11 | [afc89e6](https://github.com/cp-1/android-vps/commit/afc89e65daaf261dbdaf65a4492e0ec8c8466d10) | Tests | Raised the simulation suite to 12 cases, including damaged archives and older backups. |
| 2026-12-11 | [5a95f65](https://github.com/cp-1/android-vps/commit/5a95f655fdc9048504225bac6f20ba8cc8f1e58f) | Docs | Expanded the guide to cover the two backup modes and restore side effects. |
| 2026-12-11 | [943771e](https://github.com/cp-1/android-vps/commit/943771e9496a9e9939a624b3da6f93ee91d9c3be) | Settings | Added Full backup and Back up projects only, a restore confirmation dialog, and background file copying. |
| 2026-12-11 | [c29cd18](https://github.com/cp-1/android-vps/commit/c29cd18630068153f343e695ecb34c5e7f635845) | Backups | Added project-only backups and validated staged restore manifests before applying files or database dumps. |
| 2026-12-11 | [fdb50d0](https://github.com/cp-1/android-vps/commit/fdb50d0ac715cb804ac29fed4405a2925dd9cc47) | Restore | Split manifest validation from applying changes; an empty backup manifest does not clear existing projects. |
| 2026-12-11 | [82c05f8](https://github.com/cp-1/android-vps/commit/82c05f85bccfa4da24a34f08c734a77576bdcc3a) | Debian installer | Rejected incomplete downloads and stopped reusing an archive left by an interrupted download. No Debian SHA-256 pin was added. |
| 2026-12-11 | [ce90493](https://github.com/cp-1/android-vps/commit/ce904932f25e15d31626a25156558c5e929d9225) | APK updater | Required valid SHA-256 metadata and verified the downloaded APK before making it available to the system installer. |
| 2026-12-11 | [3d23b03](https://github.com/cp-1/android-vps/commit/3d23b039b2cf72862882539ca57b705d979ad6ba) | Tests | Added the first six shell simulations using fake database commands. |
| 2026-12-11 | [ad18f95](https://github.com/cp-1/android-vps/commit/ad18f95a1e47f01232090778d105e9c403068504) | Docs | Documented MariaDB and PostgreSQL archives, compatibility, and restore limitations. |
| 2026-12-11 | [d7c0999](https://github.com/cp-1/android-vps/commit/d7c099976754dc9b5b2c5b791a5fea8504cb1672) | Backup / restore | Added PostgreSQL dumps and restore, serialized backup operations, and made database failures visible instead of accepting incomplete backups. |

## Verification

- [First CI run](https://github.com/cp-1/android-vps/actions/runs/48819772249):
  13 shell simulations and debug assembly passed; Android lint reported two errors.
- [Follow-up CI run](https://github.com/cp-1/android-vps/actions/runs/48904306113):
  13 simulations, `assembleDebug`, and `lintDebug` passed after the Compose changes.
  The simulation suite uses fake database commands, not live databases.
- Physical Android testing and live-database verification are still pending. CI can attach a debug APK to a successful workflow run, but it does not create a GitHub Release.

## Maintaining this log

For each future change, add a dated row with its area, commit or PR link, and a short
summary of what changed. Update the verification section when there is new test evidence;
keep simulated tests separate from on-device testing.
