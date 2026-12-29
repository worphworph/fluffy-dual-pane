import pathlib,zipfile,struct,zlib
p=pathlib.Path(__file__).parent/"src/main/assets"
p.mkdir(parents=True,exist_ok=True)
def png(rgb):
 def chunk(t,d): return struct.pack(">I",len(d))+t+d+struct.pack(">I",zlib.crc32(t+d)&0xffffffff)
 return b"\x89PNG\r\n\x1a\n"+chunk(b"IHDR",struct.pack(">IIBBBBB",64,64,8,2,0,0,0))+chunk(b"IDAT",zlib.compress((b"\x00"+bytes(rgb)*64)*64))+chunk(b"IEND",b"")
images=[(b"001.png",png([255,0,0])),(b"002.png",png([0,0,255]))]
with zipfile.ZipFile(p/"neutral.cbz","w") as z:
 for name,data in images:z.writestr(name.decode(),data)
# RAR4 stored archive: Unix host=3 requires a Unix regular-file mode, not DOS 0x20.
def header(body):return struct.pack("<H",zlib.crc32(body)&0xffff)+body
rar=b"Rar!\x1a\x07\x00"+header(struct.pack("<BHHHI",0x73,0,13,0,0))
for name,data in images:
 body=struct.pack("<BHHIIBIIBBHI",0x74,0x8000,32+len(name),len(data),len(data),3,zlib.crc32(data)&0xffffffff,0,20,0x30,len(name),0o100644)+name
 rar+=header(body)+data
rar+=header(struct.pack("<BHH",0x7b,0,7))
(p/"neutral.cbr").write_bytes(rar)
# Original two-color test pattern for DjVuLibre c44.
(p/"neutral.ppm").write_bytes(b"P6\n128 128\n255\n"+b"".join((bytes((255,0,0)) if x<64 else bytes((0,0,255))) for y in range(128) for x in range(128)))
