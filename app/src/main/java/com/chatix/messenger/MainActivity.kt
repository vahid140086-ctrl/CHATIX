package com.chatix.messenger

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject

data class ChatMessage(
    val text: String,
    val mine: Boolean
)

data class ChatContact(
    val name: String,
    val phone: String,
    val messages: List<ChatMessage> = emptyList()
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            ChatixApp()
        }
    }
}

fun loadChats(context: android.content.Context): List<ChatContact> {
    return try {
        val raw = context.getSharedPreferences("chatix", 0)
            .getString("chats", "[]") ?: "[]"
        val array = JSONArray(raw)
        val result = mutableListOf<ChatContact>()

        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            val messagesJson = obj.getJSONArray("messages")
            val messages = mutableListOf<ChatMessage>()

            for (j in 0 until messagesJson.length()) {
                val m = messagesJson.getJSONObject(j)
                messages.add(
                    ChatMessage(
                        m.getString("text"),
                        m.getBoolean("mine")
                    )
                )
            }

            result.add(
                ChatContact(
                    obj.getString("name"),
                    obj.getString("phone"),
                    messages
                )
            )
        }
        result
    } catch (e: Exception) {
        emptyList()
    }
}

fun saveChats(context: android.content.Context, chats: List<ChatContact>) {
    val array = JSONArray()

    chats.forEach { chat ->
        val obj = JSONObject()
        obj.put("name", chat.name)
        obj.put("phone", chat.phone)

        val messages = JSONArray()
        chat.messages.forEach { message ->
            val m = JSONObject()
            m.put("text", message.text)
            m.put("mine", message.mine)
            messages.put(m)
        }

        obj.put("messages", messages)
        array.put(obj)
    }

    context.getSharedPreferences("chatix", 0)
        .edit()
        .putString("chats", array.toString())
        .apply()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatixApp() {
    val context = LocalContext.current
    var chats by remember { mutableStateOf(loadChats(context)) }
    var selectedPhone by remember { mutableStateOf<String?>(null) }
    var tab by remember { mutableIntStateOf(0) }
    var dark by remember { mutableStateOf(false) }
    var showAdd by remember { mutableStateOf(false) }

    val colors = if (dark) darkColorScheme() else lightColorScheme()

    fun updateChats(newChats: List<ChatContact>) {
        chats = newChats
        saveChats(context, newChats)
    }

    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl
    ) {
        MaterialTheme(colorScheme = colors) {
            val selected = chats.find { it.phone == selectedPhone }

            Scaffold(
                topBar = {
                    TopAppBar(
                        title = {
                            Text(
                                if (selected != null) selected.name else "CHATIX",
                                fontWeight = FontWeight.Bold
                            )
                        },
                        navigationIcon = {
                            if (selected != null) {
                                IconButton(onClick = {
                                    selectedPhone = null
                                }) {
                                    Icon(Icons.Default.ArrowBack, "بازگشت")
                                }
                            }
                        },
                        actions = {
                            if (selected == null && tab != 2) {
                                IconButton(onClick = { showAdd = true }) {
                                    Icon(Icons.Default.Add, "افزودن مخاطب")
                                }
                            }
                        }
                    )
                },
                bottomBar = {
                    if (selected == null) {
                        NavigationBar {
                            NavigationBarItem(
                                selected = tab == 0,
                                onClick = { tab = 0 },
                                icon = { Icon(Icons.Default.Chat, null) },
                                label = { Text("گفتگوها") }
                            )
                            NavigationBarItem(
                                selected = tab == 1,
                                onClick = { tab = 1 },
                                icon = { Icon(Icons.Default.Contacts, null) },
                                label = { Text("مخاطبین") }
                            )
                            NavigationBarItem(
                                selected = tab == 2,
                                onClick = { tab = 2 },
                                icon = { Icon(Icons.Default.Settings, null) },
                                label = { Text("تنظیمات") }
                            )
                        }
                    }
                }
            ) { padding ->
                Box(
                    Modifier
                        .fillMaxSize()
                        .padding(padding)
                ) {
                    when {
                        selected != null -> {
                            ChatScreen(
                                chat = selected,
                                onSend = { message ->
                                    val updated = chats.map {
                                        if (it.phone == selected.phone) {
                                            it.copy(
                                                messages = it.messages + ChatMessage(message, true)
                                            )
                                        } else it
                                    }
                                    updateChats(updated)
                                }
                            )
                        }

                        tab == 0 -> {
                            ChatList(chats) { phone ->
                                selectedPhone = phone
                            }
                        }

                        tab == 1 -> {
                            ContactsScreen(
                                chats = chats,
                                onOpen = { phone ->
                                    selectedPhone = phone
                                },
                                onAdd = { showAdd = true }
                            )
                        }

                        else -> {
                            SettingsScreen(
                                dark = dark,
                                onDarkChange = { dark = it }
                            )
                        }
                    }
                }
            }

            if (showAdd) {
                AddContactDialog(
                    onDismiss = { showAdd = false },
                    onSave = { name, phone ->
                        if (name.isNotBlank() && phone.isNotBlank()) {
                            val existing = chats.any { it.phone == phone }
                            if (!existing) {
                                updateChats(
                                    chats + ChatContact(name.trim(), phone.trim())
                                )
                            }
                            showAdd = false
                        }
                    }
                )
            }
        }
    }
}

