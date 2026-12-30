package com.veilleuse.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.veilleuse.R

/** The colored tiles in front of the settings. They look the same in every theme. */
enum class RowIcon(val image: Int, val color: Color) {
    POCKET(R.drawable.ic_pocket, Color(0xFFE08600)),
    DND(R.drawable.ic_dnd, Color(0xFF7D5CFF)),
    BEDTIME(R.drawable.ic_moon, Color(0xFF5E5CE6)),
    APPS(R.drawable.ic_apps, Color(0xFF0A84FF)),
    RULES(R.drawable.ic_person, Color(0xFFFF375F)),
    CONDITIONS(R.drawable.ic_clock, Color(0xFFE08600)),
    EXTRAS(R.drawable.ic_sliders, Color(0xFF30A46C)),
    DESIGN(R.drawable.ic_brush, Color(0xFFBF5AF2)),
    BACKUP(R.drawable.ic_save, Color(0xFF0095A8)),
    SETUP(R.drawable.ic_check, Color(0xFF28A745)),
    WARNING(R.drawable.ic_light, Color(0xFFFF453A)),
}

@Composable
fun IconTile(icon: RowIcon) {
    Box(
        Modifier
            .size(34.dp)
            .background(icon.color, RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon.image), contentDescription = null, Modifier.size(20.dp), tint = Color.White)
    }
}
