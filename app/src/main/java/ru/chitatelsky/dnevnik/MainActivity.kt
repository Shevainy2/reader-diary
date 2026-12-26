package ru.chitatelsky.dnevnik

import android.content.Intent
import android.os.Bundle
import androidx.activity.viewModels
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import dagger.hilt.android.AndroidEntryPoint
import ru.chitatelsky.dnevnik.ui.navigation.ReaderDiaryApp
import ru.chitatelsky.dnevnik.ui.viewmodels.ShareViewModel

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    private val shareViewModel: ShareViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // savedInstanceState != null means this is a recreation, not a new share.
        if (savedInstanceState == null) shareViewModel.handleIntent(intent)
        setContent { ReaderDiaryApp() }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        shareViewModel.handleIntent(intent, allowRepeat = true)
    }
}
