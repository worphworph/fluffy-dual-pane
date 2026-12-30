"""Original, deterministic PDF and EPUB fixtures for current-page graphic reflow only."""
from pathlib import Path
import struct, zlib, zipfile, io, hashlib, base64, json

def pdf():
    objs=[]
    def obj(data):
        objs.append(data if isinstance(data,bytes) else data.encode("ascii"));return len(objs)
    def stream(data,extra=""):
        if isinstance(data,str):data=data.encode("ascii")
        return ("<< /Length %d %s >>\nstream\n"%(len(data),extra)).encode()+data+b"\nendstream"
    obj("<< /Type /Catalog /Pages 2 0 R >>")
    obj("<< /Type /Pages /Count 5 /Kids [6 0 R 8 0 R 10 0 R 12 0 R 14 0 R] >>")
    obj("<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>")
    obj("<< /Type /Font /Subtype /Type1 /BaseFont /Times-Bold >>")
    img=zlib.compress(bytes([255,0,220])*36*36)
    obj(stream(img,"/Type /XObject /Subtype /Image /Width 36 /Height 36 /ColorSpace /DeviceRGB /BitsPerComponent 8 /Filter /FlateDecode"))
    def page(text):
        i=len(objs)+1
        obj(f"<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] /Resources << /Font << /F1 3 0 R /F2 4 0 R >> /XObject << /Im1 5 0 R >> >> /Contents {i+1} 0 R >>")
        obj(stream(text))
    def body(word,n,y=480):
        s=f"0 0 0 rg BT /F1 15 Tf 45 {y} Td "
        for i in range(22):
            s+=f"({word} LINE {i+1:02d}. Original synthetic text should remain readable.) Tj 0 -17 Td "
        s+=f"ET BT /F1 10 Tf 45 35 Td (SYNTHETIC FOOTER {n}) Tj ET\n"
        return s
    page("0 0 0 rg BT /F2 28 Tf 45 700 Td (FONT CHANGE HEADING) Tj ET\u005cn0 0 0 rg BT /F1 13 Tf 45 665 Td (A smaller sans serif line.) Tj ET\u005cn"+body("PLAIN TEXT",1,610))
    page("1 0 0 rg 60 608 175 96 re f\n0 0 0 RG 2 w 42 570 m 560 570 l S\n"+body("RECTANGLE",2,540))
    # Flat background must not swallow the page; connected vector+image+label
    # region is one graphic, with outside body text and original footer.
    page("0.90 0.96 0.88 rg 0 0 612 792 re f\n0 0.2 0.9 rg 60 608 180 94 re f\n"
         "0 0.65 0.15 rg 232 635 72 38 re f\nq 56 0 0 56 290 626 cm /Im1 Do Q\n"
         "0 0 0 rg BT /F1 18 Tf 83 650 Td (DIAGRAM LABEL) Tj ET\n"
         +body("MIXED DIAGRAM",3,560))
    # Whole-page enclosing frame is deliberately unsafe as independent figure:
    # a full crop would include the whole body, so original is the fallback.
    page("0.9 0.1 0.1 RG 6 w 8 8 596 776 re S\n0 0 1 rg 62 610 175 90 re f\n"+body("UNSAFE OVERLAP",4,555))
    # No selectable text, only a genuine scan-like raster.
    page("q 300 0 0 300 150 250 cm /Im1 Do Q\n")
    data=b"%PDF-1.4\n";offsets=[0]
    for i,o in enumerate(objs,1):
        offsets.append(len(data));data+=f"{i} 0 obj\n".encode()+o+b"\nendobj\n"
    x=len(data);data+=f"xref\n0 {len(offsets)}\n0000000000 65535 f \n".encode()+b"".join(f"{a:010d} 00000 n \n".encode() for a in offsets[1:])+f"trailer\n<< /Size {len(offsets)} /Root 1 0 R >>\nstartxref\n{x}\n%%EOF\n".encode()
    return data

