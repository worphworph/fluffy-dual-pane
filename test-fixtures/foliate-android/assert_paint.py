#!/usr/bin/env python3
import subprocess,time,runpy
def adb(*args):
    return subprocess.check_output(["adb","-s","emulator-5554",*args],timeout=15)
def logs():
    return adb("logcat","-d","-s","FoliateSmoke:I").decode(errors="replace")
def wait(pattern,count=1,timeout=60):
    until=time.monotonic()+timeout
    while time.monotonic()<until:
        s=logs()
        if s.count(pattern)>=count:return s
        if "reader failed" in s or "module unavailable" in s or "main-frame error" in s:
            raise AssertionError(s)
        time.sleep(.5)
    raise AssertionError("Missing "+pattern+"\n"+logs())
pixels=runpy.run_path("app/src/test/python/foliate_render_smoke.py")["pixels"]
def paint(label,key):
    # Wait for actual composited pixels, not just JS readiness.
    for _ in range(12):
        p=pixels(adb("exec-out","screencap","-p"))
        if p[key]>200:
            print(label,p,flush=True);return
        time.sleep(.5)
    raise AssertionError(f"{label} marker not visible: {p}\n"+logs())
s=wait("visual=initial")
print(s,flush=True)
assert "hw=true" in s,"WebView hardware-acceleration flag false"
paint("first-light","red")
wait("focus=webview")
before=logs().count("focus=toolbar")
adb("shell","input","keyevent","19")
wait("focus=toolbar",before+1,10)
before=logs().count("focus=webview")
adb("shell","input","keyevent","20")
wait("focus=webview",before+1,10)
adb("shell","input","keyevent","21")
wait("visual=dark",timeout=15)
paint("first-dark","red")
adb("shell","input","keyevent","22")
wait("visual=chapter2",timeout=15)
paint("chapter2","blue")
# Open native TOC and navigate across multiple offscreen rows; focus never opens a chapter.
before=logs().count("focus=toolbar")
adb("shell","input","keyevent","19")
wait("focus=toolbar",before+1,10)
adb("shell","input","keyevent","23")
wait("toc_focus=0 ",timeout=10)
latencies=[]
for index in range(1,19):
    started=time.monotonic()
    adb("shell","input","keyevent","20")
    wait(f"toc_focus={index} ",timeout=4)
    latencies.append(round((time.monotonic()-started)*1000))
assert "toc_selected=" not in logs()
p=pixels(adb("exec-out","screencap","-p"))
assert p.get("green",0)>5000,("focused TOC primary background not painted",p)
print("TOC focus primary pixels",p["green"],flush=True)
# Select the focused item only on OK.
adb("shell","input","keyevent","23")
wait("toc_selected=18",timeout=8)
assert logs().count("toc_selected=")==1
print("TOC D-pad latency ms",latencies,"max",max(latencies),flush=True)
print("PASS: actual Android WebView composition, remote focus/paint, and native TOC scrolling",flush=True)