@Composable
fun ChatList(
    chats: List<ChatContact>,
    onOpen: (String) -> Unit
) {
    if (chats.isEmpty()) {
        EmptyScreen("هنوز گفتگویی نداری", "برای شروع، یک مخاطب اضافه کن")
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(12.dp)
        ) {
            items(chats) { chat ->
                val last = chat.messages.lastOrNull()?.text ?: "شروع گفتگوی جدید"

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpen(chat.phone) }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Avatar(chat.name)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(chat.name, fontWeight = FontWeight.Bold)
                        Text(
                            last,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                    Icon(
                        Icons.Default.ChevronLeft,
                        contentDescription = null
                    )
                }
                HorizontalDivider()
            }
        }
    }
}

@Composable
fun ContactsScreen(
    chats: List<ChatContact>,
    onOpen: (String) -> Unit,
    onAdd: () -> Unit
) {
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("مخاطبین من", style = MaterialTheme.typography.titleLarge)
            Button(onClick = onAdd) {
                Icon(Icons.Default.PersonAdd, null)
                Spacer(Modifier.width(5.dp))
                Text("افزودن")
            }
        }

        if (chats.isEmpty()) {
            EmptyScreen("مخاطبی وجود ندارد", "با دکمه افزودن، مخاطب جدید بساز")
        } else {
            LazyColumn {
                items(chats) { chat ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { onOpen(chat.phone) }
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Avatar(chat.name)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(chat.name, fontWeight = FontWeight.Bold)
                            Text(chat.phone)
                        }
                    }
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
fun ChatScreen(
    chat: ChatContact,
    onSend: (String) -> Unit
) {
    var draft by remember(chat.phone) { mutableStateOf("") }

    Column(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(12.dp)
        ) {
            if (chat.messages.isEmpty()) {
                item {
                    EmptyScreen("گفتگو با ${chat.name}", "اولین پیامت را بنویس")
                }
            }

            items(chat.messages) { message ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (message.mine)
                        Arrangement.Start else Arrangement.End
                ) {
                    Surface(
                        color = if (message.mine)
                            MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .padding(vertical = 5.dp)
                            .widthIn(max = 280.dp)
                    ) {
                        Text(
                            message.text,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
        }

        Row(
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("پیام خود را بنویسید...") },
                maxLines = 4,
                shape = RoundedCornerShape(24.dp)
            )

            Spacer(Modifier.width(8.dp))

            FilledIconButton(
                onClick = {
                    if (draft.isNotBlank()) {
                        onSend(draft.trim())
                        draft = ""
                    }
                }
            ) {
                Icon(Icons.Default.Send, "ارسال پیام")
            }
        }
    }
}

@Composable
fun AddContactDialog(
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("افزودن مخاطب") },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("نام مخاطب") },
                    singleLine = true
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("شماره تلفن") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, phone) },
                enabled = name.isNotBlank() && phone.isNotBlank()
            ) {
                Text("ذخیره مخاطب")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("انصراف")
            }
        }
    )
}

@Composable
fun SettingsScreen(
    dark: Boolean,
    onDarkChange: (Boolean) -> Unit
) {
    Column(
        Modifier
            .fillMaxSize()
            .padding(20.dp)
    ) {
        Text("تنظیمات", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(20.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("حالت تاریک")
            Switch(
                checked = dark,
                onCheckedChange = onDarkChange
            )
        }
        Spacer(Modifier.height(20.dp))
        Text("CHATIX Messenger", style = MaterialTheme.typography.titleMedium)
        Text("نسخه 0.2.0")
    }
}

@Composable
fun Avatar(name: String) {
    Box(
        Modifier
            .size(48.dp)
            .background(
                MaterialTheme.colorScheme.primaryContainer,
                CircleShape
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            name.take(1),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onPrimaryContainer
        )
    }
}

@Composable
fun EmptyScreen(title: String, subtitle: String) {
    Box(
        Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                Icons.Default.ChatBubbleOutline,
                contentDescription = null,
                modifier = Modifier.size(52.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(12.dp))
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                subtitle,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
