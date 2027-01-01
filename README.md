# Kitabikeeda

**Kitabikeeda** (किताबी कीड़ा) is an Aniyomi-inspired Android book discovery, bookshelf, and offline reader app built with **Kotlin**, **Jetpack Compose**, **Material 3**, **Room**, and a pluggable **Source / Extension** architecture for legal **public-domain and open-access** books.

## Features

- **Pluggable Sources & Extensions (Aniyomi-style)**
  - Toggle built-in open catalogs on/off, test feed reachability, and search across all active sources at once with **Global Search**.
  - Add custom **OPDS 1.2 / Atom** feeds or **Gutendex-compatible JSON** APIs, or import an entire **JSON extension repository manifest**.
- **Built-in Open-Access Sources**
  - **Project Gutenberg** via [Gutendex API](https://gutendex.com/books/) (70,000+ classics with EPUB, TXT, HTML, covers)
  - **Standard Ebooks** via public Atom new-releases feed & public catalog search
  - **Open Library** (`openlibrary.org/search.json`) filtered to public-domain full text with IA download resolution
  - **Internet Archive** (`archive.org/advancedsearch.php`) filtered to public-domain texts with metadata file resolution
  - **Gutenberg OPDS Feed** (`gutenberg.org/ebooks/search.opds/`) powered by the built-in OPDS 1.2 XML parser
  - *(Note: Standard Ebooks' `/feeds/opds` endpoint requires a Patrons Circle account; users who have one can add it as a custom source. DOAB's REST API restricts some IPs/regions and can be added via custom source if reachable from your network.)*
- **Bookshelf / Library**
  - Track books across **All**, **Reading**, **Want to Read**, **Finished**, and **Offline** tabs.
  - Organize titles into custom **Collections** (e.g., *Favorites*, *Classics*, *Philosophy*, *Sci-Fi*, or your own shelves).
  - Persistent reading progress bars and cover cards with warm illustrated fallbacks.
- **Offline Downloads**
  - Download EPUB, TXT, PDF, or HTML editions directly into app-private storage with live progress tracking and one-tap cleanup in Settings.
- **Built-in EPUB & TXT Reader**
  - Pure-Kotlin EPUB spine/chapter parser & Project Gutenberg TXT parser (strips boilerplate headers/footers and splits chapters).
  - **4 cozy themes**: Paper, Sepia, Dusk, Night.
  - Customizable font family (Serif / Sans / Mono), font size, line spacing, and justified paragraphs.
  - Tap-to-toggle reader chrome, chapter picker, progress slider, auto-saved reading position, and chapter bookmarks.

## Custom Extension Repository JSON Format

You can host a JSON file on HTTPS (e.g., GitHub raw) or paste it directly into **Sources → Import Repo JSON**:

```json
{
  "name": "My Open Books Repo",
  "description": "Custom public-domain & open-access catalogs",
  "sources": [
    {
      "id": "gutenberg_opds_mirror",
      "name": "Project Gutenberg OPDS",
      "description": "Browse Project Gutenberg via OPDS 1.2",
      "baseUrl": "https://www.gutenberg.org/ebooks/search.opds/?sort_order=downloads",
      "type": "OPDS",
      "language": "en",
      "badge": "OPDS 1.2"
    }
  ]
}
```

Supported `type` values: `OPDS`, `GUTENDEX`, `OPEN_LIBRARY`, `INTERNET_ARCHIVE`, `STANDARD_EBOOKS`.

## Tech Stack

- **Kotlin 2.0.21** + **Jetpack Compose** (Compose BOM `2024.10.01`) + **Material 3**
- **Navigation Compose** (`2.8.4`) + **ViewModel / StateFlow**
- **Room** (`2.6.1`, KSP) for library, collections, bookmarks, and source configs
- **OkHttp** (`4.12.0`) + **kotlinx.serialization** (`1.7.3`) + **Coil Compose** (`2.7.0`)
- **Pure-JVM** OPDS XML parser, EPUB parser, and TXT chapter parser (covered by JUnit unit tests)

## Build & Test

Requires **JDK 17+**, **Gradle 8.8+**, and **Android SDK 35** (`ANDROID_HOME`).

```bash
# Run unit tests
gradle testDebugUnitTest

# Build debug APK
gradle assembleDebug
```

The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.
