package cz.meteostanice.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import cz.meteostanice.app.ui.MeteostaniceTheme
import cz.meteostanice.app.ui.PlaceholderScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MeteostaniceTheme {
                PlaceholderScreen()
            }
        }
    }
}
