"""Test only the real Fluffy UI entrypoint on an ephemeral emulator, never a user device."""
import pathlib,re,struct,subprocess,sys,time,xml.etree.ElementTree as ET,zipfile
APK=pathlib.Path(sys.argv[1])
PKG="com.worphworph.fluffy.dualpane.debug"
ADB=["adb","-s","emulator-5554"]
FIX=pathlib.Path(__file__).parent/"src/main/assets"
def call(*args,timeout=20):
 try:return subprocess.check_output(ADB+list(args),timeout=timeout,stderr=subprocess.STDOUT)
 except subprocess.CalledProcessError as e:raise RuntimeError(f"ADB {args} failed: {e.output.decode(errors='replace')}") from e
def shell(*args,timeout=20):return call("shell",*args,timeout=timeout).decode(errors="replace")
def key(k):shell("input","keyevent",k);time.sleep(.4)
def dump():
 shell("uiautomator","dump","/sdcard/librera-test-window.xml",timeout=15)
 return ET.fromstring(call("exec-out","cat","/sdcard/librera-test-window.xml"))
def labels(root):
 return [(n.get("text") or n.get("content-desc"),n.get("bounds"),n.get("focused")) for n in root.iter("node") if n.get("text") or n.get("content-desc")]
def seek(label, tries=10, scroll=False):
 for i in range(tries):
  root=dump()
  for n in root.iter("node"):
   if label in (n.get("text"),n.get("content-desc")):return n
  if scroll:shell("input","swipe","960","850","960","300","280")
  time.sleep(.5)
 raise RuntimeError("Missing UI label "+label+" observed="+str(labels(root)))
