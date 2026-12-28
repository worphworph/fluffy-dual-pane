# Separate integrated reader module - Stage 1

Goal: one optional, replaceable internal reader. Original PDF reader, PDFium alternative and Readium fallback remain completely unchanged (including settings, toolbar, zoom preferences, colors and key handling). The new setting is off by default and routes only supported file types from Fluffy's normal open action. Existing Open with remains unchanged.

- This isolated branch adds a new integrated package with a separate PDFium activity (using current Fluffy PDFium engine and cloned native viewer UI pattern), a separate EPUB/CBZ activity (current Readium fallback adapted to Fluffy themed controls), and common per-document bookmark UI/storage. The copy has independent PDF color-mode and zoom preferences; lock zoom, night/color-preserving mode, existing page navigation remain. Bookmarks, PDFium TOC and search, EPUB TOC/search are in the new overflow menu, not the old toolbar. This is NOT the final Librera replacement nor an expansion of formats yet.
- Source only. No dependencies, no APK, no CI. Hardware acceptance required.

Next: pin audited Foliate module, the reflowable engine used by LibreraW, for EPUB/MOBI/KF8(AZW3)/FB2/CBZ; strict CSP, local origin only, no untrusted scripts or exposed native bridge, bounded/random-access reading (default URL open creates a full Blob). Validate Shield WebView compatibility, CFI locations, page navigation, actual RAM and APK before enabling expanded formats. Separate codecs only when necessary for CBR/DjVu/office. Use same themed overflow and independent settings; eventual removal of development fallbacks requires explicit user approval after tests. No external app, no MuPDF dependency. Licenses GPLv3+ for Librera, MIT for Foliate; retain notices and audit native dependency licenses.

Upstream: https://github.com/foobnix/LibreraReader/tree/10.3.1 and https://github.com/johnfactotum/foliate-js
