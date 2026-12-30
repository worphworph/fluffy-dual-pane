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
 # New fixtures can put older items below the viewport. Search actual visible
 # rows, scroll the real file list (not settings) both ways, and open the row.
 root=dump()
 if not any("/storage/emulated/0/Download" in (n.get("text","")+n.get("content-desc","")) for n in root.iter("node")):
  downloads()
 def try_visible(root):
  for n in root.iter("node"):
   if name in (n.get("text"),n.get("content-desc")):tapnode(n);return True
  return False
 if not try_visible(dump()):
  found=False
  for x1,y1,x2,y2 in [(480,320,480,880)]*5+[(480,880,480,320)]*10:
   shell("input","swipe",str(x1),str(y1),str(x2),str(y2),"280");time.sleep(.25)
   if try_visible(dump()):found=True;break
  if not found:raise RuntimeError("File not visible after bounded actual directory scroll: "+name)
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
def red_centroid(data,w,h,channels,step=4):
 sx=sy=count=0
 for y in range(0,h,step):
  for x in range(0,w,step):
   i=(y*w+x)*channels
   r,g,b=data[i],data[i+1],data[i+2]
   if r>175 and g<100 and b<100:sx+=x;sy+=y;count+=1
 if count<20:return None
 return sx/count,sy/count,count
def marker():
 raw=call("exec-out","screencap",timeout=15);w,h,fmt=struct.unpack_from("<III",raw)
 point=red_centroid(raw[-w*h*4:],w,h,4)
 if not point:raise RuntimeError("Pan fixture red marker not visible: "+str(labels(dump())))
 return point
def rgba_screen():
 raw=call("exec-out","screencap",timeout=15);w,h,_=struct.unpack_from("<III",raw)
 return w,h,raw[-w*h*4:]
def region_for(n):
 return list(map(int,re.findall(r"\d+",n.get("bounds",""))))
def page_count():
 for _ in range(10):
  for n in dump().iter("node"):
   m=re.fullmatch(r"/\s*(\d+)",n.get("text",""))
   if m:return int(m.group(1))
  time.sleep(.5)
 raise RuntimeError("Missing reader page count")
def focused_title(title):
 root=dump()
 return any(n.get("focused")=="true" and any(title in (c.get("text","")+" "+c.get("content-desc","")) for c in n.iter("node")) for n in root.iter("node"))
def row_node(title):
 for n in dump().iter("node"):
  if title in (n.get("text","")+" "+n.get("content-desc","")):return n
 raise RuntimeError("TOC title not visible: "+title)
def focused_node(title):
 root=dump()
 for n in root.iter("node"):
  if n.get("focused")=="true" and any(title in c.get("text","")+" "+c.get("content-desc","") for c in n.iter("node")):return n
 raise RuntimeError("Expected focused "+title+" observed "+str(labels(root)))
def open_reader_menu(label):
 focus_counter()
 for _ in range(10):
  if focused_title("More"):break
  key("KEYCODE_DPAD_RIGHT")
 assert focused_title("More"),("Cannot focus overflow",labels(dump()))
 key("KEYCODE_DPAD_CENTER")
 for _ in range(16):
  if focused_title(label):break
  key("KEYCODE_DPAD_DOWN")
 assert focused_title(label),("Cannot focus menu "+label,labels(dump()))
 key("KEYCODE_DPAD_CENTER")
def page_number():
 focus_counter()
 root=dump()
 node=next(n for n in root.iter("node") if n.get("focused")=="true" and any(re.search(r"/\s*\d+",c.get("text","")) for c in n.iter("node")))
 return next(int(c.get("text")) for c in node.iter("node") if re.fullmatch(r"\d+",c.get("text","")))
def source_region_hash():
 import hashlib
 w,h,data=rgba_screen()
 return hashlib.sha256(data[int(h*.22)*w*4:int(h*.92)*w*4]).hexdigest()
def select_mode(label,size_steps=0):
 tap("More");tap("Reflow text")
 root=dump();assert not any(n.get("text") in ("✓","Apply") for n in root.iter("node"))
 for _ in range(size_steps):tap("+")
 tapnode(row_node(label))
 time.sleep(.5)
 assert not any(n.get("text")=="Current source page" for n in dump().iter("node")),"Mode dialog did not dismiss directly"
def cached_page_files():
 return shell("run-as",PKG,"find","cache","-name","current-page.epub").strip().splitlines()


def close_reader():
 key("KEYCODE_BACK");wait_activity("MainActivity");time.sleep(.5)
def menu_node(title):
 root=dump()
 parent={c:p for p in root.iter("node") for c in p}
 for n in root.iter("node"):
  if n.get("text")==title:
   chain=[n]
   while chain[-1] in parent:chain.append(parent[chain[-1]])
   return chain
 raise RuntimeError("Missing "+title+" "+str(labels(root)))
def selected(title):
 return any(n.get("selected")=="true" for n in menu_node(title))
def disabled(title):
 return any(n.get("enabled")=="false" for n in menu_node(title))
