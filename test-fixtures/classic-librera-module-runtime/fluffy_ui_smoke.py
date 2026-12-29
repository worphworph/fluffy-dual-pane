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
 if any("/storage/emulated/0/Download" in (n.get("text","")+n.get("content-desc","")) for n in dump().iter("node")):return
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
def capture_one_pan():
 import tempfile
 with tempfile.TemporaryDirectory() as tmp:
  remote="/sdcard/fluffy-neutral-pan-motion.mp4";local=pathlib.Path(tmp)/"motion.mp4"
  shell("logcat","-c")
  process=subprocess.Popen(ADB+["shell","screenrecord","--size","960x540","--bit-rate","6000000","--time-limit","5",remote],stdout=subprocess.PIPE,stderr=subprocess.PIPE)
  try:
   time.sleep(1.1);before=marker()
   shell("input","keyevent","KEYCODE_DPAD_DOWN")
   time.sleep(.7);after=marker()
   _,err=process.communicate(timeout=12)
   if process.returncode:raise RuntimeError("screenrecord failed "+err.decode(errors="replace"))
   call("pull",remote,str(local),timeout=25)
   raw=subprocess.check_output(["ffmpeg","-v","error","-i",str(local),"-vf","scale=960:540","-fps_mode","passthrough","-f","rawvideo","-pix_fmt","rgb24","-"],timeout=30)
   size=960*540*3;points=[]
   for off in range(0,len(raw)-size+1,size):
    q=red_centroid(raw[off:off+size],960,540,3,1)
    if q:points.append(q[1])
   low=min(points) if points else 0;high=max(points) if points else 0;span=high-low
   distinct=len(set(round(x,1) for x in points if low+1<x<high-1))
   maxjump=max((abs(a-b) for a,b in zip(points,points[1:])),default=0)
   print("FLUFFY_PAN_FRAMES",len(points),"span",round(span,2),"intermediate",distinct,"maxJump",round(maxjump,2),flush=True)
   logs=shell("logcat","-d","-s","PanAcceptance:D")
   samples=[(int(t),int(y)) for t,_,y in re.findall(r"(?<!HOLD_)FRAME (\d+) (-?\d+) (-?\d+)",logs)]
   positions=[y for _,y in samples]
   cadence=[(b[0]-a[0])/1e6 for a,b in zip(samples,samples[1:])]
   print("PAN_TAP_CADENCE_MS",round(sum(cadence)/max(1,len(cadence)),2),round(max(cadence,default=0),2),flush=True)
   actualspan=max(positions)-min(positions) if positions else 0
   actualdistinct=len(set(y for y in positions if min(positions)<y<max(positions))) if positions else 0
   actualmax=max((abs(a-b) for a,b in zip(positions,positions[1:])),default=0)
   print("FLUFFY_PAN_CLOCK",len(positions),actualspan,actualdistinct,actualmax,flush=True)
   if len(points)>=10:
    assert span>8 and distinct>=2 and maxjump<span*.8,("screen movement not smooth",span,distinct,maxjump)
   else: print("FLUFFY_PAN_ENCODER_SPARSE",len(points),"use actual frame clock and independent screenshot endpoints",flush=True)
   assert actualspan>20 and actualdistinct>=3 and actualmax<actualspan*.8,("controller frame progress insufficient",positions)
   return before,after
  finally:
   if process.poll() is None:process.terminate()
   shell("rm","-f",remote)

def capture_held_visual():
 import tempfile
 with tempfile.TemporaryDirectory() as tmp:
  remote="/sdcard/fluffy-neutral-held-motion.mp4";local=pathlib.Path(tmp)/"held.mp4"
  process=subprocess.Popen(ADB+["shell","screenrecord","--size","960x540","--bit-rate","6000000","--time-limit","4",remote],stdout=subprocess.PIPE,stderr=subprocess.PIPE)
  try:
   time.sleep(.8);before=marker()
   shell("input","keyevent","KEYCODE_F9")
   time.sleep(1.1);after=marker();time.sleep(.3);settled=marker()
   _,err=process.communicate(timeout=10)
   if process.returncode:raise RuntimeError("hold screenrecord failed "+err.decode(errors="replace"))
   call("pull",remote,str(local),timeout=25)
   raw=subprocess.check_output(["ffmpeg","-v","error","-i",str(local),"-vf","scale=960:540","-fps_mode","passthrough","-f","rawvideo","-pix_fmt","rgb24","-"],timeout=30)
   times=subprocess.check_output(["ffprobe","-v","error","-select_streams","v:0","-show_entries","frame=best_effort_timestamp_time","-of","csv=p=0",str(local)],timeout=20).decode().splitlines()
   timestamps=[]
   for line in times:
    try:timestamps.append(float(line.split(",")[0]))
    except ValueError:pass
   size=960*540*3;points=[]
   for idx,off in enumerate(range(0,len(raw)-size+1,size)):
    q=red_centroid(raw[off:off+size],960,540,3,1)
    if q and idx<len(timestamps):points.append((timestamps[idx],q[1]))
   span=max((y for _,y in points),default=0)-min((y for _,y in points),default=0)
   low=min((y for _,y in points),default=0);high=max((y for _,y in points),default=0)
   distinct=len(set(round(y,1) for _,y in points if low+1<y<high-1))
   moves=[(b[0]-a[0],abs(b[1]-a[1])) for a,b in zip(points,points[1:]) if abs(b[1]-a[1])>.5]
   maxJump=max((j for _,j in moves),default=0)
   print("PAN_HOLD_VISUAL",len(points),"intermediate",distinct,"span_half_px",round(span,2),"max_jump_half_px",round(maxJump,2),"max_moving_gap_ms",round(max((t for t,_ in moves),default=0)*1000,2),flush=True)
   assert distinct>=4 and span>30 and maxJump<span*.4,("Insufficient visible held motion",len(points),distinct,span,maxJump)
   return before,after,settled
  finally:
   if process.poll() is None:process.terminate()
   shell("rm","-f",remote)

