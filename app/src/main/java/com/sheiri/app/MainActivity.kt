package com.sheiri.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Base64
import android.util.AtomicFile
import java.io.File
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.compose.rememberAsyncImagePainter
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private data class SheiriPalette(
    val canvas: Color, val ink: Color, val accent: Color, val onAccent: Color, val muted: Color,
    val searchFill: Color, val navFill: Color, val activePill: Color,
    val card: Color, val sheet: Color, val fieldFill: Color,
    val chip: Color, val chipSelected: Color, val divider: Color
)
private val LightPalette = SheiriPalette(
    Color(0xFFF5F4EE), Color(0xFF171914), Color(0xFFC49A6C), Color(0xFF171914), Color(0xFF6F7068),
    Color(0xFFECEBE3), Color(0xFFF0EFE8), Color(0xFFF0E4D7),
    Color.White, Color(0xFFFAF9F4), Color(0xFFECEBE3),
    Color(0xFFECEBE3), Color(0xFFF0E4D7), Color(0xFFD9D8CE)
)
private val DarkPalette = SheiriPalette(
    Color(0xFF12100E), Color(0xFFF7EEE7), Color(0xFFFFB58F), Color(0xFF251B16), Color(0xFFBDB2A7),
    Color(0xFF28231F), Color(0xFF211D19), Color(0xFF49372D),
    Color(0xFF25211D), Color(0xFF211D19), Color(0xFF2D2722),
    Color(0xFF342D27), Color(0xFF514033), Color(0xFF403832)
)
private val LocalSheiriPalette = compositionLocalOf { LightPalette }
private val Canvas: Color @Composable get() = LocalSheiriPalette.current.canvas
private val Ink: Color @Composable get() = LocalSheiriPalette.current.ink
private val Accent: Color @Composable get() = LocalSheiriPalette.current.accent
private val Muted: Color @Composable get() = LocalSheiriPalette.current.muted

private data class Prompt(
    val id: Long,
    val title: String,
    val text: String,
    val category: String,
    val images: List<Uri>,
    val isPinned: Boolean = false
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent { SheiriApp() }
    }
}

