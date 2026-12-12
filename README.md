# Screen Time Mini

A tiny, free, local-only screen activity counter for Windows 10/11 and Linux Mint (X11).

## Features
- Small always-on-top counter that can be dragged around the screen.
- The counter displays hours, minutes and seconds (HH:MM:SS).
- Hebrew labels and summaries are displayed in the correct right-to-left order.
- Click the counter to see today, current week and current month totals.
- Use the in-window minimize button or the normal window controls to minimize to the OS taskbar.
- Registers itself to start at the next user login.
- Counts active use; pauses after 3 minutes without keyboard/mouse input.
- Local SQLite database. No account, network, telemetry, ads or cloud storage.

## Linux Mint
This first version targets the default Cinnamon X11 session.
```bash
sudo apt update
sudo apt install python3-tk xprintidle
python3 -m pip install -r requirements.txt
python3 screentime_mini.py
```

## Windows 10/11
Install Python 3.11+ (with Tcl/Tk), then run:
```powershell
py -m pip install -r requirements.txt
py screentime_mini.py
```

## Downloaded executables
The GitHub Release includes standalone executables (not ZIP files):
- **Windows:** download and run `ScreenTimeMini.exe`.
- **Linux Mint (X11):** download `ScreenTimeMini`, then run:
  ```bash
  sudo apt install xprintidle
  chmod +x ~/Downloads/ScreenTimeMini
  ~/Downloads/ScreenTimeMini
  ```

The first launch registers automatic startup for the current user. The Linux build is for 64-bit x86 systems and requires an X11 session; Wayland is not supported in this first version.
