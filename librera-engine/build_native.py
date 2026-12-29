#!/usr/bin/env python3
"""Build the exact upstream classic Librera native sources for the fork's ARM64 APK.
Run only in an isolated CI checkout; no user/device state is touched.
"""
import hashlib, pathlib, shutil, subprocess, sys
L="8c3e2508f20bd06e0a47e565df29bcd1c023e6ca"
M="8ad45e92f0935d3d87f1db3f873086472a5e1b24"
ABI="arm64-v8a"
root=pathlib.Path(sys.argv[1]).resolve()
out=pathlib.Path(sys.argv[2]).resolve()
module=pathlib.Path(__file__).resolve().parent
def cmd(*args):return subprocess.check_output(args,text=True).strip()
assert cmd("git","-C",str(root),"rev-parse","HEAD")==L
# Strict current-source-page export uses the pinned MuPDF structured vector collector.
# Whole-book export opts=4 and all other native behavior remain unchanged.
strict_patch=module/"patches/strict-current-page-export.patch"
subprocess.run(["git","-C",str(root),"apply","--check",str(strict_patch)],check=True)
subprocess.run(["git","-C",str(root),"apply",str(strict_patch)],check=True)
subprocess.run(["git","-C",str(root),"diff","--check"],check=True)
print("LIBRERA_STRICT_PAGE_PATCH",hashlib.sha256(strict_patch.read_bytes()).hexdigest(),flush=True)
p=root/"Builder/link_to_mupdf_1.28.5.sh"
s=p.read_text()
def patch(old,new):
 global s
 assert s.count(old)==1,old
 s=s.replace(old,new)
patch("git clone --recursive https://github.com/ArtifexSoftware/mupdf.git --branch $VERSION_TAG $MUPDF_FOLDER", """git clone --depth 1 --recursive --shallow-submodules https://github.com/ArtifexSoftware/mupdf.git --branch $VERSION_TAG $MUPDF_FOLDER || exit 1
test "$(git -C "$MUPDF_FOLDER" rev-parse HEAD)" = "8ad45e92f0935d3d87f1db3f873086472a5e1b24" || exit 1
git -C "$MUPDF_FOLDER" submodule status --recursive""")
patch("  make release","  make -j2 release || exit 1")
patch("  make generate","  make generate || exit 1")
start=s.index('"$NDK" NDK_APPLICATION_MK=jni/Application.mk APP_ABI=armeabi-v7a')
end=s.index("wait",start)+len("wait")
s=s[:start]+'''for ABI in arm64-v8a; do
  "$NDK" -j2 NDK_APPLICATION_MK=jni/Application.mk APP_ABI="$ABI" APP_PLATFORM=android-24 || exit 1
done'''+s[end:]
start=s.index("# libs-nomupdf: every library")
end=s.index('echo "=================="',start)
s=s[:start]+s[end:]
p2=p.with_name("fluffy_link_to_mupdf_1.28.5.sh")
p2.write_text(s)
subprocess.run(["bash",str(p2),"fdroid"],check=True)
mupdf=root/"Builder/mupdf-1.28.5-fdroid"
assert cmd("git","-C",str(mupdf),"rev-parse","HEAD")==M
libs=mupdf/"platform/librera/libs"/ABI
required=("libmupdf.so","libarchive.so","libmobi.so","libdjvu.so","libtiff.so")
out.mkdir(parents=True,exist_ok=True)
target=out/ABI; target.mkdir(exist_ok=True)
staged=module/"src/main/jniLibs"/ABI; staged.mkdir(parents=True,exist_ok=True)
manifest=[]
for name in required:
 source=libs/name
 assert source.is_file() and source.stat().st_size>0,name
 assert "AArch64" in cmd("readelf","-h",str(source)),name
 print("LIBRERA_ARM64",name,source.stat().st_size,flush=True)
 print(cmd("readelf","-d",str(source)),flush=True)
 shutil.copy2(source,target/name);shutil.copy2(source,staged/name)
 digest=hashlib.sha256(source.read_bytes()).hexdigest()
 manifest.append(f"{digest}  {ABI}/{name}")