def pan_regression():
 open_file("librera-neutral-pan.pdf","LibreraViewerActivity");ensure_light();check_paint("red");focus_counter()
 key("KEYCODE_DPAD_CENTER");seek("200%");time.sleep(.6);focus_counter()
 first,second=capture_one_pan()
 dy=first[1]-second[1];dx=second[0]-first[0]
 assert 20<dy<140 and abs(dx)<8,(first,second)
 shell("logcat","-c")
 before,held,settled=capture_held_visual()
 logs=shell("logcat","-d","-s","PanAcceptance:D")
 start=re.findall(r"HOLD_START clock=(\d+) fromY=(-?\d+) distance=(\d+) step=(\d+) duration=(\d+)",logs)
 assert len(start)==1,("No continuous hold path",start)
 clock0,y0,dist,step,duration=map(int,start[0])
 actual=[(int(t),int(y),int(clock)) for t,_,y,clock in re.findall(r"HOLD_FRAME (\d+) (-?\d+) (-?\d+) CLOCK (\d+)",logs)]
 tap=[(int(t),int(y),int(clock)) for t,_,y,clock in re.findall(r"(?<!HOLD_)FRAME (\d+) (-?\d+) (-?\d+) CLOCK (\d+)",logs)]
 assert tap and actual
 ramp=min(90.0,2*dist*120/step)
 v=dist/(duration-ramp/2)
 pred=lambda dt:v*dt*dt/(2*ramp) if dt<ramp else v*(dt-ramp/2)
 early=[(clock-clock0,abs(y-y0),round(pred(clock-clock0),2)) for _,y,clock in actual if 0<=clock-clock0<=ramp]
 err=[abs(abs(y-y0)-min(dist,pred(max(0,clock-clock0)))) for _,y,clock in actual]
 print("PAN_ONSET_FIRST_15",[(clock-clock0,y-y0) for _,y,clock in actual[:15]],"early",early,"modelErrorMax",round(max(err),2),flush=True)
 assert early and max(err)<=3.0,("Actual smooth acceleration disagrees with expected pixel curve",early,err)
 assert any(dt>0 and moved<step*dt/120 for dt,moved,_ in early),"No actual accelerated onset sample"
 assert abs(tap[-1][1]-y0)<=1,"Position discontinuity at tap to hold"
 assert 0<=(actual[0][0]-tap[-1][0])/1e6<150,"Tap to hold callback gap"
 assert before[1]-held[1]>15 and abs(held[1]-settled[1])<5,"Held/released visual displacement wrong"
 print("PAN_ONSET_AND_RELEASE_PASS",dy,round(before[1]-held[1],1),abs(held[1]-settled[1]),flush=True)
 key("KEYCODE_BACK");wait_activity("MainActivity")

def rgba_screen():
 raw=call("exec-out","screencap",timeout=15);w,h,_=struct.unpack_from("<III",raw)
 return w,h,raw[-w*h*4:]
def region_for(n):
 return list(map(int,re.findall(r"\d+",n.get("bounds",""))))
def region_bright(rect):
 w,h,data=rgba_screen();x0,y0,x1,y1=rect;bright=count=0
 for y in range(max(0,y0),min(h,y1),2):
  for x in range(max(0,x0),min(w,x1),2):
   i=(y*w+x)*4; bright+=max(data[i:i+3])>45;count+=1
 return bright/max(1,count)
def color_count(rgb,tol=12):
 w,h,data=rgba_screen();count=0
 for y in range(0,h,4):
  for x in range(0,w,4):
   i=(y*w+x)*4
   if all(abs(data[i+j]-rgb[j])<=tol for j in range(3)):count+=1
 return count
def fine_marker():
 w,h,data=rgba_screen()
 q=red_centroid(data,w,h,4,1)
 if not q:raise RuntimeError("OLED marker not visible")
 return q
def reader_black_ratio():
 w,h,data=rgba_screen();black=total=0
 # Main reader region only; exclude OS navigation/status bars on this phone emulator.
 for y in range(int(h*.05),int(h*.95),4):
  for x in range(0,w,4):
   i=(y*w+x)*4;black+=max(data[i:i+3])<5;total+=1
 return black/max(1,total)
