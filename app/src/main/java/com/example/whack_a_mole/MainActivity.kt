package com.example.whack_a_mole

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Bundle
import android.os.CountDownTimer
import android.os.Handler
import android.os.Looper
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.WindowManager
import android.view.animation.AnimationUtils
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.whack_a_mole.databinding.ActivityMainBinding
import kotlin.random.Random

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private var score = 0
    private var combo = 0
    private var gameActive = false
    private var paused = false
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var moleList: List<ImageView>

    // Tracks which holes have a mole and whether it's a bomb
    private val currentMoleIndices = mutableSetOf<Int>()
    private val bombIndices = mutableSetOf<Int>()

    // Difficulty settings
    private var moleCount = 1
    private var speed = 800L
    private var difficultyLabel = "Easy"
    private val gameDuration = 20000L

    // Timers
    private var countDownTimer: CountDownTimer? = null

    // SoundPool
    private lateinit var soundPool: SoundPool
    private var soundHit = 0
    private var soundMiss = 0
    private var soundBomb = 0
    private var soundCombo = 0
    private var soundGameOver = 0
    private var soundCountdown = 0
    private var soundsLoaded = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Keep screen on during gameplay
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        // Push the HUD below the status bar / camera cutout on any device
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, insets ->
            val topInset = insets.getInsets(
                WindowInsetsCompat.Type.statusBars() or
                WindowInsetsCompat.Type.displayCutout()
            ).top
            binding.hudPanel.setPadding(
                binding.hudPanel.paddingLeft,
                topInset,
                binding.hudPanel.paddingRight,
                binding.hudPanel.paddingBottom
            )
            insets
        }

        moleCount = intent.getIntExtra("MOLE_COUNT", 1)
        speed = intent.getLongExtra("SPEED", 800L)
        difficultyLabel = intent.getStringExtra("DIFFICULTY_LABEL") ?: "Easy"
        binding.difficultyText.text = difficultyLabel

        moleList = listOf(
            binding.hole1, binding.hole2, binding.hole3,
            binding.hole4, binding.hole5, binding.hole6,
            binding.hole7, binding.hole8, binding.hole9
        )

        setupSounds()
        setupHoleClickListeners()
        setupButtons()
        showCountdown()
    }

    // ─── Sound ───────────────────────────────────────────────────────────────

    private fun setupSounds() {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        soundPool = SoundPool.Builder()
            .setMaxStreams(4)
            .setAudioAttributes(attrs)
            .build()
        soundsLoaded = true
        // Sound IDs left at 0 — no-op until you add res/raw/ audio files.
        // To add sounds: place .ogg or .mp3 files in app/src/main/res/raw/ and load them:
        //   soundHit = soundPool.load(this, R.raw.hit, 1)
    }

    private fun playSound(soundId: Int, pitch: Float = 1.0f) {
        if (soundsLoaded && soundId != 0) soundPool.play(soundId, 0.8f, 0.8f, 1, 0, pitch)
    }

    // ─── Countdown before game starts ────────────────────────────────────────

    private fun showCountdown() {
        binding.countdownOverlay.visibility = View.VISIBLE
        val steps = listOf("3", "2", "1", getString(R.string.countdown_go))
        var step = 0

        fun tick() {
            if (step >= steps.size) {
                binding.countdownOverlay.visibility = View.GONE
                startGame()
                return
            }
            binding.countdownText.text = steps[step]
            val anim = AnimationUtils.loadAnimation(this, R.anim.countdown_pop)
            binding.countdownText.startAnimation(anim)
            playSound(soundCountdown, if (step < 3) 1.0f else 1.4f)
            step++
            handler.postDelayed(::tick, 900)
        }
        tick()
    }

    // ─── Hole click listeners ─────────────────────────────────────────────────

    private fun setupHoleClickListeners() {
        for (index in moleList.indices) {
            moleList[index].setOnClickListener { view ->
                if (!gameActive || paused) return@setOnClickListener

                when {
                    bombIndices.contains(index) -> {
                        // Tapped a bomb — penalty
                        score = maxOf(0, score - 2)
                        combo = 0
                        binding.scoreText.text = getString(R.string.score_label, score)
                        updateComboDisplay()
                        playSound(soundBomb, 0.7f)
                        view.performHapticFeedback(HapticFeedbackConstants.REJECT)
                        flashMissOverlay(index)
                        hideMoleAt(index)
                    }
                    currentMoleIndices.contains(index) -> {
                        // Good hit
                        combo++
                        val points = combo  // 1 pt base, +1 per combo level
                        score += points
                        binding.scoreText.text = getString(R.string.score_label, score)
                        updateComboDisplay()
                        playSound(soundHit, 1.0f + (combo * 0.05f).coerceAtMost(0.3f))
                        view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                        animateWhack(index)
                        showScorePop(view, "+$points")
                    }
                    else -> {
                        // Missed — tapped empty hole
                        score = maxOf(0, score - 1)
                        combo = 0
                        binding.scoreText.text = getString(R.string.score_label, score)
                        updateComboDisplay()
                        playSound(soundMiss, 0.8f)
                        view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                        flashMissOverlay(index)
                    }
                }
            }
        }
    }

    private fun updateComboDisplay() {
        if (combo >= 2) {
            binding.comboText.text = getString(R.string.combo_label, combo)
            binding.comboText.visibility = View.VISIBLE
            if (combo >= 3) playSound(soundCombo, 1.0f)
        } else {
            binding.comboText.visibility = View.GONE
        }
    }

    // ─── Animations ──────────────────────────────────────────────────────────

    private fun animateWhack(index: Int) {
        val hole = moleList[index]
        val anim = AnimationUtils.loadAnimation(this, R.anim.whack)
        anim.setAnimationListener(object : android.view.animation.Animation.AnimationListener {
            override fun onAnimationStart(a: android.view.animation.Animation?) {}
            override fun onAnimationRepeat(a: android.view.animation.Animation?) {}
            override fun onAnimationEnd(a: android.view.animation.Animation?) {
                hole.setImageDrawable(null)
                currentMoleIndices.remove(index)
            }
        })
        hole.startAnimation(anim)
    }

    private fun flashMissOverlay(index: Int) {
        val hole = moleList[index]
        hole.setColorFilter(android.graphics.Color.argb(160, 255, 0, 0))
        val anim = AnimationUtils.loadAnimation(this, R.anim.miss_flash)
        anim.setAnimationListener(object : android.view.animation.Animation.AnimationListener {
            override fun onAnimationStart(a: android.view.animation.Animation?) {}
            override fun onAnimationRepeat(a: android.view.animation.Animation?) {}
            override fun onAnimationEnd(a: android.view.animation.Animation?) {
                hole.clearColorFilter()
            }
        })
        hole.startAnimation(anim)
    }

    private fun showScorePop(anchorView: View, text: String) {
        val popText = TextView(this)
        popText.text = text
        popText.textSize = 22f
        popText.setTypeface(null, android.graphics.Typeface.BOLD)
        popText.setTextColor(android.graphics.Color.WHITE)
        popText.setShadowLayer(4f, 2f, 2f, android.graphics.Color.parseColor("#3E2000"))

        val location = IntArray(2)
        anchorView.getLocationInWindow(location)

        val params = android.widget.FrameLayout.LayoutParams(
            android.widget.FrameLayout.LayoutParams.WRAP_CONTENT,
            android.widget.FrameLayout.LayoutParams.WRAP_CONTENT
        )
        params.leftMargin = location[0] + anchorView.width / 2 - 30
        params.topMargin = location[1] - 20

        val rootFrame = binding.root as android.widget.FrameLayout
        rootFrame.addView(popText, params)

        val anim = AnimationUtils.loadAnimation(this, R.anim.score_pop)
        anim.setAnimationListener(object : android.view.animation.Animation.AnimationListener {
            override fun onAnimationStart(a: android.view.animation.Animation?) {}
            override fun onAnimationRepeat(a: android.view.animation.Animation?) {}
            override fun onAnimationEnd(a: android.view.animation.Animation?) {
                rootFrame.removeView(popText)
            }
        })
        popText.startAnimation(anim)
    }

    private fun animateMolePopUp(index: Int) {
        val anim = AnimationUtils.loadAnimation(this, R.anim.pop_up)
        moleList[index].startAnimation(anim)
    }

    // ─── Game flow ────────────────────────────────────────────────────────────

    private fun setupButtons() {
        binding.resetButton.setOnClickListener { resetGame() }
        binding.backToMenuButton.setOnClickListener { finish() }
        binding.pauseButton.setOnClickListener { togglePause() }
        binding.resumeButton.setOnClickListener { togglePause() }
        binding.pauseMenuButton.setOnClickListener { finish() }
    }

    private fun togglePause() {
        paused = !paused
        if (paused) {
            handler.removeCallbacks(moveMoleRunnable)
            countDownTimer?.cancel()
            binding.pauseOverlay.visibility = View.VISIBLE
        } else {
            binding.pauseOverlay.visibility = View.GONE
            startTimer()
            handler.post(moveMoleRunnable)
        }
    }

    private fun startGame() {
        gameActive = true
        paused = false
        startTimer()
        startMovingMole()
    }

    private fun resetGame() {
        countDownTimer?.cancel()
        handler.removeCallbacksAndMessages(null)
        hideAllMoles()
        score = 0
        combo = 0
        binding.scoreText.text = getString(R.string.score_label, 0)
        binding.comboText.visibility = View.GONE
        binding.gameOverLayout.visibility = View.GONE
        showCountdown()
    }

    private fun startTimer() {
        countDownTimer?.cancel()
        countDownTimer = object : CountDownTimer(gameDuration, 1000) {
            override fun onTick(millisUntilFinished: Long) {
                binding.timerText.text = getString(R.string.timer_label, millisUntilFinished / 1000)
            }
            override fun onFinish() {
                gameActive = false
                binding.timerText.text = getString(R.string.timer_label, 0L)
                hideAllMoles()
                handler.removeCallbacksAndMessages(null)
                playSound(soundGameOver, 1.0f)
                showGameOver()
            }
        }.also { it.start() }
    }

    // ─── Mole movement ───────────────────────────────────────────────────────

    private val moveMoleRunnable = object : Runnable {
        override fun run() {
            if (gameActive && !paused) {
                showRandomMoles()
                handler.postDelayed(this, speed)
            }
        }
    }

    private fun startMovingMole() {
        handler.removeCallbacks(moveMoleRunnable)
        handler.post(moveMoleRunnable)
    }

    private fun showRandomMoles() {
        hideAllMoles()

        // Pick unique random hole indices
        while (currentMoleIndices.size < moleCount) {
            currentMoleIndices.add(Random.nextInt(moleList.size))
        }

        // ~20% chance one of the moles is a bomb (only on Normal/Hard)
        bombIndices.clear()
        if (moleCount > 1 && Random.nextFloat() < 0.20f) {
            bombIndices.add(currentMoleIndices.random())
        }

        for (index in currentMoleIndices) {
            val drawable = if (bombIndices.contains(index)) R.drawable.ic_bomb_diglett
                           else R.drawable.ic_diglett
            moleList[index].setImageResource(drawable)
            animateMolePopUp(index)
        }
    }

    private fun hideMoleAt(index: Int) {
        moleList[index].setImageDrawable(null)
        currentMoleIndices.remove(index)
        bombIndices.remove(index)
    }

    private fun hideAllMoles() {
        for (index in currentMoleIndices) {
            moleList[index].clearAnimation()
            moleList[index].setImageDrawable(null)
        }
        currentMoleIndices.clear()
        bombIndices.clear()
    }

    // ─── Game over ────────────────────────────────────────────────────────────

    private fun showGameOver() {
        val highScore = updateHighScore(score)
        binding.finalScoreText.text = getString(R.string.final_score_label, score)
        binding.highScoreText.text = getString(R.string.high_score_label, highScore)
        updateStars(score)
        binding.gameOverLayout.visibility = View.VISIBLE
    }

    private fun updateStars(finalScore: Int) {
        // Thresholds scale with difficulty
        val (two, three) = when (difficultyLabel) {
            "Easy"   -> Pair(5, 10)
            "Normal" -> Pair(8, 15)
            else     -> Pair(12, 20)
        }
        val stars = when {
            finalScore >= three -> 3
            finalScore >= two   -> 2
            finalScore > 0      -> 1
            else                -> 0
        }
        val filled = R.drawable.ic_star_filled
        val empty  = R.drawable.ic_star_empty
        binding.star1.setImageResource(if (stars >= 1) filled else empty)
        binding.star2.setImageResource(if (stars >= 2) filled else empty)
        binding.star3.setImageResource(if (stars >= 3) filled else empty)
    }

    // ─── Persistence ─────────────────────────────────────────────────────────

    private fun updateHighScore(newScore: Int): Int {
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val key = "high_score_$difficultyLabel"
        val current = prefs.getInt(key, 0)
        return if (newScore > current) {
            prefs.edit().putInt(key, newScore).apply()
            saveToLeaderboard(newScore)
            newScore
        } else {
            current
        }
    }

    private fun saveToLeaderboard(newScore: Int) {
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val key = "lb_$difficultyLabel"
        val raw = prefs.getString(key, "") ?: ""
        val scores = if (raw.isEmpty()) mutableListOf()
                     else raw.split(",").map { it.toInt() }.toMutableList()
        scores.add(newScore)
        scores.sortDescending()
        val top5 = scores.take(5).joinToString(",")
        prefs.edit().putString(key, top5).apply()
    }

    // ─── Lifecycle ────────────────────────────────────────────────────────────

    override fun onPause() {
        super.onPause()
        if (gameActive && !paused) togglePause()
    }

    override fun onDestroy() {
        super.onDestroy()
        countDownTimer?.cancel()
        handler.removeCallbacksAndMessages(null)
        soundPool.release()
    }

    companion object {
        const val PREFS_NAME = "whack_a_mole_prefs"
    }
}
