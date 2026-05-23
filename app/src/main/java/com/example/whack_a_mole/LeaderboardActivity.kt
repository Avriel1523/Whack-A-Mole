package com.example.whack_a_mole

import android.content.Context
import android.os.Bundle
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.example.whack_a_mole.databinding.ActivityLeaderboardBinding

class LeaderboardActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLeaderboardBinding
    private var currentDifficulty = "Easy"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLeaderboardBinding.inflate(layoutInflater)
        setContentView(binding.root)

        showScores("Easy")

        binding.tabEasy.setOnClickListener    { showScores("Easy") }
        binding.tabNormal.setOnClickListener  { showScores("Normal") }
        binding.tabHard.setOnClickListener    { showScores("Hard") }
        binding.tabExtreme.setOnClickListener { showScores("Extreme") }
        binding.backButton.setOnClickListener { finish() }
    }

    private fun showScores(difficulty: String) {
        currentDifficulty = difficulty
        val prefs = getSharedPreferences(MainActivity.PREFS_NAME, Context.MODE_PRIVATE)
        val key = "lb_$difficulty"
        val raw = prefs.getString(key, "") ?: ""
        val scores = if (raw.isEmpty()) emptyList()
                     else raw.split(",").map { it.toInt() }

        val rankViews = listOf(
            binding.rank1, binding.rank2, binding.rank3,
            binding.rank4, binding.rank5
        )

        for (i in rankViews.indices) {
            if (i < scores.size) {
                rankViews[i].text = getString(R.string.rank_entry, i + 1, scores[i])
                rankViews[i].visibility = android.view.View.VISIBLE
            } else if (i == 0 && scores.isEmpty()) {
                rankViews[i].text = getString(R.string.no_scores)
                rankViews[i].visibility = android.view.View.VISIBLE
            } else {
                rankViews[i].visibility = android.view.View.GONE
            }
        }
    }
}
