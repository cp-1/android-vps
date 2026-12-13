# Mobile control audit

The source review covered actions and selectors on all seven app destinations, including Services subpages and the Settings index/details. It does not certify that every action works on a phone: the table is a device checklist for a later authorized build.

| Area | Source change or review | Check on Android |
| --- | --- | --- |
| Navigation and guide | Kept the labeled bottom navigation, sidebar, and compact header icons. | Open all seven destinations. Open/dismiss the guide; verify Back closes the drawer before leaving a page. |
| Home | Allow primary buttons to grow with text; add recognizable icons to Debian actions. | Verify the start/stop and LAN link; during a Debian download, tap Pause then Resume once. |
| Services | Use a scrollable Services index, separate subpages and visible port buttons. | Open each subpage, then use both Back controls. Open Manage ports, verify visible Edit actions, and try Start/Stop and Logs on Processes. In Runtimes, verify PHP Extensions shows status and Refresh updates it. Use disposable services. |
| MariaDB | Use dedicated database and table pages, with wrapping row cards on compact layouts and scroll isolated to table data in grid mode. | Verify controls while database is stopped/unavailable and while busy; browse without edits, create a recovery point on a disposable database. Check that success feedback goes away and that an error can be dismissed. Drop remains a separate confirmation. |
| Schedules | Let Run Now, Log, and Delete wrap. Busy operations disable actions that could conflict. | Run a disposable no-op job; check that logs are visible and cancel the Delete confirmation. |
| Projects | Hide New without Debian; show labeled start/stop, logs, and edit actions, with larger form selectors. | Verify the empty state on a fresh install. At 320 dp and with 1.5×/2× text, check the New/Edit modal selectors: labels can wrap and their second row has a visible gap without oversized chips. Test Logs and Start/Stop on a disposable project. |
| Terminal | Reserve at least 48 dp per key; keep the compact keyboard/menu and horizontally scrollable special keys to leave space for terminal output. | Tap the keyboard, switch key sets, send Esc/Tab/arrow keys, and use Ctrl+X inside Nano. Confirm the key row can still scroll. |
| Tunnel | Wrap token and route actions; treat each tunnel selector as one tap target. | Verify Show/Hide, Save with valid vs. empty input, Refresh while busy, and Cancel on a disconnect confirmation. Use a test account or avoid saving. |
| File Manager | Keep a compact list on phones and use adaptive tiles on wider screens; the list/grid choice can be switched manually. | Enter a nested Debian folder, filter and sort, open a small text file and go Back without losing the list position. Try tapping a breadcrumb and switching views with 1.5× text. In a project folder, check toolbar Back closes preview, goes up one level, then returns to project detail. |
| Settings | Save the scroll offset for the index and each detail; give categories icons, and make web selectors and applicable switch rows fully tappable. | Scroll to Updates or Debian, enter, and use the toolbar arrow; repeat with system Back. Both return to the same list position. Open a long detail, scroll, return, then reopen it. Repeat after rotation and check that disabled items do not look active. |

Open a confirmation, long form and log modal in each theme. Check visible button borders, distinct confirm and cancel roles, readable wrapping labels, and access to actions with the keyboard open.

Repeat at 320 and 360 dp portrait, in landscape, and on a wide screen; use English and Bahasa Indonesia and at least 1.0× and 1.5× system font sizes. Verify no inaccessible trailing actions, usable labels, predictable disabled/busy states, and a single activation per TalkBack action. Do not reset Debian or touch real projects, database records, or tokens for layout checks.

Implementation references: [save UI state in Compose](https://developer.android.com/develop/ui/compose/state-saving), [Compose flow layouts](https://developer.android.com/develop/ui/compose/layouts/flow), and [Android touch target guidance](https://developer.android.com/guide/topics/ui/accessibility/apps#touch-targets).
