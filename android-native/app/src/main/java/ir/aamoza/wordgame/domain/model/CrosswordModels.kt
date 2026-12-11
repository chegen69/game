package ir.aamoza.wordgame.domain.model

enum class WordDirection { H, V }

enum class CrosswordMode { CROSSWORD, ROWS }

data class CellMembership(
    val answerIndex: Int,
    val charIndex: Int,
    val word: String,
)

data class CrosswordCell(
    val row: Int,
    val col: Int,
    val displayLetter: String,
    val normLetter: String,
    val memberships: List<CellMembership>,
)

data class PlacedWord(
    val word: String,
    val answerIndex: Int,
    val row: Int,
    val col: Int,
    val direction: WordDirection,
    val length: Int,
)

data class UnplacedWord(
    val word: String,
    val answerIndex: Int,
)

data class CrosswordLayoutResult(
    val mode: CrosswordMode,
    val rows: Int,
    val cols: Int,
    val cells: List<CrosswordCell>,
    val cellMap: Map<Pair<Int, Int>, CrosswordCell>,
    val placedWords: List<PlacedWord>,
    val unplacedWords: List<UnplacedWord>,
)