def assert_pdf_dialog():
 open_reader_menu("Reflow text")
 assert selected("Off"),("PDF not original",labels(dump()))
 assert disabled("Whole document") and disabled("Current source page"),("PDF mode controls not disabled",labels(dump()))
 assert disabled("+") and disabled("−"),("PDF font buttons not disabled",labels(dump()))
 seek("Scroll speed");seek("100%")
 key("KEYCODE_DPAD_DOWN")
 root=dump()
 assert any(n.get("focused")=="true" and "SeekBar" in n.get("class","") for n in root.iter("node")),("PDF D-pad did not skip disabled controls",labels(root))
 key("KEYCODE_BACK")
def edge_log(page,direction):
 logs=shell("logcat","-d","-s","EdgeAcceptance:D")
 matches=re.findall(r"ARRIVAL page=(\d+) delta=(-?\d+) y=(-?\d+) bound=(\d+) zoom=([0-9.]+)",logs)
 assert matches,("Missing edge arrival",logs[-2000:])
 p,d,y,b,z=matches[-1]
 assert int(p)==page and int(d)==direction and int(y)==int(b)*direction and abs(float(z)-2)<.01,matches[-1]
 print("ORIGINAL_PAGE_EDGE_ARRIVAL",matches[-1],flush=True)
def check_no_pdf_conversion():
 paths=shell("run-as",PKG,"find","cache","-name","pdf-reflow.epub","-o","-name","current-page.epub").strip()
 assert not paths,("Unexpected conversion on PDF",paths)
print("DEBUG_APK_BYTES",APK.stat().st_size,flush=True)
call("install","-r",str(APK),timeout=60)
shell("appops","set","--uid",PKG,"MANAGE_EXTERNAL_STORAGE","allow")
shell("mkdir","-p","/sdcard/Download")
for fname in ("neutral-pan.pdf","neutral-page.epub","neutral-reflow.epub"):
 call("push",str(FIX/fname),"/sdcard/Download/"+fname)
start();manager_settings();toggle("Prefer built-in viewers");key("KEYCODE_BACK")
manager_settings();toggle("Classic Librera reader");key("KEYCODE_BACK");cold("ON");downloads()
open_file("neutral-reflow.epub","LibreraViewerActivity");ensure_light()
select_mode("Whole document");time.sleep(1);open_reader_menu("Reflow text")
assert selected("Whole document") and not disabled("Current source page"),("EPUB BOOK changed",labels(dump()))
key("KEYCODE_BACK");close_reader()
open_file("neutral-pan.pdf","LibreraViewerActivity");seek("100%");assert page_count()==2;check_paint("red");check_no_pdf_conversion();assert_pdf_dialog();close_reader()
open_file("neutral-reflow.epub","LibreraViewerActivity");open_reader_menu("Reflow text")
assert selected("Whole document"),("PDF changed EPUB preference",labels(dump()))
key("KEYCODE_BACK");close_reader()
open_file("neutral-page.epub","LibreraViewerActivity");ensure_light();select_mode("Current source page")
for _ in range(20):
 if cached_page_files():break
 time.sleep(.5)
assert cached_page_files(),("PAGE component did not prepare",labels(dump()))
check_paint("red");open_reader_menu("Reflow text")
assert selected("Current source page") and not disabled("Whole document"),("PAGE selection changed",labels(dump()))
key("KEYCODE_BACK");close_reader()
open_file("neutral-pan.pdf","LibreraViewerActivity");seek("100%");assert page_count()==2;check_paint("red");assert_pdf_dialog();check_no_pdf_conversion()
focus_counter();key("KEYCODE_DPAD_CENTER");seek("200%");time.sleep(.5)
shell("logcat","-c");shell("input","keyevent","KEYCODE_F9");time.sleep(3.0)
assert page_number()==1,("Held key unexpectedly advanced page",labels(dump()))
logs=shell("logcat","-d","-s","EdgeAcceptance:D")
matches=re.findall(r"PAN_RELEASE y=(-?\d+) bound=(\d+)",logs)
assert matches and int(matches[-1][0])==-int(matches[-1][1]),("Hold has not reached actual bottom",matches,logs[-1500:])
key("KEYCODE_DPAD_DOWN");time.sleep(1.5);seek("200%");assert page_number()==2;edge_log(1,1);check_paint("blue")
key("KEYCODE_DPAD_UP");time.sleep(1.5);seek("200%");assert page_number()==1;edge_log(0,-1)
key("KEYCODE_DPAD_CENTER");seek("100%");key("KEYCODE_DPAD_DOWN");assert page_number()==2
check_paint("blue");close_reader()
open_file("neutral-page.epub","LibreraViewerActivity");open_reader_menu("Reflow text")
assert selected("Current source page"),("PDF changed PAGE preference",labels(dump()))
key("KEYCODE_BACK");close_reader()
print("PDF_ORIGINAL_DISABLED_REFLOW_AND_EPUB_PREFERENCES_PASS",flush=True)
print("PAGE_COMPONENT_AND_BOOK_UI_PASS",flush=True)
print("ZOOM_EDGE_FORWARD_BACKWARD_AND_HELD_GUARD_PASS",flush=True)
