# eBookAudioReader — Czytacz (Reverb edition)

A fork of [malcerz/eBookAudioReader](https://github.com/malcerz/eBookAudioReader) reduced to an e-book reader with Reverb text-to-speech. The app runs locally on Android 10 or newer (ARM64). Internet is needed only to download models.

## Features

- DRM-free EPUB, classic MOBI (KF7) and UTF-8 TXT e-books. Imports text with embedded illustrations and covers (JPEG, PNG, GIF, WebP, BMP; animated images shown as stills). Original CSS and standalone SVG vector graphics are not rendered.
- Full-screen reader: Polish hyphenation, justification, text flowing around the camera cutout, three independent appearance profiles.
- Page numbers like on a PocketBook reader: every chapter starts on a new page, and the page count can be fitted to your PocketBook.
- Text-to-speech (TTS) with Reverb: CPU INT8 or GPU Vulkan INT4, including custom voices from WAV samples. Dialogue dashes are read as pauses.
- TTS speed, energy and CPU-thread benchmarks.
- Polish and English interface. The speech model is configured for Polish.

## 1. Installation and first launch

Download the APK from the latest Release of this repository and install it. Android may ask permission to install from that source. The app uses the same package name as the original; if the original is installed with a different signature, uninstall it first.

If no book has been opened, the reader displays this guide. Select the folder icon on the toolbar. If the toolbar is hidden, tap the center of the screen. Choose a local book file. The app remembers the last book and position.

## 2. Reading and gestures

- Bottom 20% of the screen: next page. Top 20%: previous page.
- Vertical swipe: smooth text scrolling. Swipe up within the right-edge strip (up to 32 dp) to brighten text or down to darken it. Grayscale 0–255 is saved in the active profile; background and screen brightness remain unchanged.
- Center of the screen: show or hide the toolbar and system bars.
- Two-finger pinch: decrease or increase font size. A change in finger separation equal to the screen width changes the font size by 25%.
- Page number (left) or percentage (right): jump to a page or percentage position.
- Magnifying glass: text search. Palette icon: switch profile (long press opens settings).
- Gear icon: TTS and Reading settings.

Within a single line, a word may be split across the camera cutout without a hyphen (e.g. “inter   rupt”). Normal line wrapping retains Polish hyphenation rules.

In Reading settings, choose font family and size, colors, letter and word spacing, line height, additional paragraph spacing, margins, justification and camera cutout geometry. Save the profile. Appearance changes preserve book offsets.

## 3. PocketBook pages

The page number on the toolbar (e.g. 57/412) is counted the way a PocketBook reader counts it, independent of the phone's font: every EPUB chapter (and MOBI page break) starts a new page, an illustration takes a page of its own, and text fills pages line by line.

To make the numbers match your PocketBook, tap the page number and choose Match PocketBook. Enter the total page count of this book on the PocketBook and, for better accuracy, the PocketBook page at the place you are now on the phone. The fit is kept for other books as long as you do not change the font or margins on the PocketBook. Defaults restores the initial settings.

The numbers approximate the PocketBook layout and may differ by a page. Reopen books imported before this version from their file so that chapters start on a new page.

## 4. Text-to-speech (TTS)

In TTS settings, download a Reverb variant or select its files. Speed and CPU-thread controls are available.

The book/play button immediately after the page number starts reading from the current position; tap again to stop. Long press opens the TTS menu, including reading your own typed or pasted text.

Reverb offers CPU INT8 and Vulkan INT4 (requires a compatible GPU and Vulkan driver). Select the model and decoder for your variant. For a custom voice, install the encoder, select a clean WAV sample (3–20 s), enter its exact transcript and a name, then create the voice locally. Use voices you have permission to use. The custom voice encoder runs on CPU. Reverb weights are for non-commercial use (CC BY-NC 4.0).

Dialogue dashes (“— Come here — he said.”) are not read aloud; the model pauses briefly instead. Hyphenated words and negative numbers are left as they are.

The model benchmark measures synthesis speed and phone energy without playing audio. Unplug the charger and keep screen brightness constant. The thread benchmark compares CPU configurations; it does not apply to Vulkan.

## 5. Language and help

Choose Polski or English in settings. Reopen this guide from settings or the menu reached by long-pressing the page number/percentage. This does not delete the open book.

Original app author: [Buy me a coffee](https://buycoffee.to/malcerz)
