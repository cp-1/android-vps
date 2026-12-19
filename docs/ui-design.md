# AndroidVPS UI: design brief and decisions

AndroidVPS is a native Android control panel for a Debian environment, not a marketing site. The UI should expose status and the next useful action without taking vertical space away from logs, the terminal or file lists. This work uses UI UX Pro Max design-system, accessibility and Jetpack Compose searches as advice. Keep the existing product behavior, Indonesian/English resources, and native widgets; do not import a web style, remote fonts, or extra dependencies.

## Layout contract

- Content starts 24 dp below the toolbar, with 20 dp side gutters and 24 dp bottom room on scrollable pages. Primary sections use a 12 dp gap; shared panels use 16 dp padding. The terminal is a single full-width shell surface with a compact two-row toolbar, inset weighted viewport, and a separate paged key strip. ESC, CTRL, ALT and the page control remain in reach. Only extremely narrow panes may need a horizontal scroll for keys.
- Processes, Runtimes, Databases, Schedules, Manage ports and PHP Extensions use the same heading component and page insets, including when no services/packages are installed. The toolbar still provides a back button and help. Settings uses the same margins for the index and every subpage.
- Main cards use the shared Panel frame. Confirmation dialogs, form dialogs, page help and log dialogs use the same Material frame with a scrollable body and separate action area, with high-contrast button borders, a visible keyboard focus edge and wrapping labels. File list entries, breadcrumb chips, and terminal key caps intentionally stay compact.

Avoid sharing width between a long description and a button on compact panes. Use the shared text-first adaptive pair for those rows and show Home metrics in two equal-width, equal-height cards per row when the content width meets the 148 dp-per-card threshold scaled by font size, plus a 12 dp gap. On narrow or enlarged layouts, reflow to one column in the same order: CPU, RAM, Storage, Network. Settings and Tunnel forms leave room for the keyboard; inline port validation stays with its field. File preview metadata and contents use one vertical scroll, not competing scroll panes.

## Style and interaction

- Use a slate/blue utility palette with separate light, dark and AMOLED tokens, selected in Settings or controlled by the system. Main text, secondary text, primary action and status text are tested against all base surfaces. Status always includes a word, not only a color. The terminal retains its separate system/light/dark preference and ANSI palette.
- Give one action prominence per task. Use native outlined icons with labels or localized accessibility descriptions. Use visible borders for selected actions and dialog buttons, not every secondary affordance. In File Manager and project folders, menu/back/help, search, copy and overflow use quiet Material icon buttons with 48 dp targets and localized labels; clickable crumbs use accent text/ripple, not outlined chips. Prefer compact, intrinsic-width icon-and-text actions. Use a balanced pair when two peer actions are known in advance. Reserve three columns for deliberately selected groups of three (for example, the three backup commands on wider panes); a grid switches to two or one columns based on that card’s actual width and system font. Three-column cells place the icon above the label; two-column cells are horizontal and equal-height. Give a primary action a dedicated row when several secondary actions share a form. Compact navigation and keyboard keys may use labeled icons or key text to keep their meaning clear. Log cards put compact 48 dp outlined copy and expand controls alongside their title, with localized accessibility labels. A collapsed card does not reserve a second action row. Keep at least a 48 dp tap target.
- Breadcrumbs are for the deep File Manager folder path only. The toolbar is the page heading. Exact title repeats in the content are suppressed while their descriptions are kept; distinct headings still render. Use quieter outlines for toolbar buttons and keep emphasis on the selected navigation item. Flat detail pages use this same pattern; nested Settings, Services and MariaDB pages use the shared toolbar back action. Table samples show the parent database name under the title.
- Keep four bottom destinations on phones and the sidebar for all seven pages. Preserve existing Settings and Services subpage back behavior. Wide content is bounded to 1080 dp, except Terminal. Do not require a horizontal gesture to find ordinary actions.
- Keep sensitive operations, port validation, token handling, data deletion confirmations, and the read-only File Manager boundary unchanged.

