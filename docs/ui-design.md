# AndroidVPS UI: design brief and decisions

AndroidVPS is a native Android control panel for a Debian environment, not a marketing site. The UI should expose status and the next useful action without taking vertical space away from logs, the terminal or file lists. This work uses UI UX Pro Max design-system, accessibility and Jetpack Compose searches as advice. Keep the existing product behavior, Indonesian/English resources, and native widgets; do not import a web style, remote fonts, or extra dependencies.

## Style and interaction

- Use a slate/blue utility palette with separate light and dark tokens, system-controlled. Main text, secondary text, primary action and status text are tested against all base surfaces. Status always includes a word, not only a color. The terminal retains its separate system/light/dark preference and ANSI palette.
- Give one action prominence per task. Use native outlined icons with labels or localized accessibility descriptions. Keep action groups wrapping and use a minimum 48 dp target for compact controls.
- Keep four bottom destinations on phones and the sidebar for all seven pages. Preserve existing Settings and Services subpage back behavior. Wide content is bounded to 1080 dp, except Terminal. Do not require a horizontal gesture to find ordinary actions.
- Keep sensitive operations, port validation, token handling, data deletion confirmations, and the read-only File Manager boundary unchanged.

| Area | Decision and smoke check |
| --- | --- |
| Home | Show server status and start/stop together before system metrics. Test readiness and quick links to Services and Files. |
| Services | Arrange the index in width-adaptive tiles, with a full-width Manage ports action. Open Processes, Runtimes/PHP, Databases, and Schedules. Open and cancel a port editor on a test instance. |
| Projects | Present New as the single obvious creation action once Debian is ready. Confirm the form is available only when usable and a status or log view still works. |
| Terminal | Quiet toolbar and distinct key strip, native viewport fills available space. Verify keyboard toggling, Nano, and preservation of terminal-specific theme choices. |
| Tunnel | Put connector status and start/stop in the prominent panel. Confirm API permissions and route details can still be expanded without changing configuration. |
| Files | Maintain list/grid styling, use a labeled filter, and restore a scrolled folder only once its entries are loaded. Test preview→Back and child folder→Back independently. |
| Settings | Keep grouped pages, with two columns when content width permits; confirm both Back controls preserve the original scroll. |
| Dialogs | Keep raised theme surfaces, accessible actions and enough width for an actual field label. |

Device acceptance: Android light and dark, English and Bahasa Indonesia, 320/360 dp phones, landscape/tablet, 1.0× and 1.5× font, keyboard visible, and TalkBack. Use disposable projects and avoid real changes during the visual smoke test. Source and contrast tests do not replace these checks.
