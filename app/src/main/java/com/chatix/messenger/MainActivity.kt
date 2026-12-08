package com.chatix.messenger

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { ChatixApp() }
    }
}

@Composable
fun ChatixApp() {
    var dark by remember { mutableStateOf(false) }
    var tab by remember { mutableIntStateOf(0) }

    val scheme = if (dark) darkColorScheme(
        primary = androidx.compose.ui.graphics.Color(0xFF168BFF)
    ) else lightColorScheme(
        primary = androidx.compose.ui.graphics.Color(0xFF087CF0)
    )

    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl
    ) {
        MaterialTheme(colorScheme = scheme) {
            Scaffold(
                topBar = {
                    CenterAlignedTopAppBar(
                        title = {
                            Text(
                                "CHATIX",
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    )
                },
                bottomBar = {
                    NavigationBar {
                        val labels = listOf("گفتگوها", "مخاطبین", "تنظیمات")
                        val icons = listOf(
                            Icons.Default.Chat,
                            Icons.Default.Contacts,
                            Icons.Default.Settings
                        )

                        labels.forEachIndexed { index, label ->
                            NavigationBarItem(
                                selected = tab == index,
                                onClick = { tab = index },
                                icon = {
                                    Icon(icons[index], contentDescription = label)
                                },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            ) { padding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .padding(16.dp)
                ) {
                    when (tab) {
                        0 -> ChatList()
                        1 -> Text(
                            "مخاطبین CHATIX",
                            style = MaterialTheme.typography.headlineSmall
                        )
                        2 -> {
                            Text(
                                "تنظیمات",
                                style = MaterialTheme.typography.headlineSmall
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("حالت تاریک")
                                Spacer(Modifier.width(12.dp))
                                Switch(
                                    checked = dark,
                                    onCheckedChange = { dark = it }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ChatList() {
    val chats = listOf(
        "به CHATIX خوش آمدی",
        "گفتگوی دوستان",
        "دستیار هوشمند CHATIX"
    )

    Text(
        "آخرین گفتگوها",
        style = MaterialTheme.typography.headlineSmall
    )

    Spacer(Modifier.height(12.dp))

    LazyColumn {
        items(chats) { chat ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 5.dp)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.AccountCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(42.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(chat)
                }
            }
        }
    }
}
