package app.fluffy.ui.screens

import android.content.SharedPreferences
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.graphics.vector.ImageVector
import app.fluffy.R
import org.json.JSONObject
import java.text.Normalizer
import java.util.Locale

/** IDs and vector mapping are compile-time explicit, independent of names, order and locale. */
internal object ShortcutIconIds {
    const val DEFAULT = "bookmark"
    private val legacy = listOf("bookmark", "folder", "folder_open", "home", "storage", "downloads", "documents", "pictures", "music", "movies", "dcim", "cloud", "sd", "archive", "folder_zip", "root", "settings")
    val all: List<String> by lazy { legacy + ShortcutIconCatalog.entries.asSequence().map { it.id }.filter { it.startsWith("material_") }.toList() }
    fun normalize(id: String?): String = when {
        id == null -> DEFAULT
        id in legacy || ShortcutIconCatalog.isMaterialId(id) -> id
        else -> DEFAULT
    }
    fun update(old: Map<String, String>, key: String, icon: String?): Map<String, String> =
        if (icon == null || (normalize(icon) == DEFAULT && !(key.startsWith("system:") && icon == DEFAULT))) old - key else old + (key to normalize(icon))
}

internal const val SHORTCUT_ICONS_PREF = "shortcut_icons_v1"

internal fun readShortcutIcons(prefs: SharedPreferences): Map<String, String> =
    runCatching {
        val json = JSONObject(prefs.getString(SHORTCUT_ICONS_PREF, "{}") ?: "{}")
        json.keys().asSequence().mapNotNull { key ->
            val icon = ShortcutIconIds.normalize(json.optString(key))
            if (icon == ShortcutIconIds.DEFAULT && !(key.startsWith("system:") && json.optString(key) == ShortcutIconIds.DEFAULT)) null else key to icon
        }.toMap()
    }.getOrDefault(emptyMap())

internal fun encodeShortcutIcons(icons: Map<String, String>): String =
    JSONObject().apply { icons.forEach { (key, icon) -> put(key, icon) } }.toString()

internal data class ShortcutIconGroup(val id: String, val polish: String, val english: String) {
    fun display(pl: Boolean) = if (pl) polish else english
}
internal data class ShortcutIconEntry(val id: String, val group: String, val polish: String, val english: String,
                                      val keywords: String, val legacyLabel: Int? = null) {
    fun display(pl: Boolean) = if (pl) polish else english
    val searchText: String by lazy { ShortcutIconCatalog.fold("$polish $english $keywords ${id.replace('_',' ')}") }
}

