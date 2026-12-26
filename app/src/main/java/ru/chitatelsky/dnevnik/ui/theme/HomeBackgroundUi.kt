package ru.chitatelsky.dnevnik.ui.theme

import androidx.compose.ui.Alignment
import ru.chitatelsky.dnevnik.R
import ru.chitatelsky.dnevnik.data.model.HomeBackground

val HomeBackground.drawableRes: Int
    get() = when (this) {
        HomeBackground.EVERYDAY -> R.drawable.home_bg_everyday
        HomeBackground.NEW_YEAR -> R.drawable.home_bg_new_year
        HomeBackground.VALENTINE -> R.drawable.home_bg_valentine
        HomeBackground.MARCH_8 -> R.drawable.home_bg_march8
        HomeBackground.EASTER -> R.drawable.home_bg_easter
        HomeBackground.SEPT_1 -> R.drawable.home_bg_sept1
        HomeBackground.HALLOWEEN -> R.drawable.home_bg_halloween
    }

/** Everyday keeps the plant and cup on the left; festive scenes are focused on their centre. */
val HomeBackground.cropAlignment: Alignment
    get() = if (this == HomeBackground.EVERYDAY) Alignment.CenterStart else Alignment.Center

val HomeBackground.isDarkScene: Boolean
    get() = this == HomeBackground.NEW_YEAR || this == HomeBackground.HALLOWEEN

val HomeBackground.optionLabel: String
    get() = when (this) {
        HomeBackground.EVERYDAY -> "Повседневный (классический)"
        HomeBackground.NEW_YEAR -> "Новый год / Рождество"
        HomeBackground.VALENTINE -> "День влюблённых"
        HomeBackground.MARCH_8 -> "8 Марта"
        HomeBackground.EASTER -> "Пасха"
        HomeBackground.SEPT_1 -> "День знаний (1 сентября)"
        HomeBackground.HALLOWEEN -> "Хэллоуин"
    }

val HomeBackground.scheduleLabel: String
    get() = when (this) {
        HomeBackground.EVERYDAY -> "Вне праздничных дат"
        HomeBackground.NEW_YEAR -> "25 декабря — 8 января"
        HomeBackground.VALENTINE -> "7–14 февраля"
        HomeBackground.MARCH_8 -> "1–8 марта"
        HomeBackground.EASTER -> "За 7 дней до Пасхи и до её окончания"
        HomeBackground.SEPT_1 -> "25 августа — 1 сентября"
        HomeBackground.HALLOWEEN -> "24–31 октября"
    }
