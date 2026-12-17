package ru.durakai.engine
enum class Suit { SPADES, CLUBS, DIAMONDS, HEARTS }
enum class Rank(val value: Int) { SIX(6), SEVEN(7), EIGHT(8), NINE(9), TEN(10), JACK(11), QUEEN(12), KING(13), ACE(14) }
data class Card(val rank: Rank, val suit: Suit) {
    fun beats(other: Card, trump: Suit): Boolean =
        (suit == other.suit && rank.value > other.rank.value) || (suit == trump && other.suit != trump)
}
