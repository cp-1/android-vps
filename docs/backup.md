# Backups and restore

AndroidVPS can archive every project into one `.tar.gz` and restore it later. Settings →
**Backups** has both actions.

## What is in a backup

- Every folder under `/root/projects/<slug>`.
- `manifest.json`: the project list (name, runtime, version, port, command, web root, mode).
- `db/<database>.sql`: SQL dumps for configured MariaDB application databases.
- `pg/<database>.dump`: PostgreSQL custom-format dumps for configured non-template databases.

`node_modules`, `vendor`, and `.git` are skipped. They are large and reproducible, so a
backup of a Laravel app is a few hundred kilobytes instead of tens of megabytes.

The app keeps the three newest archives inside Debian at `/root/.avps/backups/`. The copy you
save through the system picker is yours to move off the phone.

## Create

1. Open **Settings → Backups**.
2. Choose **Full backup** for projects and configured databases, or **Back up projects only**
   to exclude database dumps. Projects-only mode remains available when database services are off.
3. Wait for the summary (projects, databases, size), then pick where to save the file.

Start any configured database servers before creating a backup. A failed or empty dump
causes the whole backup to fail; an incomplete archive is not shown as successful.
Database names must start with an ASCII letter or underscore and contain only ASCII
letters, digits, and underscores. An unsupported name is reported, not silently skipped.

## Restore

1. Tap **Restore** and pick an `androidvps-backup.tar.gz`.
2. Confirm the restore. The archive paths and project manifest are checked before databases or
   project files are changed.
3. Start the database engines included in the archive. Older MariaDB-only backups still work.
4. MariaDB dumps can replace existing tables. PostgreSQL restores each database in one
   transaction and fails on conflicts rather than dropping objects. Prefer a fresh target.
5. On database success, project files are merged and the archived manifest is imported.
   Existing files with matching names are replaced; other files are kept.

Restoring on a fresh install leaves each project without its dependencies. Run the usual
install command in the Terminal, for example:

```sh
cd /root/projects/laravel && composer install
cd /root/projects/node-app && npm install
```

## Manifest only

**Settings → Projects → Export** writes just the project list as JSON. Import it on another
phone to recreate the definitions without copying files. Import validates duplicate folders,
reserved ports, and duplicate ports before replacing the list.

## Limits

- The archive is not encrypted. It may contain secrets from project files. Store it somewhere
  you trust, and only restore archives you created or explicitly trust.
- A restore across several databases is not one transaction. Back up the destination first.
- Database users, roles, ownership, and grants are not portable in these backups.
- A restore replaces the current project list. Export the current manifest first if you are
  experimenting.
