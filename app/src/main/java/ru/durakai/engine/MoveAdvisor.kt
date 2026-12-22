package ru.durakai.engine

/**
 * Local move evaluator for the 24-card, four-suit transferable Durak ruleset.
 * It only reasons about cards explicitly supplied by the screen-recognition layer.
 */
enum class MoveKind { ATTACK, DEFEND, TRANSFER, TAKE }

data class TablePair(val attack: Card, val defense: Card? = null)

data class GameSnapshot(
    val hand: List<Card>,
    val table: List<TablePair>,
    val trump: Suit,
    val opponentCardCounts: List<Int>,
    val isDefending: Boolean,
    val canTransfer: Boolean,
    val deckCount: Int
)

data class MoveSuggestion(
    val kind: MoveKind,
    val card: Card?,
    val confidence: Int,
    val explanation: String
)

object MoveAdvisor {
    private val suitOrder = listOf(Suit.SPADES, Suit.CLUBS, Suit.DIAMONDS, Suit.HEARTS)

    fun suggest(state: GameSnapshot): MoveSuggestion {
        // Ignore ranks 6-8: this app targets the 24-card ruleset (9 through ace).
        val playableHand = state.hand.filter(DeckRules::isValidCard)
        if (playableHand.isEmpty()) {
            return MoveSuggestion(MoveKind.TAKE, null, 100, "На руке нет карт.")
        }

        if (state.isDefending) {
            val uncovered = state.table.filter { it.defense == null }
            if (uncovered.isEmpty()) {
                return MoveSuggestion(MoveKind.TAKE, null, 100, "Все карты на столе уже побиты.")
            }

            val transfer = if (state.canTransfer) {
                bestTransfer(state.copy(hand = playableHand), uncovered.first().attack)
            } else null
            val defense = bestDefense(playableHand, uncovered.first().attack, state.trump)

            if (transfer != null) {
                val transferCost = cardCost(transfer, state.trump)
                val defenseCost = defense?.let { cardCost(it, state.trump) } ?: Int.MAX_VALUE
                if (transferCost < defenseCost && canTransferWithinHand(state, state.table.size + 1)) {
                    return MoveSuggestion(
                        MoveKind.TRANSFER,
                        transfer,
                        82,
                        "Перевод сохраняет защитную карту; проверь, что у следующего игрока достаточно места для перевода."
                    )
                }
            }

            if (defense != null) {
                return MoveSuggestion(
                    MoveKind.DEFEND,
                    defense,
                    88,
                    "Самая дешёвая подходящая карта для отбоя; козырь сохраняется, если можно побить обычной мастью."
                )
            }
            return MoveSuggestion(MoveKind.TAKE, null, 92, "Нет подходящей карты для отбоя или безопасного перевода.")
        }

        val tableRanks = state.table.flatMap { listOfNotNull(it.attack.rank, it.defense?.rank) }.toSet()
        val candidates = playableHand.filter { it.rank in tableRanks }
        val pool = if (candidates.isNotEmpty()) candidates else playableHand
        val chosen = pool.minWithOrNull(compareBy<Card>({ cardCost(it, state.trump) }, { it.rank.value }, { suitOrder.indexOf(it.suit) }))
            ?: return MoveSuggestion(MoveKind.TAKE, null, 100, "Нет карты для атаки.")
        return MoveSuggestion(
            MoveKind.ATTACK,
            chosen,
            if (candidates.isNotEmpty()) 78 else 60,
            if (candidates.isNotEmpty()) "Карта подходит по рангу к уже лежащим на столе." else "Начни с наименее ценной карты; это базовая оценка без полной информации о картах соперников."
        )
    }

    fun legalDefenses(hand: List<Card>, attack: Card, trump: Suit): List<Card> =
        hand.filter(DeckRules::isValidCard).filter { it.beats(attack, trump) }
            .sortedWith(compareBy<Card>({ cardCost(it, trump) }, { it.rank.value }))

    fun legalTransfers(hand: List<Card>, attack: Card): List<Card> =
        hand.filter(DeckRules::isValidCard).filter { it.rank == attack.rank }

    private fun bestDefense(hand: List<Card>, attack: Card, trump: Suit): Card? =
        legalDefenses(hand, attack, trump).firstOrNull()

    private fun bestTransfer(state: GameSnapshot, attack: Card): Card? =
        legalTransfers(state.hand, attack).minByOrNull { cardCost(it, state.trump) }

    private fun canTransferWithinHand(state: GameSnapshot, uncoveredCount: Int): Boolean {
        val nextOpponent = state.opponentCardCounts.firstOrNull() ?: return false
        val cardsToPass = uncoveredCount
        return nextOpponent >= cardsToPass
    }

    private fun cardCost(card: Card, trump: Suit): Int {
        val trumpPenalty = if (card.suit == trump) 100 else 0
        return trumpPenalty + card.rank.value
    }
}