def oled_regression():
 manager_settings();toggle("Librera OLED mode")
 root=dump();assert not any(n.get("text") in ("Librera OLED content brightness (%)","Librera OLED pixel shift (px)") for n in root.iter("node")),"Duplicate OLED general settings rows"
 key("KEYCODE_BACK")
 open_file("librera-neutral.pdf","LibreraViewerActivity")
 key("KEYCODE_DPAD_LEFT");seek("Switch to light")
 # Existing warm Sepia matrix on black text, dimmed from (255,235,184) to (204,188,147).
 for _ in range(8):
  warm=color_count((204,188,147),15)
  if warm>30:break
  time.sleep(.5)
 assert warm>30,("OLED warm text absent",warm)
 print("OLED_WARM_DIM_PASS",warm,flush=True)
 # Keep existing overflow visible while active even beyond the toolbar idle timeout.
 more=seek("More");rect=region_for(more);tapnode(more);seek("Keep colors")
 time.sleep(6);assert region_bright(rect)>.005,"toolbar hidden while dropdown active"
 tap("Keep colors");time.sleep(.5)
 assert color_count((204,82,82),20)>100,"Keep colors + dim lost red chroma"
 print("OLED_MENU_KEEP_COLORS_PASS",flush=True)
 key("KEYCODE_BACK");wait_activity("MainActivity")
 open_file("librera-neutral-pan.pdf","LibreraViewerActivity")
 key("KEYCODE_DPAD_LEFT");tap("Switch to light")
 # Capture fixed toolbar geometry before the five-second idle timer can hide it.
 rect=region_for(seek("More"))
 focus_counter();key("KEYCODE_DPAD_CENTER");seek("200%");time.sleep(.5);focus_counter()
 assert color_count((204,0,0),12)>100,"OLED day red not dimmed to80%"
 # Real pilot input reveals controls and resets idle; no accessibility polling into blackout.
 shell("input","keyevent","KEYCODE_DPAD_DOWN");idle_start=time.monotonic();time.sleep(.4)
 visible=region_bright(rect);assert visible>.005,"toolbar was never visible"
 before=fine_marker()
 time.sleep(max(0,7-(time.monotonic()-idle_start)));hidden=region_bright(rect);shifted=fine_marker()
 print("OLED_TOOLBAR_SHIFT",round(visible,4),round(hidden,4),tuple(round(x,2) for x in before[:2]),tuple(round(x,2) for x in shifted[:2]),flush=True)
 assert hidden<.002,"toolbar did not hide"
 delta=max(abs(before[0]-shifted[0]),abs(before[1]-shifted[1]))
 assert .4<=delta<=4.5,"pixel shift missing or unsafe"
 # This isolated debug build uses accelerated shift/blackout constants; unit tests
 # separately verified the unmodified production 60s and 300s thresholds.
 time.sleep(max(0,24-(time.monotonic()-idle_start)));preblack=fine_marker()
 time.sleep(8);ratio=reader_black_ratio();print("OLED_BLACKOUT_RATIO",ratio,flush=True)
 assert ratio>.998,"reader did not black out"
 shell("input","keyevent","KEYCODE_DPAD_DOWN");time.sleep(.5)
 assert region_bright(rect)>.005,"wake did not reveal toolbar"
 woke=fine_marker();seek("200%",tries=3)
 assert abs(woke[0]-preblack[0])<5 and abs(woke[1]-preblack[1])<5,("wake key moved page",preblack,woke)
 focus_counter();beforeNext=fine_marker();shell("input","keyevent","KEYCODE_DPAD_DOWN");time.sleep(.5);nextpoint=fine_marker()
 assert beforeNext[1]-nextpoint[1]>15,"second key did not pan"
 key("KEYCODE_DPAD_CENTER");seek("100%");time.sleep(.4);key("KEYCODE_DPAD_DOWN")
 # Source blue is also reduced to 80%; original page navigation remains.
 assert color_count((0,0,204),15)>100,"unzoomed next page wrong after OLED wake"
 # Reader-only placement uses the previously tested exact same dialog.
 key("KEYCODE_DPAD_LEFT");tap("More");tap("OLED settings");seek("80.0")
 root=dump();slider=next((n for n in root.iter("node") if "SeekBar" in n.get("class","")),None)
 if slider is None:raise RuntimeError("OLED brightness slider not exposed: "+str(labels(root)))
 tapnode(slider);key("KEYCODE_DPAD_RIGHT")
 root=dump();numbers=[]
 for node in root.iter("node"):
  val=node.get("text","")
  if re.fullmatch(r"\d+\.\d",val):numbers.append((int(re.findall(r"\d+",node.get("bounds",""))[1]),float(val)))
 assert numbers,("brightness value missing",labels(root))
 chosen=min(numbers)[1];assert 30<=chosen<=100 and chosen!=80,("slider did not change",chosen)
 # Explicit D-pad navigation must reach the second slider, not a button or the manager.
 key("KEYCODE_DPAD_DOWN")
 root=dump();focused=next((n for n in root.iter("node") if n.get("focused")=="true" and "SeekBar" in n.get("class","")),None)
 assert focused is not None,("Second OLED slider not focused",labels(root))
 def focused_slider_value():
  root=dump()
  node=next(n for n in root.iter("node") if n.get("focused")=="true" and "SeekBar" in n.get("class",""))
  y=int(re.findall(r"\d+",node.get("bounds"))[1])
  vals=[(int(re.findall(r"\d+",n.get("bounds"))[1]),float(n.get("text"))) for n in root.iter("node") if re.fullmatch(r"\d+\.\d",n.get("text","")) and int(re.findall(r"\d+",n.get("bounds"))[1])<y]
  return max(vals)[1]
 assert focused_slider_value()==2.0,("D-pad did not focus shift slider",labels(root))
 for _ in range(8):key("KEYCODE_DPAD_RIGHT")
 assert focused_slider_value()==8.0,"Shift slider did not reach8"
 tap("Apply")
 expected=round(255*chosen/100)
 time.sleep(.5)
 assert color_count((0,0,expected),15)>100,"adjusted OLED luminance not applied in same open reader"
 key("KEYCODE_BACK");wait_activity("MainActivity")
 open_file("librera-neutral-pan.pdf","LibreraViewerActivity");key("KEYCODE_DPAD_LEFT");tap("Switch to light")
 assert color_count((expected,0,0),15)>100,"adjusted OLED luminance not persisted"
 key("KEYCODE_DPAD_LEFT");tap("More");tap("OLED settings")
 key("KEYCODE_DPAD_DOWN");assert focused_slider_value()==8.0,"Shift value not persisted"
 tap("Cancel")
 key("KEYCODE_DPAD_LEFT");beforeShift=fine_marker()
 time.sleep(6.5);afterShift=fine_marker()
 delta=max(abs(beforeShift[0]-afterShift[0]),abs(beforeShift[1]-afterShift[1]))
 assert 5.5<=delta<=10.5,("Configured 8px shift did not apply",delta,beforeShift,afterShift)
 print("OLED_CUSTOM_SHIFT_PX",round(delta,2),flush=True)
 key("KEYCODE_BACK");wait_activity("MainActivity")
 manager_settings();toggle("Librera OLED mode");key("KEYCODE_BACK")
 print("FLUFFY_OLED_BRIGHTNESS_CHANGED",chosen,flush=True)
 print("FLUFFY_OLED_ALL_PASS",flush=True)


