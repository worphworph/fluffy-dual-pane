"""Synthetic two-page PDF with clean, trackable primary-color rectangles."""
import pathlib
p=pathlib.Path(__file__).parent/"src/main/assets";p.mkdir(parents=True,exist_ok=True)
objects=[b"<< /Type /Catalog /Pages 2 0 R >>",b"<< /Type /Pages /Kids [3 0 R 4 0 R] /Count 2 >>",
 b"<< /Type /Page /Parent 2 0 R /MediaBox [0 0 800 600] /Resources << /Font << /F1 5 0 R >> >> /Contents 6 0 R >>",
 b"<< /Type /Page /Parent 2 0 R /MediaBox [0 0 800 600] /Resources << /Font << /F1 5 0 R >> >> /Contents 7 0 R >>",b"<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>"]
for color in (b"1 0 0",b"0 0 1"):
 stream=color+b" rg 350 350 100 100 re f 0 0 0 rg BT /F1 12 Tf 50 50 Td (NEUTRAL SCROLL SPEED TEST) Tj ET"
 objects.append(b"<< /Length "+str(len(stream)).encode()+b" >>\nstream\n"+stream+b"\nendstream")
pdf=b"%PDF-1.4\n";off=[0]
for i,o in enumerate(objects,1):
 off.append(len(pdf));pdf+=str(i).encode()+b" 0 obj\n"+o+b"\nendobj\n"
x=len(pdf);pdf+=b"xref\n0 "+str(len(off)).encode()+b"\n0000000000 65535 f \n"+b"".join(f"{a:010d} 00000 n \n".encode() for a in off[1:])+b"trailer\n<< /Size "+str(len(off)).encode()+b" /Root 1 0 R >>\nstartxref\n"+str(x).encode()+b"\n%%EOF\n"
(p/"neutral-pan.pdf").write_bytes(pdf)
