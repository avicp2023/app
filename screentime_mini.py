import os, sys, time, sqlite3, subprocess, platform, ctypes
from pathlib import Path
from datetime import datetime, timedelta
import tkinter as tk
from tkinter import ttk
from bidi.algorithm import get_display

APP="ScreenTimeMini"
IDLE_SECONDS=180
HOME=Path.home()
DATA=(Path(os.environ.get("APPDATA", HOME)) / APP) if os.name=="nt" else (HOME/".local"/"share"/APP)
DATA.mkdir(parents=True, exist_ok=True)
DB=DATA/"usage.sqlite3"

def rtl(text):
    """Convert Hebrew logical text to the visual order Tkinter expects."""
    return get_display(str(text))

def init_db():
    with sqlite3.connect(DB) as c:
        c.execute("CREATE TABLE IF NOT EXISTS activity(start TEXT PRIMARY KEY, seconds INTEGER NOT NULL)")
def active_and_idle():
    if os.name=="nt":
        u=ctypes.windll.user32
        class LASTINPUT(ctypes.Structure):
            _fields_=[("cbSize",ctypes.c_uint),("dwTime",ctypes.c_uint)]
        li=LASTINPUT(); li.cbSize=ctypes.sizeof(li)
        u.GetLastInputInfo(ctypes.byref(li))
        tick=ctypes.windll.kernel32.GetTickCount()
        idle=((tick-li.dwTime) & 0xFFFFFFFF)/1000
        return idle < IDLE_SECONDS
    try:
        idle=float(subprocess.check_output(["xprintidle"],stderr=subprocess.DEVNULL,text=True).strip())/1000
        return idle < IDLE_SECONDS
    except (FileNotFoundError, subprocess.SubprocessError, ValueError):
        # Fail closed: without xprintidle we cannot reliably distinguish activity from idle.
        return False

def add_second():
    stamp=datetime.now().replace(microsecond=0).isoformat()
    with sqlite3.connect(DB) as c:
        c.execute("INSERT INTO activity VALUES(?,1) ON CONFLICT(start) DO UPDATE SET seconds=seconds+1",(stamp,))

def totals(start,end):
    with sqlite3.connect(DB) as c:
        row=c.execute("SELECT COALESCE(SUM(seconds),0) FROM activity WHERE start>=? AND start<?",(start.isoformat(),end.isoformat())).fetchone()
    return int(row[0])

def fmt(sec):
    total=max(0,int(sec))
    hours,rem=divmod(total,3600)
    minutes,seconds=divmod(rem,60)
    return f"{hours:02d}:{minutes:02d}:{seconds:02d}"

def setup_startup():
    if os.name=="nt":
        import winreg
        key=winreg.OpenKey(winreg.HKEY_CURRENT_USER,r"Software\Microsoft\Windows\CurrentVersion\Run",0,winreg.KEY_SET_VALUE)
        if getattr(sys, "frozen", False):
            command=f'"{Path(sys.executable).resolve()}"'
        else:
            command=f'"{Path(sys.executable).resolve()}" "{Path(__file__).resolve()}"'
        winreg.SetValueEx(key,APP,0,winreg.REG_SZ,command)
        winreg.CloseKey(key)
    else:
        p=HOME/".config"/"autostart"; p.mkdir(parents=True,exist_ok=True)
        if getattr(sys, "frozen", False):
            command=f'"{Path(sys.executable).resolve()}"'
        else:
            command=f'"{Path(sys.executable).resolve()}" "{Path(__file__).resolve()}"'
        desktop=(f"[Desktop Entry]\nType=Application\nName=Screen Time Mini\n"
                 f"Exec={command}\nX-GNOME-Autostart-enabled=true\n")
        (p/"screentimemini.desktop").write_text(desktop,encoding="utf-8")

class App:
    def __init__(self):
        init_db()
        self.root=tk.Tk(); self.root.title(rtl("מונה זמן מסך"))
        # Keep normal window decorations so the OS taskbar and native minimize work.
        self.root.attributes("-topmost",True)
        self.root.configure(bg="#172554")
        self.root.geometry("190x54+30+80")
        self.label=tk.Label(self.root,text="00:00:00",font=("Arial",13,"bold"),fg="white",bg="#172554",padx=10)
        self.label.pack(side="left",fill="both",expand=True)
        self.hide=tk.Button(self.root,text="−",command=self.minimize,bg="#1e40af",fg="white",relief="flat",width=3)
        self.hide.pack(side="right",fill="y")
        # Bind the counter surface only; binding the toplevel as well causes
        # child-widget clicks (such as the minimize button) to fire twice.
        self.label.bind("<ButtonPress-1>",self.press)
        self.label.bind("<ButtonRelease-1>",self.release)
        self.label.bind("<B1-Motion>",self.drag)
        self.root.bind("<Escape>",lambda e:self.root.destroy())
        self.drag_origin=None; self.dragged=False; self.start=time.time(); now=datetime.now(); self.seconds=totals(now.replace(hour=0,minute=0,second=0,microsecond=0),now+timedelta(seconds=1))
        self.root.after(1000,self.tick)
        setup_startup()
    def press(self,e):
        self.drag_origin=(e.x_root,e.y_root,self.root.winfo_x(),self.root.winfo_y()); self.dragged=False
    def drag(self,e):
        if not self.drag_origin:return
        x,y,wx,wy=self.drag_origin
        if abs(e.x_root-x)+abs(e.y_root-y)>5:self.dragged=True
        if self.dragged:self.root.geometry(f"+{wx+e.x_root-x}+{wy+e.y_root-y}")
    def release(self,e):
        if not self.dragged:self.report()
        self.drag_origin=None
    def tick(self):
        if active_and_idle():
            add_second(); self.seconds+=1
        self.label.config(text=fmt(self.seconds))
        self.root.after(1000,self.tick)
    def minimize(self):
        # iconify() minimizes the real top-level window into the OS taskbar.
        self.root.iconify()
    def report(self):
        now=datetime.now(); day=now.replace(hour=0,minute=0,second=0,microsecond=0)
        week=day-timedelta(days=day.weekday()); month=day.replace(day=1)
        win=tk.Toplevel(self.root); win.title(rtl("סיכום זמן שימוש")); win.attributes("-topmost",True); win.geometry("350x245")
        box=ttk.Frame(win,padding=16); box.pack(fill="both",expand=True)
        ttk.Label(box,text=rtl("סיכום זמן שימוש במחשב"),font=("Arial",14,"bold"),
                  anchor="e",justify="right").pack(fill="x",pady=(0,12))
        for name,start in [("היום",day),("השבוע",week),("החודש",month)]:
            line=rtl(f"{name}:  {fmt(totals(start,now+timedelta(seconds=1)))}")
            ttk.Label(box,text=line,font=("Arial",12),anchor="e",justify="right").pack(fill="x",pady=5)
        note=rtl("נספרת פעילות; חוסר פעילות מעל 3 דקות אינו נספר.")
        ttk.Label(box,text=note,font=("Arial",9),anchor="e",justify="right").pack(side="bottom",fill="x",pady=8)
    def run(self): self.root.mainloop()

if __name__=="__main__": App().run()