internal object ShortcutIconCatalog {
    const val ALL = "all"
    val groups: List<ShortcutIconGroup> by lazy { listOf(
        ShortcutIconGroup(ALL,"Wszystkie","All"),
        ShortcutIconGroup("files","Pliki i foldery","Files & folders"),
        ShortcutIconGroup("storage","Pamięć i urządzenia","Storage & devices"),
        ShortcutIconGroup("media","Zdjęcia i multimedia","Media"),
        ShortcutIconGroup("network","Sieć i chmura","Network & cloud"),
        ShortcutIconGroup("work","Praca i dokumenty","Work & documents"),
        ShortcutIconGroup("home","Dom i ludzie","Home & people"),
        ShortcutIconGroup("tools","Narzędzia i system","Tools & system"),
        ShortcutIconGroup("security","Bezpieczeństwo","Security"),
        ShortcutIconGroup("symbols","Oznaczenia i projekty","Tags & projects"),
    ) }
    /** Descriptor strings allocated only when the picker actually opens. No vectors constructed here. */
    val entries: List<ShortcutIconEntry> by lazy { listOf(
        ShortcutIconEntry("folder","files","Folder","Folder","katalog directory",R.string.folder),
        ShortcutIconEntry("folder_open","files","Otwarty folder","Open folder","katalog directory",R.string.folder),
        ShortcutIconEntry("documents","files","Dokumenty","Documents","plik tekst file document doc docx odt txt rtf",R.string.documents),
        ShortcutIconEntry("downloads","files","Pobrane","Downloads","download pobieranie",R.string.downloads),
        ShortcutIconEntry("archive","files","Archiwum","Archive","zip pack backup",R.string.archive),
        ShortcutIconEntry("folder_zip","files","Folder ZIP","ZIP folder","zip archive compressed kompresja 7z rar tar gz",R.string.archive),
        ShortcutIconEntry("bookmark","files","Zakładka","Bookmark","ulubione favorites",R.string.bookmarks),
        ShortcutIconEntry("material_insert_drive_file","files","Plik","File","dokument"),
        ShortcutIconEntry("material_article","files","Artykuł","Article","tekst dokument news"),
        ShortcutIconEntry("material_text_snippet","files","Tekst","Text file","notatka dokument"),
        ShortcutIconEntry("material_note","files","Notatka","Note","tekst memo"),
        ShortcutIconEntry("material_note_add","files","Nowa notatka","New note","plik dokument"),
        ShortcutIconEntry("material_create_new_folder","files","Nowy folder","New folder","katalog"),
        ShortcutIconEntry("material_folder_special","files","Folder specjalny","Special folder","ulubione favorite"),
        ShortcutIconEntry("material_folder_shared","files","Folder współdzielony","Shared folder","udostępnione shared"),
        ShortcutIconEntry("material_snippet_folder","files","Folder tekstów","Text folder","notatki dokumenty"),
        ShortcutIconEntry("material_content_copy","files","Kopie","Copies","copy backup kopiowanie"),
        ShortcutIconEntry("material_save","files","Zapis","Save","dysk kopia"),
        ShortcutIconEntry("material_backup","files","Kopia zapasowa","Backup","restore kopie"),
        ShortcutIconEntry("material_delete","files","Kosz","Trash","delete usuń recykling bin"),
        ShortcutIconEntry("storage","storage","Pamięć","Storage","dysk storage internal",R.string.storage),
        ShortcutIconEntry("sd","storage","Karta SD","SD card","micro sd pamięć",R.string.shortcut_icon_sd),
        ShortcutIconEntry("material_usb","storage","USB","USB","pendrive drive flash"),
        ShortcutIconEntry("material_memory","storage","Pamięć RAM","RAM","memory hardware chip"),
        ShortcutIconEntry("material_dns","storage","Serwer","Server","nas host disk"),
        ShortcutIconEntry("material_computer","storage","Komputer","Computer","pc desktop"),
        ShortcutIconEntry("material_laptop","storage","Laptop","Laptop","notebook pc"),
        ShortcutIconEntry("material_phone_android","storage","Telefon","Phone","smartfon android mobile"),
        ShortcutIconEntry("material_tablet_android","storage","Tablet","Tablet","android mobile"),
        ShortcutIconEntry("material_tv","storage","Telewizor","TV","television shield ekran"),
        ShortcutIconEntry("material_monitor","storage","Monitor","Monitor","ekran screen"),
        ShortcutIconEntry("material_devices","storage","Urządzenia","Devices","sprzęt hardware"),
        ShortcutIconEntry("material_router","storage","Router","Router","sieć network internet"),
        ShortcutIconEntry("material_keyboard","storage","Klawiatura","Keyboard","typing tekst"),
        ShortcutIconEntry("material_print","storage","Drukarka","Printer","drukowanie printer"),
        ShortcutIconEntry("material_scanner","storage","Skaner","Scanner","skanowanie"),
        ShortcutIconEntry("pictures","media","Obrazy","Pictures","zdjęcia photo images jpg jpeg png webp gif tiff bmp",R.string.pictures),
        ShortcutIconEntry("dcim","media","Aparat","Camera","zdjęcia fotografie DCIM",R.string.dcim),
        ShortcutIconEntry("music","media","Muzyka","Music","audio mp3 mp3 flac wav ogg aac m4a opus",R.string.music),
        ShortcutIconEntry("movies","media","Filmy","Movies","wideo video kino mkv mp4 avi mov webm video",R.string.movies),
        ShortcutIconEntry("material_photo_library","media","Album zdjęć","Photo library","galeria zdjęcia gallery"),
        ShortcutIconEntry("material_photo_album","media","Album","Photo album","zdjęcia fotografia"),
        ShortcutIconEntry("material_photo_camera","media","Fotografia","Photography","kamera photo camera"),
        ShortcutIconEntry("material_wallpaper","media","Tapety","Wallpapers","tło obraz wallpaper"),
        ShortcutIconEntry("material_collections","media","Kolekcje","Collections","zdjęcia galeria"),
        ShortcutIconEntry("material_slideshow","media","Pokaz slajdów","Slideshow","prezentacja slideshow"),
        ShortcutIconEntry("material_video_library","media","Biblioteka wideo","Video library","filmy kino video"),
        ShortcutIconEntry("material_videocam","media","Kamera wideo","Video camera","film nagrywanie"),
        ShortcutIconEntry("material_live_tv","media","Telewizja","Live TV","tv stream telewizja"),
        ShortcutIconEntry("material_theaters","media","Kino","Cinema","film movie"),
        ShortcutIconEntry("material_play_circle","media","Odtwarzanie","Playback","play player film"),
        ShortcutIconEntry("material_audio_file","media","Pliki audio","Audio files","muzyka dźwięk"),
        ShortcutIconEntry("material_library_music","media","Biblioteka muzyki","Music library","audio albums"),
        ShortcutIconEntry("material_album","media","Płyta","Album","cd music vinyl"),
        ShortcutIconEntry("material_headphones","media","Słuchawki","Headphones","audio dźwięk"),
        ShortcutIconEntry("material_mic","media","Mikrofon","Microphone","audio nagranie recording"),
        ShortcutIconEntry("material_podcasts","media","Podcasty","Podcasts","radio audio"),
        ShortcutIconEntry("material_radio","media","Radio","Radio","audio radio"),
        ShortcutIconEntry("material_subtitles","media","Napisy","Subtitles","srt captions vtt ass ssa"),
        ShortcutIconEntry("cloud","network","Chmura","Cloud","dysk drive internet",R.string.shortcut_icon_cloud),
        ShortcutIconEntry("material_cloud_queue","network","Google Drive (chmura)","Google Drive (cloud)","google drive dysk googledrive gdrive onedrive dropbox chmura cloud"),
        ShortcutIconEntry("material_cloud_download","network","Pobieranie z chmury","Cloud download","drive download"),
        ShortcutIconEntry("material_cloud_upload","network","Wysyłanie do chmury","Cloud upload","drive upload"),
        ShortcutIconEntry("material_cloud_done","network","Chmura gotowa","Cloud synced","synchronizacja"),
        ShortcutIconEntry("material_wifi","network","Wi-Fi","Wi-Fi","siec network wireless"),
        ShortcutIconEntry("material_lan","network","Sieć LAN","LAN","ethernet smb local network nas ftp sftp webdav samba"),
        ShortcutIconEntry("material_public","network","Internet","Internet","web world globus"),
        ShortcutIconEntry("material_language","network","Strony WWW","Web","internet browser"),
        ShortcutIconEntry("material_link","network","Łącze","Link","url adres shortcut"),
        ShortcutIconEntry("material_share","network","Udostępnianie","Share","shared sieć"),
        ShortcutIconEntry("material_sync","network","Synchronizacja","Sync","synchronizuj cloud"),
        ShortcutIconEntry("material_swap_horiz","network","Transfer","Transfer","przesyłanie kopiowanie"),
        ShortcutIconEntry("material_bluetooth","network","Bluetooth","Bluetooth","wireless bezprzewodowy"),
        ShortcutIconEntry("material_cast","network","Przesyłanie obrazu","Cast","stream tv chromecast"),
        ShortcutIconEntry("material_work","work","Praca","Work","biuro office teczka"),
        ShortcutIconEntry("material_business_center","work","Teczka","Briefcase","praca dokumenty business"),
        ShortcutIconEntry("material_picture_as_pdf","work","PDF","PDF","pdf dokument ebook"),
        ShortcutIconEntry("material_menu_book","work","Książki","Books","ebook czytanie epub mobi azw fb2 ebook e-book"),
        ShortcutIconEntry("material_auto_stories","work","Czytanie","Reading","ebook książki epub ebook read books"),
        ShortcutIconEntry("material_library_books","work","Biblioteka","Library","książki dokumenty"),
        ShortcutIconEntry("material_school","work","Szkoła","School","nauka uczelnia education"),
        ShortcutIconEntry("material_assignment","work","Zadania","Assignments","praca lista tasks"),
        ShortcutIconEntry("material_checklist","work","Lista zadań","Checklist","todo zadania"),
        ShortcutIconEntry("material_event","work","Kalendarz","Calendar","terminy dates"),
        ShortcutIconEntry("material_schedule","work","Czas","Schedule","zegar godzina clock"),
        ShortcutIconEntry("material_calculate","work","Kalkulator","Calculator","math matematyka"),
        ShortcutIconEntry("material_table_chart","work","Arkusze","Spreadsheets","excel csv tabela"),
        ShortcutIconEntry("material_bar_chart","work","Wykresy","Charts","wykres data"),
        ShortcutIconEntry("material_receipt_long","work","Rachunki","Receipts","faktury podatki receipt"),
        ShortcutIconEntry("material_account_balance_wallet","work","Portfel","Wallet","pieniądze finanse"),
        ShortcutIconEntry("material_credit_card","work","Karty","Cards","bank płatność payment"),
        ShortcutIconEntry("material_mail","work","Poczta","Mail","email list"),
        ShortcutIconEntry("home","home","Dom","Home","mieszkanie house",R.string.home),
        ShortcutIconEntry("material_person","home","Osoba","Person","użytkownik profile"),
        ShortcutIconEntry("material_people","home","Ludzie","People","rodzina contacts"),
        ShortcutIconEntry("material_contacts","home","Kontakty","Contacts","adres telefon"),
        ShortcutIconEntry("material_favorite","home","Ulubione","Favorites","serce love"),
        ShortcutIconEntry("material_pets","home","Zwierzęta","Pets","kot pies zwierzaki cat dog"),
        ShortcutIconEntry("material_restaurant","home","Jedzenie","Food","restauracja kuchnia"),
        ShortcutIconEntry("material_local_cafe","home","Kawa","Coffee","herbata cafe surowce"),
        ShortcutIconEntry("material_shopping_cart","home","Zakupy","Shopping","sklep cart"),
        ShortcutIconEntry("material_kitchen","home","Kuchnia","Kitchen","dom cooking lodówka"),
        ShortcutIconEntry("settings","tools","Ustawienia","Settings","konfiguracja gear",R.string.settings),
        ShortcutIconEntry("root","tools","Root","Root","system security",R.string.root_slash),
        ShortcutIconEntry("material_terminal","tools","Terminal","Terminal","termux shell command konsola"),
        ShortcutIconEntry("material_code","tools","Kod","Code","programowanie dev github"),
        ShortcutIconEntry("material_data_object","tools","Dane JSON","JSON data","kod programming"),
        ShortcutIconEntry("material_build","tools","Narzędzia","Tools","build klucz naprawa"),
        ShortcutIconEntry("material_handyman","tools","Naprawa","Handyman","ustawienia narzędzia tools"),
        ShortcutIconEntry("material_bug_report","tools","Błędy","Bug reports","debug programowanie"),
        ShortcutIconEntry("material_extension","tools","Wtyczki","Extensions","plugin addon"),
        ShortcutIconEntry("material_apps","tools","Aplikacje","Apps","programy application"),
        ShortcutIconEntry("material_android","tools","Android","Android","apk shield apk apks xapk instalator"),
        ShortcutIconEntry("material_install_mobile","tools","Instalacja","Install","apk aplikacja"),
        ShortcutIconEntry("material_developer_mode","tools","Programista","Developer","development coding"),
        ShortcutIconEntry("material_tune","tools","Regulacja","Adjust","settings konfiguracja"),
        ShortcutIconEntry("material_history","tools","Historia","History","recent ostatnie"),
        ShortcutIconEntry("material_lock","security","Blokada","Lock","hasło security prywatne"),
        ShortcutIconEntry("material_lock_open","security","Odblokowane","Unlocked","otwarte public"),
        ShortcutIconEntry("material_vpn_key","security","Klucz","Key","vpn hasło password"),
        ShortcutIconEntry("material_shield","security","Tarcza","Shield","ochrona security nvidia"),
        ShortcutIconEntry("material_verified_user","security","Zaufane","Verified user","security bezpieczeństwo"),
        ShortcutIconEntry("material_fingerprint","security","Odcisk palca","Fingerprint","biometria privacy"),
        ShortcutIconEntry("material_visibility_off","security","Ukryte","Hidden","prywatność private"),
        ShortcutIconEntry("material_visibility","security","Widoczne","Visible","podgląd eye"),
        ShortcutIconEntry("material_gpp_good","security","Chronione","Protected","ochrona security"),
        ShortcutIconEntry("material_star","symbols","Gwiazdka","Star","ulubione favorite"),
        ShortcutIconEntry("material_flag","symbols","Flaga","Flag","marker oznaczenie"),
        ShortcutIconEntry("material_label","symbols","Etykieta","Label","tag nazwa"),
        ShortcutIconEntry("material_palette","symbols","Paleta","Palette","kolory sztuka design"),
        ShortcutIconEntry("material_brush","symbols","Pędzel","Brush","malowanie art"),
        ShortcutIconEntry("material_lightbulb","symbols","Pomysły","Ideas","żarówka lightbulb"),
        ShortcutIconEntry("material_sports_esports","symbols","Gry","Games","gaming pad"),
        ShortcutIconEntry("material_health_and_safety","symbols","Zdrowie","Health","medycyna medical"),
        ShortcutIconEntry("material_medical_services","symbols","Medycyna","Medical","zdrowie medicine"),
    ) }
    fun fold(s: String): String = Normalizer.normalize(s.lowercase(Locale.ROOT).replace('ł','l'), Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "")
    fun filter(group: String, query: String): List<ShortcutIconEntry> {
        val terms = fold(query).trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        return entries.filter { (group == ALL || it.group == group) && terms.all { term -> term in it.searchText } }
    }

