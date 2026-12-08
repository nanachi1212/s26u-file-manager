package tw.personal.s26ufiles.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import tw.personal.s26ufiles.ui.BrowserTab

@Composable
fun TabStripBar(
    tabs: List<BrowserTab>,
    focusedTabId: String,
    secondaryTabId: String,
    isSplitMode: Boolean,
    onSelectTab: (String) -> Unit,
    onAddTab: () -> Unit,
    onCloseTab: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        tabs.forEach { tab ->
            val isFocused = tab.id == focusedTabId
            val isVisibleSecondary = isSplitMode && tab.id == secondaryTabId && !isFocused
            val bgColor = when {
                isFocused -> MaterialTheme.colorScheme.primaryContainer
                isVisibleSecondary -> MaterialTheme.colorScheme.secondaryContainer
                else -> MaterialTheme.colorScheme.surfaceVariant
            }
            val fgColor = when {
                isFocused -> MaterialTheme.colorScheme.onPrimaryContainer
                isVisibleSecondary -> MaterialTheme.colorScheme.onSecondaryContainer
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }

            Surface(
                color = bgColor,
                contentColor = fgColor,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.clickable { onSelectTab(tab.id) },
            ) {
                Row(
                    modifier = Modifier.padding(start = 12.dp, end = if (tabs.size > 1) 4.dp else 12.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = tab.title,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (tabs.size > 1) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "關閉分頁",
                            modifier = Modifier
                                .size(16.dp)
                                .clickable { onCloseTab(tab.id) },
                        )
                    }
                }
            }
        }

        IconButton(
            onClick = onAddTab,
            modifier = Modifier.size(32.dp),
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = "新增分頁",
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
