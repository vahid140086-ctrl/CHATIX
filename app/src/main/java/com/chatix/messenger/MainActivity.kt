package com.chatix.messenger

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            ChatixApp()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatixApp() {
    var dark by remember { mutableStateOf(false) }
    var tab by remember { mutableIntStateOf(0) }

    val scheme = if (dark) darkColorScheme() else lightColorScheme()

    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl
    ) {
        MaterialTheme(colorScheme = scheme) {
            Scaffold(
                topBar = {
                    CenterAlignedTopAppBar(
                        title = { Text("CHATIX") }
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
                                icon = { Icon(icons[index], contentDescription = label) },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            ) { padding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                ) {
                    when (tab) {
                        0 -> ChatList()
                        1 -> CenterMessage("مخاطبین")
                        2 -> SettingsPage(
                            dark = dark,
                            onDarkChange = { dark = it }
                        )
                    }
                }
            }
        }
    }
}

data class ChatItem(
    val name: String,
    val message: String,
    val time: String
)

@Composable
fun ChatList() {
    val chats = listOf(
        ChatItem("علی", "سلام، خوبی؟", "۱۰:۳۰"),
        ChatItem("محمد", "پیامت رو دیدم", "دیروز"),
        ChatItem("گروه دوستان", "جلسه چه ساعتیه؟", "دیروز")
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp)
    ) {
        items(chats) { chat ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp)
            ) {
                Text(chat.name, style = MaterialTheme.typography.titleMedium)
                Text(chat.message, style = MaterialTheme.typography.bodyMedium)
                Text(chat.time, style = MaterialTheme.typography.labelSmall)
            }
            HorizontalDivider()
        }
    }
}

@Composable
fun CenterMessage(message: String) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Text(message)
    }
}

@Composable
fun SettingsPage(
    dark: Boolean,
    onDarkChange: (Boolean) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp)
    ) {
        Text("تنظیمات", style = MaterialTheme.typography.headlineSmall)
        Spacer(modifier = Modifier.height(20.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("حالت تاریک")
            Switch(
                checked = dark,
                onCheckedChange = onDarkChange
            )
        }
    }
}
