package com.example.autoresponder

object Timing {
    const val TICK_MS = 1200L
    const val ACTION_COOLDOWN_MS = 1500L
    const val PHASE_TIMEOUT_MS = 25_000L
    const val CHAT_OPEN_DELAY_MS = 700L
    const val TEXT_SET_DELAY_MS = 300L
    const val TAP_DURATION_MS = 60L
}

// Эталонные тексты интерфейса (сравниваются после TextFold)
object UiText {
    const val QUEUE_HEADER = "очередь"
    const val QUEUE_HEADER_SECOND = "обращений"
    const val TICKET_INFO = "информация"
    const val TICKET_INFO_SECOND = "игроке"
    const val PLAYER_ID_LABEL = "игрока"
    const val TAKE = "взять"
    const val COMPLAINT = "жалоба"
    const val QUICK_REPLY = "раб"
    const val OBSERVE = "наблюдать"
    const val EXIT_OBSERVE = "выйти"
    const val CLOSE = "закрыть"
    const val QUEUE_LIST = "список"
    const val SEND = "отправить"
    const val INPUT_PLACEHOLDER = "введите"
    const val SPECTATE_KICK = "kick"
    const val SPECTATE_JAIL = "jail"
}

object Defaults {
    const val KEYWORDS = "чин,почин"
    const val FLIP_COMMAND = "/flip"
}

object Geometry {
    const val ROW_BAND_FRACTION = 0.065f
    const val SAME_LINE_FRACTION = 0.02f
    const val MIN_FUZZY_LENGTH = 5
    const val MAX_PLAYER_ID_DIGITS = 4
}