def png():
    def chunk(kind,data):
        return struct.pack(">I",len(data))+kind+data+struct.pack(">I",zlib.crc32(kind+data)&0xffffffff)
    w,h=120,70
    raw=b"".join(b"\0"+bytes([230,30,30])*w for _ in range(h))
    return b"\x89PNG\r\n\x1a\n"+chunk(b"IHDR",struct.pack(">IIBBBBB",w,h,8,2,0,0,0))+chunk(b"IDAT",zlib.compress(raw))+chunk(b"IEND",b"")

def epub():
    out=io.BytesIO()
    with zipfile.ZipFile(out,"w") as z:
        def add(name,data,stored=False):
            info=zipfile.ZipInfo(name,(2020,1,1,0,0,0));info.compress_type=zipfile.ZIP_STORED if stored else zipfile.ZIP_DEFLATED
            z.writestr(info,data)
        add("mimetype","application/epub+zip",True)
        add("META-INF/container.xml",'<container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container"><rootfiles><rootfile full-path="book.opf" media-type="application/oebps-package+xml"/></rootfiles></container>')
        add("book.opf",'<package xmlns="http://www.idpf.org/2007/opf" version="2.0" unique-identifier="uid"><metadata xmlns:dc="http://purl.org/dc/elements/1.1/"><dc:identifier id="uid">neutral-graphics</dc:identifier><dc:title>Neutral graphics reader test</dc:title><dc:language>en</dc:language></metadata><manifest><item id="ncx" href="toc.ncx" media-type="application/x-dtbncx+xml"/><item id="one" href="one.xhtml" media-type="application/xhtml+xml"/><item id="two" href="two.xhtml" media-type="application/xhtml+xml"/><item id="red" href="red.png" media-type="image/png"/><item id="svg" href="figure.svg" media-type="image/svg+xml"/></manifest><spine toc="ncx"><itemref idref="one"/><itemref idref="two"/></spine></package>')
        add("toc.ncx",'<ncx xmlns="http://www.daisy.org/z3986/2005/ncx/" version="2005-1"><head/><docTitle><text>Neutral graphics</text></docTitle><navMap><navPoint id="one" playOrder="1"><navLabel><text>Raster and text</text></navLabel><content src="one.xhtml"/></navPoint><navPoint id="two" playOrder="2"><navLabel><text>Vector and text</text></navLabel><content src="two.xhtml"/></navPoint></navMap></ncx>')
        add("red.png",png())
        add("figure.svg",'<svg xmlns="http://www.w3.org/2000/svg" width="180" height="90" viewBox="0 0 180 90"><rect width="180" height="90" fill="#0033dd"/><circle cx="130" cy="40" r="24" fill="#00bb22"/><text x="10" y="40" font-size="18" fill="white">FIGURE</text></svg>')
        for fn,title,image,color in [("one","Raster and text","red.png","RASTER"),("two","Vector and text","figure.svg","VECTOR")]:
            body=f'<h1>{title}</h1><p><strong>Bold heading</strong> and <em>italic text</em>.</p><p><img src="{image}" alt="Neutral graphic" width="120"/></p>'
            body+="".join(f"<p>{color} ANCHOR {i:02d}. Original synthetic paragraph demonstrating reflow around an illustration.</p>" for i in range(30))
            add(fn+".xhtml",'<html xmlns="http://www.w3.org/1999/xhtml"><head><title>Neutral</title></head><body>'+body+'</body></html>')
    return out.getvalue()

def files():
    return {"Fluffy-Graphic-Reflow-Test.pdf":pdf(),"Fluffy-Graphic-Reflow-Test.epub":epub()}

if __name__=="__main__":
    p=Path(__file__).parent/"src/main/assets"
    p.mkdir(parents=True,exist_ok=True)
    for name,data in files().items():
        (p/name).write_bytes(data)
        print(name,len(data),hashlib.sha256(data).hexdigest(),flush=True)
