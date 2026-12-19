# Interactive Debian terminal

AndroidVPS uses the [Termux terminal emulator and native view](https://github.com/termux/termux-app/tree/5b657c6adf4304e5198951ce815fe0205dcac29c) with a real PTY. It does not require the Termux app. The PTY starts a login Bash shell in the existing Debian environment via PRoot. The previous implementation ran `script` inside Debian but drew text line by line, so full-screen apps could not redraw the screen.

The new renderer handles cursor-addressed cells, the alternate screen, Unicode, and ANSI colors. It resizes the PTY when the phone rotates, the keyboard opens, or the font size changes. Scrolling preserves the position in the main-screen history; full-screen apps own the alternate screen.

## Controls

- Tap the terminal or the keyboard icon to type directly into the shell or editor.
- Tap **CTRL**, then a character, for shortcuts such as Ctrl+C, Ctrl+O, and Ctrl+X. **ALT** works the same way. Use **ESC**, **TAB**, and the arrow keys in the shortcut strip.
- Tap **»** to advance through the arrows and the Home, End, Page Up, Page Down, and Delete keys. The last page shows **«** to return to the beginning. ESC, CTRL, and ALT remain on every page. A hardware keyboard also works through the native terminal view.
- Pinch to change text size or use **⋮ → Smaller text / Larger text**. Use **⋮ → Theme** to choose System, Dark, or Light. The terminal remembers your font size and theme.
- Long-press to select and copy text. **⋮ → Copy transcript** copies the active buffer, with Android clipboard size limits. Multiline paste from the menu or selection toolbar asks for confirmation. Terminal escape sequences cannot overwrite the Android clipboard.
- **⋮ → Jump to latest** returns to live output. **Clear scrollback** clears history, without ending the session or modifying files.
- Navigating away does not restart the shell. **Keep shell in background** adds foreground protection while the shell runs. Force-stop and reboot still end the session.
- **Restart shell** ends running commands and discards the terminal buffer. Save editor changes before restarting.

## Smoke test on Android

1. Run `tty` and `stty size`. Open and close the keyboard or rotate the phone and run `stty size` again.
2. Open `nano /tmp/androidvps-terminal-test.txt`. Verify the header, footer, cursor, arrows, and text entry. Use **CTRL → O → Enter** to save and **CTRL → X** to exit.
3. Open `top`, confirm it redraws the frame, and press `q` to return to the shell.
4. Switch between Dark and Light during a session; verify the same shell remains open. Leave and return to Terminal, then reopen the app and check the saved theme.
5. Confirm multiline clipboard paste can be canceled without sending input.

The host smoke test in `tests/test_terminal_emulator.py` feeds screen output from real GNU nano in a Linux PTY into the same Java emulator. It does not verify Android IME, native packaging, or on-phone behavior.
