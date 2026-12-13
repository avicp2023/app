import os
import sys
import time
import sqlite3
import subprocess
import ctypes
from pathlib import Path
from datetime import datetime, timedelta

import tkinter as tk
from tkinter import ttk
from bidi.algorithm import get_display

APP = "ScreenTimeMini"
IDLE_SECONDS = 180
HOME = Path.home()
DATA = (Path(os.environ.get("APPDATA", HOME)) / APP) if os.name == "nt" else (HOME / ".local" / "share" / APP)
DATA.mkdir(parents=True, exist_ok=True)
DB = DATA / "usage.sqlite3"


def rtl(text):
    """Convert Hebrew logical text to the visual order Tkinter expects."""
    return get_display(str(text))


def init_db():
    with sqlite3.connect(DB) as connection:
        connection.execute(
            "CREATE TABLE IF NOT EXISTS activity(start TEXT PRIMARY KEY, seconds INTEGER NOT NULL)"
        )


def active_and_idle():
    """Return True only while the computer has had recent user input."""
    if os.name == "nt":
        user32 = ctypes.windll.user32

        class LASTINPUT(ctypes.Structure):
            _fields_ = [("cbSize", ctypes.c_uint), ("dwTime", ctypes.c_uint)]

        last_input = LASTINPUT()
        last_input.cbSize = ctypes.sizeof(last_input)
        if not user32.GetLastInputInfo(ctypes.byref(last_input)):
            return False

        tick = ctypes.windll.kernel32.GetTickCount()
        idle_seconds = ((tick - last_input.dwTime) & 0xFFFFFFFF) / 1000
        return idle_seconds < IDLE_SECONDS

    try:
        idle_ms = float(
            subprocess.check_output(
                ["xprintidle"], stderr=subprocess.DEVNULL, text=True
            ).strip()
        )
        return idle_ms / 1000 < IDLE_SECONDS
    except (FileNotFoundError, subprocess.SubprocessError, ValueError):
        # Fail closed: without xprintidle we cannot reliably distinguish idle time.
        return False


def add_second():
    stamp = datetime.now().replace(microsecond=0).isoformat()
    with sqlite3.connect(DB) as connection:
        connection.execute(
            """
            INSERT INTO activity(start, seconds) VALUES(?, 1)
            ON CONFLICT(start) DO UPDATE SET seconds = seconds + 1
            """,
            (stamp,),
        )


def totals(start, end):
    with sqlite3.connect(DB) as connection:
        row = connection.execute(
            "SELECT COALESCE(SUM(seconds), 0) FROM activity WHERE start >= ? AND start < ?",
            (start.isoformat(), end.isoformat()),
        ).fetchone()
    return int(row[0])


def daily_sessions(day):
    """Group recorded seconds into daily usage ranges, split by gaps over one minute."""
    start = day_start(datetime.combine(day, datetime.min.time()))
    end = start + timedelta(days=1)
    with sqlite3.connect(DB) as connection:
        rows = connection.execute(
            "SELECT start, seconds FROM activity WHERE start >= ? AND start < ? ORDER BY start",
            (start.isoformat(), end.isoformat()),
        ).fetchall()

    if not rows:
        return []

    sessions = []
    session_start = datetime.fromisoformat(rows[0][0])
    last_stamp = session_start
    last_seconds = int(rows[0][1])
    session_seconds = last_seconds

    for raw_stamp, raw_seconds in rows[1:]:
        stamp = datetime.fromisoformat(raw_stamp)
        seconds = int(raw_seconds)
        last_end = last_stamp + timedelta(seconds=last_seconds)
        gap = (stamp - last_end).total_seconds()

        if gap > 60:
            sessions.append((
                session_start,
                last_end,
                session_seconds,
            ))
            session_start = stamp
            session_seconds = seconds
        else:
            session_seconds += seconds

        last_stamp = stamp
        last_seconds = seconds

    sessions.append((
        session_start,
        last_stamp + timedelta(seconds=last_seconds),
        session_seconds,
    ))
    return sessions


