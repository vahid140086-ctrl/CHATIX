package com.chatix.messenger

import android.os.Bundle
import android.widget.Toast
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FieldValue
import org.json.JSONArray
import org.json.JSONObject

data class ChatMessage(
    val text: String,
    val mine: Boolean
)

data class ChatContact(
    val name: String,
    val phone: String,
    val messages: List<ChatMessage> = emptyList(),
    val uid: String = "",
    val chatId: String = ""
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
                    messages = messages,
                    uid = obj.optString("uid", ""),
                    chatId = obj.optString("chatId", "")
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
        obj.put("uid", chat.uid)
        obj.put("chatId", chat.chatId)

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
fun MainChatApp() {
    val context = LocalContext.current
    val db = remember { FirebaseFirestore.getInstance() }
    val auth = remember { FirebaseAuth.getInstance() }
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
                                currentUid = auth.currentUser?.uid.orEmpty(),
                                onSend = { message ->
                                    if (selected.chatId.isBlank()) {
                                        Toast.makeText(context, "این گفتگو آنلاین نیست؛ مخاطب را دوباره اضافه کن", Toast.LENGTH_LONG).show()
                                    } else {
                                        val chatRef = db.collection("chats").document(selected.chatId)
                                        val messageData = hashMapOf(
                                            "senderId" to auth.currentUser?.uid.orEmpty(),
                                            "text" to message,
                                            "createdAt" to FieldValue.serverTimestamp()
                                        )
                                        chatRef.collection("messages").add(messageData)
                                            .addOnSuccessListener {
                                                chatRef.update(
                                                    mapOf(
                                                        "lastMessage" to message,
                                                        "updatedAt" to FieldValue.serverTimestamp(),
                                                        "lastMessageAt" to FieldValue.serverTimestamp()
                                                    )
                                                )
                                            }
                                            .addOnFailureListener { error ->
                                                Toast.makeText(context, "ارسال ناموفق: ${error.localizedMessage}", Toast.LENGTH_LONG).show()
                                            }
                                    }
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
                        val email = phone.trim().lowercase()
                        val currentUid = auth.currentUser?.uid
                        if (name.isBlank() || email.isBlank()) {
                            android.widget.Toast.makeText(context, "نام و ایمیل را وارد کن", 0).show()
                        } else if (currentUid == null) {
                            android.widget.Toast.makeText(context, "ابتدا وارد حساب شو", 0).show()
                        } else if (chats.any { it.phone.equals(email, true) }) {
                            android.widget.Toast.makeText(context, "این مخاطب قبلاً اضافه شده", 0).show()
                            showAdd = false
                        } else {
                            db.collection("users").whereEqualTo("email", email).limit(1).get()
                                .addOnSuccessListener { result ->
                                    if (result.isEmpty) {
                                        android.widget.Toast.makeText(context, "کاربری با این ایمیل پیدا نشد", 1).show()
                                    } else {
                                        val userDoc = result.documents.first()
                                        val partnerUid = userDoc.getString("uid") ?: userDoc.id
                                        if (partnerUid == currentUid) {
                                            android.widget.Toast.makeText(context, "نمی‌توانی خودت را اضافه کنی", 1).show()
                                        } else {
                                            val members = listOf(currentUid, partnerUid).sorted()
                                            val chatId = members.joinToString("_")
                                            val chatData = mapOf(
                                                "members" to members,
                                                "updatedAt" to FieldValue.serverTimestamp(),
                                                "lastMessage" to "",
                                                "lastMessageAt" to FieldValue.serverTimestamp()
                                            )
                                            db.collection("chats").document(chatId)
                                                .set(chatData, com.google.firebase.firestore.SetOptions.merge())
                                                .addOnSuccessListener {
                                                    val displayName = userDoc.getString("displayName")?.takeIf { it.isNotBlank() } ?: name.trim()
                                                    updateChats(chats + ChatContact(displayName, email, uid = partnerUid, chatId = chatId))
                                                    showAdd = false
                                                    android.widget.Toast.makeText(context, "مخاطب اضافه شد", 0).show()
                                                }
                                                .addOnFailureListener { error ->
                                                    android.widget.Toast.makeText(context, "خطا در ساخت گفتگو: ${error.localizedMessage}", 1).show()
                                                }
                                        }
                                    }
                                }
                                .addOnFailureListener { error ->
                                    android.widget.Toast.makeText(context, "خطا در جستجوی کاربر: ${error.localizedMessage}", 1).show()
                                }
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
    currentUid: String,
    onSend: (String) -> Unit
) {
    var draft by remember(chat.phone) { mutableStateOf("") }
    var onlineMessages by remember(chat.chatId) { mutableStateOf(chat.messages) }

    DisposableEffect(chat.chatId, currentUid) {
        val registration = if (chat.chatId.isNotBlank()) {
            FirebaseFirestore.getInstance()
                .collection("chats").document(chat.chatId)
                .collection("messages")
                .orderBy("createdAt")
                .addSnapshotListener { snapshot, error ->
                    if (error == null && snapshot != null) {
                        onlineMessages = snapshot.documents.mapNotNull { document ->
                            val text = document.getString("text") ?: return@mapNotNull null
                            val senderId = document.getString("senderId").orEmpty()
                            ChatMessage(text, senderId == currentUid)
                        }
                    }
                }
        } else null
        onDispose { registration?.remove() }
    }

    Column(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(12.dp)
        ) {
            if (onlineMessages.isEmpty()) {
                item {
                    EmptyScreen("گفتگو با ${chat.name}", "اولین پیامت را بنویس")
                }
            }

            items(onlineMessages) { message ->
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
                    label = { Text("ایمیل حساب CHATIX") },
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

@Composable
fun ChatixApp() {
    val auth = remember { FirebaseAuth.getInstance() }
    var user by remember { mutableStateOf(auth.currentUser) }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener {
            user = it.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose {
            auth.removeAuthStateListener(listener)
        }
    }

    if (user == null) {
        AuthScreen()
    } else {
        MainChatApp()
    }
}

@Composable
fun AuthScreen() {
    val auth = remember { FirebaseAuth.getInstance() }
    val db = remember { FirebaseFirestore.getInstance() }

    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var register by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }

    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                "CHATIX",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            Text(
                if (register) "ساخت حساب کاربری" else "ورود به حساب کاربری",
                style = MaterialTheme.typography.titleLarge
            )

            Spacer(Modifier.height(24.dp))

            if (register) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("نام شما") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
            }

            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("ایمیل") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(10.dp))

            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("رمز عبور (حداقل ۶ کاراکتر)") },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(18.dp))

            Button(
                onClick = {
                    if (email.isBlank() || password.length < 6 ||
                        (register && name.isBlank())
                    ) {
                        message = "اطلاعات را کامل و صحیح وارد کن"
                    } else {
                        loading = true
                        message = ""

                        if (register) {
                            auth.createUserWithEmailAndPassword(
                                email.trim(),
                                password
                            ).addOnCompleteListener { task ->
                                if (task.isSuccessful) {
                                    val uid = auth.currentUser!!.uid
                                    val data = hashMapOf(
                                        "uid" to uid,
                                        "email" to email.trim().lowercase(),
                                        "displayName" to name.trim(),
                                        "createdAt" to FieldValue.serverTimestamp()
                                    )

                                    db.collection("users")
                                        .document(uid)
                                        .set(data)
                                        .addOnCompleteListener { saveTask ->
                                            loading = false
                                            if (!saveTask.isSuccessful) {
                                                message = "حساب ساخته شد، اما ذخیره مشخصات ناموفق بود: ${saveTask.exception?.localizedMessage}"
                                            }
                                        }
                                } else {
                                    loading = false
                                    message = task.exception?.localizedMessage
                                        ?: "ثبت‌نام انجام نشد"
                                }
                            }
                        } else {
                            auth.signInWithEmailAndPassword(
                                email.trim(),
                                password
                            ).addOnCompleteListener { task ->
                                loading = false
                                if (!task.isSuccessful) {
                                    message = task.exception?.localizedMessage
                                        ?: "ورود ناموفق بود"
                                }
                            }
                        }
                    }
                },
                enabled = !loading,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    if (loading) "لطفاً صبر کن..."
                    else if (register) "ثبت‌نام" else "ورود"
                )
            }

            TextButton(
                onClick = {
                    register = !register
                    message = ""
                },
                enabled = !loading
            ) {
                Text(
                    if (register) "قبلاً حساب دارم؛ ورود"
                    else "حساب ندارم؛ ثبت‌نام"
                )
            }

            if (message.isNotBlank()) {
                Text(
                    message,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}
