# Optional ebook reader

Readium Kotlin Toolkit 3.4.0 (BSD-3-Clause, API 24) is initialized only when the optional Activity opens; no background reader service. Its Maven dependency remains packaged even when disabled. Disable in General settings to retain the legacy file handling. EPUB 2/3, basic CBZ (upstream Divina/CBZ support marked partial), no DRM, no CBR/MOBI/FB2 or OCR.
 
Remote: left/right previous/next page, up controls, down back to the page. Contents supports nested EPUB outline or falls back to reading order. Font size and last locator stored locally. Text search is exposed only for searchable publications (EPUB) and returns up to 100 results per query; CBZ is image-only.
 
All Readium reader code lives in ui/viewers/ebook; EbookReader is its narrowly scoped routing interface. It accepts local file/content URIs only; unsupported locations fall back to existing handling. No application or PDF dependencies on Readium types outside this module. 
 
Upstream compatibility reference: https://readium.org/kotlin-toolkit/3.4.0/ . License included in assets/licenses/readium-kotlin-toolkit.txt. Verify compile, minification, EPUB/CBZ local opening, repeated process recreation, D-pad focus, search, and memory before release. 
