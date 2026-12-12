# Terminal renderer and PTY source

This directory incorporates the terminal-emulator and terminal-view components of
[Termux v0.118.3](https://github.com/termux/termux-app/tree/5b657c6adf4304e5198951ce815fe0205dcac29c).
See [UPSTREAM-LICENSE.md](UPSTREAM-LICENSE.md) for the upstream GPLv3-only terms and
the Apache-2.0 exception for code originating in [Android Terminal Emulator](https://github.com/jackpal/Android-Terminal-Emulator).
Original authors and notices are retained. No Termux bootstrap, packages, or storage
are used; the subprocess runs in the existing AndroidVPS Debian environment.

AndroidVPS combines the two modules into one Android library. Local changes use
public file-descriptor APIs, use per-session theme palettes, turn off application-driven
clipboard writes, and adapt error and scrollback behavior for the app.
