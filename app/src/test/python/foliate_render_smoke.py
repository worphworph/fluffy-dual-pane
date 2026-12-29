#!/usr/bin/env python3
"""Real-browser smoke for the integrated reader; neutral generated EPUB only."""
import base64, io, json, mimetypes, pathlib, socket, struct, subprocess, threading, time
import urllib.parse, urllib.request, zipfile, zlib
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

ASSETS = pathlib.Path("app/src/main/assets/integrated-reader").resolve()
CSP = "default-src 'none'; script-src 'self'; style-src 'self' 'unsafe-inline' blob:; img-src 'self' blob: data:; font-src 'self' blob: data:; media-src 'self' blob: data:; frame-src blob:; connect-src 'self'; object-src 'none'; base-uri 'none'; form-action 'none'"
def fixture():
    buf = io.BytesIO()
    with zipfile.ZipFile(buf, "w") as z:
        z.writestr("mimetype", "application/epub+zip", compress_type=zipfile.ZIP_STORED)
        z.writestr("META-INF/container.xml", '<?xml version="1.0"?><container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container"><rootfiles><rootfile full-path="OEBPS/book.opf" media-type="application/oebps-package+xml"/></rootfiles></container>')
        z.writestr("OEBPS/book.opf", '''<?xml version="1.0"?><package xmlns="http://www.idpf.org/2007/opf" version="3.0" unique-identifier="id"><metadata xmlns:dc="http://purl.org/dc/elements/1.1/"><dc:identifier id="id">neutral-test</dc:identifier><dc:title>Neutral test</dc:title><dc:language>en</dc:language><meta property="dcterms:modified">2026-12-28T00:00:00Z</meta></metadata><manifest><item id="nav" href="nav.xhtml" media-type="application/xhtml+xml" properties="nav"/><item id="c1" href="chapter1.xhtml" media-type="application/xhtml+xml"/><item id="c2" href="chapter2.xhtml" media-type="application/xhtml+xml"/></manifest><spine><itemref idref="c1"/><itemref idref="c2"/></spine></package>''')
        z.writestr("OEBPS/nav.xhtml", '''<html xmlns="http://www.w3.org/1999/xhtml" xmlns:epub="http://www.idpf.org/2007/ops"><head><title>Contents</title></head><body><nav epub:type="toc"><ol><li><a href="chapter1.xhtml">Neutral chapter 1</a></li><li><a href="chapter2.xhtml">Neutral chapter 2</a></li></ol></nav></body></html>''')
        for i, color in [(1,"#ff0000"),(2,"#0000ff")]:
            z.writestr(f"OEBPS/chapter{i}.xhtml", f'''<html xmlns="http://www.w3.org/1999/xhtml"><head><title>Neutral chapter {i}</title></head><body><h1>Neutral EPUB rendering fixture {i}</h1><div style="width:120px;height:40px;background:{color}">Marker</div><p>Alpha beta gamma delta. Generated test text only.</p></body></html>''')
    return buf.getvalue()
BOOK=fixture()
class Handler(BaseHTTPRequestHandler):
    def do_GET(self):
        p=urllib.parse.urlsplit(self.path)
        if p.path.startswith("/static/"):
            path=(ASSETS / p.path[len("/static/"):]).resolve()
            if not path.is_relative_to(ASSETS) or not path.is_file():
                self.send_error(404); return
            data=path.read_bytes()
            typ="text/javascript" if path.suffix==".js" else mimetypes.guess_type(path.name)[0] or "application/octet-stream"
            static=True
        elif p.path=="/slice":
            q=urllib.parse.parse_qs(p.query)
            start,end=int(q["start"][0]),int(q["end"][0])
            if not 0<=start<=end<=len(BOOK):
                self.send_error(416); return
            data=BOOK[start:end]; typ="application/octet-stream"; static=False
        else:
            self.send_error(404); return
        self.send_response(200)
        self.send_header("Content-Type",typ)
        self.send_header("Content-Length",str(len(data)))
        self.send_header("Cache-Control","no-store")
        if static:
            self.send_header("Content-Security-Policy",CSP)
            self.send_header("X-Content-Type-Options","nosniff")
        self.end_headers()
        self.wfile.write(data)
    def log_message(self,*args): pass

def free_port():
    with socket.socket() as s:
        s.bind(("127.0.0.1",0))
        return s.getsockname()[1]
def webdriver(base, method, path, payload=None):
    data=None if payload is None else json.dumps(payload).encode()
    req=urllib.request.Request(base+path, data=data, method=method, headers={"Content-Type":"application/json"})
    with urllib.request.urlopen(req,timeout=55) as r:
        return json.load(r)["value"]