| Area | Decision and smoke check |
| --- | --- |
| Home | Show server status and start/stop before separate CPU, RAM, Storage and Network cards. Use a rolling, in-memory 60 s sample window, with genuine zero readings distinct from missing data. CPU, RAM and Storage are scaled to 0–100%; RX/TX share one rate scale and distinct solid/dashed strokes. Explain system versus Debian scope in each card; do not fill an unavailable line with invented samples. |
| Services | Arrange the index in width-adaptive tiles, with a full-width Manage ports action. Open Processes, Runtimes/PHP, Databases, and Schedules. Open and cancel a port editor on a test instance. |
| Projects | Present New as the single obvious creation action once Debian is ready. Separate project status, files and operations, and avoid repeating the same heading in the toolbar and cards. Confirm the form is available only when usable and a status or log view still works. |
| Terminal | Two toolbar rows inside the same shell surface as the native viewport and distinct key strip. Verify keyboard toggling, Nano, and preservation of terminal-specific theme choices. |
| Tunnel | Put connector status and start/stop in the prominent panel. Confirm API permissions and route details can still be expanded without changing configuration. |
| Files | Use a flat breadcrumb and utility row, a grouped list with inset separators, and lightly tinted grid tiles. Give an empty folder and an unmatched filter distinct states. Keep the labeled filter and restore saved scroll only once entries load. Project-scoped folders use the toolbar Back action for a nested folder or preview, and return to the project detail at the project root. Test preview→Back and child folder→Back independently. |
| Settings | Keep grouped pages, with two columns when content width permits; confirm both Back controls preserve the original scroll. |
| MariaDB | Use the native database list → database details → table sample hierarchy. Prefer row cards at narrow widths or large font sizes, with a separate option to show the table grid. Create and Recovery are full-page destinations; delete and restore still require confirmation. |
| Dialogs | Keep raised theme surfaces, accessible actions and enough width for an actual field label. |

Device acceptance: Follow system, Light, Dark and AMOLED (switch in-app, rotate and reopen to verify persistence), English and Bahasa Indonesia, 320/360 dp phones, landscape/tablet, 1.0×, 1.5× and 2.0× font, keyboard visible, and TalkBack. Use disposable projects and avoid real changes during the visual smoke test. Source and contrast tests do not replace these checks.


Audit scenarios by surface:
- Dashboard: stop/start state, setup progress, long memory/storage figures and network totals.
- Services and database: empty/loading/failed states, long job labels, port validation with keyboard, and selected record cards.
- Projects and Tunnel: long names/paths, wrapping import choices, alternate HTTP codes, and narrow route/permission cards.
- Files: long names, empty/loading/read-only preview, then Back to the same folder and scroll position.
- Settings and dialogs: switch sections at enlarged type, edit and cancel port forms with the keyboard open, and keep both footer actions available.
- Terminal: two toolbar rows, landscape and the keyboard, page through the separate shortcuts at enlarged type, and verify the native text area remains usable.

## Screenshot-based audit of 0.8.6

Nine phone captures showed duplicate titles, pairs pinned to the first two cells of a three-column row, crowded form actions, and clipped keys at the end of the Terminal strip. The captures cover Home (top and scrolled), Processes, Projects, Project detail, Terminal, Tunnel, Update, and Backups. Database, PHP/runtimes, schedules, ports, navigation, Files and dialog behavior were reviewed in source, not visually confirmed from those captures. Do not publish the provided screenshots.

Recheck the exact screenshot states at 320/360/400 dp in light and dark themes: primary and secondary actions should have breathing room; a collapsed log should fit in one header; no duplicate page titles; on Terminal page through all shortcuts and verify there are no clipped keycaps at normal phone widths. Then review File Manager at a nested path, database list/detail/table, port dialogs, and Settings scroll restoration. Compilation and source regression checks are not device screenshots.


## File Manager and metrics follow-up

The reported File Manager capture showed box borders around its breadcrumb, search/overflow and navbar tools, and a no-match message for an unfiltered empty folder. Review the standalone root and deep project folder, active/parent crumbs, keyboard with search, sorting, file preview and Back. Use the synthetic File Manager preview fixtures for 320 dp Indonesian 1.5× and dark mode before device testing; never put the user's screenshots in the repository.

On Home, verify each card shows its own real historical series, labels wrap at large font sizes, no values are manufactured at startup or for unsupported metrics, and clearing/resuming the rolling window creates no misleading line. Check RX and TX separately, including idle zero and reset counters. Development/host previews do not prove physical-phone appearance or behavior.
