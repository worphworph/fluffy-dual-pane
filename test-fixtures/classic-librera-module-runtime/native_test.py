#!/usr/bin/env python3
"""Run pinned upstream Librera JNI build with only test-runner ABI/job changes."""
import pathlib, subprocess, sys, hashlib
root = pathlib.Path(sys.argv[1])
strict_patch=pathlib.Path(__file__).resolve().parents[2]/"librera-engine/patches/strict-current-page-export.patch"
subprocess.run(["git","-C",str(root),"apply","--check",str(strict_patch)],check=True)
subprocess.run(["git","-C",str(root),"apply",str(strict_patch)],check=True)
subprocess.run(["git","-C",str(root),"diff","--check"],check=True)
print("LIBRERA_STRICT_PAGE_TEST_PATCH",hashlib.sha256(strict_patch.read_bytes()).hexdigest(),flush=True)
# Test-only comparison with the exact Dual21 vector gate; no content/URLs.
native_file=root/"Builder/jni/libmupdf_librera_1_28_5.c"
source=native_file.read_text()
old="    int n = 0, seen = 0, has_background = 0;"
new=old+'''
    int previous_rejected=0, vectors=0, images=0, texts=0;
    for(fz_stext_block *b=text->first_block;b;b=b->next){
        if(b->type==FZ_STEXT_BLOCK_TEXT){++texts;continue;}
        if(b->type==FZ_STEXT_BLOCK_IMAGE){++images;continue;}
        if(b->type==FZ_STEXT_BLOCK_VECTOR)++vectors;
        if(b->type==FZ_STEXT_BLOCK_VECTOR &&
            (b->u.v.flags & FZ_STEXT_VECTOR_IS_RECTANGLE) &&
            !(b->u.v.flags & FZ_STEXT_VECTOR_IS_STROKED) &&
            b->u.v.argb==0xffffffffU &&
            b->bbox.x0<=text->mediabox.x0+1.0f && b->bbox.y0<=text->mediabox.y0+1.0f &&
            b->bbox.x1>=text->mediabox.x1-1.0f && b->bbox.y1>=text->mediabox.y1-1.0f)continue;
        previous_rejected=1;
    }
    INFO("PAGE_WRAP_OLD_GATE rejected=%d vectors=%d images=%d texts=%d",previous_rejected,vectors,images,texts);
'''
assert source.count(old)==1
source=source.replace(old,new)
old="    if (!text_outside) return 0;"
new=old+'''
    int label_blocks=0;
    for(int k=0;k<n;++k)if(owner[k]>=0 && blocks[k]->type==FZ_STEXT_BLOCK_TEXT)++label_blocks;
    INFO("PAGE_WRAP_GROUPS regions=%d outside=%d label_blocks=%d background=%d",regions,text_outside,label_blocks,has_background);
'''
assert source.count(old)==1
source=source.replace(old,new)
old="    if (!needs_graphic_regions) {"
assert source.count(old)==1
source=source.replace(old,old+'\n        INFO("PAGE_WRAP_PLAIN_IMAGE_PATH");')
native_file.write_text(source)

p = root / "Builder/link_to_mupdf_1.28.5.sh"
s = p.read_text()
def patch(old,new):
    global s
    assert s.count(old) == 1, old
    s = s.replace(old,new)
patch("git clone --recursive https://github.com/ArtifexSoftware/mupdf.git --branch $VERSION_TAG $MUPDF_FOLDER", """git clone --depth 1 --recursive --shallow-submodules https://github.com/ArtifexSoftware/mupdf.git --branch $VERSION_TAG $MUPDF_FOLDER || exit 1
test "$(git -C "$MUPDF_FOLDER" rev-parse HEAD)" = "8ad45e92f0935d3d87f1db3f873086472a5e1b24" || exit 1
git -C "$MUPDF_FOLDER" submodule status --recursive""")
patch("  make release", "  make -j2 release || exit 1")
patch("  make generate","  make generate || exit 1")
start=s.index('"$NDK" NDK_APPLICATION_MK=jni/Application.mk APP_ABI=armeabi-v7a')
end=s.index("wait",start)+len("wait")
s=s[:start]+'''for ABI in x86_64; do
  "$NDK" -j2 NDK_APPLICATION_MK=jni/Application.mk APP_ABI="$ABI" APP_PLATFORM=android-24 || exit 1
done'''+s[end:]
start=s.index("# libs-nomupdf: every library")
end=s.index('echo "=================="',start)
s=s[:start]+s[end:]
p2=p.with_name("test_link_to_mupdf_1.28.5.sh")
p2.write_text(s)
subprocess.run(["bash",str(p2.resolve()),"fdroid"],check=True)
libs=root/"Builder/mupdf-1.28.5-fdroid/platform/librera/libs"
for abi in ("x86_64",):
    files=sorted((libs/abi).glob("*.so"))
    names={f.name for f in files}
    assert {"libmupdf.so","libdjvu.so","libmobi.so","libarchive.so","libtiff.so"} <= names, names
    for f in files:
        print(abi,f.name,f.stat().st_size,flush=True)
        subprocess.run(["file",str(f)],check=True)
    result=subprocess.check_output(["readelf","-Ws",str(libs/abi/"libmupdf.so")],text=True)
    assert "Java_org_ebookdroid_droids_mupdf_codec_MuPdfDocument_open" in result, "Librera JNI open missing"
    assert "Java_org_ebookdroid_droids_mupdf_codec_MuPdfPage_text116" in result
    assert "Java_org_ebookdroid_droids_mupdf_codec_MuPdfPage_getPageAsHtml" in result
    print("LIBRERA_NATIVE_PASS", abi, flush=True)