def pixels(png):
    """Count high-saturation red and blue pixels in actual browser screenshot."""
    p=8; compressed=[]
    while p<len(png):
        n=struct.unpack(">I",png[p:p+4])[0]; kind=png[p+4:p+8]; data=png[p+8:p+8+n]; p+=12+n
        if kind==b"IHDR":
            w,h,depth,ctype,_,_,interlaced=struct.unpack(">IIBBBBB",data)
        elif kind==b"IDAT": compressed.append(data)
        elif kind==b"IEND": break
    assert depth==8 and ctype in (2,6) and interlaced==0,(depth,ctype,interlaced)
    bpp=3 if ctype==2 else 4; stride=w*bpp; previous=bytearray(stride); raw=zlib.decompress(b"".join(compressed)); red=blue=green=sepia_red=preserve_red=preserve_blue=0
    def paeth(a,b,c):
        q=a+b-c; da=abs(q-a); db=abs(q-b); dc=abs(q-c)
        return a if da<=db and da<=dc else b if db<=dc else c
    off=0
    for _ in range(h):
        f=raw[off]; row=bytearray(raw[off+1:off+1+stride]); off+=stride+1
        if f:
            for i in range(stride):
                a=row[i-bpp] if i>=bpp else 0; b=previous[i]; c=previous[i-bpp] if i>=bpp else 0
                pred=a if f==1 else b if f==2 else (a+b)//2 if f==3 else paeth(a,b,c)
                row[i]=(row[i]+pred)&255
        for i in range(0,stride,bpp):
            r,g,b=row[i:i+3]
            red += r>220 and g<40 and b<40
            blue += b>220 and r<40 and g<40
            green += r<30 and 160<g<235 and 110<b<190
            sepia_red += abs(r-179)<=5 and abs(g-164)<=5 and abs(b-129)<=5
            preserve_red += r>=248 and abs(g-103)<=6 and abs(b-103)<=6
            preserve_blue += abs(r-197)<=6 and abs(g-197)<=6 and b>=248
        previous=row
    return {"width":w,"height":h,"red":red,"blue":blue,"green":green,"sepia_red":sepia_red,"preserve_red":preserve_red,"preserve_blue":preserve_blue}

def main():
    server=ThreadingHTTPServer(("127.0.0.1",0),Handler)
    threading.Thread(target=server.serve_forever,daemon=True).start()
    port=free_port(); base=f"http://127.0.0.1:{port}"
    driver=subprocess.Popen(["chromedriver",f"--port={port}"],stdout=subprocess.DEVNULL,stderr=subprocess.DEVNULL)
    session=None
    try:
        for _ in range(100):
            try: webdriver(base,"GET","/status");break
            except Exception: time.sleep(.1)
        else: raise RuntimeError("ChromeDriver did not start")
        result=webdriver(base,"POST","/session",{"capabilities":{"alwaysMatch":{"browserName":"chrome","goog:chromeOptions":{"args":["--headless=new","--no-sandbox","--disable-dev-shm-usage","--window-size=960,600"]}}}})
        session=result["sessionId"]; path="/session/"+session
        print("Chrome",result["capabilities"]["browserVersion"],flush=True)
        webdriver(base,"POST",path+"/timeouts",{"script":50000,"pageLoad":20000})
        webdriver(base,"POST",path+"/url",{"url":f"http://127.0.0.1:{server.server_port}/static/reader.html"})
        def js(code,args=None,async_=False):
            return webdriver(base,"POST",path+"/execute/"+("async" if async_ else "sync"),{"script":code,"args":args or []})
        for _ in range(60):
            if js("return !!window.fluffyReader"):break
            time.sleep(.15)
        else: raise RuntimeError("Reader module did not initialize")
        print("open",js("""const done=arguments[arguments.length-1];window.fluffyReader.open("neutral.epub",arguments[0],"application/epub+zip","",1,false).then(()=>done(true),()=>done(false))""",[len(BOOK)],True),flush=True)
        geometry="""const state=JSON.parse(window.fluffyReader.snapshot(-1)); const host=document.querySelector('foliate-view'), renderer=host?.renderer, doc=renderer?.getContents()?.[0]?.doc;const rect=e=>{if(!e)return null;const r=e.getBoundingClientRect();return [r.x,r.y,r.width,r.height].map(Math.round)};return {ready:state.ready,phase:state.phase,error:state.error,failure:state.failure,toc:state.toc.length,host:rect(host),renderer:rect(renderer),frame:rect(doc?.defaultView?.frameElement),body:rect(doc?.body),fixture:doc?.body?.textContent?.includes('Neutral EPUB rendering fixture'),chapter2:doc?.body?.textContent?.includes('fixture 2')}"""
        def sample(label):
            time.sleep(.65)
            geo=js(geometry); paint=pixels(base64.b64decode(webdriver(base,"GET",path+"/screenshot")))
            print(label,json.dumps({"geometry":geo,"paint":paint}),flush=True)
            return geo,paint
        geo,paint=sample("first-light")
        assert geo["ready"] and geo["fixture"] and geo["toc"]==2, geo
        assert geo["host"][2]>0 and geo["renderer"][2]>0 and geo["frame"][2]>0 and geo["frame"][3]>0,geo
        assert paint["red"]>200,("first-page red marker not painted",geo,paint)
        js("window.fluffyReader.style(1,true);return true")
        geo,paint=sample("first-dark")
        assert paint["red"]>200,("dark page marker not painted",geo,paint)
        print("jump",js("""const done=arguments[arguments.length-1];const s=JSON.parse(window.fluffyReader.snapshot(-1));window.fluffyReader.go(s.toc[1].target).then(()=>done(true),()=>done(false))""",async_=True),flush=True)
        geo,paint=sample("chapter2")
        assert geo["chapter2"] and paint["blue"]>200,("chapter2 blue marker not painted",geo,paint)
        print("PASS: real Chrome loaded and painted neutral EPUB in light/dark and chapter jump",flush=True)
    finally:
        if session:
            try: webdriver(base,"DELETE","/session/"+session)
            except Exception: pass
        driver.terminate()
        server.shutdown()
if __name__=="__main__": main()
