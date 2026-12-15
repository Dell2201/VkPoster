package ru.sk48.poster

import android.os.Bundle
import android.content.Intent
import androidx.activity.viewModels
import ru.sk48.poster.vm.PostViewModel
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import ru.sk48.poster.ui.AppRoot
import ru.sk48.poster.ui.PosterTheme

class MainActivity : ComponentActivity() {
    private val vm by viewModels<PostViewModel>()
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val value = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty().trim()
            if (value.length in 1..8192) vm.receiveChrome(value)
        }
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (intent.action == Intent.ACTION_SEND) {
            setIntent(Intent(Intent.ACTION_MAIN))
            android.widget.Toast.makeText(this, "Окно входа закрыто. Начните вход через Chrome заново.", android.widget.Toast.LENGTH_LONG).show()
        }
        enableEdgeToEdge()
        setContent {
            PosterTheme {
                AppRoot(vm)
            }
        }
    }
}
