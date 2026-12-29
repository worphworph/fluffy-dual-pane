# Classic Librera engine extraction (work in progress, not routed into Fluffy yet)

Source pin: https://github.com/foobnix/LibreraReader/tree/8c3e2508f20bd06e0a47e565df29bcd1c023e6ca (10.3.1).
Native source pin: https://github.com/ArtifexSoftware/mupdf/tree/8ad45e92f0935d3d87f1db3f873086472a5e1b24 (1.28.5).
Native binaries must be built via Librera's patched Builder sources, not generic MuPDF or prebuilt release APKs. This source folder is not included in app build yet. Exact upstream office converter sources and NativeArchive/LibMobi/LoadingCancel/XmlParser/TextChar copied unchanged. Java declarations in MuPDF package match Librera JNI symbol ABI; host session adapts lifecycle/cache without importing the full app. GPL/AGPL and all native third-party source/notices must accompany distribution; this is not a final release notice inventory.

Test evidence: native build 52423356646; exact native PDF/EPUB/text/outline runtime 52499877876; actual office converter 52501625480. Remaining codec and integrated UI tests required. No runtime network, application services, library scan or account integration. No JNI loading when manager merely toggles the feature; only explicit session open.

Stage verified native ABI subdirectories into `src/main/jniLibs` and supply original build output folder as `-PlibreraNativeDir=...`. The build verifies each packaged native file's SHA-256 against the pinned build output. Conventional Android packaging avoids AGP source set casting issues. Production native build setup requires separate approved final integration. No current app workflow has been changed.
