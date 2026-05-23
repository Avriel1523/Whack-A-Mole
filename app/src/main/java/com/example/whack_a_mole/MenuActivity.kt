package com.example.whack_a_mole

import android.app.Dialog
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.Window
import android.view.animation.Animation
import android.view.animation.AnimationUtils
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.whack_a_mole.databinding.ActivityMenuBinding
import com.example.whack_a_mole.databinding.DialogDifficultyBinding

class MenuActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMenuBinding
    private val handler = Handler(Looper.getMainLooper())
    private var isDucking = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMenuBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupButtons()
        startDiglettBob()
    }

    // ─── Difficulty dialog ────────────────────────────────────────────────────

    private fun showDifficultyDialog() {
        val dialog = Dialog(this)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)

        val dialogBinding = DialogDifficultyBinding.inflate(layoutInflater)
        dialog.setContentView(dialogBinding.root)

        val normalUnlocked  = isUnlocked("Easy",   NORMAL_UNLOCK_SCORE)
        val hardUnlocked    = isUnlocked("Normal",  HARD_UNLOCK_SCORE)
        val extremeUnlocked = isUnlocked("Hard",    EXTREME_UNLOCK_SCORE)

        applyButtonState(
            button    = dialogBinding.diffNormal,
            hint      = dialogBinding.normalHintDialog,
            unlocked  = normalUnlocked,
            label     = getString(R.string.btn_normal),
            lockedLabel = getString(R.string.btn_normal_locked)
        )
        applyButtonState(
            button    = dialogBinding.diffHard,
            hint      = dialogBinding.hardHintDialog,
            unlocked  = hardUnlocked,
            label     = getString(R.string.btn_hard),
            lockedLabel = getString(R.string.btn_hard_locked)
        )
        applyButtonState(
            button    = dialogBinding.diffExtreme,
            hint      = dialogBinding.extremeHintDialog,
            unlocked  = extremeUnlocked,
            label     = getString(R.string.btn_extreme),
            lockedLabel = getString(R.string.btn_extreme_locked)
        )

        dialogBinding.diffEasy.setOnClickListener {
            dialog.dismiss()
            startGame(moleCount = 1, speed = 800L, label = "Easy")
        }
        dialogBinding.diffNormal.setOnClickListener {
            if (normalUnlocked) { dialog.dismiss(); startGame(2, 800L, "Normal") }
            else Toast.makeText(this, R.string.btn_normal_hint, Toast.LENGTH_SHORT).show()
        }
        dialogBinding.diffHard.setOnClickListener {
            if (hardUnlocked) { dialog.dismiss(); startGame(3, 700L, "Hard") }
            else Toast.makeText(this, R.string.btn_hard_hint, Toast.LENGTH_SHORT).show()
        }
        dialogBinding.diffExtreme.setOnClickListener {
            if (extremeUnlocked) { dialog.dismiss(); startGame(4, 600L, "Extreme") }
            else Toast.makeText(this, R.string.btn_extreme_hint, Toast.LENGTH_SHORT).show()
        }

        dialog.show()
        dialog.window?.setLayout(
            (resources.displayMetrics.widthPixels * 0.85).toInt(),
            android.view.ViewGroup.LayoutParams.WRAP_CONTENT
        )
    }

    private fun applyButtonState(
        button: android.widget.Button,
        hint: android.widget.TextView,
        unlocked: Boolean,
        label: String,
        lockedLabel: String
    ) {
        if (unlocked) {
            button.text = label
            button.setTextColor(getColor(R.color.text_outline))
            button.background = getDrawable(R.drawable.btn_wood_plank)
            hint.visibility = View.GONE
        } else {
            button.text = lockedLabel
            button.setTextColor(0xFFBDBDBD.toInt())
            button.background = getDrawable(R.drawable.btn_wood_plank_locked)
            hint.visibility = View.VISIBLE
        }
        // Always keep enabled so the click listener fires and can show the hint Toast
        button.isEnabled = true
    }

    // ─── Unlock checks ────────────────────────────────────────────────────────

    private fun isUnlocked(difficulty: String, threshold: Int): Boolean {
        val prefs = getSharedPreferences(MainActivity.PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getInt("high_score_$difficulty", 0) >= threshold
    }

    // ─── Diglett idle + tap interaction ──────────────────────────────────────

    private fun startDiglettBob() {
        val bob = AnimationUtils.loadAnimation(this, R.anim.diglett_bob)
        binding.menuDiglett.startAnimation(bob)
    }

    private fun diglettDuck() {
        if (isDucking) return
        isDucking = true

        binding.menuDiglett.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)

        val duck = AnimationUtils.loadAnimation(this, R.anim.diglett_duck)
        duck.setAnimationListener(object : Animation.AnimationListener {
            override fun onAnimationStart(a: Animation?) {}
            override fun onAnimationRepeat(a: Animation?) {}
            override fun onAnimationEnd(a: Animation?) {
                binding.menuDiglett.alpha = 0f
                handler.postDelayed({
                    binding.menuDiglett.alpha = 1f
                    val popup = AnimationUtils.loadAnimation(this@MenuActivity, R.anim.diglett_popup)
                    popup.setAnimationListener(object : Animation.AnimationListener {
                        override fun onAnimationStart(a: Animation?) {}
                        override fun onAnimationRepeat(a: Animation?) {}
                        override fun onAnimationEnd(a: Animation?) {
                            isDucking = false
                            startDiglettBob()
                        }
                    })
                    binding.menuDiglett.startAnimation(popup)
                }, 400)
            }
        })
        binding.menuDiglett.startAnimation(duck)
    }

    // ─── Buttons ─────────────────────────────────────────────────────────────

    private fun setupButtons() {
        binding.menuDiglett.setOnClickListener { diglettDuck() }

        binding.btnPlay.setOnClickListener { showDifficultyDialog() }

        binding.btnLeaderboard.setOnClickListener {
            startActivity(Intent(this, LeaderboardActivity::class.java))
        }
        binding.quitButton.setOnClickListener {
            finishAffinity()
        }
    }

    private fun startGame(moleCount: Int, speed: Long, label: String) {
        startActivity(Intent(this, MainActivity::class.java).apply {
            putExtra("MOLE_COUNT", moleCount)
            putExtra("SPEED", speed)
            putExtra("DIFFICULTY_LABEL", label)
        })
    }

    // ─── Lifecycle ────────────────────────────────────────────────────────────

    override fun onResume() {
        super.onResume()
        isDucking = false
        startDiglettBob()
    }

    override fun onPause() {
        super.onPause()
        binding.menuDiglett.clearAnimation()
        handler.removeCallbacksAndMessages(null)
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacksAndMessages(null)
    }

    companion object {
        private const val NORMAL_UNLOCK_SCORE  = 250
        private const val HARD_UNLOCK_SCORE    = 500
        private const val EXTREME_UNLOCK_SCORE = 550
    }
}
