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

## Downloaded executables
The GitHub Release includes a Windows ZIP and a Linux ZIP.

- **Windows:** extract the ZIP and run `ScreenTimeMini.exe`.
- **Linux Mint (X11):** install the idle detector, extract the ZIP, make the file executable, then launch it:
  ```bash
  sudo apt install xprintidle
  unzip ScreenTimeMini-Linux.zip
  chmod +x ScreenTimeMini
  ./ScreenTimeMini
  ```

The first launch registers automatic startup for the current user. The Linux build is for 64-bit x86 systems and requires an X11 session; Wayland is not supported in this first version.