    // The startup path validates a saved custom ID without allocating catalog rows or ImageVectors.
    fun isMaterialId(id: String): Boolean = when(id) {
        "material_insert_drive_file",
        "material_article",
        "material_text_snippet",
        "material_note",
        "material_note_add",
        "material_create_new_folder",
        "material_folder_special",
        "material_folder_shared",
        "material_snippet_folder",
        "material_content_copy",
        "material_save",
        "material_backup",
        "material_delete",
        "material_usb",
        "material_memory",
        "material_dns",
        "material_computer",
        "material_laptop",
        "material_phone_android",
        "material_tablet_android",
        "material_tv",
        "material_monitor",
        "material_devices",
        "material_router",
        "material_keyboard",
        "material_print",
        "material_scanner",
        "material_photo_library",
        "material_photo_album",
        "material_photo_camera",
        "material_wallpaper",
        "material_collections",
        "material_slideshow",
        "material_video_library",
        "material_videocam",
        "material_live_tv",
        "material_theaters",
        "material_play_circle",
        "material_audio_file",
        "material_library_music",
        "material_album",
        "material_headphones",
        "material_mic",
        "material_podcasts",
        "material_radio",
        "material_subtitles",
        "material_cloud_queue",
        "material_cloud_download",
        "material_cloud_upload",
        "material_cloud_done",
        "material_wifi",
        "material_lan",
        "material_public",
        "material_language",
        "material_link",
        "material_share",
        "material_sync",
        "material_swap_horiz",
        "material_bluetooth",
        "material_cast",
        "material_work",
        "material_business_center",
        "material_picture_as_pdf",
        "material_menu_book",
        "material_auto_stories",
        "material_library_books",
        "material_school",
        "material_assignment",
        "material_checklist",
        "material_event",
        "material_schedule",
        "material_calculate",
        "material_table_chart",
        "material_bar_chart",
        "material_receipt_long",
        "material_account_balance_wallet",
        "material_credit_card",
        "material_mail",
        "material_person",
        "material_people",
        "material_contacts",
        "material_favorite",
        "material_pets",
        "material_restaurant",
        "material_local_cafe",
        "material_shopping_cart",
        "material_kitchen",
        "material_terminal",
        "material_code",
        "material_data_object",
        "material_build",
        "material_handyman",
        "material_bug_report",
        "material_extension",
        "material_apps",
        "material_android",
        "material_install_mobile",
        "material_developer_mode",
        "material_tune",
        "material_history",
        "material_lock",
        "material_lock_open",
        "material_vpn_key",
        "material_shield",
        "material_verified_user",
        "material_fingerprint",
        "material_visibility_off",
        "material_visibility",
        "material_gpp_good",
        "material_star",
        "material_flag",
        "material_label",
        "material_palette",
        "material_brush",
        "material_lightbulb",
        "material_sports_esports",
        "material_health_and_safety",
        "material_medical_services" -> true
        else -> false
    }
}

