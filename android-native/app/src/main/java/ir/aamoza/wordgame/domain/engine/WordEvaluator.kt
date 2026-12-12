package ir.aamoza.wordgame.domain.engine

import ir.aamoza.wordgame.domain.model.LevelDefinition
import ir.aamoza.wordgame.domain.model.LexiconEntry
import ir.aamoza.wordgame.domain.model.WordCheckOutcome

object WordEvaluator {

    fun evaluateSwipedWord(
        level: LevelDefinition,
        rawWord: String,
        foundAnswers: List<String>,
        foundBonusWords: List<String>,
        lexiconByNormalized: Map<String, LexiconEntry>,
    ): WordCheckOutcome {
        val norm = PersianText.normalizePersian(rawWord)
        if (norm.length < 2) return WordCheckOutcome.Invalid
        if (!PersianText.canFormWord(norm, level.letters)) return WordCheckOutcome.Invalid

        val answerIndex = level.answers.indexOfFirst { PersianText.normalizePersian(it) == norm }
        if (answerIndex != -1) {
            val matchedWord = level.answers[answerIndex]
            val already = foundAnswers.any { PersianText.normalizePersian(it) == norm }
            return if (already) {
                WordCheckOutcome.AlreadyFound(matchedWord)
            } else {
                WordCheckOutcome.Answer(matchedWord, answerIndex)
            }
        }

        val lexEntry = lexiconByNormalized[norm]
        if (lexEntry != null) {
            val alreadyBonus = foundBonusWords.any { PersianText.normalizePersian(it) == norm }
            val displayWord = lexEntry.word
            return if (alreadyBonus) {
                WordCheckOutcome.AlreadyBonus(displayWord)
            } else {
                WordCheckOutcome.Bonus(displayWord)
            }
        }

        return WordCheckOutcome.Invalid
    }
}
