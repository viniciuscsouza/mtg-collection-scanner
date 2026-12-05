package com.mtgscanner.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.mtgscanner.R

/**
 * Launch screen: clean white surface with the app logo, product name, offline badge-free
 * subtitle, and a real progress indicator only while the catalog is extracting.
 */
@Composable
fun SplashScreen(
    status: String,
    ready: Boolean,
    error: String? = null,
    onRetry: () -> Unit = {},
) {
    SystemBarStyle(dark = false)
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Image(
            painter = painterResource(R.drawable.app_logo),
            contentDescription = "MTG Collection Scanner",
            modifier = Modifier
                .size(112.dp)
                .clip(RoundedCornerShape(26.dp)),
        )
        Spacer(Modifier.height(22.dp))
        Text(
            text = "MTG Collection Scanner",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Scanner offline de coleção",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (error != null) {
            Spacer(Modifier.height(24.dp))
            Text(
                text = error,
                style = MaterialTheme.typography.bodySmall,
                color = Ink.Danger,
            )
            Spacer(Modifier.height(16.dp))
            Button(onClick = onRetry) {
                Text("Tentar novamente")
            }
        } else if (!ready) {
            Spacer(Modifier.height(24.dp))
            Box(
                Modifier
                    .clip(pillShape)
                    .background(Ink.Surface)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = Ink.Brand,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = status,
                        style = MaterialTheme.typography.bodySmall,
                        color = Ink.TextMuted,
                    )
                }
            }
        }
    }
}
