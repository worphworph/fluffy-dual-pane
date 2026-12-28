# Separate integrated reader - implementation record and acceptance plan

The old Fluffy PDF, PDFium alternative and Readium ebook viewers remain byte-identical to Dual13. New module is default OFF; normal Fluffy open route is the only integration point, and Open with remains unchanged. Google Drive and Shizuku unchanged. No reader initialization while browsing; separate PDF/Foliate activities, release on exit. No new Google Play service or external app.

## Stage 1 (source)
Separate PDFium UI copy in integrated package: preserves the existing locked/calibrated zoom, color switching, natural-image color-preserving mode, D-pad and Fluffy theme. Private zoom/color preferences. Common app-private per-document bookmarks; PDF bookmarks share page index. Extra TOC/search/bookmarks in new overflow. Separate Readium copy retained as a development fallback for EPUB/CBZ.

## Stage 2 (source)
- Reflowable engine is the same engine family used by LibreraW: Foliate JS pinned to upstream commit 78914aef4466eb960965702401634c2cb348e9b1, MIT. Vendored exact JS modules (+ zip.js 2.8.22 BSD-3 and fflate 0.8.2 MIT, licenses in assets/integrated-reader/licenses). No node build or native library. PDF.js adapter not bundled because PDF uses existing PDFium. 
- New router: PDF, EPUB, CBZ, DRM-free MOBI/AZW/KF8-AZW3, FB2/FBZ/FB2.ZIP. Foliate uses seekable native file ranges through same-origin requests, stages non-seekable SAF to private disk only, not full-archive Blob. Per-format parsing may still use substantial RAM (FB2 entire XML, MOBI decompressed text, comic image decode). Chromium/Shield compatibility not verified. No background services. WebView is created only when reading and destroyed on exit, backing file and temp closed. Polls only while reader activity is resumed. 
- Local HTTPS reserved origin, allowlisted bundled assets and validated file ranges only; denied external requests, no file/content WebView access or JavascriptInterface, no external links, CSP blocks book-provided scripts and remote resource loads. Security and malformed-input testing still required before public release.
- Fluffy-themed toolbar, font/zoom and color switching, D-pad arrows turn pages and Up goes to toolbar / Down returns. Common bookmarks in overflow with CFI and progress. Search and TOC also overflow. EPUB/CBZ can open the copied Readium fallback if the Foliate engine fails. 
- No CBR, DjVu, office, XPS, DRM yet; these require independent codecs. Not a full Librera app port. No new dependency, no build, no install. JS wrapper syntax and mocked positive/negative/end-clamped random-range requests verified independently; Kotlin/unit tests not executed yet.

## Acceptance tests before switch becomes default
1. Verify exact original-reader behavior with new module disabled; Quick Access custom icons/selection, Google Drive SAF and Shizuku unchanged.
2. Test PDF with original TV instruction: ≤500% zoom lock across arbitrary page-number jumps, left/right and up/down, night mode, natural image colors using preserve-color mode, bookmarks add/open/remove and restart, TOC/search in overflow. Test old PDF reader separately.
3. DRM-free fixtures EPUB2, EPUB3 (incl. images/TOC), MOBI, KF8/AZW3, FB2 plain and zipped, CBZ. Test local file and SAF; non-seekable SAF copy, corrupt document, huge comic and large book, D-pad navigation, overflow focus, book theme/zoom and retained position/CFI. Confirm search returns correct paragraphs, read restart and multiple bookmarks. No hidden focus loss. Verify unsupported CBR/DjVu route remains legacy.
4. Security fixture with embedded scripts/external image URLs: no network or local unrestricted access, no script execution, no bridge. Inspect actual WebView request logs, including subframes.
5. Compare manager idle RAM/PSS to baseline before/after installing test APK; no Foliate WebView until document opens. Measure peak reader RAM/PSS and file cache size on Shield, exit and verify resources released; repeated open/close, page jump, large file and back. Compare APK ARM64 size. Keep current reader fallback until explicit user approval.
6. CI compile/unit tests/minification only after explicit approval, then signed APK hardware acceptance.

References: https://github.com/foobnix/LibreraReader/tree/10.3.1 and https://github.com/johnfactotum/foliate-js/tree/78914aef4466eb960965702401634c2cb348e9b1