def tapnode(n):
 b=list(map(int,re.findall(r"\d+",n.get("bounds",""))));assert len(b)==4,n.attrib
 shell("input","tap",str((b[0]+b[2])//2),str((b[1]+b[3])//2));time.sleep(.6)
def tap(label,scroll=False):tapnode(seek(label,scroll=scroll))
def foreground():
 s=shell("dumpsys","activity","activities")
 return "\n".join(x.strip() for x in s.splitlines() if "ResumedActivity" in x or "topResumedActivity" in x)
def wait_activity(name):
 for i in range(30):
  if PKG in foreground() and name in foreground():return
  time.sleep(.5)
 raise RuntimeError("No "+name+"; "+foreground())
def start(tag="initial"):
 t=time.monotonic();report=shell("am","start","-W","-n",PKG+"/app.fluffy.MainActivity",timeout=40);wait_activity("MainActivity")
 print("FLUFFY_START",tag,"elapsedMs",round((time.monotonic()-t)*1000),[x.strip() for x in report.splitlines() if "Time:" in x or "Status:" in x],flush=True);time.sleep(2)
def cold(tag):
 shell("am","force-stop",PKG);start(tag)
def focus_counter():
 def is_counter(n):
  return n.get("focused")=="true" and any(re.search(r"/\s*\d+",child.get("text","")+" "+child.get("content-desc","")) for child in n.iter("node"))
 for direction in ("KEYCODE_DPAD_LEFT","KEYCODE_DPAD_RIGHT"):
  for _ in range(7):
   root=dump()
   if any(is_counter(n) for n in root.iter("node")):return
   key(direction)
 raise RuntimeError("Cannot focus page counter: "+str(labels(root)))
def manager_settings():
 # Settings icon is the real toolbar entrypoint; never change private preferences by shell.
 tap("Settings");time.sleep(.4)
def toggle(label):
 tap(label,scroll=True);time.sleep(.5)
def downloads():
 try: tap("Downloads");return
 except RuntimeError:pass
 # If already inside a directory, return to Quick Access using its toolbar action.
 for name in ("Open Quick Access","Home"):
  try:tap(name);tap("Downloads");return
  except RuntimeError:pass
 root=dump()
 if any(n.get("text","").startswith("librera-neutral") for n in root.iter("node")):return
 raise RuntimeError("Downloads not accessible: "+str(labels(root)))
def open_file(name, activity):
 try: tap(name)
 except RuntimeError:
  downloads();tap(name)
 wait_activity(activity)
def screen_pixels():
 raw=call("exec-out","screencap",timeout=10)
 w,h,fmt=struct.unpack_from("<III",raw)
 assert w>0 and h>0 and len(raw)>=w*h*4,(w,h,fmt,len(raw))
 data=raw[-w*h*4:]
 red=blue=0
 for i in range(0,len(data),16):
  rr,gg,bb=data[i],data[i+1],data[i+2]
  red+=rr>175 and gg<110 and bb<110
  blue+=bb>175 and rr<110 and gg<110
 return red,blue
def ensure_light():
 for _ in range(12):
  root=dump()
  dark=next((n for n in root.iter("node") if n.get("content-desc")=="Switch to dark"),None)
  if dark is not None:return
  light=next((n for n in root.iter("node") if n.get("content-desc")=="Switch to light"),None)
  if light is not None:tapnode(light)
  time.sleep(.5)
 raise RuntimeError("Viewer color toolbar never became ready: "+str(labels(root)))

def check_paint(which):
 ensure_light()
 for i in range(20):
  red,blue=screen_pixels()
  if (red if which=="red" else blue)>1000:
   print("FLUFFY_PAINT",which,red,blue,flush=True);return
  time.sleep(.5)
 raise RuntimeError("No expected "+which+" page; "+str((red,blue))+" UI="+str(labels(dump())))
def memory(tag):
 pid=shell("pidof",PKG).strip().split()[0]
 mem=shell("dumpsys","meminfo",PKG,timeout=20)
 lines=[l.strip() for l in mem.splitlines() if "TOTAL PSS:" in l or "TOTAL RSS:" in l or ("TOTAL" in l and "SWAP" not in l)]
 maps=shell("run-as",PKG,"cat","/proc/"+pid+"/maps")
 # Native mmap may use base.apk offset instead of .so pathname. Compare exact ZIP payload ranges.
 ranges={}
 with zipfile.ZipFile(APK) as z,open(APK,"rb") as f:
  for item in z.infolist():
   if re.search(r"lib/x86_64/lib(mupdf|archive|mobi|djvu|tiff)\.so$",item.filename):
    f.seek(item.header_offset);header=f.read(30);name_len,extra_len=struct.unpack_from("<HH",header,26)
    begin=item.header_offset+30+name_len+extra_len
    ranges[item.filename.rsplit("/",1)[1]]=(begin,begin+item.file_size)
 found=set()
 for l in maps.splitlines():
  for lib in ranges:
   if lib in l:found.add(lib)
  m=re.match(r"^([0-9a-f]+)-([0-9a-f]+)\s+\S+\s+([0-9a-f]+).*?(/\S+\.apk)$",l)
  if m and "base.apk" in m.group(4):
   foff=int(m.group(3),16);length=int(m.group(2),16)-int(m.group(1),16)
   for lib,(lo,hi) in ranges.items():
    if foff>=lo and foff<hi and foff+length>lo:found.add(lib)
 categories=[l.strip() for l in mem.splitlines() if re.match(r"\s*(Native Heap|Dalvik Heap|Graphics|Java Heap|Code|Private Other|System):?\s",l)]
 workspace=shell("run-as",PKG,"ls","cache")
 active_ws=[x for x in workspace.splitlines() if x.startswith("librera-session-")]
 print("FLUFFY_MEMORY",tag,"pid",pid,"native",sorted(found),"memory",lines[-4:],"categories",categories,"workspaces",len(active_ws),flush=True)
 if tag.startswith("afterCloseSettled"):assert not active_ws,"reader workspace retained after close"
 return found
print("FLUFFY_DEBUG_APK_BYTES",APK.stat().st_size,flush=True)
call("install","-r",str(APK),timeout=60)
print("FLUFFY_TEST_PACKAGE",shell("pm","path",PKG),flush=True)
shell("appops","set","--uid",PKG,"MANAGE_EXTERNAL_STORAGE","allow")
shell("mkdir","-p","/sdcard/Download")
call("push",str(FIX/"neutral.pdf"),"/sdcard/Download/librera-neutral.pdf")
call("push",str(FIX/"neutral.epub"),"/sdcard/Download/librera-neutral.epub")
for ext in ("txt","html"):call("push",str(FIX/f"neutral.{ext}"),f"/sdcard/Download/librera-neutral.{ext}")
start()
# Fresh debug install means both optional settings begin false.
manager_settings();toggle("Prefer built-in viewers");key("KEYCODE_BACK")
for i in range(3):cold("OFF-"+str(i+1))
assert not memory("coldOff"),"reader already mapped while OFF"
downloads();open_file("librera-neutral.pdf","PdfViewerActivity")
check_paint("red");key("KEYCODE_BACK");wait_activity("MainActivity")
manager_settings();toggle("Classic Librera reader");key("KEYCODE_BACK")
for i in range(3):cold("ON-"+str(i+1))
assert not memory("coldOn"),"reader mapped merely because switch ON"
open_file("librera-neutral.pdf","LibreraViewerActivity")
check_paint("red")
assert "libmupdf.so" in memory("reading"),"expected MuPDF native mapping not observed"
focus_counter();key("KEYCODE_DPAD_DOWN");check_paint("blue")
# Native toolbar's short OK toggles calibrated zoom; Down then Up remain D-pad paths.
focus_counter();key("KEYCODE_DPAD_CENTER");seek("200%",tries=10);key("KEYCODE_DPAD_CENTER");seek("100%",tries=10)
tap("More")
root=dump();ordered=["Reading bookmarks","Table of contents","Find text","Info","Keep colors","Share","Delete"]
ys=[]
for name in ordered:
 n=next((n for n in root.iter("node") if n.get("text")==name),None)
 if n is None:raise RuntimeError("Missing menu item "+name+" observed="+str(labels(root)))
 ys.append(int(re.findall(r"\d+",n.get("bounds"))[1]))
assert ys==sorted(ys),("overflow order",ys)
print("FLUFFY_MENU_ORDER_PASS",ordered,flush=True)
key("KEYCODE_BACK")
key("KEYCODE_BACK");wait_activity("MainActivity");time.sleep(3);memory("afterClose")
# Repeat actual opens/zoom/closes in same process; no artificial GC, measure natural settling.
for cycle in range(1,4):
 open_file("librera-neutral.pdf","LibreraViewerActivity");check_paint("red");focus_counter()
 key("KEYCODE_DPAD_CENTER");seek("200%",tries=10);key("KEYCODE_DPAD_CENTER");seek("100%",tries=10)
 key("KEYCODE_BACK");wait_activity("MainActivity");time.sleep(3);memory("afterCloseCycle"+str(cycle))
start_wait=time.monotonic()
for seconds in (30,60,120):
 time.sleep(max(0,seconds-(time.monotonic()-start_wait)));memory("afterCloseSettled"+str(seconds)+"s")
open_file("librera-neutral.epub","LibreraViewerActivity")
seek("/ 2",tries=15)
tap("More");tap("Table of contents");seek("Neutral first",tries=15);tap("Neutral second")
seek("2",tries=10)
check_paint("blue")
print("FLUFFY_EPUB_TOC_PASS",flush=True)
key("KEYCODE_BACK");wait_activity("MainActivity")
for ext in ("txt","html"):
 open_file("librera-neutral."+ext,"TextViewerActivity");key("KEYCODE_BACK");wait_activity("MainActivity")
print("FLUFFY_NATIVE_TEXT_ROUTE_ON_PASS",flush=True)
manager_settings();toggle("Classic Librera reader");key("KEYCODE_BACK")
for ext in ("txt","html"):
 open_file("librera-neutral."+ext,"TextViewerActivity");key("KEYCODE_BACK");wait_activity("MainActivity")
print("FLUFFY_NATIVE_TEXT_ROUTE_OFF_PASS",flush=True)
open_file("librera-neutral.pdf","PdfViewerActivity")
check_paint("red")
print("FLUFFY_UI_ALL_PASS",flush=True)
