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
    """Prepare Hebrew text for Tkinter on the current platform."""
    value = str(text)
    # Tk on Windows already applies bidirectional layout to logical Hebrew.
    # Linux Tk builds used by this app need the python-bidi visual ordering.
    return value if os.name == "nt" else get_display(value)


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
        sessions = daily_sessions(now.date())

        window = tk.Toplevel(self.root)
        # Keep logical Hebrew in the native title bar; only content widgets use bidi.
        window.title("סיכום זמן שימוש")
        window.attributes("-topmost", True)
        window.geometry("370x250")
        window.minsize(350, 225)
        window.resizable(True, True)
        window.configure(bg="#f4f7fb")

        # On Windows, provide one clear custom enlarge/restore control in the
        # blue header and remove the native maximize box to avoid two controls.
        # Linux keeps its native window-manager maximize/restore button.
        if os.name == "nt":
            window.update_idletasks()
            try:
                from ctypes import wintypes

                user32 = ctypes.WinDLL("user32", use_last_error=True)
                get_ancestor = user32.GetAncestor
                get_ancestor.argtypes = [wintypes.HWND, wintypes.UINT]
                get_ancestor.restype = wintypes.HWND
                hwnd = get_ancestor(wintypes.HWND(window.winfo_id()), 2)  # GA_ROOT
                if not hwnd:
                    raise OSError("Could not obtain the summary window handle")

                GWL_STYLE = -16
                WS_MAXIMIZEBOX = 0x00010000
                SWP_NOSIZE = 0x0001
                SWP_NOMOVE = 0x0002
                SWP_NOZORDER = 0x0004
                SWP_FRAMECHANGED = 0x0020

                get_style = user32.GetWindowLongW
                get_style.argtypes = [wintypes.HWND, ctypes.c_int]
                get_style.restype = ctypes.c_long
                set_style = user32.SetWindowLongW
                set_style.argtypes = [wintypes.HWND, ctypes.c_int, ctypes.c_long]
                set_style.restype = ctypes.c_long
                set_position = user32.SetWindowPos
                set_position.argtypes = [
                    wintypes.HWND, wintypes.HWND,
                    ctypes.c_int, ctypes.c_int, ctypes.c_int, ctypes.c_int,
                    wintypes.UINT,
                ]
                set_position.restype = wintypes.BOOL

                style_flags = get_style(hwnd, GWL_STYLE)
                set_style(hwnd, GWL_STYLE, style_flags & ~WS_MAXIMIZEBOX)
                if not set_position(
                    hwnd, None, 0, 0, 0, 0,
                    SWP_NOSIZE | SWP_NOMOVE | SWP_NOZORDER | SWP_FRAMECHANGED,
                ):
                    raise ctypes.WinError(ctypes.get_last_error())
            except Exception:
                # The custom enlarge button below remains available if a
                # Windows theme or Tk build does not expose the native handle.
                pass

        style = ttk.Style(window)
        try:
            style.theme_use("clam")
        except tk.TclError:
            pass
        style.configure(
            "Summary.Treeview",
            background="#ffffff",
            fieldbackground="#ffffff",
            foreground="#1e293b",
            rowheight=20,
            font=("Arial", 9),
            borderwidth=0,
        )
        style.configure(
            "Summary.Treeview.Heading",
            background="#e8f0fe",
            foreground="#1e3a8a",
            font=("Arial", 9, "bold"),
            relief="flat",
        )
        style.map(
            "Summary.Treeview",
            background=[("selected", "#dbeafe")],
            foreground=[("selected", "#1e3a8a")],
        )

        header = tk.Frame(window, bg="#1e40af", height=32)
        header.pack(fill="x")
        header.pack_propagate(False)

        title_label = tk.Label(
            header,
            text=rtl("סיכום זמן שימוש"),
            font=("Arial", 10, "bold"),
            fg="#ffffff",
            bg="#1e40af",
            anchor="e",
        )
        title_label.pack(side="right", padx=(8, 10), fill="y")

        if os.name == "nt":
            maximize_state = {
                "expanded": False,
                "normal_geometry": None,
            }

            def toggle_maximize():
                if not maximize_state["expanded"]:
                    window.update_idletasks()
                    maximize_state["normal_geometry"] = window.geometry()
                    try:
                        window.state("zoomed")
                    except tk.TclError:
                        screen_w = window.winfo_screenwidth()
                        screen_h = window.winfo_screenheight()
                        window.geometry(f"{screen_w}x{screen_h}+0+0")
                    maximize_state["expanded"] = True
                    maximize_button.config(text=rtl("החזר"))
                else:
                    try:
                        window.state("normal")
                    except tk.TclError:
                        pass
                    window.update_idletasks()
                    if maximize_state["normal_geometry"]:
                        window.geometry(maximize_state["normal_geometry"])
                    window.update_idletasks()
                    maximize_state["expanded"] = False
                    maximize_button.config(text=rtl("הגדל"))

            maximize_button = tk.Button(
                header,
                text=rtl("הגדל"),
                command=toggle_maximize,
                font=("Arial", 8, "bold"),
                fg="#1e40af",
                bg="#eff6ff",
                activeforeground="#1e3a8a",
                activebackground="#dbeafe",
                relief="flat",
                bd=0,
                padx=8,
                cursor="hand2",
            )
            maximize_button.pack(side="left", padx=6, pady=4)

        body = tk.Frame(window, bg="#f4f7fb", padx=8, pady=6)
        body.pack(fill="both", expand=True)

        # Use only the operating-system title-bar maximize/restore control.
        # The window manager remembers the original compact geometry.
        
        # Three light summary cards.
        cards = tk.Frame(body, bg="#f4f7fb")
        cards.pack(fill="x", pady=(0, 5))
        summary_values = [
            ("היום", totals(day, now + timedelta(seconds=1))),
            ("השבוע", totals(week, now + timedelta(seconds=1))),
            ("החודש", totals(month, now + timedelta(seconds=1))),
        ]
        for label_text, value in summary_values:
            card = tk.Frame(
                cards,
                bg="#ffffff",
                highlightbackground="#dbe5f1",
                highlightthickness=1,
                padx=4,
                pady=3,
            )
            card.pack(side="right", fill="both", expand=True, padx=2)
            tk.Label(
                card,
                text=rtl(label_text),
                font=("Arial", 8),
                fg="#64748b",
                bg="#ffffff",
            ).pack(fill="x")
            tk.Label(
                card,
                text=fmt(value),
                font=("Arial", 10, "bold"),
                fg="#1e3a8a",
                bg="#ffffff",
            ).pack(fill="x")

        section_title = tk.Label(
            body,
            text=rtl("פירוט מקטעי השימוש היום"),
            font=("Arial", 9, "bold"),
            fg="#243b53",
            bg="#f4f7fb",
            anchor="e",
        )
        section_title.pack(fill="x", pady=(0, 2))

        table_frame = tk.Frame(body, bg="#f4f7fb")
        table_frame.pack(fill="both", expand=True)

        columns = ("start", "end", "duration")
        table = ttk.Treeview(
            table_frame,
            columns=columns,
            show="headings",
            height=2,
            style="Summary.Treeview",
        )
        table.heading("start", text=rtl("שעת התחלה"), anchor="center")
        table.heading("end", text=rtl("שעת סיום"), anchor="center")
        table.heading("duration", text=rtl("משך"), anchor="center")
        table.column("start", width=98, minwidth=75, anchor="center", stretch=True)
        table.column("end", width=98, minwidth=75, anchor="center", stretch=True)
        table.column("duration", width=90, minwidth=75, anchor="center", stretch=True)

        scrollbar = ttk.Scrollbar(table_frame, orient="vertical", command=table.yview)
        table.configure(yscrollcommand=scrollbar.set)
        table.pack(side="left", fill="both", expand=True)
        scrollbar.pack(side="right", fill="y")

        if sessions:
            for session_start, session_end, counted_seconds in sessions:
                table.insert(
                    "",
                    "end",
                    values=(
                        session_start.strftime("%H:%M:%S"),
                        session_end.strftime("%H:%M:%S"),
                        fmt(counted_seconds),
                    ),
                )
        else:
            table.insert("", "end", values=("-", "-", rtl("אין עדיין נתונים")))

        chart_header = tk.Label(
            body,
            text=rtl("פיזור השימוש לאורך היממה"),
            font=("Arial", 8, "bold"),
            fg="#64748b",
            bg="#f4f7fb",
            anchor="e",
        )
        chart_header.pack(fill="x", pady=(4, 1))

        chart = tk.Canvas(
            body,
            height=34,
            bg="#ffffff",
            highlightbackground="#dbe5f1",
            highlightthickness=1,
            bd=0,
        )
        chart.pack(fill="x")

        def draw_timeline(event=None):
            chart.delete("all")
            width = max(chart.winfo_width(), 100)
            left, right = 10, width - 10
            track_width = max(1, right - left)
            center_y = 10
            chart.create_rectangle(
                left, center_y - 3, right, center_y + 3,
                fill="#e2e8f0", outline=""
            )
            midnight = day
            for session_start, session_end, counted_seconds in sessions:
                start_seconds = max(
                    0, (session_start - midnight).total_seconds()
                )
                end_seconds = min(
                    86400, (session_end - midnight).total_seconds()
                )
                x1 = left + track_width * start_seconds / 86400
                x2 = left + track_width * end_seconds / 86400
                if x2 - x1 < 2:
                    x2 = min(right, x1 + 2)
                chart.create_rectangle(
                    x1, center_y - 4, x2, center_y + 4,
                    fill="#3b82f6", outline=""
                )
            chart.create_text(
                left, 27, text="00:00", anchor="w",
                fill="#64748b", font=("Arial", 7)
            )
            chart.create_text(
                (left + right) / 2, 27, text="12:00", anchor="center",
                fill="#64748b", font=("Arial", 7)
            )
            chart.create_text(
                right, 27, text="24:00", anchor="e",
                fill="#64748b", font=("Arial", 7)
            )

        chart.bind("<Configure>", draw_timeline)
        draw_timeline()

    def run(self):
        self.root.mainloop()


if __name__ == "__main__":
    App().run()