/** Only the requested vector getter is invoked; Compose's vector cache never preloads the catalog. */
internal fun shortcutIconVector(id: String?): ImageVector = when (ShortcutIconIds.normalize(id)) {
    "folder" -> Icons.Default.Folder
    "folder_open" -> Icons.Default.FolderOpen
    "documents" -> Icons.Default.Description
    "downloads" -> Icons.Default.Download
    "archive" -> Icons.Default.Archive
    "folder_zip" -> Icons.Default.FolderZip
    "material_insert_drive_file" -> Icons.Default.InsertDriveFile
    "material_article" -> Icons.Default.Article
    "material_text_snippet" -> Icons.Default.TextSnippet
    "material_note" -> Icons.Default.Note
    "material_note_add" -> Icons.Default.NoteAdd
    "material_create_new_folder" -> Icons.Default.CreateNewFolder
    "material_folder_special" -> Icons.Default.FolderSpecial
    "material_folder_shared" -> Icons.Default.FolderShared
    "material_snippet_folder" -> Icons.Default.SnippetFolder
    "material_content_copy" -> Icons.Default.ContentCopy
    "material_save" -> Icons.Default.Save
    "material_backup" -> Icons.Default.Backup
    "material_delete" -> Icons.Default.Delete
    "storage" -> Icons.Default.Storage
    "sd" -> Icons.Default.SdCard
    "material_usb" -> Icons.Default.Usb
    "material_memory" -> Icons.Default.Memory
    "material_dns" -> Icons.Default.Dns
    "material_computer" -> Icons.Default.Computer
    "material_laptop" -> Icons.Default.Laptop
    "material_phone_android" -> Icons.Default.PhoneAndroid
    "material_tablet_android" -> Icons.Default.TabletAndroid
    "material_tv" -> Icons.Default.Tv
    "material_monitor" -> Icons.Default.Monitor
    "material_devices" -> Icons.Default.Devices
    "material_router" -> Icons.Default.Router
    "material_keyboard" -> Icons.Default.Keyboard
    "material_print" -> Icons.Default.Print
    "material_scanner" -> Icons.Default.Scanner
    "pictures" -> Icons.Default.Image
    "dcim" -> Icons.Default.CameraAlt
    "music" -> Icons.Default.MusicNote
    "movies" -> Icons.Default.Movie
    "material_photo_library" -> Icons.Default.PhotoLibrary
    "material_photo_album" -> Icons.Default.PhotoAlbum
    "material_photo_camera" -> Icons.Default.PhotoCamera
    "material_wallpaper" -> Icons.Default.Wallpaper
    "material_collections" -> Icons.Default.Collections
    "material_slideshow" -> Icons.Default.Slideshow
    "material_video_library" -> Icons.Default.VideoLibrary
    "material_videocam" -> Icons.Default.Videocam
    "material_live_tv" -> Icons.Default.LiveTv
    "material_theaters" -> Icons.Default.Theaters
    "material_play_circle" -> Icons.Default.PlayCircle
    "material_audio_file" -> Icons.Default.AudioFile
    "material_library_music" -> Icons.Default.LibraryMusic
    "material_album" -> Icons.Default.Album
    "material_headphones" -> Icons.Default.Headphones
    "material_mic" -> Icons.Default.Mic
    "material_podcasts" -> Icons.Default.Podcasts
    "material_radio" -> Icons.Default.Radio
    "material_subtitles" -> Icons.Default.Subtitles
    "cloud" -> Icons.Default.Cloud
    "material_cloud_queue" -> Icons.Default.CloudQueue
    "material_cloud_download" -> Icons.Default.CloudDownload
    "material_cloud_upload" -> Icons.Default.CloudUpload
    "material_cloud_done" -> Icons.Default.CloudDone
    "material_wifi" -> Icons.Default.Wifi
    "material_lan" -> Icons.Default.Lan
    "material_public" -> Icons.Default.Public
    "material_language" -> Icons.Default.Language
    "material_link" -> Icons.Default.Link
    "material_share" -> Icons.Default.Share
    "material_sync" -> Icons.Default.Sync
    "material_swap_horiz" -> Icons.Default.SwapHoriz
    "material_bluetooth" -> Icons.Default.Bluetooth
    "material_cast" -> Icons.Default.Cast
    "material_work" -> Icons.Default.Work
    "material_business_center" -> Icons.Default.BusinessCenter
    "material_picture_as_pdf" -> Icons.Default.PictureAsPdf
    "material_menu_book" -> Icons.Default.MenuBook
    "material_auto_stories" -> Icons.Default.AutoStories
    "material_library_books" -> Icons.Default.LibraryBooks
    "material_school" -> Icons.Default.School
    "material_assignment" -> Icons.Default.Assignment
    "material_checklist" -> Icons.Default.Checklist
    "material_event" -> Icons.Default.Event
    "material_schedule" -> Icons.Default.Schedule
    "material_calculate" -> Icons.Default.Calculate
    "material_table_chart" -> Icons.Default.TableChart
    "material_bar_chart" -> Icons.Default.BarChart
    "material_receipt_long" -> Icons.Default.ReceiptLong
    "material_account_balance_wallet" -> Icons.Default.AccountBalanceWallet
    "material_credit_card" -> Icons.Default.CreditCard
    "material_mail" -> Icons.Default.Mail
    "home" -> Icons.Default.Home
    "material_person" -> Icons.Default.Person
    "material_people" -> Icons.Default.People
    "material_contacts" -> Icons.Default.Contacts
    "material_favorite" -> Icons.Default.Favorite
    "material_pets" -> Icons.Default.Pets
    "material_restaurant" -> Icons.Default.Restaurant
    "material_local_cafe" -> Icons.Default.LocalCafe
    "material_shopping_cart" -> Icons.Default.ShoppingCart
    "material_kitchen" -> Icons.Default.Kitchen
    "settings" -> Icons.Default.Settings
    "root" -> Icons.Default.Security
    "material_terminal" -> Icons.Default.Terminal
    "material_code" -> Icons.Default.Code
    "material_data_object" -> Icons.Default.DataObject
    "material_build" -> Icons.Default.Build
    "material_handyman" -> Icons.Default.Handyman
    "material_bug_report" -> Icons.Default.BugReport
    "material_extension" -> Icons.Default.Extension
    "material_apps" -> Icons.Default.Apps
    "material_android" -> Icons.Default.Android
    "material_install_mobile" -> Icons.Default.InstallMobile
    "material_developer_mode" -> Icons.Default.DeveloperMode
    "material_tune" -> Icons.Default.Tune
    "material_history" -> Icons.Default.History
    "material_lock" -> Icons.Default.Lock
    "material_lock_open" -> Icons.Default.LockOpen
    "material_vpn_key" -> Icons.Default.VpnKey
    "material_shield" -> Icons.Default.Shield
    "material_verified_user" -> Icons.Default.VerifiedUser
    "material_fingerprint" -> Icons.Default.Fingerprint
    "material_visibility_off" -> Icons.Default.VisibilityOff
    "material_visibility" -> Icons.Default.Visibility
    "material_gpp_good" -> Icons.Default.GppGood
    "material_star" -> Icons.Default.Star
    "material_flag" -> Icons.Default.Flag
    "material_label" -> Icons.Default.Label
    "material_palette" -> Icons.Default.Palette
    "material_brush" -> Icons.Default.Brush
    "material_lightbulb" -> Icons.Default.Lightbulb
    "material_sports_esports" -> Icons.Default.SportsEsports
    "material_health_and_safety" -> Icons.Default.HealthAndSafety
    "material_medical_services" -> Icons.Default.MedicalServices
    else -> Icons.Default.Bookmark
}
