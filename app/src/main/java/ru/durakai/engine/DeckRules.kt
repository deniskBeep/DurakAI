package ru.durakai.engine

/**
 * Rules for the user's 24-card Durak Online table.
 * Sixes, sevens and eights are not part of this deck.
 */
object DeckRules {
    val ranks24: List<Rank> = listOf(
        Rank.NINE, Rank.TEN, Rank.JACK, Rank.QUEEN, Rank.KING, Rank.ACE
    )

    val cards24: List<Card> = Suit.values().flatMap { suit ->
        ranks24.map { rank -> Card(rank, suit) }
    }

    fun isValidCard(card: Card): Boolean = card.rank in ranks24
}
