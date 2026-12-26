package ru.chitatelsky.dnevnik.ui.components

import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import kotlinx.coroutines.delay
import java.time.LocalDate

/** Keeps the seasonal background in step with midnight without restarting the app. */
@androidx.compose.runtime.Composable
fun rememberTodayDate(): State<LocalDate> = produceState(initialValue = LocalDate.now()) {
    while (true) {
        delay(60_000)
        value = LocalDate.now()
    }
}
