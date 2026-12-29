# Classic Librera engine in Fluffy Dual Pane

Optional normal-open reader, disabled by default; the original Fluffy Android PdfRenderer and TXT/HTML viewers stay intact. The isolated module uses the classic Librera JNI/converters, not another reader or an upstream APK.

Corresponding source pins:
- Classic Librera 10.3.1: https://github.com/foobnix/LibreraReader/tree/8c3e2508f20bd06e0a47e565df29bcd1c023e6ca
- MuPDF 1.28.5: https://github.com/ArtifexSoftware/mupdf/tree/8ad45e92f0935d3d87f1db3f873086472a5e1b24 (including exact recursive submodule commits; upstream Librera Builder applies its patches).
- Fluffy host adapters, JNI declarations, Java converters, build recipe: https://github.com/worphworph/fluffy-dual-pane/tree/dual-pane-v17-librera-engine/librera-engine
- libmobi LGPL notices: https://github.com/bfabiszewski/libmobi/tree/85dcfe803fc2a21020ddcf15c3eb66b93d388add
- libwebp BSD and patent notices: https://github.com/webmproject/libwebp/tree/ca332209cb5567c9b249c86788cb2dbf8847e760

The component source licenses remain as supplied: Librera GPLv3; MuPDF, jbig2dec and extract AGPLv3; DjVuLibre GPLv2 or later (GPLv3 option); libmobi LGPLv3+; remaining native libraries, fonts and hyphenation data under their original notices. The APK carries upstream license and copyright texts, including font and hyphenation notices, under assets/librera-upstream-licenses. Do not remove their notices or distribute the combined application as closed source. Source is available at the exact pins above and this fork's corresponding commit; preserve these links and the build recipe with any distribution.

Native build: GitHub Android workflow uses Ubuntu host build tools and Android NDK 30.0.16248370. Clone exact Librera tag/commit into an isolated directory, configure librera_ndk_dir and librera_fdroid_ndk_dir in CI Gradle properties, then execute build_native.py with source and output directories. Script calls exact upstream Builder with only pinned clone, bounded jobs, ARM64-only and unneeded output-copy changes; verifies original source pins, ELF architecture, JNI symbols, SHA-256, stages five libraries and notices. Use -PlibreraNativeDir pointing to that output for Gradle tests and release build. No prebuilt native libraries are accepted, no runtime background service/network, and no signer changes.

Verified engine runtime and UI acceptance: 52517535398 (PDF, EPUB, FB2/ZIP, MOBI, Office, comics, DjVu, XPS; original reader and text routes; actual D-pad, zoom, paint and menu tests). All 26 extension spellings and corresponding neutral content tests passed in 52519715317 (MOBI aliases held embedded v6; not proof of genuine KF8/Print Replica or arbitrary Palm databases). Repeated-close acceptance runs separately. Native ARM64 original build: 52423356646. Exact product route supports 22 extension spellings; TXT/HTML/HTM/XHTML retain original Fluffy behavior. DRM, genuine Print Replica and arbitrary Palm database support are not guaranteed by alias tests.
