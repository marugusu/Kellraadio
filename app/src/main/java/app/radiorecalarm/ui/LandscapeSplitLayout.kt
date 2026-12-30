package app.radiorecalarm.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.radiorecalarm.ui.theme.KellraadioTheme

@Composable
internal fun LandscapeSplitLayout(
    playerOnRight: Boolean,
    playerWeight: Float,
    navigationRail: @Composable () -> Unit,
    playerPane: @Composable () -> Unit,
    contentPane: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    val mainPaneOrder = DeviceDisplayPrefs.resolveLandscapeMainPaneOrder(playerOnRight)

    Row(modifier = modifier.fillMaxSize()) {
        navigationRail()
        VerticalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)

        mainPaneOrder.forEachIndexed { index, slot ->
            if (index > 0 && playerOnRight) {
                key("landscape_pane_divider") {
                    VerticalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
            key(slot) {
                when (slot) {
                    LandscapeMainPane.CONTENT -> {
                        Box(
                            modifier = Modifier
                                .weight(1f - playerWeight)
                                .fillMaxHeight()
                        ) {
                            contentPane()
                        }
                    }

                    LandscapeMainPane.PLAYER -> {
                        Box(
                            modifier = Modifier
                                .weight(playerWeight)
                                .fillMaxHeight()
                        ) {
                            playerPane()
                        }
                    }
                }
            }
        }
    }
}

@Preview(name = "Landscape Split - Player Left", widthDp = 960, heightDp = 540, showBackground = true)
@Composable
private fun LandscapeSplitLayoutPlayerLeftPreview() {
    KellraadioTheme {
        LandscapeSplitLayout(
            playerOnRight = false,
            playerWeight = 0.5f,
            navigationRail = {
                Box(
                    modifier = Modifier
                        .width(72.dp)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.background),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Rail", color = MaterialTheme.colorScheme.primary)
                }
            },
            playerPane = {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.surface),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Player", color = MaterialTheme.colorScheme.onSurface)
                }
            },
            contentPane = {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Content", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }
}

@Preview(name = "Landscape Split - Player Right", widthDp = 960, heightDp = 540, showBackground = true)
@Composable
private fun LandscapeSplitLayoutPlayerRightPreview() {
    KellraadioTheme {
        LandscapeSplitLayout(
            playerOnRight = true,
            playerWeight = 0.5f,
            navigationRail = {
                Box(
                    modifier = Modifier
                        .width(72.dp)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.background),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Rail", color = MaterialTheme.colorScheme.primary)
                }
            },
            playerPane = {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.surface),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Player", color = MaterialTheme.colorScheme.onSurface)
                }
            },
            contentPane = {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Content", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }
}
