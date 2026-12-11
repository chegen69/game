package ir.aamoza.wordgame

import ir.aamoza.wordgame.domain.engine.CrosswordLayoutEngine
import ir.aamoza.wordgame.domain.engine.PersianText
import ir.aamoza.wordgame.domain.model.CrosswordMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CrosswordLayoutEngineTest {

    @Test
    fun buildsValidIntersectingCrosswordGridForConnectedWords() {
        val answers = listOf("بهار", "ابر", "راه", "بار")
        val layout = CrosswordLayoutEngine.buildCrosswordLayout(answers)
        assertEquals(CrosswordMode.CROSSWORD, layout.mode)
        assertTrue(layout.placedWords.size >= 2)
        assertTrue(layout.cols <= 10 && layout.rows <= 9)

        // Verify every cell has consistent normalized letters across intersecting memberships
        for (cell in layout.cells) {
            for (m in cell.memberships) {
                val letters = PersianText.splitPersianLetters(m.word)
                assertEquals(cell.normLetter, PersianText.normalizePersian(letters[m.charIndex]))
            }
        }
    }

    @Test
    fun fallsBackToRowsWhenWordsShareNoLetters() {
        val answers = listOf("سرد", "ناب")
        val layout = CrosswordLayoutEngine.buildCrosswordLayout(answers)
        assertEquals(CrosswordMode.ROWS, layout.mode)
        assertEquals(2, layout.unplacedWords.size)
    }
}