symbols=cmd("readelf","-Ws",str(target/"libmupdf.so"))
for sym in ("Java_org_ebookdroid_droids_mupdf_codec_MuPdfDocument_open","Java_org_ebookdroid_droids_mupdf_codec_MuPdfPage_text116","Java_org_ebookdroid_droids_mupdf_codec_MuPdfPage_getPageAsHtml"):
 assert sym in symbols,sym
(out/"SHA256SUMS").write_text("\n".join(manifest)+"\n")
subprocess.run(["sha256sum","-c","SHA256SUMS"],cwd=out,check=True)
# Ship the exact notices from the pinned, actually built sources; no runtime code loads them.
notices=module/"src/main/assets/librera-upstream-licenses"
notices.mkdir(parents=True,exist_ok=True)
def copy(base,rel,dst=None):
 src=base/rel
 assert src.is_file(),str(src)
 dest=notices/(dst or rel);dest.parent.mkdir(parents=True,exist_ok=True)
 shutil.copy2(src,dest)
copy(module,"LICENSE-LIBRERA.txt")
copy(module,"LICENSE-MUPDF.txt")
copy(module,"README.md","CORRESPONDING-SOURCE.md")
commit=cmd("git","-C",str(module.parent),"rev-parse","HEAD")
(notices/"FORK-EXACT-SOURCE.txt").write_text("https://github.com/worphworph/fluffy-dual-pane/tree/"+commit+"\n")
for f in (module/"third-party-notices").iterdir():
 if f.is_file():copy(module,"third-party-notices/"+f.name)
for rel in ("libarchive-3.8.10/COPYING","libjpeg-turbo-3.2.1/LICENSE.md","libjpeg-turbo-3.2.1/README.ijg","libtiff-4.7.2/LICENSE.md"):
 copy(root/"Builder/jni",rel,"librera-vendored/"+rel)
header=(root/"Builder/jni/libdjvu-3.5.28/src/ddjvuapi.h").read_text()
assert header.startswith("/*") and "LizardTech" in header[:header.index("*/")]
(notices/"DjVuLibre-COPYRIGHT.txt").write_text(header[:header.index("*/")+2]+"\n")
for rel in ("COPYING","thirdparty/brotli/LICENSE","thirdparty/cmark-gfm/COPYING","thirdparty/extract/COPYING","thirdparty/freetype/LICENSE.TXT","thirdparty/freetype/docs/FTL.TXT","thirdparty/freetype/docs/GPLv2.TXT","thirdparty/gumbo-parser/COPYING","thirdparty/harfbuzz/COPYING","thirdparty/jbig2dec/COPYING","thirdparty/jbig2dec/LICENSE","thirdparty/lcms2/LICENSE","thirdparty/libjpeg/README","thirdparty/mujs/COPYING","thirdparty/openjpeg/LICENSE","resources/README","resources/fonts/droid/NOTICE","resources/fonts/han/LICENSE.txt","resources/fonts/han/README.txt","resources/fonts/noto/COPYING","resources/fonts/sil/OFL.txt","resources/fonts/sil/README.txt","resources/fonts/urw/OFL.txt","resources/hyphen/README"):
 copy(mupdf,rel,"mupdf/"+rel)
for f in (mupdf/"resources/hyphen/license").glob("*.info"):
 copy(mupdf,str(f.relative_to(mupdf)),"mupdf/"+str(f.relative_to(mupdf)))
print("LIBRERA_NOTICE_FILES",sum(1 for p in notices.rglob("*") if p.is_file()),flush=True)
print("LIBRERA_ARM64_NATIVE_BYTES",sum((target/n).stat().st_size for n in required),flush=True)
