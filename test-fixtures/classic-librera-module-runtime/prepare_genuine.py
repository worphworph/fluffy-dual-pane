"""Make a neutral real Print Replica structure and select genuine official non-DRM fixtures."""
import pathlib,struct,shutil
p=pathlib.Path(__file__).parent/"src/main/assets"
def record0(raw):return struct.unpack_from(">I",raw,78)[0]
v8=(p/"sample-obfuscated-fonts.mobi").read_bytes(); off=record0(v8)
assert v8[60:68]==b"BOOKMOBI" and v8[off+16:off+20]==b"MOBI"
assert struct.unpack_from(">I",v8,off+36)[0]==8 and struct.unpack_from(">H",v8,off+12)[0]==0
(p/"genuine-kf8.azw3").write_bytes(v8)
palm=(p/"sample-textread.mobi").read_bytes();off=record0(palm)
assert palm[60:68]==b"TEXtREAd" and struct.unpack_from(">H",palm,off+12)[0]==0
(p/"genuine-palmdoc.pdb").write_bytes(palm);(p/"genuine-palmdoc.prc").write_bytes(palm)
# Original generated PDF only: actual Print Replica %MOP table (one table, one section)
# in an uncompressed, unencrypted BOOKMOBI Palm database. The official libmobi
# parser must identify it and extract the PDF byte-for-byte before Android tests.
pdf=(p/"neutral.pdf").read_bytes()
replica=b"%MOP"+struct.pack(">IIII",1,1,20,len(pdf))+pdf
assert len(replica)<4096
rh=struct.pack(">HHIHHHH",1,0,len(replica),1,4096,0,0)
mh=b"MOBI"+struct.pack(">IIIII",24,2,65001,20261229,6)
rec0=rh+mh
header=struct.pack(">32sHHIIIIII4s4sIIH",b"Neutral PDF Print Replica",0,0,0,0,0,0,0,0,b"BOOK",b"MOBI",3,0,2)
assert len(header)==78
off0=78+2*8+2;off1=off0+len(rec0)
records=struct.pack(">II",off0,1)+struct.pack(">II",off1,2)+b"\0\0"
content=header+records+rec0+replica
assert content[off1:off1+4]==b"%MOP" and content[off1+20:]==pdf
(p/"genuine-print-replica.azw4").write_bytes(content)
print("TRUE_FORMAT_FIXTURES KF8 version8/unencrypted, PalmDOC TEXtREAd/unencrypted, synthetic Print Replica with exact original PDF",flush=True)