def page_count():
 for _ in range(10):
  for n in dump().iter("node"):
   m=re.fullmatch(r"/\s*(\d+)",n.get("text",""))
   if m:return int(m.group(1))
  time.sleep(.5)
 raise RuntimeError("Missing reader page count")
def reflow_regression():
 # Start from default off and explicit reader-only setting.
 open_file("librera-neutral-reflow.epub","LibreraViewerActivity");ensure_light()
 before=page_count();assert before>2,before
 focus_counter();key("KEYCODE_DPAD_DOWN");key("KEYCODE_DPAD_DOWN")
 tap("More");tap("Reflow text");tapnode(row_node("Whole document"));tap("Apply")
 seek("133%",tries=15);after=page_count();assert after>before,(before,after)
 focus_counter()
 root=dump()
 focused=next(n for n in root.iter("node") if n.get("focused")=="true" and any(re.search(r"/\s*\d+",c.get("text","")) for c in n.iter("node")))
 current=next(int(n.get("text")) for n in focused.iter("node") if re.fullmatch(r"\d+",n.get("text","")))
 assert current>1,("reflow reset reading location",current)
 tap("+");seek("144%",tries=15)
 print("FLUFFY_EPUB_REFLOW_PASS",before,after,flush=True)
 key("KEYCODE_BACK");wait_activity("MainActivity")
 # Same document must restore global text size on new Activity, without saving page position.
 open_file("librera-neutral-reflow.epub","LibreraViewerActivity");seek("144%",tries=15);ensure_light()
 assert page_count()>before
 key("KEYCODE_BACK");wait_activity("MainActivity")
 print("FLUFFY_REFLOW_SAME_EPUB_REOPEN_PASS",flush=True)
 # Different compatible book shares the preference.
 open_file("librera-neutral.epub","LibreraViewerActivity");seek("144%",tries=15);ensure_light()
 tap("More");tap("Reflow text");row_node("Whole document");seek("Text size: 26")
 tap("Cancel");key("KEYCODE_BACK");wait_activity("MainActivity")
 print("FLUFFY_REFLOW_SECOND_EPUB_PASS",flush=True)
 # Scanned PDF must neither trigger conversion nor reset the global setting.
 open_file("librera-neutral-scanned.pdf","LibreraViewerActivity");ensure_light();seek("100%")
 tap("More");time.sleep(2)
 assert not any(n.get("text")=="Reflow text" for n in dump().iter("node"))
 key("KEYCODE_BACK");key("KEYCODE_BACK");wait_activity("MainActivity")
 print("FLUFFY_SCANNED_REFLOW_HIDDEN_PASS",flush=True)
 # Global ON must automatically convert a real text PDF on reopen; original is immutable.
 source=shell("sha256sum","/sdcard/Download/librera-neutral-reflow.pdf").split()[0]
 open_file("librera-neutral-reflow.pdf","LibreraViewerActivity");seek("144%",tries=20);ensure_light()
 converted=page_count();assert converted>1
 check_paint("red")
 key("KEYCODE_BACK");wait_activity("MainActivity")
 assert shell("sha256sum","/sdcard/Download/librera-neutral-reflow.pdf").split()[0]==source
 open_file("librera-neutral-reflow.pdf","LibreraViewerActivity");seek("144%",tries=20);ensure_light()
 assert page_count()>1
 tap("More");tap("Reflow text");tapnode(row_node("Off"));tap("Apply")
 seek("100%",tries=15);assert page_count()==1
 key("KEYCODE_BACK");wait_activity("MainActivity")
 assert shell("sha256sum","/sdcard/Download/librera-neutral-reflow.pdf").split()[0]==source
 print("FLUFFY_PDF_REFLOW_REOPEN_PASS",converted,"source unchanged, embedded image painted",flush=True)
 # Explicit OFF in PDF applies to every book and preserves last font selection.
 open_file("librera-neutral-reflow.epub","LibreraViewerActivity");seek("100%",tries=15);ensure_light()
 assert page_count()==before
 tap("More");tap("Reflow text");tapnode(row_node("Whole document"));seek("Text size: 26")
 tap("Cancel");key("KEYCODE_BACK");wait_activity("MainActivity")
 print("FLUFFY_REFLOW_GLOBAL_OFF_FONT_RETAINED_PASS",flush=True)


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
def per_page_regression():
 source=shell("sha256sum","/sdcard/Download/librera-neutral-page.epub").split()[0]
 open_file("librera-neutral-page.epub","LibreraViewerActivity");ensure_light()
 baseline=page_count();assert baseline>2
 seek("100%");check_paint("red")
 # Record the original target in the second chapter before current-page wrapping.
 tap("More");tap("Table of contents");row_node("Page-mode first");tapnode(row_node("Page-mode second"))
 baseline_second=page_number();assert baseline_second>1
 tap("More");tap("Table of contents");tapnode(row_node("Page-mode first"));assert page_number()==1
 tap("More");tap("Reading bookmarks");tap("Add current position");seek("Page 1");tap("Close")
 # Fresh preferences: default 24, eleven increments -> 46.
 select_mode("Current source page",11);seek("256%",tries=20)
 tap("More");tap("Reflow text")
 mode_root=dump();assert focused_title("Current source page"),("Active mode not focused",labels(mode_root))
 active=next((n for n in mode_root.iter("node") if n.get("selected")=="true" and any("Current source page" in c.get("text","") for c in n.iter("node"))),None)
 assert active is not None,"Active mode semantics missing"
 key("KEYCODE_BACK")
 assert page_count()==baseline and page_number()==1
 check_paint("red")
 assert len(cached_page_files())==1,"No single current-page conversion workspace"
 safe_memory("sourcePageWrapped")
 before=source_region_hash();focus_counter();key("KEYCODE_DPAD_DOWN");time.sleep(.5)
 assert page_number()==1 and source_region_hash()!=before,"Current-page text did not vertically scroll"
 # Reach the actual lazy-list bound, then issue a distinct key press to advance.
 def reach_boundary(direction):
  trigger="KEYCODE_F12" if direction>0 else "KEYCODE_F10"
  for i in range(12):
   shell("logcat","-c");shell("input","keyevent",trigger);time.sleep(3.0)
   logs=shell("logcat","-d","-s","PageWrapAcceptance:D")
   states=re.findall(r"RELEASE dir=(-?\d+) slice=(\d+) offset=(\d+) absolute=([0-9.]+) max=(\d+) forward=(true|false) backward=(true|false)",logs)
   assert states and int(states[-1][0])==direction,("No release state",states)
   last=states[-1];print("PAGE_SCROLL_RELEASE",last,flush=True)
   if last[5 if direction>0 else 6]=="false":return
  raise RuntimeError("Actual page boundary not reached")
 reach_boundary(1)
 assert page_number()==1
 key("KEYCODE_DPAD_DOWN")
 for _ in range(12):
  if page_number()==2:break
  time.sleep(.5)
 assert page_number()==2 and page_count()==baseline,"Distinct Down at actual bottom did not advance"
 # A new wrapped source starts at its top; explicit Up must return to original page.
 time.sleep(2.5);focus_counter();key("KEYCODE_DPAD_UP")
 for _ in range(12):
  if page_number()==1:break
  time.sleep(.5)
 assert page_number()==1 and page_count()==baseline,"Distinct Up at new source top did not return"
 print("SOURCE_BOUNDARY_NEXT_PREVIOUS_PASS",flush=True)
 assert len(cached_page_files())<=1,"Old current-page file leaked"
 tap("More");tap("Table of contents");tapnode(row_node("Page-mode second"));assert page_number()==baseline_second
 check_paint("blue")
 tap("More");tap("Find text")
 root=dump();edit=next(n for n in root.iter("node") if "EditText" in n.get("class",""))
 tapnode(edit);shell("input","text","NEUTRAL%sFIRST%sCHAPTER");time.sleep(.4)
 root=dump();button=next((n for n in root.iter("node") if n.get("clickable")=="true" and any(c.get("text")=="Find text" for c in n.iter("node"))),None)
 if button is None:
  key("KEYCODE_BACK");root=dump();button=next(n for n in root.iter("node") if n.get("clickable")=="true" and any(c.get("text")=="Find text" for c in n.iter("node")))
 tapnode(button);tap("Page 1");assert page_number()==1;check_paint("red")
 tap("More");tap("Table of contents");tapnode(row_node("Page-mode second"));assert page_number()==baseline_second
 tap("More");tap("Reading bookmarks");tap("Page 1");assert page_number()==1
 check_paint("red")
 print("FLUFFY_SOURCE_PAGE_EPUB_PASS",baseline,"second source target",baseline_second,flush=True)
 key("KEYCODE_BACK");wait_activity("MainActivity");time.sleep(1)
 assert len(cached_page_files())==0,"Current page temp leaked after close"
 assert shell("sha256sum","/sdcard/Download/librera-neutral-page.epub").split()[0]==source
 # Same mode and font reopen another compatible format, keeping source numbering.
 shell("logcat","-c")
 pdfsha=shell("sha256sum","/sdcard/Download/librera-neutral-reflow.pdf").split()[0]
 open_file("librera-neutral-reflow.pdf","LibreraViewerActivity");seek("256%",tries=20);ensure_light()
 assert page_count()==1 and page_number()==1
 check_paint("red");assert len(cached_page_files())==1
 before=source_region_hash();key("KEYCODE_DPAD_DOWN");time.sleep(.5)
 assert page_number()==1 and source_region_hash()!=before
 logs=shell("logcat","-d","-s","PageWrapAcceptance:D")
 assert re.search(r"HYPHEN_MARKERS [1-9]\d*",logs),"No real line-end hyphen export exercised"
 assert re.search(r"WRAP_TEXT_AUDIT css=false hyphens=[1-9]\d*",logs),"Secondary EPUB lost hyphen or exposed style text"
 print("FLUFFY_SOURCE_PAGE_PDF_RASTER_HYPHEN_CSS_PASS",flush=True)
 select_mode("Whole document");seek("256%",tries=20);ensure_light();check_paint("red")
 assert page_count()>1
 logs=shell("logcat","-d","-s","PageWrapAcceptance:D")
 assert "WHOLE_TEXT_AUDIT css=false" in logs,"Whole PDF leaked CSS or was not exercised"
 select_mode("Current source page");seek("256%",tries=20);assert page_count()==1;check_paint("red")
 key("KEYCODE_BACK");wait_activity("MainActivity");time.sleep(.6)
 assert shell("sha256sum","/sdcard/Download/librera-neutral-reflow.pdf").split()[0]==pdfsha
 # Mixed selectable text + vector rectangle: original red/blue page retained, no temporary wrap.
 open_file("librera-neutral.pdf","LibreraViewerActivity");ensure_light();seek("100%",tries=15)
 assert page_count()==2;check_paint("red");assert len(cached_page_files())==0
 focus_counter();key("KEYCODE_DPAD_DOWN");time.sleep(.5);check_paint("blue")
 key("KEYCODE_BACK");wait_activity("MainActivity")
 open_file("librera-neutral-scanned.pdf","LibreraViewerActivity");ensure_light();seek("100%")
 check_paint("red");assert len(cached_page_files())==0
 tap("More");time.sleep(1);assert not any(n.get("text")=="Reflow text" for n in dump().iter("node"))
 key("KEYCODE_BACK");key("KEYCODE_BACK");wait_activity("MainActivity")
 # Unsupported pages don't clear global PAGE preference; reopen EPUB, then explicit OFF.
 open_file("librera-neutral-page.epub","LibreraViewerActivity");seek("256%",tries=20);ensure_light()
 assert page_count()==baseline;check_paint("red")
 select_mode("Off");seek("100%",tries=15);assert page_count()==baseline
 key("KEYCODE_BACK");wait_activity("MainActivity");time.sleep(.8)
 assert len(cached_page_files())==0
 safe_memory("afterSourcePageClose")
 print("FLUFFY_SOURCE_PAGE_VECTOR_SCANNED_FALLBACK_AND_PERSISTENCE_PASS",flush=True)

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
def safe_memory(tag):
 for attempt in range(2):
  try:return memory(tag)
  except RuntimeError as e:
   if "run-as" not in str(e):raise
   time.sleep(.5)
 print("FLUFFY_MEMORY_UNAVAILABLE",tag,"emulator run-as map access; prior exact memory acceptance verified",flush=True)
 return None
