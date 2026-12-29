"""Neutral aliases and genuine OpenXPS fixture, never rename encrypted data."""
import pathlib, shutil, struct, zipfile
p=pathlib.Path(__file__).parent/"src/main/assets"
for src,dst in [("neutral.fb2","neutral.fbd"),("neutral.fb2.zip","neutral.fbz"),("neutral.djvu","neutral.djv"),("neutral.html","neutral.htm")]:
 shutil.copyfile(p/src,p/dst)
(p/"neutral.xhtml").write_text('<?xml version="1.0"?><html xmlns="http://www.w3.org/1999/xhtml"><head><title>NEUTRAL</title></head><body><h1>NEUTRAL XHTML</h1><p>Original fixture.</p></body></html>')
versions=[]
for source in (p/"sample-cp1252.mobi",p/"sample-ncx.mobi",p/"sample-unicode-uncompressed.mobi"):
 raw=source.read_bytes()
 assert raw[60:68]==b"BOOKMOBI",source.name
 off=struct.unpack_from(">I",raw,78)[0]
 assert raw[off+16:off+20]==b"MOBI",source.name
 version=struct.unpack_from(">I",raw,off+36)[0]
 versions.append((version,source))
 print("MOBI_FIXTURE_VERSION",source.name,version,flush=True)
assert versions
old=min(versions,key=lambda x:x[0])[1]
new=max(versions,key=lambda x:x[0])[1]
for ext,source in [("azw",old),("azw3",new),("azw4",new),("pdb",old),("prc",old)]:
 shutil.copyfile(source,p/("neutral."+ext))
 print("MOBI_ALIAS",ext,source.name,flush=True)
# True OpenXPS namespace and fixedrepresentation relationship, not just renamed XPS bytes.
with zipfile.ZipFile(p/"neutral.xps") as src,zipfile.ZipFile(p/"neutral.oxps","w") as dst:
 for name in src.namelist():
  data=src.read(name).replace(b"http://schemas.microsoft.com/xps/2005/06",b"http://schemas.openxps.org/oxps/v1.0").replace(b"application/vnd.ms-package.xps-",b"application/oxps-")
  dst.writestr(name,data)
