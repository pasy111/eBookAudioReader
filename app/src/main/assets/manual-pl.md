# eBookAudioReader — Czytacz (wersja Reverb)

[English instructions](README.en.md)

Fork aplikacji [malcerz/eBookAudioReader](https://github.com/malcerz/eBookAudioReader): czytnik e-booków z czytaniem na głos przez Reverb i odtwarzaczem audiobooków zsynchronizowanym z tekstem przez Whisper. Aplikacja działa lokalnie na Androidzie 10 lub nowszym (ARM64). Internet jest potrzebny tylko do pobrania modeli.

## Funkcje

- E-booki EPUB, klasyczny MOBI (KF7) i TXT UTF-8 bez DRM. Importowany jest tekst wraz z osadzonymi ilustracjami i okładkami (JPEG, PNG, GIF, WebP, BMP; animacje jako nieruchomy obraz). Nie odtwarza oryginalnego CSS ani samodzielnych grafik wektorowych SVG.
- Pełnoekranowy czytnik: polskie dzielenie wyrazów, justowanie, tekst opływający wycięcie aparatu, trzy niezależne profile wyglądu.
- Numeracja stron jak w czytniku PocketBook: każdy rozdział zaczyna się na nowej stronie, a liczbę stron można dopasować do PocketBooka.
- Czytanie na głos (TTS) polskim lektorem Reverb (INT8, procesor). Myślniki dialogowe są czytane jako pauzy.
- Lokalny odtwarzacz audiobooków z zapamiętaniem folderu, pliku, pozycji i prędkości (1–2×), także w tle.
- Dwukierunkowa synchronizacja e-book ↔ audiobook lokalnym modelem Whisper.
- Polski i angielski interfejs. Model mowy jest skonfigurowany do języka polskiego.

## 1. Instalacja i pierwsze uruchomienie

Pobierz plik APK z najnowszego Release tego repozytorium i zainstaluj go. Android może poprosić o zezwolenie na instalację z danego źródła. Aplikacja ma ten sam identyfikator co oryginał; jeśli oryginał jest zainstalowany z innym podpisem, najpierw go odinstaluj.

Jeżeli nie otwarto jeszcze książki, czytnik wyświetla tę instrukcję. Wybierz ikonę folderu na pasku. Jeżeli pasek jest ukryty, dotknij środka ekranu. Wskaż lokalny plik książki. Aplikacja zapamięta ostatnią książkę i pozycję.

## 2. Czytanie i gesty

- Dolne 20% ekranu: następna strona. Górne 20%: poprzednia.
- Przesuwanie pionowe: płynne przewijanie tekstu. Przy prawej krawędzi (pas do 32 dp) przesunięcie palcem w górę rozjaśnia czcionkę, w dół przyciemnia. Odcień 0–255 zapisywany jest w aktywnym profilu; tło i jasność ekranu pozostają bez zmian.
- Środek ekranu: pokaż lub ukryj pasek i paski systemowe.
- Szczypanie dwoma palcami: zmniejsz lub zwiększ czcionkę. Zmiana rozstawu o szerokość ekranu odpowiada zmianie rozmiaru o 25%.
- Numer strony (po lewej) lub procent (po prawej): skok do strony lub pozycji procentowej.
- Lupka: wyszukiwanie tekstu. Ikona palety: zmiana profilu (długie przytrzymanie otwiera ustawienia).
- Koło zębate: ustawienia (zakładki Czytanie, Głos i Audiobook). Ikona słuchawek otwiera od razu zakładkę Audiobook.

W obrębie jednego wiersza słowo może zostać rozdzielone wycięciem aparatu bez dywizu (np. „prze   rywa”). Zwykłe przenoszenie między wierszami nadal korzysta z polskich reguł.

W zakładce Czytanie wybierz profil, motyw (kolor tła), jasność tekstu, krój i rozmiar czcionki, odstęp wierszy, marginesy i wyrównanie. Podgląd na górze pokazuje efekt od razu, a zmiany zapisują się automatycznie w wybranym profilu. Rzadziej używane opcje (nazwa profilu, odstępy akapitów, słów i liter, marginesy górny i dolny, wycięcie aparatu) są pod „Więcej opcji”.

## 3. Strony jak w PocketBooku

Numer strony na pasku (np. 57/412) jest liczony tak jak w czytniku PocketBook, niezależnie od czcionki w telefonie: każdy rozdział EPUB (oraz podział strony w MOBI) zaczyna nową stronę, ilustracja zajmuje osobną stronę, a tekst wypełnia strony wiersz po wierszu.

Aby numery zgadzały się z Twoim PocketBookiem, dotknij numeru strony i wybierz Dopasuj do PocketBooka. Podaj liczbę wszystkich stron tej książki na PocketBooku, a dla większej dokładności także numer strony PocketBooka w miejscu, w którym jesteś w telefonie. Dopasowanie obowiązuje dla kolejnych książek, dopóki nie zmienisz czcionki ani marginesów na PocketBooku. Przycisk Domyślne przywraca ustawienia początkowe.

Numery są przybliżeniem układu PocketBooka i mogą różnić się o stronę. Książki zaimportowane przed tą wersją otwórz ponownie z pliku, aby rozdziały zaczynały się od nowej strony.

## 4. Czytanie na głos (TTS)

W zakładce Głos pobierz polskiego lektora Reverb (działa offline na procesorze) i ustaw tempo czytania. Przycisk Odsłuchaj próbkę pozwala sprawdzić głos. Jeśli masz już pliki modelu, wybierz „Mam już pliki modelu – wskaż je”.

Przycisk książki z symbolem Play tuż za numerem strony rozpoczyna czytanie od bieżącego miejsca; ponowne dotknięcie zatrzymuje. Przytrzymaj go, aby otworzyć menu TTS, w tym czytanie własnego wpisanego lub wklejonego tekstu.

Myślniki dialogowe („— Chodź tu — powiedział.”) nie są odczytywane; lektor robi w ich miejscu krótką pauzę. Wyrazy z łącznikiem (biało-czerwony) i liczby ujemne pozostają bez zmian. Wagi Reverb są przeznaczone do użytku niekomercyjnego (CC BY-NC 4.0).

## 5. Audiobook i synchronizacja

W zakładce Audiobook wybierz folder z plikami audio tej książki. Aplikacja zapamiętuje folder, plik, pozycję i prędkość osobno dla każdej książki. Odtwarzacz ma przewijanie o 30 sekund, wybór pliku lub rozdziału oraz prędkość 1–2×. Odtwarzanie działa w tle. Gdy nagranie ma okładkę, dotknij jej, aby wyświetlać ją podczas słuchania; dotknięcie okładki na ekranie wraca do tekstu.

Synchronizacja wymaga modelu Whisper. W zakładce Audiobook wybierz Pobierz model Whisper (whisper.cpp small q8_0, ok. 264 MB); po pobraniu model zostanie wybrany automatycznie. Możesz też wskazać własny plik .bin. Słuchaj od miejsca w książce znajduje w nagraniu bieżący fragment e-booka. Czytaj od miejsca w nagraniu rozpoznaje ostatnie 12 sekund usłyszanego dźwięku i przenosi tekst do tego miejsca; przy niejednoznacznym dopasowaniu próbuje dłuższych fragmentów. Kalibracja (⅓ i ⅔ książki) poprawia trafność szukania w nagraniu.

## 6. Język i pomoc

W ustawieniach przełącz język przyciskiem PL/EN w prawym górnym rogu. Instrukcję można ponownie otworzyć ikoną książki w ustawieniach lub menu pod długim przytrzymaniem numeru strony/procentu. Nie usuwa to otwartej książki.

Autor oryginalnej aplikacji: [Postaw mi kawę](https://buycoffee.to/malcerz)