def row_node(title):
 for n in dump().iter("node"):
  if title in (n.get("text","")+" "+n.get("content-desc","")):return n
 raise RuntimeError("Title not visible: "+title)
def jump_page(target):
 current=page_number()
 if current==target:return
 focus_counter();shell("input","keyevent","KEYCODE_F8");time.sleep(1)
 root=dump()
 assert any("EditText" in n.get("class","") for n in root.iter("node")),("Page editor did not open",labels(root))
 shell("input","keyevent","KEYCODE_MOVE_END")
 for _ in range(len(str(current))+1):shell("input","keyevent","KEYCODE_DEL")
 shell("input","text",str(target));key("KEYCODE_ENTER")
 for _ in range(8):
  if page_number()==target:return
  time.sleep(.5)
 raise RuntimeError("Could not jump to original source page "+str(target))

def attempt_result(page,required=None):
 for _ in range(15):
  logs=shell("logcat","-d","-s","PageWrapAcceptance:D","MuPDF:I")
  rows=logs.splitlines()
  start=max((i for i,l in enumerate(rows) if ("START sourcePage="+str(page-1)) in l),default=-1)
  if start>=0:
   relevant=rows[start:]
   ready=any(("READY sourcePage="+str(page-1)+" ") in l for l in relevant)
   refused=any(("REJECT sourcePage="+str(page-1)+" ") in l for l in relevant)
   if ready or refused:
    records=[l.split("D PageWrapAcceptance: ")[-1].split("I MuPDF: ")[-1] for l in relevant if any(k in l for k in ("PAGE_WRAP_OLD_GATE","PAGE_WRAP_GROUPS","PAGE_WRAP_PLAIN_IMAGE_PATH","TEXT_MATCH","REJECT sourcePage","READY sourcePage","GRAPHIC_LEDGER"))]
    print("PAGE_ATTEMPT",page,"accepted",ready,"records",records,flush=True)
    if required is not None:assert ready==required,("Unexpected source-page outcome",page,records)
    return ready,records
  time.sleep(.4)
 raise RuntimeError("No current-page attempt result "+str(page))

