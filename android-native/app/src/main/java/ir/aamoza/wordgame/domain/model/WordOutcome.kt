package ir.aamoza.wordgame.domain.model

sealed interface WordCheckOutcome {
    data class Answer(val matchedWord: String, val answerIndex: Int) : WordCheckOutcome
    data class AlreadyFound(val matchedWord: String) : WordCheckOutcome
    data class Bonus(val matchedWord: String) : WordCheckOutcome
    data class AlreadyBonus(val matchedWord: String) : WordCheckOutcome
    data object Invalid : WordCheckOutcome
}