private val pageOrder = listOf("Home", "Collections", "Settings")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SheiriApp() {
    var page by rememberSaveable { mutableStateOf("Home") }
    val context = LocalContext.current
    var prompts by remember { mutableStateOf(loadPrompts(context)) }
    val preferences = remember { context.getSharedPreferences("sheiri", Context.MODE_PRIVATE) }
    var collectionNames by remember {
        mutableStateOf((preferences.getStringSet("collections", emptySet())?.toSet() ?: emptySet()) + prompts.map { it.category })
    }
    var pinnedCollections by remember { mutableStateOf(context.getSharedPreferences("sheiri", Context.MODE_PRIVATE).getStringSet("pinned_collections", emptySet())?.toSet() ?: emptySet()) }
    var collectionPreset by rememberSaveable { mutableIntStateOf(context.getSharedPreferences("sheiri", Context.MODE_PRIVATE).getInt("collection_preset", 0).coerceIn(0, 9)) }
    var viewingPrompt by remember { mutableStateOf<Prompt?>(null) }
    var search by rememberSaveable { mutableStateOf("") }
    var homeCategory by rememberSaveable { mutableStateOf("All") }
    var showEditor by rememberSaveable { mutableStateOf(false) }
    var editorCategory by rememberSaveable { mutableStateOf("Writing") }
    var editingPrompt by remember { mutableStateOf<Prompt?>(null) }
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(prompts) {
        val saveResult = runCatching { withContext(Dispatchers.IO) { savePrompts(context, prompts) } }
        if (saveResult.isFailure) {
            snackbarHostState.showSnackbar("Couldn't save your prompts. Check available device storage.")
        }
    }
    LaunchedEffect(collectionNames, prompts) {
        collectionNames = collectionNames + prompts.map { it.category }
        preferences.edit().putStringSet("collections", collectionNames).apply()
    }
    val darkMode = isSystemInDarkTheme()
    val palette = if (darkMode) DarkPalette else LightPalette

    CompositionLocalProvider(LocalSheiriPalette provides palette) {
        MaterialTheme(
            colorScheme = if (darkMode) darkColorScheme(
                primary = Accent, onPrimary = palette.onAccent, background = Canvas,
                surface = palette.card, onSurface = Ink, surfaceVariant = palette.fieldFill
            ) else lightColorScheme(
                primary = Accent, onPrimary = palette.onAccent, background = Canvas,
                surface = palette.card, onSurface = Ink, surfaceVariant = palette.fieldFill
            )
        ) {
            Scaffold(
                containerColor = Canvas,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    NavigationBar(containerColor = palette.navFill, tonalElevation = 0.dp) {
                        pageOrder.forEach { item ->
                            val selected = page == item
                            val scale by animateFloatAsState(
                                if (selected) 1.12f else 1f,
                                animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
                                label = "navIconScale"
                            )
                            NavigationBarItem(
                                selected = selected,
                                onClick = { page = item },
                                icon = {
                                    Icon(
                                        imageVector = when (item) {
                                            "Home" -> Icons.Rounded.Home
                                            "Collections" -> Icons.Rounded.Folder
                                            else -> Icons.Rounded.Settings
                                        },
                                        contentDescription = item,
                                        modifier = Modifier.graphicsLayer { scaleX = scale; scaleY = scale }
                                    )
                                },
                                label = { Text(item) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = Ink, selectedTextColor = Ink,
                                    indicatorColor = palette.activePill,
                                    unselectedIconColor = Muted, unselectedTextColor = Muted
                                )
                            )
                        }
                    }
                },
                floatingActionButton = {
                    AnimatedVisibility(
                        visible = page == "Home",
                        enter = fadeIn(tween(180)) + scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)),
                        exit = fadeOut(tween(120)) + scaleOut(tween(120))
                    ) {
                        ExtendedFloatingActionButton(
                            onClick = {
                                editingPrompt = null
                                editorCategory = "Writing"
                                showEditor = true
                            },
                            containerColor = Accent, contentColor = LocalSheiriPalette.current.onAccent,
                            shape = RoundedCornerShape(24.dp),
                            elevation = FloatingActionButtonDefaults.elevation(3.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("New prompt", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            ) { padding ->
                AnimatedContent(
                    targetState = page,
                    modifier = Modifier.padding(padding),
                    transitionSpec = {
                        val forward = pageOrder.indexOf(targetState) >= pageOrder.indexOf(initialState)
                        (slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) { if (forward) it / 7 else -it / 7 } +
                            fadeIn(tween(220))) togetherWith
                            (slideOutHorizontally(tween(220, easing = FastOutSlowInEasing)) { if (forward) -it / 7 else it / 7 } +
                                fadeOut(tween(160))) using SizeTransform(clip = false)
                    },
                    label = "mainPageTransition"
                ) { target ->
                    when (target) {
                        "Home" -> HomeScreen(
                            prompts = prompts, search = search, selectedCategory = homeCategory,
                            pinnedCollections = pinnedCollections,
                            onTogglePromptPin = { target -> prompts = prompts.map { if (it.id == target.id) it.copy(isPinned = !it.isPinned) else it } },
                            onToggleCollectionPin = { category ->
                                pinnedCollections = if (category in pinnedCollections) pinnedCollections - category else pinnedCollections + category
                                context.getSharedPreferences("sheiri", Context.MODE_PRIVATE).edit().putStringSet("pinned_collections", pinnedCollections).apply()
                            },
                            onSearchChange = { search = it },
                            onCategoryChange = { homeCategory = it },
                            onSettingsClick = { page = "Settings" },
                            onQuickCreate = { category ->
                                editorCategory = category
                                editingPrompt = null
                                showEditor = true
                            },
                            onCopy = { prompt -> copyPrompt(context, prompt) },
                            onView = { viewingPrompt = it },
                            onEdit = { prompt ->
                                editingPrompt = prompt
                                editorCategory = prompt.category
                                showEditor = true
                            },
                            onDelete = { prompt ->
                                prompts = prompts.filterNot { it.id == prompt.id }
                                scope.launch {
                                    val result = snackbarHostState.showSnackbar(
                                        message = "Prompt deleted",
                                        actionLabel = "Undo",
                                        withDismissAction = true,
                                        duration = SnackbarDuration.Short
                                    )
                                    if (result == SnackbarResult.ActionPerformed) prompts = prompts + prompt
                                }
                            }
                        )
                        "Collections" -> CollectionsScreen(
                            prompts = prompts,
                            collectionNames = collectionNames,
                            collectionPreset = collectionPreset,
                            pinnedCollections = pinnedCollections,
                            onCreateCollection = { name ->
                                collectionNames = collectionNames + name
                                preferences.edit().putStringSet("collections", collectionNames + name).apply()
                            },
                            onToggleCollectionPin = { category ->
                                pinnedCollections = if (category in pinnedCollections) pinnedCollections - category else pinnedCollections + category
                                context.getSharedPreferences("sheiri", Context.MODE_PRIVATE).edit().putStringSet("pinned_collections", pinnedCollections).apply()
                            },
                            onCopy = { copyPrompt(context, it) },
                            onView = { viewingPrompt = it },
                            onEdit = { editingPrompt = it; editorCategory = it.category; showEditor = true },
                            onFilter = { category ->
                                homeCategory = category
                                search = ""
                                page = "Home"
                            }
                        )
                        else -> SettingsScreen(prompts = prompts, collectionPreset = collectionPreset, onCollectionPresetChange = { selected -> collectionPreset = selected; context.getSharedPreferences("sheiri", Context.MODE_PRIVATE).edit().putInt("collection_preset", selected).apply() }, onImport = { imported -> prompts = mergeImportedPrompts(prompts, imported) })
                    }
                }
            }

            viewingPrompt?.let { prompt ->
                AlertDialog(
                    onDismissRequest = { viewingPrompt = null },
                    title = { Text(prompt.title) },
                    text = { Text(prompt.text) },
                    confirmButton = { TextButton(onClick = { viewingPrompt = null; editingPrompt = prompt; editorCategory = prompt.category; showEditor = true }) { Text("Edit") } },
                    dismissButton = { TextButton(onClick = { viewingPrompt = null }) { Text("Close") } }
                )
            }
            if (showEditor) {
                PromptEditor(
                    initialCategory = editorCategory,
                    initialPrompt = editingPrompt,
                    onDismiss = { showEditor = false; editingPrompt = null },
                    onSave = { saved ->
                        prompts = if (editingPrompt == null) {
                            listOf(saved) + prompts
                        } else {
                            prompts.map { if (it.id == saved.id) saved else it }
                        }
                        showEditor = false
                        editingPrompt = null
                    }
                )
            }
        }
    }
}

private fun loadPrompts(context: Context): List<Prompt> {
    val file = File(context.filesDir, "prompts.json")
    val atomicFile = AtomicFile(file)
    val legacyData = context.getSharedPreferences("sheiri", Context.MODE_PRIVATE)
        .getString("prompts", "[]") ?: "[]"
    val storedData = runCatching {
        atomicFile.openRead().bufferedReader(Charsets.UTF_8).use { it.readText() }
    }.getOrNull()

    fun decode(data: String): List<Prompt> = runCatching {
        val array = org.json.JSONArray(data)
        (0 until array.length()).map { index ->
            val prompt = array.getJSONObject(index)
            Prompt(
                prompt.getLong("id"),
                prompt.optString("title"),
                prompt.getString("text"),
                prompt.optString("category", "Writing"),
                (0 until prompt.optJSONArray("images").orEmptyLength()).map { imageIndex ->
                    Uri.parse(prompt.getJSONArray("images").getString(imageIndex))
                },
                prompt.optBoolean("isPinned", false)
            )
        }
    }.getOrNull() ?: emptyList()

    if (storedData != null) {
        val restored = decode(storedData)
        if (restored.isNotEmpty() || storedData.trim() == "[]") return restored
    }

    val legacyPrompts = decode(legacyData)
    if (!file.exists() && (legacyPrompts.isNotEmpty() || legacyData.trim() == "[]")) {
        runCatching { savePrompts(context, legacyPrompts) }
    }
    return legacyPrompts
}

private fun org.json.JSONArray?.orEmptyLength() = this?.length() ?: 0

@Synchronized
private fun savePrompts(context: Context, prompts: List<Prompt>) {
    val data = org.json.JSONArray().apply {
        prompts.forEach { prompt ->
            put(
                JSONObject()
                    .put("id", prompt.id)
                    .put("title", prompt.title)
                    .put("text", prompt.text)
                    .put("category", prompt.category)
                    .put("images", org.json.JSONArray(prompt.images.map(Uri::toString)))
                    .put("isPinned", prompt.isPinned)
            )
        }
    }.toString()

    val atomicFile = AtomicFile(File(context.filesDir, "prompts.json"))
    var output: java.io.FileOutputStream? = null
    try {
        output = atomicFile.startWrite()
        output.write(data.toByteArray(Charsets.UTF_8))
        output.fd.sync()
        atomicFile.finishWrite(output)
        output = null
    } catch (error: Exception) {
        output?.let { atomicFile.failWrite(it) }
        throw error
    }
}

private fun encodePrompts(context: Context, prompts: List<Prompt>) = org.json.JSONArray().apply {
    prompts.forEach { p ->
        val imageData = org.json.JSONArray()
        p.images.forEach { uri ->
            val encoded = runCatching {
                context.contentResolver.openInputStream(uri)?.use { Base64.encodeToString(it.readBytes(), Base64.NO_WRAP) }
            }.getOrNull()
            imageData.put(JSONObject().put("uri", uri.toString()).put("data", encoded ?: JSONObject.NULL)
                .put("mime", context.contentResolver.getType(uri) ?: "image/jpeg"))
        }
        put(JSONObject().put("id", p.id).put("title", p.title).put("text", p.text).put("category", p.category)
            .put("images", org.json.JSONArray(p.images.map(Uri::toString))).put("imageData", imageData)
            .put("isPinned", p.isPinned))
    }
}.toString(2)

private fun decodePrompts(context: Context, json: String): List<Prompt> {
    val array = org.json.JSONArray(json)
    return (0 until array.length()).map { i -> array.getJSONObject(i).let { p ->
        val restoredImages = mutableListOf<Uri>()
        val imageData = p.optJSONArray("imageData")
        if (imageData != null) {
            for (imageIndex in 0 until imageData.length()) {
                val image = imageData.optJSONObject(imageIndex) ?: continue
                val data = image.optString("data")
                if (data.isNotBlank() && data != "null") {
                    runCatching {
                        val bytes = Base64.decode(data, Base64.DEFAULT)
                        val extension = when (image.optString("mime")) {
                            "image/png" -> "png"
                            "image/webp" -> "webp"
                            else -> "jpg"
                        }
                        val target = File(context.filesDir, "restored_images/${System.currentTimeMillis()}_${i}_${imageIndex}.$extension")
                        target.parentFile?.mkdirs()
                        target.writeBytes(bytes)
                        restoredImages += Uri.fromFile(target)
                    }
                } else {
                    image.optString("uri").takeIf(String::isNotBlank)?.let { restoredImages += Uri.parse(it) }
                }
            }
        } else {
            (0 until p.optJSONArray("images").orEmptyLength()).forEach { imageIndex ->
                restoredImages += Uri.parse(p.getJSONArray("images").getString(imageIndex))
            }
        }
        Prompt(p.optLong("id", System.currentTimeMillis() + i), p.optString("title"), p.getString("text"),
            p.optString("category", "Writing"), restoredImages, p.optBoolean("isPinned", false))
    } }
}

private fun mergeImportedPrompts(existing: List<Prompt>, imported: List<Prompt>): List<Prompt> {
    val merged = existing.toMutableList()
    imported.forEach { incoming ->
        val duplicateContent = merged.any {
            it.title == incoming.title && it.text == incoming.text && it.category == incoming.category
        }
        if (duplicateContent) return@forEach
        val idCollision = merged.any { it.id == incoming.id }
        val safePrompt = if (idCollision) incoming.copy(id = generateSequence(System.currentTimeMillis()) { it + 1L }.first { candidate -> merged.none { it.id == candidate } }) else incoming
        merged += safePrompt
    }
    return merged
}

private fun copyPrompt(context: Context, prompt: Prompt) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText(prompt.title, prompt.text))
}