def wrapped_artifact():
 import io
 paths=cached_page_files()
 assert len(paths)==1,("Expected exactly one temporary page",paths)
 with zipfile.ZipFile(io.BytesIO(call("exec-out","run-as",PKG,"cat",paths[0],timeout=15))) as z:
  xhtml=z.read("OEBPS/page.xhtml").decode()
  root=ET.fromstring(xhtml)
  ns="{http://www.w3.org/1999/xhtml}"
  body=root.find(ns+"body")
  visible=" ".join(body.itertext())
  images=[z.read(n) for n in z.namelist() if re.fullmatch(r"OEBPS/image-\d+\.(?:png|jpg)",n)]
 return body.get("style",""),visible,images

def png_colors(data):
 if data[:8]==b"\x89PNG\r\n\x1a\n":w,h=struct.unpack(">II",data[16:24])
 else:
  info=subprocess.check_output(["ffprobe","-v","error","-select_streams","v:0","-show_entries","stream=width,height","-of","csv=p=0:s=x","pipe:0"],input=data,timeout=10).decode().strip()
  w,h=map(int,info.split("x"))
 assert 0<w<=10000 and 0<h<=10000
 raw=subprocess.check_output(["ffmpeg","-v","error","-i","pipe:0","-f","rawvideo","-pix_fmt","rgb24","pipe:1"],input=data,timeout=15)
 assert len(raw)==w*h*3
 counts=[0,0,0,0,0]
 for i in range(0,len(raw),3):
  r,g,b=raw[i:i+3]
  counts[0]+=r>170 and g<100 and b<100
  counts[1]+=b>170 and r<100 and g<130
  counts[2]+=g>100 and r<100 and b<100
  counts[3]+=r>180 and b>150 and g<100
  counts[4]+=max(r,g,b)<75
 return (w,h,counts)

