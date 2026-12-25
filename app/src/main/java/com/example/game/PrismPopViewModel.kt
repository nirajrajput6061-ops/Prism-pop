package com.example.game

import android.app.Application
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class PrismPopViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = PreferencesRepository(application.applicationContext)
    val soundEngine = SoundEngine(application.applicationContext)
    val backgroundMusic = BackgroundMusic()

    private val _uiState = MutableStateFlow(GameUiState())
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    private var nextUid = 1L
    private var timerJob: Job? = null
    private var fxJob: Job? = null
    private var praiseJob: Job? = null
    private var blitzElapsedMs = 0L

    private companion object {
        const val MAX_PARTICLES = 180
        const val MAX_FLOATING_TEXTS = 12
        const val MAX_LINE_FLASHES = 16
        const val MAX_PLACEMENT_POPS = 24
        const val TIMER_TICK_MS = 200L
    }

    init {
        soundEngine.warmUp()
        viewModelScope.launch {
            prefs.bestScoresFlow.collect { scores ->
                _uiState.update { it.copy(bestScores = scores) }
            }
        }
        viewModelScope.launch {
            var initializedMusic = false
            prefs.settingsFlow.collect { settings ->
                soundEngine.enabled = settings.soundEnabled
                backgroundMusic.enabled = settings.musicEnabled
                _uiState.update { it.copy(settings = settings) }
                if (!initializedMusic) {
                    initializedMusic = true
                    if (settings.musicEnabled) {
                        backgroundMusic.start()
                    }
                }
            }
        }
        startLoadingSequence()
    }

    private fun startLoadingSequence() {
        viewModelScope.launch {
            val steps = 20
            for (i in 1..steps) {
                delay(48L)
                _uiState.update { it.copy(loadingProgress = i.toFloat() / steps) }
            }
            delay(160L)
            _uiState.update { it.copy(screen = AppScreen.MENU) }
        }
    }

    fun startGame(mode: GameMode) {
        soundEngine.playButton()
        timerJob?.cancel()
        praiseJob?.cancel()
        fxJob?.cancel()
        blitzElapsedMs = 0L

        val initialBoard = if (mode == GameMode.SURGE) {
            GameEngine.generateSurgeSeedBoard()
        } else {
            GameEngine.emptyBoard()
        }
        val tray = GameEngine.generateFairTray(initialBoard, nextUid = { nextUid++ })

        _uiState.update { state ->
            state.copy(
                screen = AppScreen.GAME,
                mode = mode,
                board = initialBoard,
                tray = tray,
                score = 0,
                linesCleared = 0,
                combo = 0,
                maxCombo = 0,
                nonClearMoves = 0,
                timeRemaining = mode.initialSeconds ?: 90,
                surgeEnergy = 0f,
                surgeMultiplier = 1,
                isNewBest = false,
                isTimeUp = false,
                activeModal = ActiveModal.NONE,
                particles = emptyList(),
                placementPops = emptyList(),
                floatingTexts = emptyList(),
                lineFlashes = emptyList(),
                boardGlow = 0f,
                shakeStrength = 0f,
                praise = null,
            )
        }

        if (mode == GameMode.BLITZ) {
            startBlitzTimer()
        }
    }

    fun returnToMenu() {
        soundEngine.playButton()
        timerJob?.cancel()
        praiseJob?.cancel()
        fxJob?.cancel()
        blitzElapsedMs = 0L
        _uiState.update {
            it.copy(
                screen = AppScreen.MENU,
                activeModal = ActiveModal.NONE,
                praise = null,
                particles = emptyList(),
                placementPops = emptyList(),
                floatingTexts = emptyList(),
                lineFlashes = emptyList(),
                boardGlow = 0f,
                shakeStrength = 0f,
            )
        }
    }

    fun restartGame() {
        startGame(_uiState.value.mode)
    }

    fun openModal(modal: ActiveModal) {
        soundEngine.playButton()
        _uiState.update { it.copy(activeModal = modal) }
    }

    fun closeModal() {
        soundEngine.playButton()
        _uiState.update { it.copy(activeModal = ActiveModal.NONE) }
        ensureFxLoopRunningIfNeeded()
    }

    fun onAppForegrounded() {
        soundEngine.onAppForeground()
        backgroundMusic.onAppForeground()
    }

    /** Auto-pauses active Blitz / gameplay and pauses music when user leaves the app. */
    fun onAppBackgrounded() {
        soundEngine.onAppBackground()
        backgroundMusic.onAppBackground()
        val state = _uiState.value
        if (state.screen == AppScreen.GAME && state.activeModal == ActiveModal.NONE) {
            _uiState.update { it.copy(activeModal = ActiveModal.PAUSE) }
        }
    }

    fun toggleSound() {
        val next = !_uiState.value.settings.soundEnabled
        soundEngine.enabled = next
        _uiState.update { it.copy(settings = it.settings.copy(soundEnabled = next)) }
        if (next) soundEngine.playButton()
        viewModelScope.launch { prefs.setSoundEnabled(next) }
    }

    fun toggleMusic() {
        val next = !_uiState.value.settings.musicEnabled
        soundEngine.playButton()
        backgroundMusic.enabled = next
        _uiState.update { it.copy(settings = it.settings.copy(musicEnabled = next)) }
        if (next) backgroundMusic.start()
        viewModelScope.launch { prefs.setMusicEnabled(next) }
    }

    fun toggleHaptics() {
        val next = !_uiState.value.settings.hapticsEnabled
        soundEngine.playButton()
        _uiState.update { it.copy(settings = it.settings.copy(hapticsEnabled = next)) }
        viewModelScope.launch { prefs.setHapticsEnabled(next) }
        if (next) triggerHaptic(strong = false)
    }

    fun resetBestScores() {
        soundEngine.playButton()
        viewModelScope.launch { prefs.resetBestScores() }
        _uiState.update { it.copy(isNewBest = false) }
    }

    fun onPiecePickup() {
        soundEngine.playPickup()
        triggerHaptic(strong = false)
    }

    fun onInvalidDrop() {
        soundEngine.playInvalid()
    }

    fun canPlace(
        board: List<List<CrystalColor?>>,
        shape: BlockShape,
        anchorRow: Int,
        anchorCol: Int,
    ): Boolean = GameEngine.canPlace(board, shape, anchorRow, anchorCol)

    fun previewClearingLines(
        board: List<List<CrystalColor?>>,
        shape: BlockShape,
        anchorRow: Int,
        anchorCol: Int,
    ): Pair<Set<Int>, Set<Int>> = GameEngine.previewClearingLines(board, shape, anchorRow, anchorCol)

    fun placePiece(trayIndex: Int, anchorRow: Int, anchorCol: Int): Boolean {
        val current = _uiState.value
        if (current.screen != AppScreen.GAME || current.activeModal != ActiveModal.NONE) return false
        val piece = current.tray.getOrNull(trayIndex) ?: return false
        if (!GameEngine.canPlace(current.board, piece.shape, anchorRow, anchorCol)) {
            soundEngine.playInvalid()
            return false
        }

        val size = GameEngine.BOARD_SIZE
        val mutableBoard = current.board.map { it.toMutableList() }
        val newPops = current.placementPops.toMutableList()
        for (cell in piece.shape.cells) {
            val r = anchorRow + cell.row
            val c = anchorCol + cell.col
            mutableBoard[r][c] = piece.color
            newPops.add(PlacementPop(row = r, col = c, color = piece.color.glow, progress = 0f))
        }
        trimToLatest(newPops, MAX_PLACEMENT_POPS)

        val fullRows = (0 until size).filter { r -> (0 until size).all { c -> mutableBoard[r][c] != null } }
        val fullCols = (0 until size).filter { c -> (0 until size).all { r -> mutableBoard[r][c] != null } }
        val clearedCount = fullRows.size + fullCols.size

        val newParticles = current.particles.toMutableList()
        val newFlashes = current.lineFlashes.toMutableList()
        val newTexts = current.floatingTexts.toMutableList()

        if (clearedCount > 0) {
            val clearedColorMap = LinkedHashMap<Int, CrystalColor>(clearedCount * size)
            fullRows.forEach { r ->
                newFlashes.add(LineFlash(isRow = true, index = r, progress = 0f, color = piece.color.glow))
                for (c in 0 until size) {
                    mutableBoard[r][c]?.let { clearedColorMap[r * size + c] = it }
                }
            }
            fullCols.forEach { c ->
                newFlashes.add(LineFlash(isRow = false, index = c, progress = 0f, color = piece.color.glow))
                for (r in 0 until size) {
                    mutableBoard[r][c]?.let { clearedColorMap[r * size + c] = it }
                }
            }
            val perCellBudget = if (clearedColorMap.size > 18) 4 else 6
            clearedColorMap.forEach { (key, color) ->
                val r = key / size
                val c = key % size
                mutableBoard[r][c] = null
                if (newParticles.size < MAX_PARTICLES) {
                    spawnCellParticles(newParticles, r, c, color, perCellBudget)
                }
            }
            trimToLatest(newFlashes, MAX_LINE_FLASHES)
        }

        val isBoardEmpty = clearedCount > 0 && mutableBoard.all { row -> row.all { it == null } }
        val placementPoints = piece.shape.cells.size * 10
        var newCombo = current.combo
        var newNonClear = current.nonClearMoves
        var newSurgeEnergy = current.surgeEnergy
        var newSurgeMult = current.surgeMultiplier
        var gainedPoints = placementPoints
        var timeBonus = 0
        var praiseEvent: PraiseEvent? = null

        val centerRow = anchorRow + piece.shape.rows / 2f
        val centerCol = anchorCol + piece.shape.cols / 2f

        if (clearedCount > 0) {
            newCombo = current.combo + 1
            newNonClear = 0
            val clearPoints = GameEngine.calculateClearPoints(
                clearedCount = clearedCount,
                comboAfterClear = newCombo,
                mode = current.mode,
                surgeMultiplier = current.surgeMultiplier,
            )
            gainedPoints += clearPoints

            if (isBoardEmpty) {
                gainedPoints += GameEngine.PRISM_CLEAR_BONUS
            }
            praiseEvent = GameEngine.buildPraiseEvent(
                id = nextUid++,
                lines = clearedCount,
                combo = newCombo,
                points = gainedPoints,
                isPrismClear = isBoardEmpty,
            )

            if (current.mode == GameMode.BLITZ) {
                timeBonus = GameEngine.calculateBlitzTimeBonus(clearedCount)
                newTexts.add(
                    FloatingText(
                        id = nextUid++,
                        text = "+${timeBonus}s",
                        x = centerCol.coerceIn(1.2f, 6.8f),
                        y = (centerRow - 0.8f).coerceIn(0.8f, 6.8f),
                        color = Color(0xFF3FE0FF),
                        alpha = 1f,
                        scale = 1.15f,
                        life = 0f,
                        maxLife = 1.05f,
                    ),
                )
            }

            if (current.mode == GameMode.SURGE) {
                val (e, m) = GameEngine.advanceSurge(
                    currentEnergy = newSurgeEnergy,
                    currentMultiplier = newSurgeMult,
                    clearedCount = clearedCount,
                    newCombo = newCombo,
                    isPrismClear = isBoardEmpty,
                )
                newSurgeEnergy = e
                newSurgeMult = m
            }

            val popupRow = fullRows.firstOrNull()?.toFloat()?.plus(0.5f) ?: centerRow
            val popupCol = fullCols.firstOrNull()?.toFloat()?.plus(0.5f) ?: centerCol
            newTexts.add(
                FloatingText(
                    id = nextUid++,
                    text = "+$gainedPoints",
                    x = popupCol.coerceIn(1.2f, 6.8f),
                    y = popupRow.coerceIn(1.0f, 7.0f),
                    color = Color(0xFFFFE66D),
                    alpha = 1f,
                    scale = if (clearedCount >= 2 || newCombo >= 2) 1.35f else 1.05f,
                    life = 0f,
                    maxLife = 1.1f,
                ),
            )

            soundEngine.playClear(clearedCount, newCombo)
            triggerHaptic(strong = clearedCount >= 2 || newCombo >= 2)
        } else {
            newNonClear += 1
            if (newNonClear >= GameEngine.COMBO_GRACE_NON_CLEAR_MOVES) {
                newCombo = 0
            }
            if (current.mode == GameMode.SURGE) {
                val (e, m) = GameEngine.advanceSurge(
                    currentEnergy = newSurgeEnergy,
                    currentMultiplier = newSurgeMult,
                    clearedCount = 0,
                    newCombo = newCombo,
                    isPrismClear = false,
                )
                newSurgeEnergy = e
                newSurgeMult = m
            }
            newTexts.add(
                FloatingText(
                    id = nextUid++,
                    text = "+$placementPoints",
                    x = centerCol.coerceIn(1.0f, 7.0f),
                    y = centerRow.coerceIn(0.8f, 7.2f),
                    color = Color.White,
                    alpha = 0.95f,
                    scale = 0.9f,
                    life = 0f,
                    maxLife = 0.7f,
                ),
            )
            soundEngine.playPlace()
            triggerHaptic(strong = false)
        }

        trimToLatest(newTexts, MAX_FLOATING_TEXTS)

        val updatedScore = current.score + gainedPoints
        val updatedTime = if (current.mode == GameMode.BLITZ) {
            (current.timeRemaining + timeBonus).coerceAtMost(GameEngine.BLITZ_MAX_SECONDS)
        } else {
            current.timeRemaining
        }
        val prevBest = current.bestScores.forMode(current.mode)
        val crossedNewBest = prevBest > 0 && !current.isNewBest && updatedScore > prevBest
        val isNewBest = current.isNewBest || updatedScore > prevBest
        val newBestScores = if (updatedScore > prevBest) {
            when (current.mode) {
                GameMode.BLITZ -> current.bestScores.copy(blitz = updatedScore)
                GameMode.CLASSIC -> current.bestScores.copy(classic = updatedScore)
                GameMode.SURGE -> current.bestScores.copy(surge = updatedScore)
            }
        } else {
            current.bestScores
        }

        if (updatedScore > prevBest) {
            viewModelScope.launch { prefs.saveBestScore(current.mode, updatedScore) }
        }

        val immutableBoard = mutableBoard.map { it.toList() }
        val updatedTray = current.tray.toMutableList()
        updatedTray[trayIndex] = null

        val nextTray = if (updatedTray.all { it == null }) {
            GameEngine.generateFairTray(immutableBoard, nextUid = { nextUid++ })
        } else {
            GameEngine.refreshFitFlags(immutableBoard, updatedTray)
        }

        val gameOver = !nextTray.any { it != null && it.canFit }
        val shake = when {
            clearedCount >= 3 -> 1f
            clearedCount == 2 -> 0.65f
            clearedCount == 1 -> 0.25f
            else -> current.shakeStrength
        }
        val glow = when {
            isBoardEmpty -> 1f
            clearedCount >= 2 -> 0.92f
            clearedCount == 1 -> 0.62f
            else -> current.boardGlow
        }
        val glowColor = if (clearedCount > 0) piece.color.glow else current.boardGlowColor

        _uiState.update {
            it.copy(
                board = immutableBoard,
                tray = nextTray,
                score = updatedScore,
                scoreBumpToken = it.scoreBumpToken + 1,
                linesCleared = it.linesCleared + clearedCount,
                combo = newCombo,
                maxCombo = maxOf(it.maxCombo, newCombo),
                nonClearMoves = newNonClear,
                timeRemaining = updatedTime,
                surgeEnergy = newSurgeEnergy,
                surgeMultiplier = newSurgeMult,
                isNewBest = isNewBest,
                bestScores = newBestScores,
                particles = newParticles,
                placementPops = newPops,
                floatingTexts = newTexts,
                lineFlashes = newFlashes,
                boardGlow = glow,
                boardGlowColor = glowColor,
                shakeStrength = shake,
                activeModal = if (gameOver) ActiveModal.GAME_OVER else ActiveModal.NONE,
                isTimeUp = false,
            )
        }

        if (crossedNewBest && !gameOver) {
            soundEngine.playNewBest()
        }
        if (praiseEvent != null) {
            showPraise(praiseEvent)
        }
        ensureFxLoopRunning()

        if (gameOver) {
            timerJob?.cancel()
            soundEngine.playGameOver()
        }
        return true
    }

    private fun <T> trimToLatest(list: MutableList<T>, max: Int) {
        if (list.size > max) {
            val drop = list.size - max
            repeat(drop) { list.removeAt(0) }
        }
    }

    private fun showPraise(event: PraiseEvent) {
        praiseJob?.cancel()
        _uiState.update { it.copy(praise = event) }
        praiseJob = viewModelScope.launch {
            delay(1500L)
            _uiState.update { state ->
                if (state.praise?.id == event.id) state.copy(praise = null) else state
            }
        }
    }

    private fun spawnCellParticles(
        out: MutableList<Particle>,
        row: Int,
        col: Int,
        color: CrystalColor,
        count: Int,
    ) {
        repeat(count) {
            if (out.size >= MAX_PARTICLES) return
            val angle = Random.nextFloat() * 6.28318f
            val speed = 1.6f + Random.nextFloat() * 4.4f
            val roll = Random.nextFloat()
            val shape = when {
                roll < 0.34f -> ParticleShape.SPARKLE
                roll < 0.78f -> ParticleShape.DIAMOND
                else -> ParticleShape.SQUARE
            }
            out.add(
                Particle(
                    id = nextUid++,
                    x = col + 0.25f + Random.nextFloat() * 0.5f,
                    y = row + 0.25f + Random.nextFloat() * 0.5f,
                    vx = cos(angle) * speed,
                    vy = sin(angle) * speed - 1.4f,
                    size = if (shape == ParticleShape.SPARKLE) 0.20f + Random.nextFloat() * 0.24f else 0.16f + Random.nextFloat() * 0.22f,
                    rotation = Random.nextFloat() * 360f,
                    vr = -260f + Random.nextFloat() * 520f,
                    alpha = 1f,
                    life = 0f,
                    maxLife = 0.48f + Random.nextFloat() * 0.36f,
                    color = if (shape == ParticleShape.SPARKLE) Color.White else if (Random.nextBoolean()) color.light else color.base,
                    shape = shape,
                ),
            )
        }
    }

    private fun ensureFxLoopRunningIfNeeded() {
        val s = _uiState.value
        if (s.particles.isNotEmpty() || s.placementPops.isNotEmpty() || s.floatingTexts.isNotEmpty() ||
            s.lineFlashes.isNotEmpty() || s.shakeStrength > 0f || s.boardGlow > 0f
        ) {
            ensureFxLoopRunning()
        }
    }

    private fun ensureFxLoopRunning() {
        if (fxJob?.isActive == true) return
        fxJob = viewModelScope.launch {
            var lastNs = System.nanoTime()
            while (true) {
                delay(16L)
                val nowNs = System.nanoTime()
                val dt = ((nowNs - lastNs) / 1_000_000_000f).coerceIn(0.008f, 0.05f)
                lastNs = nowNs

                val current = _uiState.value
                if (current.screen != AppScreen.GAME) break
                if (current.activeModal == ActiveModal.PAUSE || current.activeModal == ActiveModal.SETTINGS) {
                    continue
                }

                var hasWork = false
                _uiState.update { state ->
                    val particles = if (state.particles.isEmpty()) {
                        emptyList()
                    } else {
                        state.particles.mapNotNull { p ->
                            val nextLife = p.life + dt
                            if (nextLife >= p.maxLife) {
                                null
                            } else {
                                val ratio = nextLife / p.maxLife
                                p.copy(
                                    x = p.x + p.vx * dt,
                                    y = p.y + p.vy * dt,
                                    vy = p.vy + 9.5f * dt,
                                    rotation = p.rotation + p.vr * dt,
                                    life = nextLife,
                                    alpha = (1f - ratio * ratio).coerceIn(0f, 1f),
                                )
                            }
                        }
                    }
                    val pops = if (state.placementPops.isEmpty()) {
                        emptyList()
                    } else {
                        state.placementPops.mapNotNull { pop ->
                            val next = pop.progress + dt * 4.4f
                            if (next >= 1f) null else pop.copy(progress = next)
                        }
                    }
                    val texts = if (state.floatingTexts.isEmpty()) {
                        emptyList()
                    } else {
                        state.floatingTexts.mapNotNull { t ->
                            val nextLife = t.life + dt
                            if (nextLife >= t.maxLife) {
                                null
                            } else {
                                val ratio = nextLife / t.maxLife
                                t.copy(
                                    y = t.y - 1.3f * dt,
                                    life = nextLife,
                                    alpha = (1f - ratio * ratio).coerceIn(0f, 1f),
                                )
                            }
                        }
                    }
                    val flashes = if (state.lineFlashes.isEmpty()) {
                        emptyList()
                    } else {
                        state.lineFlashes.mapNotNull { f ->
                            val next = f.progress + dt * 2.8f
                            if (next >= 1f) null else f.copy(progress = next)
                        }
                    }
                    val decayFactor = Math.pow(0.84, (dt / 0.016f).toDouble()).toFloat()
                    val shake = if (state.shakeStrength > 0.02f) {
                        state.shakeStrength * decayFactor
                    } else {
                        0f
                    }
                    val glowDecay = Math.pow(0.91, (dt / 0.016f).toDouble()).toFloat()
                    val glow = if (state.boardGlow > 0.015f) {
                        state.boardGlow * glowDecay
                    } else {
                        0f
                    }
                    hasWork = particles.isNotEmpty() || pops.isNotEmpty() || texts.isNotEmpty() ||
                        flashes.isNotEmpty() || shake > 0f || glow > 0f
                    state.copy(
                        particles = particles,
                        placementPops = pops,
                        floatingTexts = texts,
                        lineFlashes = flashes,
                        boardGlow = glow,
                        shakeStrength = shake,
                    )
                }
                if (!hasWork) break
            }
        }
    }

    private fun startBlitzTimer() {
        timerJob?.cancel()
        blitzElapsedMs = 0L
        timerJob = viewModelScope.launch {
            var lastTickMs = System.currentTimeMillis()
            while (true) {
                delay(TIMER_TICK_MS)
                val nowMs = System.currentTimeMillis()
                val delta = (nowMs - lastTickMs).coerceIn(0L, 1000L)
                lastTickMs = nowMs

                val state = _uiState.value
                if (state.screen != AppScreen.GAME || state.mode != GameMode.BLITZ) break
                if (state.activeModal != ActiveModal.NONE) continue

                blitzElapsedMs += delta
                if (blitzElapsedMs >= 1000L) {
                    val elapsedSeconds = (blitzElapsedMs / 1000L).toInt()
                    blitzElapsedMs %= 1000L
                    val nextTime = (state.timeRemaining - elapsedSeconds).coerceAtLeast(0)
                    if (nextTime in 1..10 && nextTime != state.timeRemaining) {
                        soundEngine.playTick()
                    }
                    if (nextTime == 0) {
                        soundEngine.playGameOver()
                        _uiState.update {
                            it.copy(
                                timeRemaining = 0,
                                isTimeUp = true,
                                activeModal = ActiveModal.GAME_OVER,
                            )
                        }
                        break
                    } else {
                        _uiState.update { it.copy(timeRemaining = nextTime) }
                    }
                }
            }
        }
    }

    private fun triggerHaptic(strong: Boolean) {
        if (!_uiState.value.settings.hapticsEnabled) return
        _uiState.update {
            it.copy(
                hapticPulseToken = it.hapticPulseToken + 1,
                hapticStrong = strong,
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        timerJob?.cancel()
        fxJob?.cancel()
        praiseJob?.cancel()
        backgroundMusic.release()
        soundEngine.release()
    }
}
