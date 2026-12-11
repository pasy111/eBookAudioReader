# eBookAudioReader — Czytacz (wersja Reverb)

[English instructions](README.en.md)

Fork aplikacji [malcerz/eBookAudioReader](https://github.com/malcerz/eBookAudioReader) uproszczony do czytnika e-booków z czytaniem na głos przez Reverb. Aplikacja działa lokalnie na Androidzie 10 lub nowszym (ARM64). Internet jest potrzebny tylko do pobrania modeli.

## Funkcje

- E-booki EPUB, klasyczny MOBI (KF7) i TXT UTF-8 bez DRM. Importowany jest tekst wraz z osadzonymi ilustracjami i okładkami (JPEG, PNG, GIF, WebP, BMP; animacje jako nieruchomy obraz). Nie odtwarza oryginalnego CSS ani samodzielnych grafik wektorowych SVG.
- Pełnoekranowy czytnik: polskie dzielenie wyrazów, justowanie, tekst opływający wycięcie aparatu, trzy niezależne profile wyglądu.
- Numeracja stron jak w czytniku PocketBook: każdy rozdział zaczyna się na nowej stronie, a liczbę stron można dopasować do PocketBooka.
- Czytanie na głos (TTS) silnikiem Reverb: CPU INT8 lub GPU Vulkan INT4, także własnym głosem z próbki WAV. Myślniki dialogowe są czytane jako pauzy.
- Benchmark szybkości i zużycia energii TTS oraz liczby wątków CPU.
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
- Koło zębate: ustawienia TTS i Czytanie.

W obrębie jednego wiersza słowo może zostać rozdzielone wycięciem aparatu bez dywizu (np. „prze   rywa”). Zwykłe przenoszenie między wierszami nadal korzysta z polskich reguł.

W ustawieniach Czytanie wybierz krój i rozmiar czcionki, kolory, odstępy liter i słów, interlinię, dodatkowy odstęp akapitów, marginesy, justowanie i geometrię wycięcia aparatu. Zapisz profil. Zmiana wyglądu nie zmienia zapisanych offsetów książki.

## 3. Strony jak w PocketBooku

Numer strony na pasku (np. 57/412) jest liczony tak jak w czytniku PocketBook, niezależnie od czcionki w telefonie: każdy rozdział EPUB (oraz podział strony w MOBI) zaczyna nową stronę, ilustracja zajmuje osobną stronę, a tekst wypełnia strony wiersz po wierszu.

Aby numery zgadzały się z Twoim PocketBookiem, dotknij numeru strony i wybierz Dopasuj do PocketBooka. Podaj liczbę wszystkich stron tej książki na PocketBooku, a dla większej dokładności także numer strony PocketBooka w miejscu, w którym jesteś w telefonie. Dopasowanie obowiązuje dla kolejnych książek, dopóki nie zmienisz czcionki ani marginesów na PocketBooku. Przycisk Domyślne przywraca ustawienia początkowe.

Numery są przybliżeniem układu PocketBooka i mogą różnić się o stronę. Książki zaimportowane przed tą wersją otwórz ponownie z pliku, aby rozdziały zaczynały się od nowej strony.

## 4. Czytanie na głos (TTS)

W ustawieniach TTS pobierz wariant Reverb lub wskaż jego pliki. Dostępne są tempo i liczba wątków CPU.

Przycisk książki z symbolem Play tuż za numerem strony rozpoczyna czytanie od bieżącego miejsca; ponowne dotknięcie zatrzymuje. Przytrzymaj go, aby otworzyć menu TTS, w tym czytanie własnego wpisanego lub wklejonego tekstu.

Reverb oferuje CPU INT8 oraz Vulkan INT4 (wymaga kompatybilnego GPU i sterownika Vulkan). Wybierz model i dekoder odpowiednie dla wariantu. Własny głos: zainstaluj enkoder, wskaż czystą próbkę WAV (3–20 s), podaj dokładną transkrypcję i nazwę, a następnie utwórz głos lokalnie. Używaj głosów, do których masz zgodę. Enkoder własnego głosu działa na CPU. Wagi Reverb są przeznaczone do użytku niekomercyjnego (CC BY-NC 4.0).

Myślniki dialogowe („— Chodź tu — powiedział.”) nie są odczytywane; model robi w ich miejscu krótką pauzę. Wyrazy z łącznikiem (biało-czerwony) i liczby ujemne pozostają bez zmian.

Benchmark modelu mierzy szybkość syntezy i energię telefonu bez odtwarzania dźwięku. Odłącz ładowarkę i zachowaj stałą jasność ekranu. Benchmark wątków porównuje konfiguracje CPU; nie dotyczy Vulkan.

## 5. Język i pomoc

W ustawieniach wybierz Polski lub English. Instrukcję można ponownie otworzyć z ustawień lub menu pod długim przytrzymaniem numeru strony/procentu. Nie usuwa to otwartej książki.

Autor oryginalnej aplikacji: [Postaw mi kawę](https://buycoffee.to/malcerz)