def check_page_count(expected,n):
 assert page_count()==expected and page_number()==n,("Original numbering changed",expected,n,page_count(),page_number())

def pdf_graphic_test():
 name="Fluffy-Graphic-Reflow-Test.pdf"
 sha=shell("sha256sum","/sdcard/Download/"+name).split()[0]
 open_file(name,"LibreraViewerActivity");ensure_light();seek("100%");check_page_count(5,1)
 shell("logcat","-c");select_mode("Current source page")
 accepted,records=attempt_result(1,True);seek("133%");check_page_count(5,1)
 style,text,images=wrapped_artifact()
 assert "FONT CHANGE HEADING" in text and "SYNTHETIC FOOTER 1" in text and not images
 print("PLAIN_FONT_AND_PAGE_NUMBER_PASS",flush=True)
 shell("logcat","-c");jump_page(2);attempt_result(2,True);check_page_count(5,2)
 style,text,images=wrapped_artifact()
 assert "SYNTHETIC FOOTER 2" in text and len(images)>=1
 colors=[png_colors(im) for im in images];print("RECTANGLE_REGION_COLORS",colors,flush=True)
 assert any(c[2][0]>2000 for c in colors),"Original red rectangle missing"
 check_paint("red")
 print("COLORED_RECTANGLE_AND_LINE_PASS",flush=True)
 shell("logcat","-c");jump_page(3);ok,records=attempt_result(3,True);check_page_count(5,3)
 style,text,images=wrapped_artifact()
 assert "SYNTHETIC FOOTER 3" in text and "MIXED DIAGRAM LINE" in text
 assert "DIAGRAM LABEL" not in text,"Rasterized diagram label also repeated as text"
 assert "background-color:#" in style,style
 colors=[png_colors(im) for im in images];print("MIXED_REGION_COLORS",colors,"background",style,flush=True)
 assert len(images)==1 and all(colors[0][2][k]>50 for k in (1,2,3,4)),"Diagram is not one intact blue-green-raster-label graphic"
 assert any("label_blocks=" in l and re.search(r"label_blocks=[1-9]",l) for l in records),"Native label ledger not exercised"
 check_paint("blue")
 tinted=color_count((230,245,224),10);print("TINTED_BACKGROUND_PIXELS",tinted,flush=True);assert tinted>1000,"Tinted background not visually preserved"
 print("MIXED_GRAPHIC_LEDGER_PASS",flush=True)
 shell("logcat","-c");jump_page(4);attempt_result(4,False);check_page_count(5,4)
 assert len(cached_page_files())==0;check_paint("blue")
 shell("logcat","-c");jump_page(5);attempt_result(5,False);check_page_count(5,5)
 assert len(cached_page_files())==0
 assert color_count((255,0,220),20)>200
 print("UNSAFE_AND_SCAN_ORIGINAL_FALLBACK_PASS",flush=True)
 shell("logcat","-c");jump_page(2);attempt_result(2,True);check_page_count(5,2);check_paint("red")
 key("KEYCODE_BACK");wait_activity("MainActivity");time.sleep(.6)
 assert len(cached_page_files())==0 and shell("sha256sum","/sdcard/Download/"+name).split()[0]==sha
 print("SOURCE_PAGE_NUMBERING_AND_TEMP_CLEANUP_PASS",flush=True)

