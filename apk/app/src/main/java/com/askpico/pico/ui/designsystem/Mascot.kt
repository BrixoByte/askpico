package com.askpico.pico.ui.designsystem

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import com.askpico.pico.R
import com.askpico.pico.ui.theme.AppDimens

/** Approved mascot artwork with optional voice-state rings. */
@Composable
fun Mascot(
    size: Dp,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
) {
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Image(
            painter = painterResource(R.drawable.pico_mascot),
            contentDescription = contentDescription,
            modifier = Modifier.requiredSize(size * AppDimens.MascotArtworkScale),
        )
    }
}