def day_start(value):
    return value.replace(hour=0, minute=0, second=0, microsecond=0)


def fmt(seconds):
    total = max(0, int(seconds))
    hours, remainder = divmod(total, 3600)
    minutes, seconds = divmod(remainder, 60)
    return f"{hours:02d}:{minutes:02d}:{seconds:02d}"


def setup_startup():
    """Register this executable or script for the current user's next login."""
    if os.name == "nt":
        import winreg

        key = winreg.OpenKey(
            winreg.HKEY_CURRENT_USER,
            r"Software\Microsoft\Windows\CurrentVersion\Run",
            0,
            winreg.KEY_SET_VALUE,
        )
        if getattr(sys, "frozen", False):
            command = f'"{Path(sys.executable).resolve()}"'
        else:
            command = f'"{Path(sys.executable).resolve()}" "{Path(__file__).resolve()}"'
        winreg.SetValueEx(key, APP, 0, winreg.REG_SZ, command)
        winreg.CloseKey(key)
    else:
        autostart_dir = HOME / ".config" / "autostart"
        autostart_dir.mkdir(parents=True, exist_ok=True)
        if getattr(sys, "frozen", False):
            command = f'"{Path(sys.executable).resolve()}"'
        else:
            command = f'"{Path(sys.executable).resolve()}" "{Path(__file__).resolve()}"'
        desktop_entry = (
            "[Desktop Entry]\n"
            "Type=Application\n"
            "Name=Screen Time Mini\n"
            f"Exec={command}\n"
            "X-GNOME-Autostart-enabled=true\n"
        )
        (autostart_dir / "screentimemini.desktop").write_text(
            desktop_entry, encoding="utf-8"
        )


