package com.sinq.app.data

/** The colour of the home-screen cards. [PHONE] is ivory, and green when the phone is dark. */
enum class WidgetCards { PHONE, IVORY, GREEN }

/** What the Widgets page decides about the cards on the home screen. */
data class WidgetLook(
    val cards: WidgetCards = WidgetCards.PHONE,
    /** The time of day on the prayer clock. Off: the phone already shows it. */
    val clockTime: Boolean = false,
    /** ሞትን አስብ in gold on green, whatever the other cards are. */
    val goldMemento: Boolean = false,
)