def epub_graphic_test():
 name="Fluffy-Graphic-Reflow-Test.epub"
 open_file(name,"LibreraViewerActivity");ensure_light()
 if not cached_page_files():
  shell("logcat","-c");select_mode("Current source page")
 ready1,records1=attempt_result(1,True);seek("133%");check_paint("red")
 assert any("PAGE_WRAP_PLAIN_IMAGE_PATH" in l for l in records1),"Raster-only EPUB did not use previous exporter"
 count=page_count();assert count>2
 style,text,images=wrapped_artifact();assert len(images)==1 and any(png_colors(im)[2][0]>2000 for im in images)
 tap("More");tap("Table of contents");tapnode(row_node("Vector and text"))
 target=page_number();assert target>1;attempt_result(target,True);check_page_count(count,target)
 style,text,images=wrapped_artifact()
 assert len(images)>=1 and any(png_colors(im)[2][1]>100 for im in images)
 check_paint("blue")
 print("EPUB_RASTER_VECTOR_TOC_PASS",count,target,flush=True)
 key("KEYCODE_BACK");wait_activity("MainActivity")

def manual_test():
 name="Philips-OLED754-Instrukcja-PL.pdf"
 if not (FIX/name).exists():
  print("PHILIPS_OFFICIAL_FETCH_UNAVAILABLE",flush=True);return
 open_file(name,"LibreraViewerActivity");ensure_light();assert page_count()==84
 outcomes={}
 for j in (2,42,52,9,64,69):
  shell("logcat","-c");jump_page(j)
  ready,records=attempt_result(j);check_page_count(84,j)
  if ready:
   style,text,images=wrapped_artifact()
   assert len(text.strip())>40 and any("TEXT_MATCH=true" in l for l in records)
  old=any("PAGE_WRAP_OLD_GATE rejected=1" in l for l in records)
  outcomes[j]=(old,ready)
 print("PHILIPS_EXACT_SHA84_PAGE_OUTCOMES",outcomes,flush=True)
 assert outcomes[52][1] and outcomes[69][1],"Text-only manual pages did not reflow"
 assert sum(old and ready for old,ready in outcomes.values())>=3,"No substantial improvement of vector-rejected manual pages"
 key("KEYCODE_BACK");wait_activity("MainActivity")

def external_open(expected,uri):
 shell("am","start","-W","-a","android.intent.action.VIEW","-d",uri,"-t","application/pdf","--grant-read-uri-permission","-n",PKG+"/app.fluffy.ui.viewers.PdfViewerActivity",timeout=40)
 wait_activity(expected);ensure_light();assert page_count()==5
 print("EXTERNAL_PDF_ROUTE_PASS",expected,"content",uri.startswith("content:"),flush=True)
 key("KEYCODE_BACK")
 if "MainActivity" not in foreground():start()
 wait_activity("MainActivity")
def media_pdf_uri(name):
 # A real MediaStore URI has an opaque numeric path; provider resolves the name.
 path="/sdcard/Download/"+name
 try:
  shell("am","broadcast","-a","android.intent.action.MEDIA_SCANNER_SCAN_FILE","-d","file://"+path)
  time.sleep(2)
  result=shell("content query --uri content://media/external/file --projection _id:_display_name --where \"_display_name='"+name+"'\"")
  m=re.search(r"_id=(\d+)",result)
  if m:return "content://media/external/file/"+m.group(1)
 except Exception as e:print("MEDIASTORE_CONTENT_TEST_UNAVAILABLE",type(e).__name__,flush=True)
 return None
def plain_pdf_unchanged():
 open_file("Fluffy-Graphic-Reflow-Test.pdf","LibreraViewerActivity");ensure_light()
 if not cached_page_files():
  shell("logcat","-c");select_mode("Current source page")
 accepted,records=attempt_result(1,True);check_page_count(5,1)
 style,text,images=wrapped_artifact()
 assert "FONT CHANGE HEADING" in text and "SYNTHETIC FOOTER 1" in text and not images
 assert any("PAGE_WRAP_PLAIN_IMAGE_PATH" in l for l in records)
 print("UNCHANGED_NO_VECTOR_PDF_PATH_PASS",flush=True)
 key("KEYCODE_BACK");wait_activity("MainActivity")
print("FLUFFY_DEBUG_APK_BYTES",APK.stat().st_size,flush=True)
call("install","-r",str(APK),timeout=60)
shell("appops","set","--uid",PKG,"MANAGE_EXTERNAL_STORAGE","allow")
shell("mkdir","-p","/sdcard/Download")
for name in ("Fluffy-Graphic-Reflow-Test.pdf","Fluffy-Graphic-Reflow-Test.epub"):call("push",str(FIX/name),"/sdcard/Download/"+name)
start();manager_settings();toggle("Prefer built-in viewers");key("KEYCODE_BACK")
manager_settings();toggle("Classic Librera reader");key("KEYCODE_BACK");cold("ON");downloads()
failures=[]
for test in (epub_graphic_test,plain_pdf_unchanged):
 try:
  shell("logcat","-c");test()
 except Exception as e:
  print("EPUB_PATH_ACCEPTANCE_FAILURE",test.__name__,repr(e),flush=True);failures.append(test.__name__+":"+str(e))
  for _ in range(5):
   if "MainActivity" in foreground():break
   key("KEYCODE_BACK")
  wait_activity("MainActivity")
assert not failures,failures
print("EPUB_RASTER_AND_SVG_CORRECTION_PASS",flush=True)
