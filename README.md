# Screen Time Mini
A tiny, free, local-only screen activity counter for Windows 10/11 and Linux Mint (X11).

## Features
- Small always-on-top counter that can be dragged around the screen.
- Click the counter to see today, current week and current month totals.
- Registers itself to start at the next user login.
- Counts active use; pauses after 3 minutes without keyboard/mouse input.
- Local SQLite database. No account, network, telemetry, ads or cloud storage.

## Linux Mint
This first version targets the default Cinnamon X11 session.
```bash
sudo apt update
sudo apt install python3-tk xprintidle xdotool
python3 screentime_mini.py
```

## Windows 10/11
Install Python 3.11+ (with Tcl/Tk), then run:
```powershell
py screentime_mini.py
```

GitHub Actions builds standalone executables for Windows and Linux when a `v*` tag is pushed. Linux users need `xprintidle` installed for accurate idle detection.
