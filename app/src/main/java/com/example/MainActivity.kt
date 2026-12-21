package com.example

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.game.GamePrefs
import com.example.ui.GameScreen
import com.example.ui.GameViewModel
import com.example.ui.theme.PixelFlapTheme

class MainActivity : ComponentActivity() {

    private val gameViewModel: GameViewModel by viewModels {
        GameViewModel.Factory(GamePrefs(applicationContext))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent {
            PixelFlapTheme {
                GameScreen(viewModel = gameViewModel)
            }
        }
    }
}
