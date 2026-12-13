# Screen Time Mini

A small, free, local-only screen activity counter for Windows 10/11 and Linux Mint (X11).

## What the two counters mean
- **Top line:** active computer-use time since the current app launch. It always starts at 00:00:00 after the app is opened again.
- **Second line:** total active computer-use time for the current calendar day, including earlier launches that day. This value is saved locally and is not reset when the app closes or the computer restarts.
- When the app stays open through midnight, the daily total switches to the new day. The current-launch counter continues until the app is closed.
- Time is counted only while there has been keyboard or mouse activity within the last 3 minutes.

## Summary window
- Compact window, with the original Hebrew headings shown in the correct reading order.
- Shows totals for today, the current week and the current month.
- The daily section lists each recorded usage range as **start time – end time**, followed by the actual counted duration for that range.
- **Windows:** Hebrew uses native Windows bidirectional rendering. The report has one in-window **Enlarge / Restore** control; the duplicate native maximize box is removed.
- **Linux Mint:** Hebrew retains the Linux bidi rendering and the native title-bar maximize/restore control.
- The report uses a light blue-and-white design, three summary cards, a scrollable usage table and a 24-hour timeline showing when each usage range occurred.
- Ranges are separated when there is a gap of more than one minute between recorded active periods. The details list scrolls when there are more ranges than fit.

## Other features
- Small always-on-top window that can be dragged.
- Hebrew labels and summaries are displayed right-to-left.
- Click either counter row to open the summary.
- Use the minimize button or normal window controls to minimize to the OS taskbar; counting continues.
- Registers itself to start at the next user login.
- Local SQLite database only. No account, network, telemetry, ads or cloud storage.

## First launch — Linux Mint
The ready-to-run Linux file is included in the GitHub Release. No Python installation is needed.

1. Download **ScreenTimeMini** from the release page.
2. Open Terminal and install the idle-detection utility:
   ```bash
   sudo apt update
   sudo apt install xprintidle
   ```
3. If the file is in Downloads, run:
   ```bash
   cd ~/Downloads
   chmod +x ScreenTimeMini
   ./ScreenTimeMini
   ```
4. On first launch, the program registers itself for automatic startup at the next login.

Linux requirements: Linux Mint/Cinnamon running an X11 session (not Wayland). The standalone build is for 64-bit x86 Linux.

## First launch — Windows 10/11
1. Download **ScreenTimeMini.exe** from the GitHub Release page.
2. Open the Downloads folder and double-click **ScreenTimeMini.exe**.
3. On first launch, the program registers itself to start automatically when you sign in. No Python installation is needed.

Run it as your regular Windows user; Administrator permissions are not required.

## Important behavior
- **Minimize (−):** hides the window to the taskbar and continues counting.
- **Close (X):** exits the program and stops counting. Open it again to start a new launch counter.
- The second-line daily total remains saved after closing, reopening, or restarting the computer.
- Usage data is stored on this computer only.

## Data location
- Windows: `%APPDATA%/ScreenTimeMini/usage.sqlite3`
- Linux: `~/.local/share/ScreenTimeMini/usage.sqlite3`
