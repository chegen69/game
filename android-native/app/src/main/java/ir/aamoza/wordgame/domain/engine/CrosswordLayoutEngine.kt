package ir.aamoza.wordgame.domain.engine

import ir.aamoza.wordgame.domain.model.CellMembership
import ir.aamoza.wordgame.domain.model.CrosswordCell
import ir.aamoza.wordgame.domain.model.CrosswordLayoutResult
import ir.aamoza.wordgame.domain.model.CrosswordMode
import ir.aamoza.wordgame.domain.model.PlacedWord
import ir.aamoza.wordgame.domain.model.UnplacedWord
import ir.aamoza.wordgame.domain.model.WordDirection
import kotlin.math.abs

object CrosswordLayoutEngine {

    private data class PreparedWord(
        val word: String,
        val answerIndex: Int,
        val letters: List<String>,
        val norms: List<String>,
    )

    private data class InternalCell(
        val row: Int,
        val col: Int,
        val displayLetter: String,
        val normLetter: String,
        var hasH: Boolean,
        var hasV: Boolean,
        val memberships: MutableList<CellMembership>,
    )

    private data class AttemptResult(
        val grid: Map<Pair<Int, Int>, InternalCell>,
        val placed: List<PlacedWord>,
        val unplaced: List<UnplacedWord>,
        val minRow: Int,
        val maxRow: Int,
        val minCol: Int,
        val maxCol: Int,
    )

    private data class PlacementCheck(
        val ok: Boolean,
        val intersections: Int,
        val score: Double,
    )

    fun buildCrosswordLayout(answers: List<String>): CrosswordLayoutResult {
        val prepared = answers.mapIndexed { answerIndex, word ->
            val letters = PersianText.splitPersianLetters(word)
            PreparedWord(
                word = word,
                answerIndex = answerIndex,
                letters = letters,
                norms = letters.map { PersianText.normalizePersian(it) },
            )
        }

        val longestFirst = prepared.sortedWith(
            compareByDescending<PreparedWord> { it.letters.size }.thenBy { it.answerIndex }
        )

        val attemptH = attemptBuild(longestFirst, WordDirection.H)
        val attemptV = attemptBuild(longestFirst, WordDirection.V)

        fun scoreAttempt(a: AttemptResult): Double {
            val w = a.maxCol - a.minCol + 1
            val h = a.maxRow - a.minRow + 1
            return a.placed.size * 100.0 - (w * h) - if (w > 9) 20.0 else 0.0
        }

        val chosen = if (scoreAttempt(attemptH) >= scoreAttempt(attemptV)) attemptH else attemptV

        if (chosen.placed.size < 2) {
            return CrosswordLayoutResult(
                mode = CrosswordMode.ROWS,
                rows = 0,
                cols = 0,
                cells = emptyList(),
                cellMap = emptyMap(),
                placedWords = emptyList(),
                unplacedWords = answers.mapIndexed { idx, w -> UnplacedWord(w, idx) },
            )
        }

        val rows = chosen.maxRow - chosen.minRow + 1
        val cols = chosen.maxCol - chosen.minCol + 1
        val cells = ArrayList<CrosswordCell>(chosen.grid.size)
        val cellMap = HashMap<Pair<Int, Int>, CrosswordCell>(chosen.grid.size * 2)

        for (rawCell in chosen.grid.values) {
            val normRow = rawCell.row - chosen.minRow
            val normCol = rawCell.col - chosen.minCol
            val cell = CrosswordCell(
                row = normRow,
                col = normCol,
                displayLetter = rawCell.displayLetter,
                normLetter = rawCell.normLetter,
                memberships = rawCell.memberships.toList(),
            )
            cells.add(cell)
            cellMap[normRow to normCol] = cell
        }

        val placedWords = chosen.placed.map { p ->
            p.copy(
                row = p.row - chosen.minRow,
                col = p.col - chosen.minCol,
            )
        }.sortedBy { it.answerIndex }

        return CrosswordLayoutResult(
            mode = CrosswordMode.CROSSWORD,
            rows = rows,
            cols = cols,
            cells = cells,
            cellMap = cellMap,
            placedWords = placedWords,
            unplacedWords = chosen.unplaced,
        )
    }

