# Optional PDFium reader

The Android PdfRenderer path stays default. Settings → Alternative PDF reader toggles the separate PDFium viewer. No document is opened using PDFium when the switch is off. The APK includes its native libraries regardless of selection.

Dependencies: [Infomaniak AndroidPdfView 3.2.18](https://github.com/Infomaniak/android-pdfview/tree/3.2.18) and [Infomaniak PdfiumAndroid 1.9.12](https://github.com/Infomaniak/PdfiumAndroid/tree/1.9.12), Apache-2.0; the native PDFium project and its bundled third-party components have their own license notices. Retain upstream notices on distribution. No AGPL dependency added.

Search reads pages on demand in eight-page native document batches, closes text and document handles, and displays matching page numbers (not OCR or per-match highlighting). The table of contents reads PDF bookmarks. The viewer uses upstream tile rendering, with RGB565-quality bitmap mode selected to reduce memory, and reuses Fluffy's saved zoom and dark-mode matrices. Exact APK size, runtime memory, remote-control behavior, color fidelity, and search performance require build and Shield acceptance tests; no untested guarantee of constant sharpness.

Removal/replacement: remove PdfiumViewer.kt and its routing in PdfViewerActivity, its one settings field/key/string mapping and strings, the two Gradle dependencies and scoped repository, and JNI keep rule. Do not touch the default Android renderer.
