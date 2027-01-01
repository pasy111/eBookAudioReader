package pl.czytacz.tts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PolishNormalizerTest {
    private fun check(vararg cases: Pair<String, String>) =
        cases.forEach { (raw, spoken) -> assertEquals(raw, spoken, PolishNormalizer.word(PolishNormalizer.clean(raw))) }

    @Test fun ellipsisIsNeverSpoken() = check(
        "…" to "", "..." to "", "tak…" to "tak.", "tak..." to "tak.", "...i" to "i", "…i" to "i", "no...nie" to "no, nie",
        "co...?" to "co?", "co?..." to "co?", "tak...," to "tak,", "koniec...”" to "koniec.", "(…)" to "",
    )

    @Test fun dashesAndHyphensAreNeverSpoken() = check(
        "-" to ",", "—" to ",", "–" to ",", "--" to ",", "—Chodź" to "Chodź", "tu—" to "tu,", "tak—powiedział" to "tak, powiedział",
        "biało-czerwony" to "biało czerwony", "10-15" to "dziesięć piętnaście", "-5" to "minus pięć", "tu…—" to "tu,",
    )

    @Test fun otherSymbolsAreNeverSpoken() = check(
        "„Tak”," to "Tak,", "»Nie«" to "Nie", "*ważne*" to "ważne", "***" to "", "i/lub" to "i lub", "#1" to "jeden", "•" to "",
        "sło\u00ADwo" to "słowo", "😀" to "", "Co?!" to "Co?!", "Nie!!!" to "Nie!",
    )

    @Test fun meaningIsKept() = check(
        "słowo" to "słowo", "Koniec." to "Koniec.", "np." to "na przykład", "50%" to "pięćdziesiąt procent", "%" to "procent",
        "50%," to "pięćdziesiąt procent,", "20°C" to "dwadzieścia stopni Celsjusza", "3,5" to "trzy przecinek pięć",
        "d'Artagnan" to "d'Artagnan", "12:30" to "dwanaście:trzydzieści", "m.in." to "między innymi",
    )

    @Test fun onlySafeCharactersReachTheVoice() {
        for (code in 0x21..0x2FFF) {
            val c = code.toChar()
            for (raw in listOf("$c", "a$c", "${c}a", "a${c}b")) {
                val out = PolishNormalizer.word(PolishNormalizer.clean(raw))
                assertTrue("U+${code.toString(16)}: $raw -> $out", out.all {
                    it.isLetterOrDigit() || it in " .,;:!?'\u2019" || it.category == CharCategory.NON_SPACING_MARK
                })
            }
        }
    }
}
