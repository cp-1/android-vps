# AndroidVPS

A Debian server that lives inside an Android app. No root, no Termux, no aaPanel.

[Quick start](#first-run) · [Panduan tiap halaman](docs/pages/README.md) · [Backups and restore](#backups-and-restore) · [Build and verify](#build-and-verify) · [Fork change log](log.md)

## Mobile controls

Common action buttons use visible borders and icon labels. Related actions use up to three equal-width columns, with fewer columns on narrow displays and at larger font sizes. Log cards put Copy and other log actions at the upper right. The Debian shell header, two-row toolbar, native terminal and shortcut strip are one continuous panel. Wide cards and compact settings fields reflow with text size; the folder preview scrolls as one page.

## Fork status

This development branch of [`cp-1/android-vps`](https://github.com/cp-1/android-vps)
is based on upstream AndroidVPS v0.8.0. It combines shared-storage projects, the improved
terminal, and optional MCP with the fork's project-only mode, PostgreSQL backup and restore,
and stricter download checks. See [log.md](log.md) for the change history.

Use the [verification workflow](.github/workflows/verify-androidvps.yml) for this branch's
simulation, Android build, lint, and downloadable debug APK results. Simulations are not
on-device testing or tests against live databases.

```
┌──────────────────────────────────────────────────────────────┐
│ Android app (Kotlin + Compose)                               │
│                                                              │
│  foreground service ── proot ── Debian 12                    │
│    ├── nginx / Caddy  :8080                                  │
│    ├── PHP-FPM        versioned unix sockets                 │
│    ├── Node + PM2     :3000                                  │
│    ├── projects        vhosts, direct apps, workers          │
│    ├── MariaDB        :3306 (optional, loopback)             │
│    ├── OpenSSH        :2222 (optional)                       │
│    └── cloudflared    token mode                             │
└──────────────────────────────────────────────────────────────┘
```

## What works

- **English and Bahasa Indonesia**: choose the app language in **Settings → Language**.
  The choice is remembered; Debian commands and raw logs are unchanged.
- **Copy logs**: copy buffered output from Activity, individual services, package installs,
  projects, scheduled jobs, and Tunnel. Use **Settings → Server diagnostics → Copy logs**
  for a diagnostic summary. Very large logs only copy their newest portion.

- **Debian 12 arm64** downloaded once, unpacked into app storage, run with proot.
- **Base CLI tools**: `sudo`, `curl`, `wget`, `nano`, `git`, `unzip`, `zip`, `xz`,
  `less`, and `procps`, so you can install and manage custom apps from the terminal.
- **Stack installer**: nginx, PHP 8.2 + SQLite, Node.js, SQLite CLI, optional MariaDB.
- **Runtime manager**: add and remove PHP 8.1–8.6, Node 18–24, Go, optional Python,
  Caddy, MariaDB, PostgreSQL, OpenSSH, and Supervisor.
- **Project manager**: PHP, static, Node, Python, Go, and worker projects, each with its
  own port, generated nginx/Caddy vhost or process definition, and start/stop/logs. Projects
  can live in app storage or in an opt-in shared folder visible to file managers and ADB.
- **Supervisor** in a foreground service: start/stop/restart with backoff, per-service
  logs, whole-process-tree kill, and orphan cleanup after a force-stop.
- **Interactive Terminal**: a Debian shell with the Termux screen engine and native PTY, so
  full-screen tools like Nano can address the cursor and redraw the screen. The terminal has
  keyboard shortcuts, zoom, scrollback, and saved System, Dark, and Light themes.
- **System monitoring**: CPU, RAM, swap, storage, network rates and totals, uptime, process
  count, and a 60-second CPU sparkline.
- **SSH server** with a configurable port, key auth by default, optional password auth.
- **Cloudflare Tunnel** with two parts: a connector token that runs the tunnel, and an
  optional scoped API token that lets you edit hostname → port routes and DNS from the app.
- **Databases**: create MariaDB databases and users, copy connection URLs, and drop them
  again from Services → Databases.
- **Health checks**: running projects show an HTTP status code and latency.
- **Operations**: disk usage per project, size-based log rotation, project manifest
  export/import, and full or project-only archives for app and shared-storage projects.
  Full backups include configured MariaDB and PostgreSQL databases.
- **Scheduled jobs**: cron commands managed from Services → Schedules, with presets,
  pause/resume, run now, and per-job logs.
- **PostgreSQL**: supervised on `127.0.0.1:5432` under the `postgres` user, with a local
  `avps` superuser and credentials in `/root/.avps/postgres.cnf`.
- **MCP server** (optional): the upstream Model Context Protocol endpoint is off by default.
  Follow the [MCP security guidance](docs/mcp.md) before enabling it.
- **In-app updates**: check upstream GitHub Releases, require valid SHA-256 metadata and
  verify the APK before opening the system installer. The Debian installer rejects incomplete
  downloads and discards stale partial archives; it does not yet pin a Debian archive SHA-256.
- **Battery/Wi-Fi locks** so the server keeps running with the screen off.

## Requirements

- Android 10+ (API 29), arm64 device.
- About 1.5 GB free storage for Debian plus the stack.
- Sideload only. An app that downloads and executes binaries cannot ship on Google Play.
- For Cloudflare: an existing tunnel, its connector token, and optionally an API token to
  manage routes from the app.

## Install

For a prebuilt upstream APK, use [upstream Releases](https://github.com/bayurifkialghifari/android-vps/releases).
For the changes in this fork, [build the development branch](#build-and-verify); the upstream
APK does not include the fork changes.

Android will not install an update over an app signed with a different key. For testing
this fork, prefer a separate device or test profile. **Do not uninstall a working copy until
its backup is saved outside the app and you've checked it.** Uninstalling removes the
Debian installation, project files, and databases.

## First run

1. **Install Debian** — downloads about 78 MB, unpacks about 300 MB.
2. **Install stack** — apt installs nginx/PHP/Node/SQLite; MariaDB is a checkbox.
3. **Start server** — nginx serves `http://<phone-ip>:8080`, Node serves `:3000`.
4. **Add runtimes** — Services → Runtimes for more PHP/Node versions, Go, SSH, Caddy, and
   databases.
5. **Create a project** — Projects → New. Pick a runtime and port; the app writes the
   starter files and generated server config.
6. **Tunnel** — paste the connector token, or add an API token and pick a tunnel then tap
   **Use this tunnel for the connector**. Add hostname → port routes and apply them.

## App navigation

On phones, the bottom navigation opens Home, Services, Projects, and Terminal; the menu button opens all pages. The bottom bar hides with the keyboard. Wide screens use a permanent sidebar instead. Each page has a
**Cara pakai** help button with instructions and cautions for that screen. The
[Indonesian page guides](docs/pages/README.md) cover Home, Services, Projects, Terminal,
Tunnel, File Manager, and Settings separately. In Services, open Processes, Runtimes, Databases, or Schedules as separate pages. **Manage ports** opens a dedicated list with an outlined **Edit port** button for each listener.

Settings opens a short menu. Choose **Backups & projects** for archives or the project manifest,
**SSH** or **MCP** for remote access, and **Debian storage** for removal. The app keeps updates,
diagnostics, web server, device, and license information on their own pages.
Back restores the Settings list at its previous position. Action groups wrap on
small screens instead of hiding buttons horizontally. See the
[mobile control audit and device checklist](docs/mobile-controls.md).

Home shows CPU, RAM, Storage and Network in a two-column grid that stacks on narrow screens or at larger text sizes. Each charts up to 60 seconds
of real in-memory samples; Network shows receive and send separately. CPU reflects Debian
processes, RAM and network are device-wide, and storage shows the filesystem used by the app.
Missing measurements are shown as unavailable. File Manager uses quiet icon actions and
flat breadcrumbs, with different messages for an empty folder and a filter with no results.

The app supports System, Light, Dark and AMOLED themes. Page titles live in the toolbar; action groups use compact icon-and-text buttons or balanced columns when space allows. Log cards put Copy in the upper-right when available, and the Terminal chevron cycles through the shortcut keys. For layout and accessibility decisions, see the [UI design brief](docs/ui-design.md).

## App appearance

Open **Settings → Appearance** (Indonesian: **Pengaturan → Tampilan**) and choose
**Follow system**, **Light**, **Dark**, or **AMOLED** (black with mint accents).
Changes apply immediately and are saved for the next launch. The terminal keeps
its independent theme menu. Services subpages share the same heading, page
insets and card spacing, including when Debian or a runtime is missing.

## Debian File Manager

Open **Menu → File Manager** after setting up Debian. Browse its private folders, navigate with breadcrumbs,
filter and sort, switch between compact list and adaptive grid, copy Debian paths,
and open a full-page preview of small UTF-8 files. File Manager is read-only;
for editing or runtime mounts such as `/mnt/projects`, use Terminal. See the
[Indonesian File Manager guide](docs/pages/files.md).

## Project details and imports

Open **Projects**, tap a project, then use **Open folder** to browse that project's
files without browsing the rest of Debian. The detail page separates status, file access, and project controls, with the local HTTP link
while the project is running. In scoped folders, Back returns to the parent folder or the
project detail when at the root.

Use **Import ZIP** to pick an archive on Android, or **Import from GitHub** to copy
the default branch of a public repo without credentials or Git history. Both
create a new, stopped project in app storage; nothing runs as part of import.
See [project setup and limits](docs/projects.md#importing-an-existing-project).

## Stable fork updates

Stable APKs come from [the fork's GitHub Releases](https://github.com/cp-1/android-vps/releases)
and use one signing certificate. Preview installs separately and does not replace stable.
Choose **Update**, never **Uninstall**, to retain supported existing installations and
Debian state. See [safe updates and legacy signing conflicts](docs/safe-updates.md).

## Background Debian installation

Use **Pause download** and **Resume download** in Home. The app verifies the complete
archive before unpacking it and retains the partial file if the phone stops the app.
App-managed stack/runtime and package installs use a foreground notification. Terminal
users can opt into **Keep shell in background**. [How it works and its limits](docs/debian-download.md).

## Configurable service ports

Open **Services → Manage ports** for the default nginx/Caddy endpoint,
Node.js demo, MariaDB, PostgreSQL, SSH and MCP. Changing a port does not reinstall Debian.
MariaDB and PostgreSQL remain local-only. See [service ports and troubleshooting](docs/service-ports.md).

## MariaDB and PHP

**Services → Databases → database → table** opens a read-only sample on a dedicated page.
Use **Create database** to add a database or **Recovery** to view saved local recovery points. Dropping a database requires a saved point first; restoring a point
does not overwrite an existing database. [MariaDB recovery guide](docs/mariadb-recovery.md).

**Services → Runtimes → PHP → PHP Extensions** shows CLI and FPM separately for each
installed version and manages supported optional modules. After changing FPM, restart
its service under **Processes**. [PHP runtime guide](docs/runtimes.md#php).

## Backups and restore

Open **Settings → Backups & projects** and choose:

| Mode | Includes | Use it when |
| --- | --- | --- |
| **Full backup** | Project files, project manifest, and dumps from configured MariaDB/PostgreSQL | You need the application data and the configured database services are running. |
| **Back up projects only** | Project files and manifest, without database dumps | Database services are stopped, or you only need the code and project setup. |

Keep an exported copy outside the app. Restore checks the archive and project manifest before
changing project files or databases, and it asks for confirmation first. Matching files
and MariaDB tables can be overwritten. Shared-storage projects require Android's All files access. Test an important backup on a disposable destination
before relying on it. See [the full backup and restore guide](docs/backup.md).

## Build and verify

Use JDK 21 and the Android SDK with Android platform 36 and build-tools 36.0.0.
Set `ANDROID_HOME` or point `local.properties` at the SDK. For the fork changes, check
out `integrate/upstream-v0.8.0` before building.

Linux/macOS:

```sh
python3 -m unittest discover -s tests -v
bash ./gradlew assembleDebug lintDebug
```

Windows PowerShell:

```powershell
$env:JAVA_HOME = "C:\path\to\jdk-21"
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
.\gradlew.bat assembleDebug lintDebug
```

The local debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.
The branch [verification workflow](.github/workflows/verify-androidvps.yml) is manual only.
It does not build an APK on push and does not publish a release. See [docs/building.md](docs/building.md)
for upstream build and signing details.

The APK bundles `libproot.so`, `libproot-loader.so` and `libcloudflared.so` from
[Homedroid](https://github.com/sudiptacmd/homedroid) and Cloudflare. They are real
executables named `lib*.so` so Android extracts them to `nativeLibraryDir`, the only place
an app targeting SDK 29+ may execute from. `useLegacyPackaging` and `extractNativeLibs`
are required for that.

## Documentation

| Document | Contents |
| --- | --- |
| [PRD.md](PRD.md) | Product requirements, users, scope, milestones |
| [DESIGN.md](DESIGN.md) | Architecture, process model, storage, security |
| [docs/features.md](docs/features.md) | Feature matrix and status |
| [docs/android.md](docs/android.md) | Android limits, permissions, ports, battery |
| [docs/terminal.md](docs/terminal.md) | PTY, keyboard layout, key row |
| [docs/runtimes.md](docs/runtimes.md) | PHP, Node, Go, Python, Caddy, databases, SSH |
| [docs/projects.md](docs/projects.md) | Project model, process modes, generated files |
| [docs/backup.md](docs/backup.md) | Backups, restore, and manifest export |
| [docs/schedules.md](docs/schedules.md) | Cron jobs, schedule format, job logs |
| [docs/tunnel.md](docs/tunnel.md) | Cloudflare Tunnel setup and security |
| [docs/mcp.md](docs/mcp.md) | MCP server, client setup, tools, and security |
| [docs/building.md](docs/building.md) | Build, sign, CI, project layout |
| [docs/troubleshooting.md](docs/troubleshooting.md) | Common failures and fixes |
| [docs/roadmap.md](docs/roadmap.md) | Planned releases |
| [docs/pages/README.md](docs/pages/README.md) | Indonesian usage guides, one per app page |
| [log.md](log.md) | Fork changes and evidence for each commit |
| [CHANGELOG.md](CHANGELOG.md) | Upstream release history |
| [CONTRIBUTING.md](CONTRIBUTING.md) | Development guidelines |

## Layout

```
app/src/main/java/com/karuhundeveloper/androidvps/
├── core/
│   ├── Paths.kt             app storage + nativeLibraryDir
│   ├── Proot.kt             proot command/env builder
│   ├── Rootfs.kt            download, xz unpack, DNS/apt setup
│   ├── Tar.kt               rootfs-safe tar extractor
│   ├── Proc.kt              process-tree helpers
│   ├── TerminalSession.kt   Native PTY shell through PRoot
│   ├── Metrics.kt           CPU/RAM/disk/network sampler
│   ├── Settings.kt          non-secret preferences
│   ├── RuntimeManager.kt    install and discover runtimes
│   ├── ProjectManager.kt    project definitions and generated config
│   ├── DatabaseManager.kt   MariaDB databases, users, and credentials
│   ├── BackupManager.kt     project + database archives, manifest restore
│   ├── ScheduleManager.kt   cron jobs, runner scripts, job logs
│   ├── HealthMonitor.kt     HTTP probes for running projects
│   ├── Updater.kt           GitHub release check, APK download, changelog
│   └── ServerController.kt  state, stack install, supervisor
├── service/ServerService.kt foreground service + notification
└── ui/                      Compose screens (Home, Services, Projects, Terminal, Tunnel, Settings)
```

## Limits (by design)

- **Docker cannot run.** proot has no namespaces, cgroups or overlayfs. Use a remote
  Docker host or QEMU if you truly need it.
- **No systemd.** Services are supervised by the app; `policy-rc.d` blocks package
  post-install scripts from trying to start daemons.
- **Ports below 1024 are unavailable.** nginx listens on 8080, not 80.
- **Databases are heavy.** MariaDB runs with `innodb_use_native_aio=0`; PostgreSQL runs
  under the `postgres` user through `setpriv`, backed by proot's `--sysvipc` extension.
- **Android may kill children.** On Android 12+, raise the phantom process limit:
  `adb shell device_config put activity_manager max_phantom_processes 2147483647`
- **Battery optimisation** must be disabled for reliable background operation.
- **The phone is not a production server.** Backups are manual, and there is no SLA or
  battery redundancy.

## Screenshots

These upstream screenshots may show older Terminal and Settings layouts.

| Home | Projects |
| --- | --- |
| <img src="docs/screenshots/home.png" width="320" alt="Home screen with CPU, RAM, storage and network metrics"> | <img src="docs/screenshots/projects.png" width="320" alt="Project cards with health checks"> |
| **Services** | **Runtimes** |
| <img src="docs/screenshots/services.png" width="320" alt="Supervised processes"> | <img src="docs/screenshots/runtimes.png" width="320" alt="PHP and Node runtime versions"> |
| **Databases** | **Terminal** |
| <img src="docs/screenshots/databases.png" width="320" alt="MariaDB database manager"> | <img src="docs/screenshots/terminal.png" width="320" alt="Terminal with sudo and php -v"> |
| **Cloudflare Tunnel** | **Public routes** |
| <img src="docs/screenshots/tunnel.png" width="320" alt="Cloudflare Tunnel connector, account and tunnel selection"> | <img src="docs/screenshots/tunnel-routes.png" width="320" alt="Public routes mapping hostnames to local project ports"> |
| **Settings** | **MCP server** |
| <img src="docs/screenshots/settings.png" width="320" alt="Settings with update checks and changelog"> | <img src="docs/screenshots/mcp.png" width="320" alt="MCP server settings with endpoint, port, LAN and shell toggles, and token actions"> |
| **Schedules** | |
| <img src="docs/screenshots/schedules.png" width="320" alt="Scheduled cron jobs with presets, run now, and per-job logs"> | |

Screenshots are from a Lenovo TB320FC running Android 15.

## License

GPL-3.0. Bundled proot and loader come from Homedroid (proot is GPL-2.0-or-later);
cloudflared is Apache-2.0. See [NOTICE](NOTICE).
