package ir.aamoza.wordgame

import ir.aamoza.wordgame.domain.engine.PersianText
import ir.aamoza.wordgame.domain.engine.WordEvaluator
import ir.aamoza.wordgame.domain.model.LevelDefinition
import ir.aamoza.wordgame.domain.model.LexiconEntry
import ir.aamoza.wordgame.domain.model.WordCategory
import ir.aamoza.wordgame.domain.model.WordCheckOutcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PersianTextAndEvaluatorTest {

    @Test
    fun normalizePersianUnifiesArabicAndHamzaVariants() {
        assertEquals("کتاب", PersianText.normalizePersian("كتاب"))
        assertEquals("ایرانی", PersianText.normalizePersian("ايراني"))
        assertEquals("اباد", PersianText.normalizePersian("آباد"))
        assertEquals("۱۲۳", PersianText.toPersianDigits(123))
    }

    @Test
    fun canFormWordRespectsLetterMultiplicity() {
        val wheel = listOf("م", "ا", "ه", "ش")
        assertTrue(PersianText.canFormWord("ماه", wheel))
        assertTrue(PersianText.canFormWord("شام", wheel))
        assertFalse(PersianText.canFormWord("ماما", wheel)) // only one م and one ا
        assertFalse(PersianText.canFormWord("آباد", wheel))
    }

    @Test
    fun evaluatorDistinguishesAnswersBonusAndDuplicates() {
        val level = LevelDefinition(
            id = 10,
            chapterId = 1,
            letters = listOf("م", "ا", "ه", "ش"),
            answers = listOf("ماه", "شام"),
            difficulty = "خیلی ساده",
            difficultyScore = 10,
            rewardCoins = 111,
            category = WordCategory.NATURE,
            source = "curated",
        )
        val lexicon = mapOf(
            "ماه" to LexiconEntry("ماه", "ماه", 3, 1, WordCategory.NATURE),
            "شام" to LexiconEntry("شام", "شام", 3, 1, WordCategory.GENERAL),
            "مه" to LexiconEntry("مه", "مه", 2, 1, WordCategory.NATURE),
        )

        val ans = WordEvaluator.evaluateSwipedWord(level, "ماه", emptyList(), emptyList(), lexicon)
        assertTrue(ans is WordCheckOutcome.Answer)

        val dup = WordEvaluator.evaluateSwipedWord(level, "ماه", listOf("ماه"), emptyList(), lexicon)
        assertTrue(dup is WordCheckOutcome.AlreadyFound)

        val bonus = WordEvaluator.evaluateSwipedWord(level, "مه", listOf("ماه"), emptyList(), lexicon)
        assertTrue(bonus is WordCheckOutcome.Bonus)

        val invalid = WordEvaluator.evaluateSwipedWord(level, "شما", emptyList(), emptyList(), lexicon)
        assertTrue(invalid is WordCheckOutcome.Invalid)
    }
}
