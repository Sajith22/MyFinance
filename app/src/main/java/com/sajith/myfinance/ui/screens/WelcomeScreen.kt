package com.sajith.myfinance.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sajith.myfinance.R

/** The first page of the app, shown once: what it does, and a button to start. */
@Composable
fun WelcomeScreen(onStart: () -> Unit) = Surface(
    Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background
) {
    Column(
        Modifier
            .safeDrawingPadding()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Scrolls in landscape and with large text, while the button stays in view
        Column(
            Modifier
                .weight(1f)
                .widthIn(max = 480.dp)
                .verticalScroll(rememberScrollState())
                .padding(vertical = 24.dp),
            Arrangement.Center,
            Alignment.CenterHorizontally
        ) {
            Logo(104.dp)
            Spacer(Modifier.height(24.dp))
            Text(
                stringResource(R.string.app_name),
                Modifier.semantics { heading() },
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.headlineLarge
            )
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.welcome_tagline),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(Modifier.height(40.dp))
            Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
                Highlight(
                    painterResource(R.drawable.ic_add),
                    stringResource(R.string.welcome_add_title),
                    stringResource(R.string.welcome_add_text)
                )
                Highlight(
                    painterResource(R.drawable.ic_split),
                    stringResource(R.string.welcome_split_title),
                    stringResource(R.string.welcome_split_text)
                )
                Highlight(
                    rememberVectorPainter(Icons.Filled.Lock),
                    stringResource(R.string.welcome_account_title),
                    stringResource(R.string.welcome_account_text)
                )
            }
        }
        Button(
            onStart,
            Modifier
                .padding(vertical = 16.dp)
                .widthIn(max = 480.dp)
                .fillMaxWidth()
                .heightIn(min = 52.dp)
        ) { Text(stringResource(R.string.welcome_start), style = MaterialTheme.typography.titleMedium) }
    }
}

/** The launcher icon. Compose can't draw adaptive icons, so this puts the same two layers together. */
@Composable
private fun Logo(size: Dp) = Box(
    Modifier
        .size(size)
        .clip(RoundedCornerShape(percent = 22))
        .background(Brush.linearGradient(listOf(colorResource(R.color.logo_start), colorResource(R.color.logo_end)))),
    Alignment.Center
) {
    // Launchers show the middle 72 of the icon's 108 units
    Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.requiredSize(size * 1.5f))
}

@Composable
private fun Highlight(icon: Painter, title: String, text: String) = Row(
    Modifier
        .fillMaxWidth()
        .semantics(mergeDescendants = true) {},
    Arrangement.spacedBy(16.dp),
    Alignment.CenterVertically
) {
    Box(
        Modifier
            .size(48.dp)
            .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
        Alignment.Center
    ) { Icon(icon, null, tint = MaterialTheme.colorScheme.onPrimaryContainer) }
    Column {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(
            text,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}
