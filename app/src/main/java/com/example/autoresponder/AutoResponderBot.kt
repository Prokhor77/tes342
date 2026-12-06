package com.example.autoresponder

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class Phase { SCANNING, TAKEN, REPLIED, SPECTATING, EXITING, CLOSING }

data class BotStatus(val running: Boolean, val phase: Phase)

private class TicketContext(val key: String) {
    var playerId: String? = null
    var sendChecked = false
    var flipSent = false
    var closeTapped = false
}

// Конечный автомат: обращение берётся, отвечается, проверяется /flip и закрывается
class AutoResponderBot(
    private val screen: ScreenSource,
    private val ocr: OcrEngine,
    private val input: InputController,
    private val config: BotConfig,
    private val log: BotLogger,
    private val scope: CoroutineScope,
    private val clock: () -> Long = System::currentTimeMillis
) {
    private val _status = MutableStateFlow(BotStatus(running = false, phase = Phase.SCANNING))
    val status: StateFlow<BotStatus> = _status.asStateFlow()
    val isRunning get() = _status.value.running

    private var job: Job? = null
    private var ticket: TicketContext? = null
    private val skippedKeys = mutableSetOf<String>()
    private var phaseStartedAt = 0L
    private var lastActionAt = 0L

    private val phase get() = _status.value.phase

    fun start() {
        if (isRunning) return
        ticket = null
        _status.value = BotStatus(running = true, phase = Phase.SCANNING)
        job = scope.launch { runLoop() }
        log.info("Бот включён")
    }

    fun stop() {
        job?.cancel()
        job = null
        ticket = null
        _status.value = BotStatus(running = false, phase = Phase.SCANNING)
        log.info("Бот выключен")
    }

    private suspend fun runLoop() {
        while (currentCoroutineContext().isActive) {
            try {
                tick()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                log.error("Ошибка шага", e)
            }
            delay(Timing.TICK_MS)
        }
    }

    private suspend fun tick() {
        val model = readScreen() ?: return
        if (isPhaseTimedOut()) return abort("таймаут фазы $phase", model)
        when (phase) {
            Phase.SCANNING -> scan(model)
            Phase.TAKEN -> reply(model)
            Phase.REPLIED -> startObserve(model)
            Phase.SPECTATING -> flip(model)
            Phase.EXITING -> exitObserve(model)
            Phase.CLOSING -> closeTicket(model)
        }
    }

    private suspend fun readScreen(): ScreenModel? {
        val bitmap = screen.capture() ?: return null
        val width = bitmap.width
        val height = bitmap.height
        val words = withContext(Dispatchers.Default) {
            try { ocr.recognize(bitmap) } finally { bitmap.recycle() }
        }
        return ScreenModel(words, width, height)
    }

    private suspend fun scan(model: ScreenModel) {
        if (!model.isQueue) return
        val matcher = ComplaintMatcher(config.keywords)
        val row = model.complaintRows()
            .firstOrNull { it.key !in skippedKeys && matcher.matches(it.message) } ?: return
        if (!tapWord(row.takeButton, "ВЗЯТЬ №${row.key}")) return
        ticket = TicketContext(row.key)
        setPhase(Phase.TAKEN)
    }

    private suspend fun reply(model: ScreenModel) {
        val current = ticket ?: return abort("нет контекста", model)
        if (!model.isTicket) return
        current.playerId = current.playerId ?: model.readPlayerId() ?: return
        val button = model.find(UiText.QUICK_REPLY, Region.BOTTOM_LEFT) ?: return
        if (tapWord(button, "Раб")) setPhase(Phase.REPLIED)
    }

    private suspend fun startObserve(model: ScreenModel) {
        val current = ticket ?: return abort("нет контекста", model)
        if (!model.isTicket) return
        if (!current.sendChecked) {
            current.sendChecked = true
            // Если поле ввода не пустое, быстрый ответ только вставил текст
            val sendButton = model.find(UiText.SEND)
            if (!model.has(UiText.INPUT_PLACEHOLDER) && sendButton != null) {
                tapWord(sendButton, "ОТПРАВИТЬ")
                return
            }
        }
        val button = model.find(UiText.OBSERVE) ?: return
        if (tapWord(button, "НАБЛЮДАТЬ")) setPhase(Phase.SPECTATING)
    }

    private suspend fun flip(model: ScreenModel) {
        val current = ticket ?: return abort("нет контекста", model)
        if (!model.isSpectating || current.flipSent) return
        val targetId = model.readSpectatedId() ?: current.playerId ?: return abort("нет ID игрока", model)
        if (!sendFlip(model, targetId)) return abort("не удалось отправить команду", model)
        current.flipSent = true
        setPhase(Phase.EXITING)
    }

    private suspend fun sendFlip(model: ScreenModel, playerId: String): Boolean {
        val chat = config.chatPoint ?: return false.also { log.info("Не задана точка чата") }
        if (!input.tap(chat.x(model.width), chat.y(model.height))) return false
        delay(Timing.CHAT_OPEN_DELAY_MS)
        if (!input.setChatText("${config.flipCommand} $playerId")) return false
        delay(Timing.TEXT_SET_DELAY_MS)
        log.info("Команда ${config.flipCommand} для ID $playerId")
        return input.confirmChatText()
    }

    private suspend fun exitObserve(model: ScreenModel) {
        if (model.isSpectating) {
            val button = model.find(UiText.EXIT_OBSERVE, Region.BOTTOM) ?: return
            tapWord(button, "Выйти")
            return
        }
        if (model.isTicket || model.isQueue) setPhase(Phase.CLOSING) else tapReopenPoint(model)
    }

    private suspend fun closeTicket(model: ScreenModel) {
        val current = ticket ?: return abort("нет контекста", model)
        when {
            model.isQueue -> finish(current)
            model.isTicket -> advanceClosing(model, current)
            else -> tapReopenPoint(model)
        }
    }

    private suspend fun advanceClosing(model: ScreenModel, current: TicketContext) {
        if (!current.closeTapped) {
            val close = model.find(UiText.CLOSE, Region.TOP) ?: return
            if (tapWord(close, "ЗАКРЫТЬ ОБРАЩЕНИЕ")) current.closeTapped = true
            return
        }
        val list = model.find(UiText.QUEUE_LIST, Region.TOP) ?: return
        tapWord(list, "СПИСОК ОЧЕРЕДИ")
    }

    private suspend fun tapReopenPoint(model: ScreenModel) {
        val point = config.reopenPoint ?: return
        tapAt(point.x(model.width), point.y(model.height), "возврат в панель")
    }

    private fun finish(current: TicketContext) {
        log.info("Обращение №${current.key} обработано")
        skippedKeys += current.key
        ticket = null
        setPhase(Phase.SCANNING)
    }

    private fun abort(reason: String, model: ScreenModel) {
        log.error("Сброс: $reason. Экран: ${model.dumpText()}")
        ticket?.let { skippedKeys += it.key }
        ticket = null
        setPhase(Phase.SCANNING)
    }

    private suspend fun tapWord(word: OcrWord, label: String) =
        tapAt(word.box.centerX, word.box.centerY, label)

    private suspend fun tapAt(x: Int, y: Int, label: String): Boolean {
        if (clock() - lastActionAt < Timing.ACTION_COOLDOWN_MS) return false
        log.info("Нажатие: $label")
        val done = input.tap(x, y)
        if (done) lastActionAt = clock()
        return done
    }

    private fun setPhase(next: Phase) {
        phaseStartedAt = clock()
        _status.update { it.copy(phase = next) }
    }

    private fun isPhaseTimedOut() =
        phase != Phase.SCANNING && clock() - phaseStartedAt > Timing.PHASE_TIMEOUT_MS
}
