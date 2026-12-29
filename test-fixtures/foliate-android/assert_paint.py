#!/usr/bin/env python3
import subprocess,time,runpy
def adb(*args): return subprocess.check_output(["adb","-s","emulator-5554",*args],timeout=20)
def logs(): return adb("logcat","-d","-s","FoliateSmoke:I").decode(errors="replace")
def wait(pattern,count=1,timeout=30):
    until=time.monotonic()+timeout
    while time.monotonic()<until:
        s=logs()
        if s.count(pattern)>=count:return s
        if "reader failed" in s or "module unavailable" in s or "main-frame error" in s:raise AssertionError(s)
        time.sleep(.25)
    raise AssertionError("Missing "+pattern+"\n"+logs())
def key(code):adb("shell","input","keyevent",str(code))
pixels=runpy.run_path("app/src/test/python/foliate_render_smoke.py")["pixels"]
def paint(label,key):
    for _ in range(10):
        p=pixels(adb("exec-out","screencap","-p"))
        if p[key]>200:
            print(label,p,flush=True);return
        time.sleep(.5)
    raise AssertionError(f"{label} marker not visible: {p}\n"+logs())
s=wait("visual=initial",timeout=60);print(s,flush=True)
assert "hw=true" in s
paint("first-day","red")
wait("focus=counter")
key(23);wait("scale=1.6",timeout=8);paint("short-OK zoom","red")
key(23);wait("scale=1.0",timeout=8)
key(22);wait("focus=night",timeout=8);key(23);wait("palette=sepia",timeout=8);paint("native PDF warm-sepia red marker","sepia_red")
key(22);wait("focus=keep",timeout=8);key(23);wait("keep=true",timeout=8);paint("native PDF preserve-color red marker","preserve_red")
before=logs().count("focus=counter")
key(21);key(21);wait("focus=counter",before+1,8)
key(20);wait("page_step=1",timeout=8);paint("Down next chapter preserve-blue","preserve_blue")
key(19);wait("page_step=-1",timeout=8);paint("Up previous chapter preserve-red","preserve_red")
# Long OK injects a real key down/up pair with elapsed 650ms, test-only Activity.
adb("shell","am","start","-n","test.foliate.smoke/.MainActivity","-f","0x20000000","--ez","neutral_long_ok","true")
wait("counter_jump",timeout=8);wait("toc_focus=0 ",timeout=8)
latencies=[]
for index in range(1,19):
    started=time.monotonic();key(20);wait(f"toc_focus={index} ",timeout=4)
    latencies.append(round((time.monotonic()-started)*1000))
assert "toc_selected=" not in logs()
p=pixels(adb("exec-out","screencap","-p"));assert p["green"]>5000,p
key(23);wait("toc_selected=18",timeout=8);assert logs().count("toc_selected=")==1
print("TOC focus primary pixels",p["green"],"latencies ms",latencies,flush=True)
print("PASS: real Android page paint, PDF-equivalent color matrices, counter Up/Down, short/long OK and TOC focus",flush=True)