    private fun attemptBuild(
        orderedWords: List<PreparedWord>,
        anchorDir: WordDirection,
    ): AttemptResult {
        val grid = LinkedHashMap<Pair<Int, Int>, InternalCell>()
        val placed = ArrayList<PlacedWord>()
        val placedIndices = HashSet<Int>()

        var minRow = 0
        var maxRow = 0
        var minCol = 0
        var maxCol = 0

        fun placeWord(item: PreparedWord, row: Int, col: Int, dir: WordDirection) {
            for (i in item.letters.indices) {
                val r = if (dir == WordDirection.H) row else row + i
                val c = if (dir == WordDirection.H) col + i else col
                val key = r to c
                val existing = grid[key]
                if (existing != null) {
                    if (dir == WordDirection.H) existing.hasH = true else existing.hasV = true
                    existing.memberships.add(CellMembership(item.answerIndex, i, item.word))
                } else {
                    grid[key] = InternalCell(
                        row = r,
                        col = c,
                        displayLetter = item.letters[i],
                        normLetter = item.norms[i],
                        hasH = dir == WordDirection.H,
                        hasV = dir == WordDirection.V,
                        memberships = mutableListOf(CellMembership(item.answerIndex, i, item.word)),
                    )
                }
                if (r < minRow) minRow = r
                if (r > maxRow) maxRow = r
                if (c < minCol) minCol = c
                if (c > maxCol) maxCol = c
            }
            placed.add(
                PlacedWord(
                    word = item.word,
                    answerIndex = item.answerIndex,
                    row = row,
                    col = col,
                    direction = dir,
                    length = item.letters.size,
                )
            )
            placedIndices.add(item.answerIndex)
        }

        if (orderedWords.isEmpty()) {
            return AttemptResult(grid, placed, emptyList(), 0, 0, 0, 0)
        }

        placeWord(orderedWords[0], 0, 0, anchorDir)

        fun canPlace(item: PreparedWord, startR: Int, startC: Int, dir: WordDirection): PlacementCheck {
            val len = item.letters.size
            val beforeKey = if (dir == WordDirection.H) startR to (startC - 1) else (startR - 1) to startC
            val afterKey = if (dir == WordDirection.H) startR to (startC + len) else (startR + len) to startC
            if (grid.containsKey(beforeKey) || grid.containsKey(afterKey)) {
                return PlacementCheck(false, 0, Double.NEGATIVE_INFINITY)
            }

            var intersections = 0
            var nextMinR = minRow
            var nextMaxR = maxRow
            var nextMinC = minCol
            var nextMaxC = maxCol

            for (i in 0 until len) {
                val r = if (dir == WordDirection.H) startR else startR + i
                val c = if (dir == WordDirection.H) startC + i else startC

                if (r < nextMinR) nextMinR = r
                if (r > nextMaxR) nextMaxR = r
                if (c < nextMinC) nextMinC = c
                if (c > nextMaxC) nextMaxC = c

                val existing = grid[r to c]
                if (existing != null) {
                    if (existing.normLetter != item.norms[i]) {
                        return PlacementCheck(false, 0, Double.NEGATIVE_INFINITY)
                    }
                    if ((dir == WordDirection.H && existing.hasH) ||
                        (dir == WordDirection.V && existing.hasV)
                    ) {
                        return PlacementCheck(false, 0, Double.NEGATIVE_INFINITY)
                    }
                    intersections += 1
                } else {
                    val perpA = if (dir == WordDirection.H) (r - 1) to c else r to (c - 1)
                    val perpB = if (dir == WordDirection.H) (r + 1) to c else r to (c + 1)
                    if (grid.containsKey(perpA) || grid.containsKey(perpB)) {
                        return PlacementCheck(false, 0, Double.NEGATIVE_INFINITY)
                    }
                }
            }

            if (intersections == 0) {
                return PlacementCheck(false, 0, Double.NEGATIVE_INFINITY)
            }

            val width = nextMaxC - nextMinC + 1
            val height = nextMaxR - nextMinR + 1
            if (width > 10 || height > 9) {
                return PlacementCheck(false, 0, Double.NEGATIVE_INFINITY)
            }

            val area = width * height
            val aspectPenalty = abs(width - height) * 2.5
            val score = intersections * 45.0 - area - aspectPenalty
            return PlacementCheck(true, intersections, score)
        }

        for (pass in 0 until 3) {
            var addedInPass = false
            for (item in orderedWords) {
                if (placedIndices.contains(item.answerIndex)) continue

                var bestRow = 0
                var bestCol = 0
                var bestDir: WordDirection? = null
                var bestScore = Double.NEGATIVE_INFINITY

                val existingCells = grid.values.toList()
                for (cell in existingCells) {
                    for (k in item.norms.indices) {
                        if (item.norms[k] != cell.normLetter) continue

                        if (!cell.hasH) {
                            val candC = cell.col - k
                            val check = canPlace(item, cell.row, candC, WordDirection.H)
                            if (check.ok && (bestDir == null || check.score > bestScore)) {
                                bestRow = cell.row
                                bestCol = candC
                                bestDir = WordDirection.H
                                bestScore = check.score
                            }
                        }

                        if (!cell.hasV) {
                            val candR = cell.row - k
                            val check = canPlace(item, candR, cell.col, WordDirection.V)
                            if (check.ok && (bestDir == null || check.score > bestScore)) {
                                bestRow = candR
                                bestCol = cell.col
                                bestDir = WordDirection.V
                                bestScore = check.score
                            }
                        }
                    }
                }

                if (bestDir != null) {
                    placeWord(item, bestRow, bestCol, bestDir)
                    addedInPass = true
                }
            }
            if (!addedInPass) break
        }

        val unplaced = orderedWords
            .filter { !placedIndices.contains(it.answerIndex) }
            .map { UnplacedWord(it.word, it.answerIndex) }
            .sortedBy { it.answerIndex }

        return AttemptResult(grid, placed, unplaced, minRow, maxRow, minCol, maxCol)
    }
}
