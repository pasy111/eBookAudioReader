# eBookAudioReader — Czytacz (Reverb edition)

A fork of [malcerz/eBookAudioReader](https://github.com/malcerz/eBookAudioReader): an e-book reader with Reverb text-to-speech and an audiobook player synchronized with the text through Whisper. The app runs locally on Android 10 or newer (ARM64). Internet is needed only to download models.

## Features

- DRM-free EPUB, classic MOBI (KF7) and UTF-8 TXT e-books. Imports text with embedded illustrations and covers (JPEG, PNG, GIF, WebP, BMP; animated images shown as stills). Original CSS and standalone SVG vector graphics are not rendered.
- Full-screen reader: Polish hyphenation, justification, text flowing around the camera cutout, three independent appearance profiles.
- Page numbers like on a PocketBook reader: every chapter starts on a new page, and the page count can be fitted to your PocketBook.
- Text-to-speech (TTS) with the Reverb Polish voice (INT8, CPU). Dialogue dashes are read as pauses.
- Local audiobook player with remembered folder, track, position and speed (1–2×), including background playback.
- Two-way e-book ↔ audiobook synchronization with a local Whisper model.
- Library of many books: each keeps its position, audiobook and synchronization.
- A photo of the page on another e-reader (e.g. PocketBook) or of a paper book takes you to the same place in the app and in the audiobook; it also works the other way.
- Long press on a word: read aloud or play the audiobook from there.
- Polish and English interface. The speech model is configured for Polish.

## 1. Installation and first launch

Download the APK from the latest Release of this repository and install it. Android may ask permission to install from that source. The app uses the same package name as the original; if the original is installed with a different signature, uninstall it first.

If no book has been opened, the reader displays this guide. Select the folder icon (Library) on the toolbar and Add book. If the toolbar is hidden, tap the center of the screen. The app opens the book you read last.

## 2. Reading and gestures

- Right third of the screen: next page. Left third: previous page.
- Vertical swipe: smooth text scrolling. Swipe up within the right-edge strip (up to 32 dp) to brighten text or down to darken it. Grayscale 0–255 is saved in the active profile; background and screen brightness remain unchanged.
- Center of the screen, or a swipe up from the bottom edge: show the toolbar. While it is shown, a tap on the text only hides it (no page turn).
- Two-finger pinch: decrease or increase font size. A change in finger separation equal to the screen width changes the font size by 25%.
- Page number (left) or percentage (right): jump to a page or percentage position.
- Long press on a word: menu with Read aloud from here (TTS) and Play the audiobook from here.
- Camera icon: find the place from a photo of another e-reader's page.
- Magnifying glass: text search. Palette icon: switch profile (long press opens settings).
- Gear icon: settings (Reading, Voice and Audiobook tabs). The headphones icon opens the Audiobook tab directly.

Within a single line, a word may be split across the camera cutout without a hyphen (e.g. “inter   rupt”). Normal line wrapping retains Polish hyphenation rules.

In the Reading tab, choose a profile, theme (background color), text brightness, font family and size, line spacing, margins and justification. The preview at the top shows the result immediately, and changes are saved to the selected profile automatically. Less common options (profile name, paragraph, word and letter spacing, top and bottom margins, camera cutout) are under “More options”.

## 3. Library

The folder icon opens the library: book cards with a cover (the first illustration, or a coloured cover with initials), progress, last read date and an audiobook badge. The book you are reading now is at the top; with more books a title search appears. Tap a card to open the book: its reading position, audiobook folder, track, audio position, speed and synchronization calibration come back. Add book imports a new book (importing the same book again keeps its state). The ⋮ menu on a card lets you rename a book or remove it from the library; audiobook files and the Whisper model stay. Long-pressing the folder icon opens the file picker directly.

## 4. Sync with the e-reader (PocketBook) and the paper book

**E-reader → app.** The camera icon (long press opens the camera directly) lets you photograph a page of the same book on another e-reader (e.g. PocketBook) or pick the photo from the gallery. The app recognizes the text on the phone (no internet), finds the passage in the open book and jumps there. You can then start the audiobook from that passage (through Whisper) or read aloud. A sharp photo of the whole page without glare works best. When the photo shows the PocketBook page number (e.g. 203 / 455), the app fits its page numbers to it; after 1–3 photos the page numbers match.

**Paper book → app.** Take a photo of a page or of the whole spread of the paper book in the same way. For a spread the app reads both pages separately and asks which one to continue from. Page numbers printed in the header or footer are remembered for the book.

**App → paper book.** Camera icon → App → paper book shows the page number in the paper edition (worked out from photos; approximate after one photo, exact after a spread or two photos from different places) and the first words of the passage to continue from.

**App → e-reader.** Camera icon → App → e-reader shows a short phrase from the current place that occurs only once in the book (type it into the PocketBook search), the PocketBook page number and the percentage. Copy phrase puts it on the clipboard.

## 5. PocketBook pages

The page number on the toolbar (e.g. 57/412) is counted the way a PocketBook reader counts it, independent of the phone's font: every EPUB chapter (and MOBI page break) starts a new page, an illustration takes a page of its own, and text fills pages line by line.

To make the numbers match your PocketBook, tap the page number and choose Match PocketBook. Enter the total page count of this book on the PocketBook and, for better accuracy, the PocketBook page at the place you are now on the phone. The fit is kept for other books as long as you do not change the font or margins on the PocketBook. Defaults restores the initial settings.

The numbers approximate the PocketBook layout and may differ by a page. Reopen books imported before this version from their file so that chapters start on a new page.

## 6. Text-to-speech (TTS)

In the Voice tab, download the Reverb Polish voice (runs offline on the CPU) and set the reading speed. Play sample lets you check the voice. If you already have the model files, choose “I already have the model files – select them”.

The book/play button immediately after the page number starts reading from the current position; tap again to stop. Long press opens the TTS menu, including reading your own typed or pasted text.

Dialogue dashes (“— Come here — he said.”) are not read aloud; the voice pauses briefly instead. Hyphenated words and negative numbers are left as they are. Reverb weights are for non-commercial use (CC BY-NC 4.0).

## 7. Audiobook and synchronization

In the Audiobook tab, choose the folder with this book's audio files. The app remembers the folder, file, position and speed separately for each book. The player offers 30-second skips, file or chapter selection and 1–2× speed. Playback continues in the background. When the recording has a cover, tap it to show it while listening; tapping the cover on screen returns to the text.

Synchronization needs a Whisper model. In the Audiobook tab choose Download Whisper model (whisper.cpp small q8_0, about 264 MB); it is selected automatically when the download finishes. You can also choose your own .bin file. Listen from the book position finds the current e-book passage in the recording. Read from the audio position recognizes the last 12 seconds you heard and moves the text there; if the match is ambiguous it tries longer samples. Calibration (⅓ and ⅔ of the book) improves the search in the recording.

## 8. Language and help

Switch the language with the PL/EN button in the top right corner of settings. Reopen this guide with the book icon in settings or the menu reached by long-pressing the page number/percentage. This does not delete the open book.

Original app author: [Buy me a coffee](https://buycoffee.to/malcerz)
