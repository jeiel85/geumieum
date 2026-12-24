"""Plays the game by touch on a 1080x2400 phone emulator and keeps screenshots.

python tools/play.py <debug apk> <re-signed release apk> <output folder>
The rules are read back from the app's own save, so a drag that only looks right does not pass.
"""
import re, subprocess, sys, time
from math import ceil
from pathlib import Path

DEBUG, RELEASE, OUT = sys.argv[1], sys.argv[2], Path(sys.argv[3])
PKG = "com.jeiel85.geumieum.debug"; D = 2.625
OUT.mkdir(parents=True, exist_ok=True)

def adb(*a, raw=False):
    r = subprocess.run(["adb", *a], capture_output=True, check=True).stdout
    return r if raw else r.decode("utf-8", "replace")
def sh(c): return adb("shell", c)
def shot(name): (OUT / f"{name}.png").write_bytes(adb("exec-out", "screencap", "-p", raw=True)); print("shot", name, flush=True)
def save(): return sh(f"run-as {PKG} cat shared_prefs/play.xml 2>/dev/null || true")
def log(): m = re.search(r'name="log">([^<]*)<', save()); return m[1] if m else ""
def pot(): m = re.search(r'name="pot" value="(\d+)"', save()); return int(m[1]) if m else 1
def drag(a, b, ms=260): sh(f"input swipe {int(a[0])} {int(a[1])} {int(b[0])} {int(b[1])} {ms}")
def tap(p): sh(f"input tap {int(p[0])} {int(p[1])}")
def check(ok, what):
    print("ok" if ok else "FAILED", what, flush=True)
    if not ok: shot("failed"); raise SystemExit(what)
def start(number=None):
    sh(f"am force-stop {PKG}")
    if number:
        xml = f'<?xml version="1.0" encoding="utf-8" standalone="yes" ?><map><int name="pot" value="{number}" /></map>'
        subprocess.run(["adb", "shell", f"run-as {PKG} sh -c 'mkdir -p shared_prefs; cat > shared_prefs/play.xml'"], input=xml.encode(), check=True)
    sh(f"am start -W -n {PKG}/com.jeiel85.geumieum.ui.MainActivity"); began = time.time()
    # The start is over once the title is there to read.
    while "번째 그릇" not in sh("uiautomator dump /data/local/tmp/u.xml >/dev/null 2>&1; cat /data/local/tmp/u.xml 2>/dev/null; rm -f /data/local/tmp/u.xml"):
        if time.time() - began > 40: check(False, "the game came up")
    print(f"up after {time.time() - began:.1f}s", flush=True); time.sleep(1)

adb("install", "-r", DEBUG)
sh("cmd overlay enable com.android.internal.systemui.navbar.gestural || true"); time.sleep(3)
start()
frame = sh("dumpsys window displays")
top = max([int(x) for x in re.findall(r"type=statusBars[^\n]*?frame=\[0,0\]\[1080,(\d+)\]", frame)] or [128]); low = 63
H = 2400 - top - low; bar, gap = 60 * D, 18 * D
print("insets", top, low)

