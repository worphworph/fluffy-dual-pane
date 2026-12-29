"""Generated original neutral PDF/EPUB for real offline text-layout acceptance."""
from pathlib import Path
import zipfile,zlib
p=Path(__file__).parent/"src/main/assets"
p.mkdir(parents=True,exist_ok=True)
def pdf(name,with_text):
 objs=[]
 def obj(data):
  objs.append(data if isinstance(data,bytes) else data.encode());return len(objs)
 def stream(body,extra=""):
  return f"<< /Length {len(body)} {extra} >>\nstream\n".encode()+body+b"\nendstream"
 obj("<< /Type /Catalog /Pages 2 0 R >>")
 obj("<< /Type /Pages /Count 1 /Kids [3 0 R] >>")
 obj("<< /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] /Resources << /Font << /F1 4 0 R >> /XObject << /Im1 5 0 R >> >> /Contents 6 0 R >>")
 obj("<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>")
 img=zlib.compress(bytes([220,0,0])*80*80)
 obj(stream(img,"/Type /XObject /Subtype /Image /Width 80 /Height 80 /ColorSpace /DeviceRGB /BitsPerComponent 8 /Filter /FlateDecode"))
 content="q 90 0 0 90 45 650 cm /Im1 Do Q\n"
 if with_text:
  content+="BT /F1 13 Tf 45 635 Td "
  for i in range(35):
   content+=f"(NEUTRAL REFLOW LINE {i:02d} Calm reading uses a comfortable width.) Tj 0 -15 Td "
  content+="ET"
 obj(stream(content.encode()))
 data=b"%PDF-1.4\n";offsets=[0]
 for i,o in enumerate(objs,1):
  offsets.append(len(data));data+=f"{i} 0 obj\n".encode()+o+b"\nendobj\n"
 x=len(data);data+=f"xref\n0 {len(offsets)}\n0000000000 65535 f \n".encode()+b"".join(f"{a:010d} 00000 n \n".encode() for a in offsets[1:])+f"trailer\n<< /Size {len(offsets)} /Root 1 0 R >>\nstartxref\n{x}\n%%EOF\n".encode()
 (p/name).write_bytes(data)
pdf("neutral-reflow.pdf",True)
pdf("neutral-scanned.pdf",False)
with zipfile.ZipFile(p/"neutral-reflow.epub","w") as z:
 z.writestr("mimetype","application/epub+zip",compress_type=zipfile.ZIP_STORED)
 z.writestr("META-INF/container.xml",'<container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container"><rootfiles><rootfile full-path="book.opf" media-type="application/oebps-package+xml"/></rootfiles></container>')
 z.writestr("book.opf",'<package xmlns="http://www.idpf.org/2007/opf" version="2.0" unique-identifier="uid"><metadata xmlns:dc="http://purl.org/dc/elements/1.1/"><dc:identifier id="uid">neutral</dc:identifier><dc:title>Neutral reflow</dc:title><dc:language>en</dc:language></metadata><manifest><item id="c" href="text.xhtml" media-type="application/xhtml+xml"/></manifest><spine><itemref idref="c"/></spine></package>')
 body="".join(f"<p>NEUTRAL ANCHOR {i:03d}. This is original test text for a reading layout. A comfortable reader wraps the line and retains the reading position.</p>" for i in range(180))
 z.writestr("text.xhtml",'<html xmlns="http://www.w3.org/1999/xhtml"><head><title>Neutral</title></head><body>'+body+'</body></html>')
print("NEUTRAL_REFLOW_FIXTURES_READY")
