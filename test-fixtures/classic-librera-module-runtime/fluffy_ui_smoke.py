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

def show_speed(expected,change=None):
 open_reader_menu("Reflow text")
 seek("Scroll speed");seek(str(expected)+"%")
 for _ in range(8):
  root=dump()
  slider=next((n for n in root.iter("node") if "SeekBar" in n.get("class","") and n.get("focused")=="true"),None)
  if slider is not None:break
  key("KEYCODE_DPAD_DOWN")
 else:raise RuntimeError("D-pad cannot focus speed slider: "+str(labels(dump())))
 bounds=region_for(slider)
 print("SCROLL_SLIDER_DPAD_BOUNDS",bounds,"value",expected,flush=True)
 assert bounds[3]-bounds[1]<=100,("Speed slider not compact",bounds)
 if change is not None:
  delta=(change-expected)//25
  for _ in range(abs(delta)):key("KEYCODE_DPAD_RIGHT" if delta>0 else "KEYCODE_DPAD_LEFT")
  seek(str(change)+"%")
  print("SCROLL_SLIDER_DPAD_VALUE",expected,change,flush=True)
 key("KEYCODE_BACK")
def read_hold(expected,page_mode):
 logs=shell("logcat","-d","-s","PanAcceptance:D")
 starts=re.findall(r"HOLD_START clock=(\d+) fromY=(-?\d+) distance=(\d+) step=(\d+) duration=(\d+) speed=(\d+)",logs)
 assert len(starts)==1,("No single uninterrupted hold",starts)
 clock0,y0,distance,step,duration,speed=map(int,starts[0])
 assert speed==expected
 frames=[(int(t),int(y),int(clock)) for t,_,y,clock in re.findall(r"HOLD_FRAME (\d+) (-?\d+) (-?\d+) CLOCK (\d+)",logs)]
 steady=[(clock,y) for _,y,clock in frames if clock-clock0>=100 and abs(y-y0)<distance-1]
 speeds=[abs(b[1]-a[1])/(b[0]-a[0]) for a,b in zip(steady,steady[1:]) if b[0]>a[0]]
 assert len(speeds)>=2,("Insufficient steady motion",starts,frames)
 import statistics
 median=statistics.median(speeds)
 goal=step/(12000/expected)
 print("ACTUAL_HOLD_SPEED","PAGE" if page_mode else "FIXED",expected,"px/ms",round(median,3),"target",round(goal,3),"samples",len(speeds),flush=True)
 assert abs(median-goal)<=max(.07,goal*.18),(median,goal)
 if page_mode:
  actual=[(int(t),float(v)) for t,v in re.findall(r"PAGE_SPEED_POSITION (\d+) ([0-9.]+)",logs)]
  assert len(actual)>3 and actual[-1][1]-actual[0][1]>20,("No actual lazy viewport movement",actual)
  current=[(clock,v) for clock,v in actual if clock-clock0>=100]
  speeds2=[(b[1]-a[1])/(b[0]-a[0]) for a,b in zip(current,current[1:]) if b[0]>a[0] and b[1]>a[1]]
  assert len(speeds2)>=2,("No actual steady source-page motion",actual)
  visible=statistics.median(speeds2)
  print("ACTUAL_PAGE_VIEWPORT_SPEED",expected,round(visible,3),flush=True)
  assert abs(visible-goal)<=max(.1,goal*.25),(visible,goal)
  return visible
 return median

def fixed_measure(percent):
 focus_counter();key("KEYCODE_DPAD_CENTER");seek("200%");time.sleep(.5);focus_counter()
 before=marker();key("KEYCODE_DPAD_DOWN");time.sleep(.5);after=marker()
 displacement=before[1]-after[1];assert 20<displacement<140
 shell("logcat","-c");before=marker();shell("input","keyevent","KEYCODE_F9");time.sleep(1)
 after=marker();time.sleep(.25);settled=marker()
 assert before[1]-after[1]>25 and abs(after[1]-settled[1])<5
 return displacement,read_hold(percent,False)

def page_measure(percent):
 focus_counter();assert page_number()==1
 shell("logcat","-c");shell("input","keyevent","KEYCODE_F9");time.sleep(1)
 assert page_number()==1
 return read_hold(percent,True)

def close_reader():
 key("KEYCODE_BACK");wait_activity("MainActivity");time.sleep(.4)
print("SPEED_DEBUG_APK_BYTES",APK.stat().st_size,flush=True)
call("install","-r",str(APK),timeout=60)
shell("appops","set","--uid",PKG,"MANAGE_EXTERNAL_STORAGE","allow")
shell("mkdir","-p","/sdcard/Download")
for fname in ("neutral-pan.pdf","Fluffy-Graphic-Reflow-Test.pdf"):call("push",str(FIX/fname),"/sdcard/Download/"+fname)
start();manager_settings();toggle("Prefer built-in viewers");key("KEYCODE_BACK")
manager_settings();toggle("Classic Librera reader");key("KEYCODE_BACK");cold("ON");downloads()
open_file("neutral-pan.pdf","LibreraViewerActivity");ensure_light();show_speed(100)
tap100,vel100=fixed_measure(100);close_reader()
open_file("neutral-pan.pdf","LibreraViewerActivity");ensure_light();show_speed(100,200)
tap200,vel200=fixed_measure(200);close_reader()
assert abs(tap100-tap200)<4,("Tap displacement changed",tap100,tap200)
assert 1.75<vel200/vel100<2.25,("Fixed hold speed ratio",vel100,vel200)
print("FIXED_100_200_SPEED_PASS","ratio",round(vel200/vel100,2),"same tap",tap100,tap200,flush=True)
open_file("neutral-pan.pdf","LibreraViewerActivity");ensure_light();show_speed(200,100);close_reader()
open_file("Fluffy-Graphic-Reflow-Test.pdf","LibreraViewerActivity");ensure_light();select_mode("Current source page")
seek("133%");show_speed(100);p100=page_measure(100);close_reader()
open_file("Fluffy-Graphic-Reflow-Test.pdf","LibreraViewerActivity");seek("133%");ensure_light();show_speed(100,200)
p200=page_measure(200);close_reader()
assert 1.65<p200/p100<2.35,("PAGE actual speed ratio",p100,p200)
open_file("Fluffy-Graphic-Reflow-Test.pdf","LibreraViewerActivity");seek("133%");ensure_light();show_speed(200);close_reader()
print("PAGE_100_200_SPEED_PASS","ratio",round(p200/p100,2),flush=True)
print("LIBRERA_SCROLL_SPEED_PERSISTENCE_AND_DPAD_PASS",flush=True)