@Composable
private fun HomeScreen(
    prompts: List<Prompt>,
    search: String,
    selectedCategory: String,
    pinnedCollections: Set<String>,
    onTogglePromptPin: (Prompt) -> Unit,
    onToggleCollectionPin: (String) -> Unit,
    onSearchChange: (String) -> Unit,
    onCategoryChange: (String) -> Unit,
    onSettingsClick: () -> Unit,
    onQuickCreate: (String) -> Unit,
    onCopy: (Prompt) -> Unit,
    onEdit: (Prompt) -> Unit,
    onDelete: (Prompt) -> Unit,
    onView: (Prompt) -> Unit
) {
    val palette = LocalSheiriPalette.current
    val categories = remember(prompts) { listOf("All") + prompts.map { it.category }.distinct().sorted() }
    val filtered = prompts.filter {
        (selectedCategory == "All" || it.category == selectedCategory) &&
            (it.title.contains(search, true) || it.text.contains(search, true) || it.category.contains(search, true))
    }.sortedByDescending { it.isPinned }
    val pinnedGroups = remember(prompts, pinnedCollections) {
        prompts.filter { it.category in pinnedCollections }.groupBy { it.category }.toSortedMap(String.CASE_INSENSITIVE_ORDER)
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp).padding(top = 12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("sheiri", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold, color = Ink)
            IconButton(onClick = onSettingsClick, modifier = Modifier.size(48.dp).background(palette.searchFill, CircleShape)) {
                Icon(Icons.Rounded.Person, "Settings", tint = palette.accent)
            }
        }
        Spacer(Modifier.height(20.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Your prompt library", modifier = Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, color = Ink)
            Surface(color = palette.chipSelected, shape = CircleShape) {
                Text("${prompts.size} ${if (prompts.size == 1) "prompt" else "prompts"}", Modifier.padding(horizontal = 13.dp, vertical = 8.dp), color = palette.accent, style = MaterialTheme.typography.labelLarge)
            }
        }
        Spacer(Modifier.height(18.dp))
        TextField(
            value = search, onValueChange = onSearchChange, modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Search prompts...", color = Muted) },
            leadingIcon = { Icon(Icons.Rounded.Search, null, tint = Muted) },
            trailingIcon = {
                if (search.isNotEmpty()) IconButton(onClick = { onSearchChange("") }) { Icon(Icons.Rounded.Close, "Clear search") }
            },
            singleLine = true, shape = CircleShape,
            colors = TextFieldDefaults.colors(
                unfocusedContainerColor = palette.searchFill, focusedContainerColor = palette.searchFill,
                disabledContainerColor = palette.searchFill, focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent, disabledIndicatorColor = Color.Transparent
            )
        )
        Spacer(Modifier.height(16.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(9.dp), contentPadding = PaddingValues(bottom = 5.dp)) {
            items(categories, key = { it }) { category ->
                val selected = selectedCategory == category
                Surface(onClick = { onCategoryChange(category) }, shape = RoundedCornerShape(12.dp),
                    color = if (selected) palette.accent else Color.Transparent,
                    border = if (selected) null else BorderStroke(1.dp, palette.divider)) {
                    Row(Modifier.padding(horizontal = 15.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (selected) { Icon(Icons.Rounded.Check, null, tint = palette.onAccent, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(6.dp)) }
                        Text(category, color = if (selected) palette.onAccent else Ink, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
        if (pinnedGroups.isNotEmpty() && search.isBlank() && selectedCategory == "All") {
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Pinned collections", style = MaterialTheme.typography.titleMedium, color = Ink, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                Icon(Icons.Rounded.PushPin, null, tint = palette.accent, modifier = Modifier.size(17.dp))
            }
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                items(pinnedGroups.toList(), key = { it.first }) { (category, items) ->
                    Surface(onClick = { onCategoryChange(category) }, color = palette.card, shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, palette.divider)) {
                        Column(Modifier.width(145.dp).padding(13.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Icon(Icons.Rounded.Folder, null, tint = palette.accent)
                            Text(category, color = Ink, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${items.size} ${if (items.size == 1) "prompt" else "prompts"}", color = Muted, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(if (selectedCategory == "All") "Saved prompts" else selectedCategory, style = MaterialTheme.typography.titleMedium, color = Ink, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.weight(1f))
            Text("${filtered.size} ${if (filtered.size == 1) "item" else "items"}", color = Muted, style = MaterialTheme.typography.labelSmall)
        }
        if (filtered.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Icon(Icons.Rounded.SearchOff, null, tint = Muted, modifier = Modifier.size(34.dp))
                    Text(if (prompts.isEmpty()) "Your saved prompts will appear here" else "No prompts found", color = Ink, fontWeight = FontWeight.SemiBold)
                    Text(if (prompts.isEmpty()) "Create your first prompt to get started." else "Try another search or category.", color = Muted)
                    if (prompts.isEmpty()) Button(onClick = { onQuickCreate("Writing") }) { Text("New prompt") }
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 320.dp),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 10.dp, bottom = 108.dp),
                horizontalArrangement = Arrangement.spacedBy(11.dp),
                verticalArrangement = Arrangement.spacedBy(11.dp)
            ) {
                gridItems(filtered, key = { it.id }, span = { if (it.isPinned) GridItemSpan(maxLineSpan) else GridItemSpan(1) }) { prompt ->
                    PromptCard(prompt, onCopy, onEdit, onDelete, onView, onTogglePromptPin)
                }
            }
        }
    }
}

@Composable
private fun EmptyPromptLibraryCard(onQuickCreate: (String) -> Unit) {
    val palette = LocalSheiriPalette.current
    val infinite = androidx.compose.animation.core.rememberInfiniteTransition(label = "emptyIconFloat")
    val offset by infinite.animateFloat(
        initialValue = 0f, targetValue = -5f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            animation = tween(1500, easing = FastOutSlowInEasing),
            repeatMode = androidx.compose.animation.core.RepeatMode.Reverse
        ), label = "emptyIconOffset"
    )
    Surface(
        modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp),
        color = palette.card.copy(alpha = 0.72f), border = BorderStroke(1.dp, palette.divider)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(Modifier.size(68.dp).graphicsLayer { translationY = offset }.clip(CircleShape).background(palette.chip), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.BookmarkBorder, null, tint = palette.accent, modifier = Modifier.size(36.dp))
            }
            Text("Your saved prompts will appear here", color = palette.ink, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
            Text("Create a prompt and attach reference images.", color = palette.muted, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)) {
                EmptyStateAction("Image generation", palette) { onQuickCreate("Image generation") }
                EmptyStateAction("Writing assistant", palette) { onQuickCreate("Writing assistant") }
            }
        }
    }
}

@Composable
private fun EmptyStateAction(label: String, palette: SheiriPalette, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) .96f else 1f, label = "quickCreateScale")
    Surface(
        onClick = onClick, interactionSource = interaction,
        modifier = Modifier.graphicsLayer { scaleX = scale; scaleY = scale },
        shape = CircleShape, color = palette.chip, border = BorderStroke(1.dp, palette.divider)
    ) {
        Row(Modifier.padding(horizontal = 13.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            Icon(Icons.Rounded.Add, null, tint = palette.accent, modifier = Modifier.size(19.dp))
            Text(label, color = palette.ink, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    }
}

@Composable
private fun CopyPill(onCopy: () -> Unit) {
    var copied by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    val fill by animateColorAsState(
        if (copied) LocalSheiriPalette.current.chipSelected else LocalSheiriPalette.current.chip,
        label = "copyPillColor"
    )
    Surface(
        onClick = {
            onCopy()
            copied = true
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        },
        shape = CircleShape, color = fill,
        modifier = Modifier.widthIn(min = 104.dp).heightIn(min = 48.dp),
        border = BorderStroke(1.dp, LocalSheiriPalette.current.divider)
    ) {
        Row(Modifier.padding(horizontal = 13.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            AnimatedContent(targetState = copied, label = "copyLabel") { done ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(if (done) Icons.Rounded.Check else Icons.Rounded.ContentCopy, null, modifier = Modifier.size(16.dp), tint = Ink)
                    Text(if (done) "Copied" else "Copy", color = Ink, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

@Composable
private fun PromptCard(
    prompt: Prompt,
    onCopy: (Prompt) -> Unit,
    onEdit: (Prompt) -> Unit,
    onDelete: (Prompt) -> Unit,
    onView: (Prompt) -> Unit,
    onTogglePin: (Prompt) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var preview by remember { mutableStateOf<Uri?>(null) }
    val palette = LocalSheiriPalette.current
    Card(
        modifier = Modifier.fillMaxWidth().animateContentSize(spring()),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = palette.card),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(Modifier.padding(15.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(prompt.title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (prompt.isPinned) Icon(Icons.Rounded.PushPin, "Pinned", tint = palette.accent, modifier = Modifier.size(17.dp))
                Box {
                    IconButton(onClick = { menu = true }, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.MoreVert, "Prompt options", tint = Muted)
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text(if (prompt.isPinned) "Unpin prompt" else "Pin prompt") },
                            leadingIcon = { Icon(if (prompt.isPinned) Icons.Rounded.PushPin else Icons.Rounded.PushPin, null) },
                            onClick = { onTogglePin(prompt); menu = false })
                        DropdownMenuItem(text = { Text("View") }, leadingIcon = { Icon(Icons.Rounded.Visibility, null) }, onClick = { onView(prompt); menu = false })
                        DropdownMenuItem(text = { Text("Edit") }, leadingIcon = { Icon(Icons.Rounded.Edit, null) }, onClick = { onEdit(prompt); menu = false })
                        DropdownMenuItem(text = { Text("Delete", color = MaterialTheme.colorScheme.error) }, leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null, tint = MaterialTheme.colorScheme.error) }, onClick = { onDelete(prompt); menu = false })
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Column(Modifier.fillMaxWidth().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { expanded = !expanded }) {
                Text(prompt.text, style = MaterialTheme.typography.bodyMedium, color = palette.muted,
                    maxLines = if (expanded) Int.MAX_VALUE else 3, overflow = TextOverflow.Ellipsis)
                if (prompt.text.length > 110) {
                    Text(if (expanded) "Show less" else "Read more", color = palette.accent, style = MaterialTheme.typography.labelMedium)
                }
            }
            if (prompt.images.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    items(prompt.images) { uri ->
                        AsyncImage(model = uri, contentDescription = "Prompt reference image", contentScale = ContentScale.Crop,
                            modifier = Modifier.size(58.dp).clip(RoundedCornerShape(10.dp)).clickable { preview = uri })
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(color = palette.chipSelected, shape = RoundedCornerShape(9.dp)) {
                    Text(prompt.category.lowercase(), Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelMedium, color = palette.ink)
                }
                Spacer(Modifier.weight(1f))
                CopyPill { onCopy(prompt) }
            }
        }
    }
    if (preview != null) {
        Dialog(onDismissRequest = { preview = null }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Box(Modifier.fillMaxSize().background(Color(0xF0000000)).clickable { preview = null }, contentAlignment = Alignment.Center) {
                AsyncImage(model = preview, contentDescription = "Full-screen image preview", contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth().fillMaxHeight(.88f))
                IconButton(onClick = { preview = null }, modifier = Modifier.align(Alignment.TopEnd).padding(18.dp).background(Color.Black.copy(.55f), CircleShape)) {
                    Icon(Icons.Rounded.Close, "Close preview", tint = Color.White)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun PromptEditor(
    initialCategory: String,
    initialPrompt: Prompt?,
    onDismiss: () -> Unit,
    onSave: (Prompt) -> Unit
) {
    var title by rememberSaveable(initialPrompt?.id) { mutableStateOf(initialPrompt?.title.orEmpty()) }
    var text by rememberSaveable(initialPrompt?.id) { mutableStateOf(initialPrompt?.text.orEmpty()) }
    var category by rememberSaveable(initialPrompt?.id, initialCategory) { mutableStateOf(initialPrompt?.category ?: initialCategory) }
    var customCategory by rememberSaveable { mutableStateOf("") }
    var showCustomCategory by rememberSaveable { mutableStateOf(false) }
    var images by remember(initialPrompt?.id) { mutableStateOf(initialPrompt?.images ?: emptyList()) }
    val context = LocalContext.current
    val baseCategories = listOf("Writing", "Coding", "Marketing", "Image generation", "Design", "Productivity")
    val categories = (baseCategories + if (category !in baseCategories) listOf(category) else emptyList()).distinct()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(10)) { selected ->
        selected.forEach { runCatching { context.contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION) } }; images = (images + selected).distinct()
    }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val palette = LocalSheiriPalette.current
    val selectedFill = palette.chipSelected
    val selectedText = Ink
    val canSave = text.isNotBlank()
    val saveFill by animateColorAsState(
        if (canSave) selectedFill else palette.fieldFill,
        label = "saveButtonColor"
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss, sheetState = sheetState,
        containerColor = palette.sheet, contentColor = Ink,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            Box(Modifier.padding(top = 10.dp, bottom = 4.dp).size(width = 36.dp, height = 4.dp).clip(CircleShape).background(palette.divider))
        }
    ) {
        Column(
            Modifier.fillMaxWidth().fillMaxHeight(.94f).verticalScroll(rememberScrollState())
                .imePadding().navigationBarsPadding().padding(horizontal = 24.dp).padding(top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Text(if (initialPrompt == null) "New prompt" else "Edit prompt",
                style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = Ink)
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                TextField(value = title, onValueChange = { title = it }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    placeholder = { Text("Prompt title") }, singleLine = true, shape = RoundedCornerShape(14.dp), colors = editorFieldColors())
                TextField(value = text, onValueChange = { text = it }, modifier = Modifier.fillMaxWidth().heightIn(min = 132.dp),
                    placeholder = { Text("Prompt text") }, minLines = 5, shape = RoundedCornerShape(14.dp), colors = editorFieldColors())
            }
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Category", fontWeight = FontWeight.SemiBold, color = Ink)
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    categories.forEach { item ->
                        FilterChip(
                            selected = category == item, onClick = { category = item },
                            label = { Text(item, fontWeight = FontWeight.Medium) },
                            leadingIcon = if (category == item) ({ Icon(Icons.Rounded.Check, null, Modifier.size(18.dp)) }) else null,
                            shape = CircleShape,
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = selectedFill, selectedLabelColor = selectedText,
                                selectedLeadingIconColor = selectedText, containerColor = palette.chip, labelColor = Ink
                            ), border = null
                        )
                    }
                    SuggestionChip(onClick = { showCustomCategory = true }, label = { Text("+  New") },
                        shape = CircleShape, colors = SuggestionChipDefaults.suggestionChipColors(containerColor = palette.chip, labelColor = Ink), border = null)
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Reference images", fontWeight = FontWeight.SemiBold, color = Ink)
                Text("Attach images to keep them with this prompt when sharing with an AI app.", style = MaterialTheme.typography.bodyMedium, color = Muted)
                if (images.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        items(images, key = { it.toString() }) { uri ->
                            Box(Modifier.animateItem()) {
                                AsyncImage(model = uri, contentDescription = "Selected reference image",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(82.dp).clip(RoundedCornerShape(12.dp)))
                                IconButton(onClick = { images = images - uri },
                                    modifier = Modifier.align(Alignment.TopEnd).size(27.dp).background(Color.Black.copy(alpha = .68f), CircleShape)) {
                                    Icon(Icons.Rounded.Close, "Remove image", tint = Color.White, modifier = Modifier.size(15.dp))
                                }
                            }
                        }
                    }
                }
                Box(
                    Modifier.fillMaxWidth().height(54.dp).clip(CircleShape).drawBehind {
                        drawRoundRect(
                            color = palette.divider,
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(
                                width = 1.dp.toPx(),
                                pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(7.dp.toPx(), 5.dp.toPx()))
                            )
                        )
                    }.clickable { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.AddPhotoAlternate, null, tint = Ink)
                        Text(if (images.isEmpty()) "Add images" else "Add more images", color = Ink, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onDismiss) { Text("Cancel", color = Ink, fontWeight = FontWeight.Medium) }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = {
                        onSave(Prompt(initialPrompt?.id ?: System.currentTimeMillis(), title.trim().ifBlank { text.trim().lineSequence().first().take(40).ifBlank { "Untitled prompt" } }, text.trim(), category, images, initialPrompt?.isPinned ?: false))
                    },
                    enabled = canSave, shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = saveFill, contentColor = selectedText,
                        disabledContainerColor = saveFill, disabledContentColor = Muted),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp)
                ) { Text(if (initialPrompt == null) "Save prompt" else "Update prompt", fontWeight = FontWeight.SemiBold) }
            }
        }
    }
    if (showCustomCategory) {
        AlertDialog(
            onDismissRequest = { showCustomCategory = false },
            containerColor = palette.sheet, titleContentColor = Ink, textContentColor = Ink,
            title = { Text("New category") },
            text = {
                TextField(value = customCategory, onValueChange = { customCategory = it }, singleLine = true,
                    placeholder = { Text("Category name") }, shape = RoundedCornerShape(14.dp), colors = editorFieldColors())
            },
            confirmButton = {
                TextButton(onClick = {
                    if (customCategory.isNotBlank()) category = customCategory.trim()
                    customCategory = ""; showCustomCategory = false
                }) { Text("Add", color = Ink) }
            },
            dismissButton = { TextButton(onClick = { showCustomCategory = false }) { Text("Cancel", color = Ink) } }
        )
    }
}

@Composable
private fun editorFieldColors() = TextFieldDefaults.colors(
    focusedTextColor = Ink, unfocusedTextColor = Ink, disabledTextColor = Muted,
    cursorColor = Accent, focusedPlaceholderColor = Muted, unfocusedPlaceholderColor = Muted,
    focusedContainerColor = LocalSheiriPalette.current.fieldFill,
    unfocusedContainerColor = LocalSheiriPalette.current.fieldFill,
    disabledContainerColor = LocalSheiriPalette.current.fieldFill,
    focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent, disabledIndicatorColor = Color.Transparent
)

private val collectionPresetNames = listOf(
    "Work files", "Memories", "Scenic", "Workflow", "Pocket",
    "Collage", "Editorial", "Aurora", "Film", "Layered"
)

@Composable
private fun CollectionsScreen(
    prompts: List<Prompt>,
    collectionNames: Set<String>,
    collectionPreset: Int,
    pinnedCollections: Set<String>,
    onCreateCollection: (String) -> Unit,
    onToggleCollectionPin: (String) -> Unit,
    onCopy: (Prompt) -> Unit,
    onView: (Prompt) -> Unit,
    onEdit: (Prompt) -> Unit,
    onFilter: (String) -> Unit
) {
    var menuCategory by remember { mutableStateOf<String?>(null) }
    var search by rememberSaveable { mutableStateOf("") }
    var showCreateDialog by rememberSaveable { mutableStateOf(false) }
    var newCollectionName by rememberSaveable { mutableStateOf("") }
    val palette = LocalSheiriPalette.current
    val groups = remember(prompts, collectionNames, search) {
        val matchingNames = collectionNames.filter { it.contains(search, true) }.toSortedSet(String.CASE_INSENSITIVE_ORDER)
        matchingNames.associateWith { category ->
            prompts.filter { it.category.equals(category, ignoreCase = true) &&
                (search.isBlank() || it.title.contains(search, true) || it.text.contains(search, true) || category.contains(search, true)) }
        }
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp).padding(top = 12.dp)) {
        Text("sheiri", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold, color = Ink)
        Spacer(Modifier.height(24.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Collections", modifier = Modifier.weight(1f), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold, color = Ink)
            Surface(color = palette.chipSelected, shape = CircleShape) {
                Text("${groups.size} ${if (groups.size == 1) "collection" else "collections"}", Modifier.padding(horizontal = 13.dp, vertical = 8.dp), color = palette.accent, style = MaterialTheme.typography.labelLarge)
            }
        }
        Spacer(Modifier.height(18.dp))
        TextField(value = search, onValueChange = { search = it }, modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Search collections...", color = Muted) },
            leadingIcon = { Icon(Icons.Rounded.Search, null, tint = Muted) },
            trailingIcon = { if (search.isNotEmpty()) IconButton(onClick = { search = "" }) { Icon(Icons.Rounded.Close, "Clear") } },
            singleLine = true, shape = CircleShape,
            colors = TextFieldDefaults.colors(unfocusedContainerColor = palette.searchFill, focusedContainerColor = palette.searchFill,
                disabledContainerColor = palette.searchFill, focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent, disabledIndicatorColor = Color.Transparent))
        Spacer(Modifier.height(12.dp))
        OutlinedButton(
            onClick = { newCollectionName = ""; showCreateDialog = true },
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, palette.divider)
        ) {
            Icon(Icons.Rounded.CreateNewFolder, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("New collection")
        }
        Spacer(Modifier.height(12.dp))
        if (groups.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Your collections will appear here", color = Muted) }
        } else {
            LazyVerticalGrid(columns = GridCells.Adaptive(minSize = 155.dp), modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 18.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                gridItems(groups.toList(), key = { it.first }) { (category, items) ->
                    val isPinned = category in pinnedCollections
                    CollectionCoverCard(
                        category = category,
                        promptCount = items.size,
                        coverImages = items.flatMap { it.images }.distinct().take(3),
                        preset = collectionPreset,
                        isPinned = isPinned,
                        menuExpanded = menuCategory == category,
                        onCardClick = { onFilter(category) },
                        onMenuClick = { menuCategory = category },
                        onMenuDismiss = { menuCategory = null },
                        onTogglePin = { onToggleCollectionPin(category); menuCategory = null },
                        onOpen = { onFilter(category); menuCategory = null }
                    )
                }
            }
        }
    }
    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("New collection") },
            text = {
                OutlinedTextField(
                    value = newCollectionName,
                    onValueChange = { newCollectionName = it },
                    label = { Text("Collection name") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val name = newCollectionName.trim()
                    if (name.isNotEmpty() && collectionNames.none { it.equals(name, true) }) {
                        onCreateCollection(name)
                        showCreateDialog = false
                    }
                }, enabled = newCollectionName.isNotBlank() && collectionNames.none { it.equals(newCollectionName.trim(), true) }) {
                    Text("Create")
                }
            },
            dismissButton = { TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun CollectionCoverCard(
    category: String,
    promptCount: Int,
    coverImages: List<Uri>,
    preset: Int,
    isPinned: Boolean,
    menuExpanded: Boolean,
    onCardClick: () -> Unit,
    onMenuClick: () -> Unit,
    onMenuDismiss: () -> Unit,
    onTogglePin: () -> Unit,
    onOpen: () -> Unit
) {
    val palette = LocalSheiriPalette.current
    val colors = when ((category.hashCode() and Int.MAX_VALUE) % 5) {
        0 -> listOf(Color(0xFF78BCEB), Color(0xFF315EDB), Color(0xFF20B8D2))
        1 -> listOf(Color(0xFFFF6557), Color(0xFFEB1749), Color(0xFFFFA0A6))
        2 -> listOf(Color(0xFF9B8BEF), Color(0xFF5545B8), Color(0xFFDF9DDB))
        3 -> listOf(Color(0xFF61C8A7), Color(0xFF237E83), Color(0xFFB4D96F))
        else -> listOf(Color(0xFFFFC36F), Color(0xFFE97848), Color(0xFFDB536D))
    }
    Box(
        Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(26.dp))
            .background(palette.card).clickable(onClick = onCardClick)
    ) {
        when (preset.coerceIn(0, 9)) {
            0 -> WorkFilesArtwork(category, promptCount, colors, palette)
            1 -> MemoriesArtwork(category, promptCount, coverImages, colors, palette)
            2 -> ScenicArtwork(category, promptCount, coverImages, colors, palette)
            3 -> WorkflowArtwork(category, promptCount, coverImages, colors, palette)
            4 -> PocketArtwork(category, promptCount, colors, palette)
            5 -> CollageArtwork(category, promptCount, coverImages, colors, palette)
            6 -> EditorialArtwork(category, promptCount, coverImages, colors, palette)
            7 -> AuroraArtwork(category, promptCount, colors, palette)
            8 -> FilmArtwork(category, promptCount, coverImages, colors, palette)
            else -> LayeredArtwork(category, promptCount, colors, palette)
        }
        Surface(
            modifier = Modifier.align(Alignment.BottomStart).padding(start = 12.dp, bottom = 12.dp),
            shape = CircleShape,
            color = Color.Black.copy(alpha = .62f)
        ) {
            Text(
                "$promptCount ${if (promptCount == 1) "prompt" else "prompts"}",
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                color = Color.White,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
            )
        }
        if (isPinned) {
            Surface(
                Modifier.align(Alignment.TopStart).padding(9.dp),
                shape = CircleShape, color = Color.Black.copy(alpha = .48f)
            ) {
                Icon(Icons.Rounded.PushPin, "Pinned to Home", tint = Color.White, modifier = Modifier.padding(7.dp).size(14.dp))
            }
        }
        Box(Modifier.align(Alignment.TopEnd).padding(5.dp)) {
            IconButton(onClick = onMenuClick, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Rounded.MoreHoriz, "Collection options", tint = if (preset in listOf(1, 2, 3, 6, 8)) Color.White else palette.ink)
            }
            DropdownMenu(expanded = menuExpanded, onDismissRequest = onMenuDismiss) {
                DropdownMenuItem(
                    text = { Text(if (isPinned) "Unpin from Home" else "Pin to Home") },
                    leadingIcon = { Icon(Icons.Rounded.PushPin, null) },
                    onClick = onTogglePin
                )
                DropdownMenuItem(
                    text = { Text("Open collection") },
                    leadingIcon = { Icon(Icons.Rounded.FolderOpen, null) },
                    onClick = onOpen
                )
            }
        }
    }
}

@Composable
private fun CollectionMeta(title: String, count: Int, palette: SheiriPalette, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(title, color = palette.ink, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun WorkFilesArtwork(title: String, count: Int, colors: List<Color>, p: SheiriPalette) {
    Box(Modifier.fillMaxSize().background(p.card)) {
        Box(Modifier.fillMaxWidth().fillMaxHeight(.59f).background(Brush.linearGradient(colors))) {
            repeat(3) { i ->
                Box(Modifier.align(Alignment.Center).offset(x = ((i - 1) * 23).dp, y = 15.dp)
                    .rotate((i - 1) * 8f).size(width = 78.dp, height = 95.dp)
                    .clip(RoundedCornerShape(9.dp)).background(Color(0xFFFFFEFA))) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        repeat(4) { Box(Modifier.fillMaxWidth(if (it == 1) .65f else .9f).height(2.dp).background(Color(0xFFE4E3DF))) }
                    }
                }
            }
        }
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(.57f)
            .background(p.card, RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)).padding(14.dp)) {
            CollectionMeta(title, count, p)
            Spacer(Modifier.weight(1f))
            Text("NOTES & MORE", color = p.muted, style = MaterialTheme.typography.labelSmall, letterSpacing = androidx.compose.ui.unit.TextUnit.Unspecified)
        }
    }
}

@Composable
private fun MemoriesArtwork(title: String, count: Int, images: List<Uri>, colors: List<Color>, p: SheiriPalette) {
    Box(Modifier.fillMaxSize().background(Color(0xFF111111)).padding(15.dp)) {
        Column {
            Text("MEMORIES", color = Color.LightGray, style = MaterialTheme.typography.labelLarge, letterSpacing = androidx.compose.ui.unit.TextUnit.Unspecified)
            Text(title, color = Color.White, style = MaterialTheme.typography.headlineSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("YOUR COLLECTION", color = Color.LightGray, style = MaterialTheme.typography.labelSmall)
        }
        Box(Modifier.align(Alignment.BottomEnd).fillMaxWidth(.57f).fillMaxHeight(.58f).rotate(5f)
            .clip(RoundedCornerShape(13.dp)).background(Brush.linearGradient(colors))) {
            images.getOrNull(0)?.let { AsyncImage(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        }
        Box(Modifier.align(Alignment.BottomCenter).offset(x = (-34).dp, y = 8.dp).fillMaxWidth(.42f).fillMaxHeight(.42f)
            .rotate(-9f).clip(RoundedCornerShape(12.dp)).background(colors.first())) {
            images.getOrNull(1)?.let { AsyncImage(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        }
    }
}

@Composable
private fun ScenicArtwork(title: String, count: Int, images: List<Uri>, colors: List<Color>, p: SheiriPalette) {
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(colors))) {
        images.firstOrNull()?.let { AsyncImage(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = .86f)))))
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(15.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("COLLECTION", color = Color.White.copy(alpha = .72f), style = MaterialTheme.typography.labelSmall)
            Text(title, color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Medium,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun WorkflowArtwork(title: String, count: Int, images: List<Uri>, colors: List<Color>, p: SheiriPalette) {
    Box(Modifier.fillMaxSize().background(p.card)) {
        Box(Modifier.fillMaxWidth().fillMaxHeight(.58f).background(Brush.linearGradient(colors))) {
            images.firstOrNull()?.let { AsyncImage(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        }
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(.56f)
            .background(p.card, RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)).padding(13.dp)) {
            Text("ACTIVE COLLECTION", color = p.muted, style = MaterialTheme.typography.labelSmall)
            Text(title, color = p.ink, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(5.dp))
            Text("A space for your saved prompts.", color = p.muted, style = MaterialTheme.typography.labelSmall, maxLines = 2)
            Spacer(Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                repeat(3) { Surface(shape = CircleShape, color = p.chip) { Text(listOf("Saved", "Ideas", "More")[it], Modifier.padding(horizontal = 7.dp, vertical = 4.dp), color = p.muted, style = MaterialTheme.typography.labelSmall) } }
                Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun PocketArtwork(title: String, count: Int, colors: List<Color>, p: SheiriPalette) {
    Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFFEDF1D9), Color(0xFFD8E0CE))))) {
        Box(Modifier.align(Alignment.Center).fillMaxWidth(.82f).fillMaxHeight(.78f).clip(RoundedCornerShape(28.dp))
            .background(Color(0xFF183018))) {
            repeat(3) { i ->
                Box(Modifier.align(Alignment.TopCenter).offset(y = (i * 15 - 25).dp).fillMaxWidth(.72f).height(72.dp)
                    .clip(RoundedCornerShape(12.dp)).background(colors[(i + 1) % colors.size]))
            }
            Column(Modifier.fillMaxSize().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.height(35.dp))
                Text("✳ ✳ ✳", color = Color.White.copy(alpha = .65f), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Text(title, color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun CollageArtwork(title: String, count: Int, images: List<Uri>, colors: List<Color>, p: SheiriPalette) {
    Box(Modifier.fillMaxSize().background(p.canvas)) {
        repeat(3) { i ->
            Box(Modifier.align(Alignment.Center).offset(x = ((i - 1) * 33).dp, y = (-10 + (i % 2) * 10).dp)
                .rotate((i - 1) * 10f).fillMaxWidth(.59f).fillMaxHeight(.67f)
                .clip(RoundedCornerShape(17.dp)).background(colors[i])) {
                images.getOrNull(i)?.let { AsyncImage(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
            }
        }
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(p.card.copy(alpha = .96f),
            RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)).padding(13.dp)) {
            Text(title, color = p.ink, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun EditorialArtwork(title: String, count: Int, images: List<Uri>, colors: List<Color>, p: SheiriPalette) {
    Box(Modifier.fillMaxSize().background(Color(0xFFF4F1E8))) {
        Column(Modifier.fillMaxWidth().padding(15.dp)) {
            Text("SHEIRI / COLLECTION", color = Color(0xFF6C6A61), style = MaterialTheme.typography.labelSmall)
            Spacer(Modifier.height(7.dp))
            Text(title, color = Color(0xFF171714), style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(.48f)
            .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
            .background(Brush.linearGradient(colors))) {
            images.firstOrNull()?.let { AsyncImage(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        }
    }
}

@Composable
private fun AuroraArtwork(title: String, count: Int, colors: List<Color>, p: SheiriPalette) {
    Box(Modifier.fillMaxSize().background(Brush.linearGradient(colors))) {
        repeat(4) { i ->
            Box(Modifier.align(Alignment.Center).offset(x = ((i - 1) * 13).dp, y = ((i - 1) * 12).dp)
                .fillMaxWidth(.72f).fillMaxHeight(.62f).rotate((i - 1) * 4f)
                .clip(RoundedCornerShape(20.dp)).background(Color.White.copy(alpha = .16f + i * .06f)))
        }
        Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(15.dp)) {
            Text("COLLECTION", color = Color.White.copy(alpha = .75f), style = MaterialTheme.typography.labelSmall)
            Text(title, color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun FilmArtwork(title: String, count: Int, images: List<Uri>, colors: List<Color>, p: SheiriPalette) {
    Box(Modifier.fillMaxSize().background(Color(0xFF171717)).padding(10.dp)) {
        Column(Modifier.fillMaxSize()) {
            Text("S H E I R I   /   F I L E", color = Color.LightGray, style = MaterialTheme.typography.labelSmall)
            Spacer(Modifier.height(8.dp))
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                repeat(3) { i ->
                    Box(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(8.dp)).background(colors[i])) {
                        images.getOrNull(i)?.let { AsyncImage(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                    }
                }
            }
            Spacer(Modifier.height(9.dp))
            Text(title, color = Color.White, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun LayeredArtwork(title: String, count: Int, colors: List<Color>, p: SheiriPalette) {
    Box(Modifier.fillMaxSize().background(p.canvas)) {
        repeat(3) { i ->
            Box(Modifier.align(Alignment.Center).offset(x = ((i - 1) * 7).dp, y = ((i - 1) * 12).dp)
                .fillMaxWidth(.76f).fillMaxHeight(.72f).rotate((i - 1) * 3f)
                .clip(RoundedCornerShape(19.dp)).background(colors[i]))
        }
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(p.card.copy(alpha = .97f),
            RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)).padding(14.dp)) {
            Text(title, color = p.ink, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun SettingsScreen(prompts: List<Prompt>, collectionPreset: Int, onCollectionPresetChange: (Int) -> Unit, onImport: (List<Prompt>) -> Unit, modifier: Modifier = Modifier) {
    var status by remember { mutableStateOf("Check whether a new version is available.") }
    var checking by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val categories = prompts.map { it.category }.distinct().size
    val exportPicker = rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let { runCatching { context.contentResolver.openOutputStream(it)?.bufferedWriter()?.use { out -> out.write(encodePrompts(context, prompts)) } } }
    }
    val importPicker = rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { selected -> runCatching { context.contentResolver.openInputStream(selected)?.bufferedReader()?.use { input -> decodePrompts(context, input.readText()) } ?: error("Could not open backup file") }.onSuccess { imported -> onImport(imported) } }
    }
    val imageCount = prompts.sumOf { it.images.size }
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("sheiri", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Black, color = Ink)
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Settings", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, color = Ink)
            Spacer(Modifier.weight(1f))
            Surface(color = LocalSheiriPalette.current.chip, shape = CircleShape) {
                Text("v${BuildConfig.VERSION_NAME}", Modifier.padding(horizontal = 12.dp, vertical = 7.dp), color = Ink, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            }
        }
        Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = LocalSheiriPalette.current.card)) {
            Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                SummaryMetric("Prompts", prompts.size.toString())
                SummaryMetric("Categories", categories.toString())
                SummaryMetric("Images", imageCount.toString())
            }
        }
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = LocalSheiriPalette.current.card)
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Collection appearance", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Ink)
                        Text("Choose a folder cover style. Applies to every collection.", color = Muted, style = MaterialTheme.typography.bodySmall)
                    }
                    Surface(shape = CircleShape, color = LocalSheiriPalette.current.chipSelected) {
                        Text("10 styles", Modifier.padding(horizontal = 10.dp, vertical = 6.dp), color = Ink, style = MaterialTheme.typography.labelMedium)
                    }
                }
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.height(340.dp),
                    userScrollEnabled = true,
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    items(10) { index ->
                        val selected = collectionPreset == index
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                                .background(if (selected) LocalSheiriPalette.current.chipSelected else LocalSheiriPalette.current.fieldFill)
                                .clickable { onCollectionPresetChange(index) }.padding(9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(Modifier.size(38.dp).clip(RoundedCornerShape(10.dp))
                                .background(Brush.linearGradient(when(index % 4) {
                                    0 -> listOf(Color(0xFF75B8EA), Color(0xFF345BD0))
                                    1 -> listOf(Color(0xFF171717), Color(0xFF454545))
                                    2 -> listOf(Color(0xFFFF9B70), Color(0xFFD84B48))
                                    else -> listOf(Color(0xFF8FC6A7), Color(0xFF245B45))
                                })), contentAlignment = Alignment.Center) {
                                Icon(when(index) {
                                    0 -> Icons.Rounded.Description
                                    1 -> Icons.Rounded.Collections
                                    2 -> Icons.Rounded.Landscape
                                    3 -> Icons.Rounded.Dashboard
                                    4 -> Icons.Rounded.AccountBalanceWallet
                                    5 -> Icons.Rounded.PhotoLibrary
                                    6 -> Icons.Rounded.Article
                                    7 -> Icons.Rounded.Layers
                                    8 -> Icons.Rounded.Movie
                                    else -> Icons.Rounded.FolderCopy
                                }, null, tint = Color.White, modifier = Modifier.size(21.dp))
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(collectionPresetNames[index], Modifier.weight(1f), color = Ink,
                                style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (selected) Icon(Icons.Rounded.CheckCircle, null, tint = Accent, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
        Card(
            modifier = Modifier.fillMaxWidth().animateContentSize(spring()),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = LocalSheiriPalette.current.card)
        ) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("App updates", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Ink)
                Text("Installed version: ${BuildConfig.VERSION_NAME}", color = Ink)
                Text(status, style = MaterialTheme.typography.bodyMedium, color = Muted)
                Button(
                    enabled = !checking,
                    onClick = {
                        checking = true
                        status = "Checking GitHub releases…"
                        scope.launch {
                            val result = withContext(Dispatchers.IO) { checkLatestRelease() }
                            checking = false
                            status = result.message
                            if (result.downloadUrl != null) {
                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(result.downloadUrl))) }
                                    .onFailure { status = "Update found, but the download link could not be opened." }
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = LocalSheiriPalette.current.onAccent)
                ) {
                    AnimatedContent(targetState = checking, label = "updateButtonState") { loading ->
                        if (loading) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Ink)
                            Text("Checking…")
                        } else Text("Check for updates")
                    }
                }
            }
        }
        Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = LocalSheiriPalette.current.card)) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Backup & restore", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Ink)
                Text("Export prompts and categories as JSON, or import a backup.", color = Muted)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { exportPicker.launch("sheiri-backup.json") }) { Icon(Icons.Rounded.Upload, null); Text("Export") }
                    Button(onClick = { importPicker.launch(arrayOf("application/json", "text/*")) }, colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = LocalSheiriPalette.current.onAccent)) { Icon(Icons.Rounded.Download, null); Text("Import") }
                }
            }
        }
        Text("Sheiri · Prompt library", style = MaterialTheme.typography.bodySmall, color = Muted)
    }
}

@Composable
private fun SummaryMetric(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = Ink, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(label, color = Muted, style = MaterialTheme.typography.labelMedium)
    }
}

private data class UpdateResult(val message: String, val downloadUrl: String? = null)

private fun checkLatestRelease(): UpdateResult {
    var connection: HttpURLConnection? = null
    return try {
        connection = (URL("https://api.github.com/repos/abhim5yu/Sheiri/releases?per_page=30").openConnection() as HttpURLConnection).apply {
            connectTimeout = 15000
            readTimeout = 15000
            requestMethod = "GET"
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "Sheiri-Android")
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
        }
        val code = connection.responseCode
        if (code !in 200..299) return UpdateResult("GitHub could not be reached (HTTP $code). Try again later.")
        val releases = org.json.JSONArray(connection.inputStream.bufferedReader().use { it.readText() })
        val latestWithApk = (0 until releases.length()).map { releases.getJSONObject(it) }
            .filter { !it.optBoolean("draft", true) }
            .firstNotNullOfOrNull { release ->
                val assets = release.optJSONArray("assets") ?: return@firstNotNullOfOrNull null
                val apk = (0 until assets.length()).map { assets.getJSONObject(it) }.firstOrNull {
                    it.optString("name").endsWith(".apk", ignoreCase = true) && it.optString("browser_download_url").startsWith("https://")
                } ?: return@firstNotNullOfOrNull null
                release to apk.optString("browser_download_url")
            } ?: return UpdateResult("No published release with an APK was found.")
        val latestVersion = latestWithApk.first.optString("tag_name").removePrefix("v")
        val currentVersion = BuildConfig.VERSION_NAME
        fun parts(version: String) = version.split(Regex("[^0-9]+")).mapNotNull(String::toIntOrNull)
        val latestParts = parts(latestVersion)
        val currentParts = parts(currentVersion)
        val comparison = (0 until maxOf(latestParts.size, currentParts.size)).firstNotNullOfOrNull { i ->
            latestParts.getOrElse(i) { 0 }.compareTo(currentParts.getOrElse(i) { 0 }).takeIf { it != 0 }
        } ?: 0
        if (comparison <= 0) UpdateResult("You're using the latest version ($currentVersion).")
        else UpdateResult("Version $latestVersion is available. Opening APK download…", latestWithApk.second)
    } catch (_: Exception) {
        UpdateResult("Update check failed. Check your internet connection and try again.")
    } finally {
        connection?.disconnect()
    }
}