class App:
    def __init__(self):
        init_db()

        self.root = tk.Tk()
        self.root.title("מונה זמן מסך")
        self.root.attributes("-topmost", True)
        self.root.configure(bg="#172554")
        self.root.geometry("255x78+30+80")
        self.root.minsize(225, 70)

        # The first line is a fresh counter for this app launch.
        # The second line is the persistent total for the current calendar day.
        self.session_seconds = 0
        now = datetime.now()
        self.current_day = now.date()
        self.day_seconds = totals(day_start(now), now + timedelta(seconds=1))

        content = tk.Frame(self.root, bg="#172554")
        content.pack(fill="both", expand=True)

        text_area = tk.Frame(content, bg="#172554")
        text_area.pack(
            side="left", fill="both", expand=True, padx=(9, 3), pady=(4, 3)
        )

        self.counter_label = tk.Label(
            text_area,
            text=fmt(self.session_seconds),
            font=("Arial", 18, "bold"),
            fg="white",
            bg="#172554",
            anchor="e",
            justify="right",
        )
        self.counter_label.pack(fill="x", expand=True)

        self.day_label = tk.Label(
            text_area,
            text=rtl(f"סה״כ ליממה: {fmt(self.day_seconds)}"),
            font=("Arial", 9),
            fg="#dbeafe",
            bg="#172554",
            anchor="e",
            justify="right",
        )
        self.day_label.pack(fill="x")

        self.minimize_button = tk.Button(
            content,
            text="−",
            command=self.minimize,
            bg="#1e40af",
            fg="white",
            activebackground="#1d4ed8",
            activeforeground="white",
            relief="flat",
            width=3,
            bd=0,
        )
        self.minimize_button.pack(side="right", fill="y", padx=(0, 5), pady=5)

        # Both display rows open the report; dragging either row moves the widget.
        for widget in (self.counter_label, self.day_label):
            widget.bind("<ButtonPress-1>", self.press)
            widget.bind("<ButtonRelease-1>", self.release)
            widget.bind("<B1-Motion>", self.drag)

        self.root.bind("<Escape>", lambda event: self.root.destroy())
        self.drag_origin = None
        self.dragged = False

        self.root.after(1000, self.tick)
        setup_startup()

    def press(self, event):
        self.drag_origin = (
            event.x_root,
            event.y_root,
            self.root.winfo_x(),
            self.root.winfo_y(),
        )
        self.dragged = False

    def drag(self, event):
        if not self.drag_origin:
            return
        x, y, window_x, window_y = self.drag_origin
        if abs(event.x_root - x) + abs(event.y_root - y) > 5:
            self.dragged = True
        if self.dragged:
            self.root.geometry(
                f"+{window_x + event.x_root - x}+{window_y + event.y_root - y}"
            )

    def release(self, event):
        if not self.dragged:
            self.report()
        self.drag_origin = None

    def refresh_display(self):
        self.counter_label.config(text=fmt(self.session_seconds))
        self.day_label.config(
            text=rtl(f"סה״כ ליממה: {fmt(self.day_seconds)}")
        )

    def tick(self):
        now = datetime.now()

        # If the app stays open across midnight, the daily line changes to the
        # new calendar day while the current-launch counter keeps running.
        if now.date() != self.current_day:
            self.current_day = now.date()
            self.day_seconds = totals(
                day_start(now), now + timedelta(seconds=1)
            )

        if active_and_idle():
            add_second()
            self.session_seconds += 1
            self.day_seconds += 1

        self.refresh_display()
        self.root.after(1000, self.tick)

    def minimize(self):
        # Minimize to the operating system taskbar/dock, but keep counting.
        self.root.iconify()

    def report(self):
        now = datetime.now()
        day = day_start(now)
        week = day - timedelta(days=day.weekday())
        month = day.replace(day=1)

        window = tk.Toplevel(self.root)
        # The native title bar expects logical Hebrew order; do not apply bidi here.
        window.title("סיכום זמן שימוש")
        window.attributes("-topmost", True)
        # Keep the previous compact footprint. The daily detail list scrolls if needed.
        window.geometry("350x205")
        window.resizable(False, False)

        box = ttk.Frame(window, padding=9)
        box.pack(fill="both", expand=True)

        ttk.Label(
            box,
            text=rtl("סיכום זמן שימוש במחשב"),
            font=("Arial", 12, "bold"),
            anchor="e",
            justify="right",
        ).pack(fill="x", pady=(0, 4))

        for name, period_start in [("היום", day), ("השבוע", week), ("החודש", month)]:
            line = rtl(
                f"{name}:  {fmt(totals(period_start, now + timedelta(seconds=1)))}"
            )
            ttk.Label(
                box,
                text=line,
                font=("Arial", 10),
                anchor="e",
                justify="right",
            ).pack(fill="x", pady=1)

        ttk.Separator(box, orient="horizontal").pack(fill="x", pady=(4, 3))
        ttk.Label(
            box,
            text=rtl("מקטעי השימוש היום (שעת התחלה – שעת סיום | זמן שנספר):"),
            font=("Arial", 9, "bold"),
            anchor="e",
            justify="right",
        ).pack(fill="x", pady=(0, 3))

        detail_frame = ttk.Frame(box)
        detail_frame.pack(fill="both", expand=True)

        details = tk.Text(
            detail_frame,
            height=4,
            width=38,
            font=("Arial", 9),
            wrap="none",
            relief="solid",
            borderwidth=1,
            padx=4,
            pady=2,
        )
        scrollbar = ttk.Scrollbar(
            detail_frame, orient="vertical", command=details.yview
        )
        details.configure(yscrollcommand=scrollbar.set)
        details.pack(side="left", fill="both", expand=True)
        scrollbar.pack(side="right", fill="y")

        sessions = daily_sessions(now.date())
        if sessions:
            for session_start, session_end, counted_seconds in sessions:
                details.insert(
                    "end",
                    f"{session_start:%H:%M:%S} - {session_end:%H:%M:%S}"
                    f"   |   {fmt(counted_seconds)}\n",
                )
        else:
            details.insert("end", rtl("אין עדיין שימוש שנרשם היום."))
        details.configure(state="disabled")

    def run(self):
        self.root.mainloop()


if __name__ == "__main__":
    App().run()
