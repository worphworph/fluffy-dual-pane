import pathlib,zipfile
p=pathlib.Path(__file__).parent/"src/main/assets"
p.mkdir(parents=True,exist_ok=True)
objects=[
 b"<< /Type /Catalog /Pages 2 0 R >>",
 b"<< /Type /Pages /Kids [3 0 R 4 0 R] /Count 2 >>",
 b"<< /Type /Page /Parent 2 0 R /MediaBox [0 0 800 600] /Resources << /Font << /F1 5 0 R >> >> /Contents 6 0 R >>",
 b"<< /Type /Page /Parent 2 0 R /MediaBox [0 0 800 600] /Resources << /Font << /F1 5 0 R >> >> /Contents 7 0 R >>",
 b"<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>",
]
for color,word in [(b"1 0 0",b"NEUTRAL RED"),(b"0 0 1",b"NEUTRAL BLUE")]:
 stream=color+b" rg 100 150 300 200 re f 0 0 0 rg BT /F1 40 Tf 100 450 Td ("+word+b") Tj ET"
 objects.append(b"<< /Length "+str(len(stream)).encode()+b" >>\nstream\n"+stream+b"\nendstream")
pdf=b"%PDF-1.4\n"; off=[0]
for i,ob in enumerate(objects,1):
 off.append(len(pdf)); pdf+=str(i).encode()+b" 0 obj\n"+ob+b"\nendobj\n"
x=len(pdf); pdf+=b"xref\n0 "+str(len(off)).encode()+b"\n0000000000 65535 f \n"+b"".join(f"{a:010d} 00000 n \n".encode() for a in off[1:]) + b"trailer\n<< /Size "+str(len(off)).encode()+b" /Root 1 0 R >>\nstartxref\n"+str(x).encode()+b"\n%%EOF\n"
(p/"neutral.pdf").write_bytes(pdf)
with zipfile.ZipFile(p/"neutral.epub","w") as z:
 z.writestr("mimetype","application/epub+zip",compress_type=zipfile.ZIP_STORED)
 z.writestr("META-INF/container.xml",'<?xml version="1.0"?><container version="1.0" xmlns="urn:oasis:names:tc:opendocument:xmlns:container"><rootfiles><rootfile full-path="book.opf" media-type="application/oebps-package+xml"/></rootfiles></container>')
 z.writestr("book.opf",'<?xml version="1.0"?><package version="2.0" unique-identifier="id" xmlns="http://www.idpf.org/2007/opf"><metadata xmlns:dc="http://purl.org/dc/elements/1.1/"><dc:identifier id="id">neutral-test</dc:identifier><dc:title>Neutral</dc:title><dc:language>en</dc:language></metadata><manifest><item id="ncx" href="toc.ncx" media-type="application/x-dtbncx+xml"/><item id="one" href="one.xhtml" media-type="application/xhtml+xml"/><item id="two" href="two.xhtml" media-type="application/xhtml+xml"/></manifest><spine toc="ncx"><itemref idref="one"/><itemref idref="two"/></spine></package>')
 z.writestr("toc.ncx",'<?xml version="1.0"?><ncx xmlns="http://www.daisy.org/z3986/2005/ncx/" version="2005-1"><head><meta name="dtb:uid" content="neutral-test"/></head><docTitle><text>Neutral</text></docTitle><navMap><navPoint id="one" playOrder="1"><navLabel><text>Neutral first</text></navLabel><content src="one.xhtml"/></navPoint><navPoint id="two" playOrder="2"><navLabel><text>Neutral second</text></navLabel><content src="two.xhtml"/><navPoint id="sub" playOrder="3"><navLabel><text>Neutral nested subsection with a deliberately long wrapped title for accessible remote selection and detailed reading navigation across the source chapter, preserving every word even when the text extends onto several distinct lines</text></navLabel><content src="two.xhtml#sub"/></navPoint></navPoint></navMap></ncx>')
 for f,word,color in [("one","NEUTRAL RED","red"),("two","NEUTRAL BLUE","blue")]:
  z.writestr(f+".xhtml",f'<html xmlns="http://www.w3.org/1999/xhtml"><head><title>{word}</title></head><body><h1>{word}</h1><p style="background-color:{color}; color:white; padding:20px">Neutral synthetic chapter</p><p id="sub">Original fixture generated for reader testing.</p></body></html>')