def tray(n):
    """Where [n] loose shards lie: the same arithmetic as the screen's."""
    y0 = bar + (H - 2 * bar) * .5 + gap; y1 = H - bar; w = 1080 - 2 * gap; h = y1 - y0
    c = max(range(1, 7), key=lambda k: min(w / k, h / ceil(n / k))); rows = ceil(n / c); sw = w / c; shh = min(h / rows, sw * 1.3)
    return [(540 + (i % c - ((n - c * (i // c) if i // c == rows - 1 else c) - 1) / 2) * sw, top + (y0 + y1) / 2 + (i // c - (rows - 1) / 2) * shh) for i in range(n)]

shot("1-start")
# The first pot is a bowl: about 1.96 wide and 1.02 high.
s = (1080 - 4 * gap) / 1.96; cy = top + (bar + gap + bar + (H - 2 * bar) * .5) / 2
places = [(540 + x * s, cy + y * s) for y in (-.32, -.02, .3) for x in (0, -.32, .32, -.64, .64, -.85, .85)]
placed = lambda: log().split("|")[0].count("p")
for want in range(1, 5):
    left = 5 - want; done = False
    # A shard that missed flies home; grabbing it on the way would spoil the next aim, so let it land.
    for rest in (.6, 1.5):
        for a in tray(left):
            for b in places:
                if not done: drag(a, b); time.sleep(rest); done = placed() >= want
    check(done, f"shard {want} of 4 went back by dragging")
    if want == 2: time.sleep(1); shot("2-half")
time.sleep(2); shot("3-cracks")
start(); check(placed() == 4, "the pot is still whole after a restart")
s2 = (1080 - 4 * gap) / 1.96; cy2 = top + H / 2
for k, y in enumerate([-.45, -.33, -.21, -.09, .03, .15, .27, .39, .5]):
    drag((540 - 1.0 * s2, cy2 + y * s2), (540 + 1.0 * s2, cy2 + y * s2), 700)
    if k == 4: shot("4-gold")
time.sleep(.5); gold = log().split("|")[1]; check(gold and "0" not in gold, "the gold filled every crack")
time.sleep(4); shot("5-done")
tap((540, 2400 - low - 24 * D - 28 * D)); time.sleep(2); check(pot() == 2, "the next pot came")

start(6); before = "".join(c for c in log().split("|")[0])
tap(tray(6)[0]); time.sleep(1); check(log() != before and re.match(r"^[0-3]{6}\|", log()), "a tap turned a shard"); shot("6-turned")
bulb = (1080 - 16 * D - 24 * D, 2400 - low - 30 * D)
tap(bulb); time.sleep(1); check(placed() == 1, "help put one shard back")
for n in (3, 9, 11, 16, 28): start(n); shot(f"pot-{n:02d}")
for _ in range(15): tap(bulb); time.sleep(.35)
time.sleep(2); shot("pot-28-whole")
start(13); tap((1080 - 8 * D - 24 * D, top + 30 * D)); time.sleep(4); shot("7-shelf"); time.sleep(12); shot("7-shelf-later")
sh("wm size 2560x1600; wm density 320"); time.sleep(3); start(10); shot("8-tablet"); sh("wm size reset; wm density reset")
sh("wm size 1080x1920; wm density 480"); time.sleep(3); start(23); shot("9-small"); sh("wm size reset; wm density reset")
sh("cmd uimode night no"); time.sleep(2)
for size in ("1080x420", "420x1080", "2400x1080"):  # a sliver of a split screen both ways, and a phone on its side
    sh(f"wm size {size}"); time.sleep(3); shot(f"size-{size}")
    for x, y in ((.3, .6), (.7, .8), (.5, .5)): w, h = map(int, size.split("x")); drag((x * w, y * h), (.3 * w, .4 * h))
sh("wm size reset"); time.sleep(3); start(28)
print(sh(f"monkey -p {PKG} -s 7 --throttle 15 --pct-touch 45 --pct-motion 45 --pct-rotation 5 --pct-syskeys 0 --pct-appswitch 5 --ignore-security-exceptions 3000 2>&1 | tail -3"))
# Other apps on the emulator crash too, so keep every trace but judge only by this game's.
crashes = adb("logcat", "-b", "crash", "-d"); (OUT / "crashes.txt").write_text(crashes, "utf-8")
check(f"Process: {PKG}" not in crashes and f">>> {PKG} <<<" not in crashes, "the game never crashed"); print(adb("logcat", "-d", "-s", "Geumieum:W")[-300:])
adb("install", "-r", RELEASE); sh("am start -W -n com.jeiel85.geumieum/.ui.MainActivity"); time.sleep(4)
check("com.jeiel85.geumieum/" in sh("dumpsys activity activities | grep topResumed"), "the shrunk release build runs"); shot("10-release")
