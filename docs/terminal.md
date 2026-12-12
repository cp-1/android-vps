# Terminal

The terminal is a real PTY inside Debian, not a fake command runner.

## How it works

`TerminalSession` starts:

```sh
script -q -f -c "bash -l" /dev/null
```

inside proot. `script` allocates a pseudo-terminal, so bash sees a TTY. The Android view
renders line-oriented output instead of a complete terminal grid; full-screen programs
that depend on cursor positioning or an alternate screen may not render correctly.

Output is decoded as a continuous UTF-8 stream and kept in a 2000-line scrollback buffer. The renderer
understands ANSI SGR sequences instead of stripping them, so `ls --color`, `git status`,
`grep --color`, prompts, and other coloured tools keep their styling:

- bold, dim, italic, underline, inverse, and strikethrough;
- the 16 basic colours, 256-colour palettes, and 24-bit true colour;
- a carriage return (`\r`) rewrites the current line, so progress bars such as `curl`
  and `apt` update in place instead of filling the buffer;
- a backspace (`\b`) deletes one character.

Input is written to the process stdin with `\r`.

## Keyboard layout

Early builds left a large gap between the keyboard and the input field. The fix has four
parts:

1. `android:windowSoftInputMode="adjustResize"` on `MainActivity`.
2. `enableEdgeToEdge()` with a transparent navigation bar.
3. A single `imePadding()` on the terminal input area — never two.
4. The bottom navigation bar hides while the IME is visible.

The input field also calls `BringIntoViewRequester.bringIntoView()` when it gains focus,
which handles small screens and split-screen mode.

## Session toolbar and command bar

- The header shows whether the Debian shell is running. Use **Start** after it exits.
- **⋮** holds paste into the command draft, transcript copy/clear, font size (9–22 sp),
  shortcut groups, scroll controls, and restart. Restart and clear require confirmation.
- The command bar sends one plain-text line at a time. Paste into the draft and review
  it before sending. The draft is kept if the shell write fails.
- **Hide keyboard** dismisses the IME without leaving Terminal. Select output by
  long-pressing it, or copy the entire buffered transcript from **⋮**.

## Shortcut keys

The horizontal row defaults to **Ctrl+C**, **Tab**, arrows and **Esc**. Choose
**⋮ → Show extra keys** for **Ctrl+D**, **Ctrl+Z**, **Ctrl+L**, **Home**, **End**,
**PgUp** and **PgDn**. These keys are sent directly to the shell; use the Android text
field and keyboard to edit the command draft.

## Scrolling

The output follows the most recent line by default, including when the scrollback has
reached its limit. Drag the output to pause this, then tap **Jump to latest** to resume.
Clear removes only the local transcript. Restart swaps the shell but retains any
transcript still in the rolling buffer.

## Tips

- Use `apt update && apt upgrade` sparingly; it is slow under proot.
- `passwd` sets the root password used by SSH password authentication.
- `ssh-keygen` and `~/.ssh/authorized_keys` work normally for key auth.
- Long-running commands should go through PM2 or supervisor, not the terminal, so they
  survive app backgrounding.
- If the shell exits, the Terminal screen shows the exit code; tap Start to
  open a new session.
- Shared projects are visible at `/mnt/projects`; see [projects.md](projects.md).

## Troubleshooting

| Symptom | Fix |
| --- | --- |
| No prompt | Debian is not installed, or the shell stopped; tap Start after installing Debian |
| Keyboard covers input | Ensure the activity uses `adjustResize` and only one `imePadding` |
| Garbled output | Try a line-oriented command instead of a full-screen program |
| Colours look wrong | Update to 0.7.0 or newer; older builds strip ANSI |
| Command not found | The runtime is not installed or not on `PATH`; check Services → Runtimes |
| Terminal slow | proot adds overhead; avoid huge directory listings |
