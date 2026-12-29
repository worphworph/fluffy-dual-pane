"""Regression: optional readers are absent; native PDF and external open paths survive."""
import pathlib
import re
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[4]
APP = ROOT / "app"
SRC = APP / "src/main"
JAVA = SRC / "java/app/fluffy"

class NativeReaderOnlyTest(unittest.TestCase):
    def test_removed_modules_and_dependencies(self):
        for path in ["ui/viewers/PdfiumViewer.kt", "ui/viewers/ebook", "ui/viewers/integrated"]:
            self.assertFalse((JAVA / path).exists(), path)
        self.assertFalse((SRC / "assets/integrated-reader").exists())
        gradle = (APP / "build.gradle.kts").read_text()
        self.assertNotRegex(gradle, r"org\.readium|com\.infomaniak\.pdf")
        manifest = (SRC / "AndroidManifest.xml").read_text()
        self.assertIn(".ui.viewers.PdfViewerActivity", manifest)
        self.assertNotRegex(manifest, r"IntegratedPdfActivity|IntegratedEbookActivity|FoliateReaderActivity|EbookReaderActivity")
    def test_only_native_pdf_activity(self):
        viewer = (JAVA / "ui/viewers/PdfViewerActivity.kt").read_text()
        self.assertIn("FullscreenPdfViewer(inputUri, s, onColorModeChange, onClose = { finish() })", viewer)
        self.assertIn("PdfRenderer(pfd)", viewer)
        self.assertNotIn("usePdfiumViewer", viewer)
    def test_settings_and_open_routes(self):
        settings = (JAVA / "data/repository/SettingsDefinition.kt").read_text()
        self.assertNotRegex(settings, r"enableIntegratedReader|enableEbookReader|usePdfiumViewer")
        self.assertIn("preferBuiltInViewers", settings)
        activity = (JAVA / "MainActivity.kt").read_text()
        self.assertNotRegex(activity, r"IntegratedReader|EbookReader")
        self.assertIn("FileSystemAccess.isArchiveFile(name)", activity)
        self.assertIn("ScreenKey.Archive(uri = arch.toString())", activity)
        self.assertIn("launchImageViewer(uris, startIndex = index, title = name, directorySnapshot = true)", activity)
        helper = (JAVA / "helper/AppUtils.kt").read_text()
        self.assertIn('mime == "application/pdf" || displayName.lowercase().endsWith(".pdf")', helper)
        self.assertIn("launchPdfViewer(exported)", helper)
        self.assertIn("openWithExport(src, displayName, preferMime, forceChooser = forceChooser)", helper)
        self.assertIn("if (!forceChooser && preferBuiltInViewers)", helper)

if __name__ == "__main__":
    unittest.main()
