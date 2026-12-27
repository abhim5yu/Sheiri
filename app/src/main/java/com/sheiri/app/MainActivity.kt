package com.sheiri.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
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
    Color(0xFF121311), Color(0xFFF1F3EE), Color(0xFFD7B58F), Color(0xFF171914), Color(0xFFADB2A8),
    Color(0xFF1D1F1B), Color(0xFF1D1F1B), Color(0xFF3A3027),
    Color(0xFF1D1F1B), Color(0xFF1D1F1B), Color(0xFF292C25),
    Color(0xFF292C25), Color(0xFF3A3027), Color(0xFF383C33)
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
    val images: List<Uri>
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
    var page by remember { mutableStateOf("Home") }
    val context = LocalContext.current
    var prompts by remember { mutableStateOf(loadPrompts(context)) }
    var viewingPrompt by remember { mutableStateOf<Prompt?>(null) }
    var search by remember { mutableStateOf("") }
    var homeCategory by remember { mutableStateOf("All") }
    var showEditor by remember { mutableStateOf(false) }
    var editorCategory by remember { mutableStateOf("Writing") }
    var editingPrompt by remember { mutableStateOf<Prompt?>(null) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(prompts) { savePrompts(context, prompts) }
    val snackbarHostState = remember { SnackbarHostState() }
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
                                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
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
                            onCopy = { copyPrompt(context, it) },
                            onView = { viewingPrompt = it },
                            onEdit = { editingPrompt = it; editorCategory = it.category; showEditor = true },
                            onFilter = { category ->
                                homeCategory = category
                                search = ""
                                page = "Home"
                            }
                        )
                        else -> SettingsScreen(prompts = prompts, onImport = { imported -> prompts = (imported + prompts).distinctBy { it.id } })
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

private fun loadPrompts(context: Context): List<Prompt> = runCatching {
    val data = context.getSharedPreferences("sheiri", Context.MODE_PRIVATE).getString("prompts", "[]")!!
    val array = org.json.JSONArray(data)
    (0 until array.length()).map { i ->
        val p = array.getJSONObject(i)
        Prompt(p.getLong("id"), p.optString("title"), p.getString("text"), p.optString("category", "Writing"),
            (0 until p.optJSONArray("images").orEmptyLength()).map { Uri.parse(p.getJSONArray("images").getString(it)) })
    }
}.getOrDefault(emptyList())

private fun org.json.JSONArray?.orEmptyLength() = this?.length() ?: 0

private fun savePrompts(context: Context, prompts: List<Prompt>) {
    val data = org.json.JSONArray().apply { prompts.forEach { p ->
        put(JSONObject().put("id", p.id).put("title", p.title).put("text", p.text).put("category", p.category)
            .put("images", org.json.JSONArray(p.images.map(Uri::toString))))
    } }
    context.getSharedPreferences("sheiri", Context.MODE_PRIVATE).edit().putString("prompts", data.toString()).apply()
}

private fun encodePrompts(prompts: List<Prompt>) = org.json.JSONArray().apply { prompts.forEach { p ->
    put(JSONObject().put("id", p.id).put("title", p.title).put("text", p.text).put("category", p.category).put("images", org.json.JSONArray(p.images.map(Uri::toString))))
} }.toString(2)

private fun decodePrompts(json: String): List<Prompt> {
    val array = org.json.JSONArray(json)
    return (0 until array.length()).map { i -> array.getJSONObject(i).let { p ->
        Prompt(p.optLong("id", System.currentTimeMillis() + i), p.optString("title"), p.getString("text"),
            p.optString("category", "Writing"), (0 until p.optJSONArray("images").orEmptyLength()).map { Uri.parse(p.getJSONArray("images").getString(it)) })
    } }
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
    onSearchChange: (String) -> Unit,
    onCategoryChange: (String) -> Unit,
    onSettingsClick: () -> Unit,
    onQuickCreate: (String) -> Unit,
    onCopy: (Prompt) -> Unit,
    onEdit: (Prompt) -> Unit,
    onDelete: (Prompt) -> Unit,
    onView: (Prompt) -> Unit
) {
    val categories = remember(prompts) { listOf("All") + prompts.map { it.category }.distinct().sorted() }
    val filtered = prompts.filter {
        (selectedCategory == "All" || it.category == selectedCategory) &&
            (it.title.contains(search, true) || it.text.contains(search, true) || it.category.contains(search, true))
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp).padding(top = 12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("sheiri", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Black, color = Ink)
            IconButton(
                onClick = onSettingsClick,
                modifier = Modifier.size(48.dp).background(LocalSheiriPalette.current.searchFill, CircleShape)
            ) { Icon(Icons.Rounded.Tune, contentDescription = "Settings", tint = Muted) }
        }
        Spacer(Modifier.height(18.dp))
        TextField(
            value = search, onValueChange = onSearchChange, modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Search prompts", color = Muted) },
            leadingIcon = { Icon(Icons.Rounded.Search, null, tint = Muted) },
            trailingIcon = {
                AnimatedVisibility(search.isNotEmpty(), enter = fadeIn() + scaleIn(), exit = fadeOut() + scaleOut()) {
                    IconButton(onClick = { onSearchChange("") }) { Icon(Icons.Rounded.Close, "Clear search") }
                }
            },
            singleLine = true, shape = CircleShape,
            colors = TextFieldDefaults.colors(
                unfocusedContainerColor = LocalSheiriPalette.current.searchFill,
                focusedContainerColor = LocalSheiriPalette.current.searchFill,
                disabledContainerColor = LocalSheiriPalette.current.searchFill,
                focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                disabledIndicatorColor = Color.Transparent
            )
        )
        Spacer(Modifier.height(22.dp))
        Text("Your prompt library", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Medium, color = Ink)
        Spacer(Modifier.height(12.dp))
        if (prompts.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 4.dp)) {
                items(categories, key = { it }) { category ->
                    val selected = selectedCategory == category
                    val fill by animateColorAsState(
                        if (selected) LocalSheiriPalette.current.chipSelected else LocalSheiriPalette.current.chip,
                        label = "categoryPillColor"
                    )
                    Surface(
                        onClick = { onCategoryChange(category) },
                        shape = CircleShape, color = fill,
                        border = BorderStroke(1.dp, if (selected) Color.Transparent else LocalSheiriPalette.current.divider)
                    ) {
                        Text(category, modifier = Modifier.padding(horizontal = 15.dp, vertical = 9.dp),
                            color = Ink, style = MaterialTheme.typography.labelLarge, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
                    }
                }
            }
        }
        AnimatedContent(
            targetState = when {
                prompts.isEmpty() && search.isBlank() -> "empty"
                filtered.isEmpty() -> "none"
                else -> "list"
            },
            label = "promptContent"
        ) { state ->
            when (state) {
                "empty" -> Box(Modifier.fillMaxSize().padding(bottom = 68.dp), contentAlignment = Alignment.Center) {
                    EmptyPromptLibraryCard(onQuickCreate)
                }
                "none" -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.SearchOff, null, tint = Muted, modifier = Modifier.size(34.dp))
                        Text("No prompts found", color = Ink, fontWeight = FontWeight.SemiBold)
                        Text("Try another search or category.", color = Muted, style = MaterialTheme.typography.bodyMedium)
                        TextButton(onClick = { onSearchChange(""); onCategoryChange("All") }) { Text("Reset filters", color = Ink) }
                    }
                }
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 10.dp, bottom = 104.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(filtered, key = { it.id }) { prompt ->
                        PromptCard(prompt, onCopy, onEdit, onDelete, onView, Modifier.animateItem())
                    }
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
        border = BorderStroke(1.dp, LocalSheiriPalette.current.divider)
    ) {
        Row(Modifier.padding(horizontal = 13.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            AnimatedContent(targetState = copied, label = "copyLabel") { done ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(if (done) Icons.Rounded.Check else Icons.Rounded.ContentCopy, null, modifier = Modifier.size(16.dp), tint = Ink)
                    Text(if (done) "Copied ✓" else "Copy", color = Ink, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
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
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    var preview by remember { mutableStateOf<Uri?>(null) }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) .985f else 1f, label = "promptCardPress")
    val rotation by animateFloatAsState(if (expanded) 180f else 0f, label = "expandChevron")
    Card(
        modifier = modifier.fillMaxWidth().graphicsLayer { scaleX = scale; scaleY = scale }
            .animateContentSize(spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = LocalSheiriPalette.current.card),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { expanded = !expanded }) {
                    Text(prompt.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, color = Ink)
                    Spacer(Modifier.height(7.dp))
                    Text(prompt.text, style = MaterialTheme.typography.bodyLarge, color = Ink,
                        maxLines = if (expanded) Int.MAX_VALUE else 2, overflow = TextOverflow.Ellipsis)
                }
                Box(
                    Modifier.size(48.dp).clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { expanded = !expanded },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.ExpandMore, "Expand prompt", tint = Muted,
                        modifier = Modifier.graphicsLayer { rotationZ = rotation })
                }
            }
            if (prompt.images.isNotEmpty()) {
                Spacer(Modifier.height(13.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(prompt.images) { uri ->
                        AsyncImage(
                            model = uri, contentDescription = "Prompt reference image",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(76.dp).clip(RoundedCornerShape(12.dp)).clickable { preview = uri }
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(color = LocalSheiriPalette.current.chip, shape = RoundedCornerShape(8.dp)) {
                    Text(prompt.category, Modifier.padding(horizontal = 10.dp, vertical = 5.dp), style = MaterialTheme.typography.labelLarge, color = Ink)
                }
                if (prompt.images.isNotEmpty()) {
                    Spacer(Modifier.width(8.dp))
                    Icon(Icons.Rounded.Image, null, tint = Muted, modifier = Modifier.size(16.dp))
                    Text("${prompt.images.size}", color = Muted, style = MaterialTheme.typography.labelMedium)
                }
                Spacer(Modifier.weight(1f))
                CopyPill { onCopy(prompt) }
            }
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = { onView(prompt) }) { Icon(Icons.Rounded.Visibility, null, Modifier.size(17.dp)); Spacer(Modifier.width(5.dp)); Text("View", color = Ink) }
                TextButton(onClick = { onEdit(prompt) }) {
                    Icon(Icons.Rounded.Edit, null, modifier = Modifier.size(17.dp)); Spacer(Modifier.width(5.dp)); Text("Edit", color = Ink)
                }
                TextButton(onClick = { onDelete(prompt) }) {
                    Icon(Icons.Rounded.DeleteOutline, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(17.dp)); Spacer(Modifier.width(5.dp)); Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
    if (preview != null) {
        Dialog(onDismissRequest = { preview = null }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Box(Modifier.fillMaxSize().background(Color(0xF0000000)).clickable { preview = null }, contentAlignment = Alignment.Center) {
                AsyncImage(
                    model = preview, contentDescription = "Full-screen image preview",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth().fillMaxHeight(.88f)
                )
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
    var title by remember(initialPrompt?.id) { mutableStateOf(initialPrompt?.title.orEmpty()) }
    var text by remember(initialPrompt?.id) { mutableStateOf(initialPrompt?.text.orEmpty()) }
    var category by remember(initialPrompt?.id, initialCategory) { mutableStateOf(initialPrompt?.category ?: initialCategory) }
    var customCategory by remember { mutableStateOf("") }
    var showCustomCategory by remember { mutableStateOf(false) }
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
                        onSave(Prompt(initialPrompt?.id ?: System.currentTimeMillis(), title.trim().ifBlank { text.trim().lineSequence().first().take(40).ifBlank { "Untitled prompt" } }, text.trim(), category, images))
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

@Composable
private fun CollectionsScreen(prompts: List<Prompt>, onCopy: (Prompt) -> Unit, onView: (Prompt) -> Unit, onEdit: (Prompt) -> Unit, onFilter: (String) -> Unit) {
    var expandedCategories by remember { mutableStateOf(setOf<String>()) }
    val groups = remember(prompts) { prompts.groupBy { it.category }.toSortedMap(String.CASE_INSENSITIVE_ORDER) }
    Column(Modifier.fillMaxSize().padding(horizontal = 22.dp).padding(top = 12.dp)) {
        Text("sheiri", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Black, color = Ink)
        Spacer(Modifier.height(26.dp))
        Text("Collections", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, color = Ink)
        Text("Choose a category when creating or editing a prompt. It is added here automatically.", color = Muted, style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(14.dp))
        if (groups.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.FolderOpen, null, tint = Muted, modifier = Modifier.size(38.dp))
                    Spacer(Modifier.height(10.dp))
                    Text("Your categories will appear here", color = Muted)
                }
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(groups.toList(), key = { it.first }) { (category, items) ->
                    val expanded = category in expandedCategories
                    Card(
                        modifier = Modifier.fillMaxWidth().animateContentSize(spring()),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = LocalSheiriPalette.current.card)
                    ) {
                        Column(Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Folder, null, tint = Accent)
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f).clickable {
                                    expandedCategories = if (expanded) expandedCategories - category else expandedCategories + category
                                }) {
                                    Text(category, color = Ink, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium)
                                    Text("${items.size} prompts", color = Muted, style = MaterialTheme.typography.labelMedium)
                                }
                                TextButton(onClick = { onFilter(category) }) { Text("Filter", color = Ink) }
                                IconButton(onClick = {
                                    expandedCategories = if (expanded) expandedCategories - category else expandedCategories + category
                                }) {
                                    Icon(Icons.Rounded.ExpandMore, "Expand category", tint = Muted,
                                        modifier = Modifier.graphicsLayer { rotationZ = if (expanded) 180f else 0f })
                                }
                            }
                            AnimatedVisibility(expanded) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items.forEach { prompt ->
                                        HorizontalDivider(color = LocalSheiriPalette.current.divider)
                                        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Column(Modifier.weight(1f)) {
                                                Text(prompt.title, color = Ink, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(prompt.text, color = Muted, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
                                            }
                                            Spacer(Modifier.width(8.dp))
                                            TextButton(onClick = { onView(prompt) }) { Text("View") }
                                            TextButton(onClick = { onEdit(prompt) }) { Text("Edit") }
                                            CopyPill { onCopy(prompt) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsScreen(prompts: List<Prompt>, onImport: (List<Prompt>) -> Unit, modifier: Modifier = Modifier) {
    var status by remember { mutableStateOf("Check whether a new version is available.") }
    var checking by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val categories = prompts.map { it.category }.distinct().size
    val exportPicker = rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let { runCatching { context.contentResolver.openOutputStream(it)?.bufferedWriter()?.use { out -> out.write(encodePrompts(prompts)) } } }
    }
    val importPicker = rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { selected -> runCatching { context.contentResolver.openInputStream(selected)?.bufferedReader()?.use { input -> decodePrompts(input.readText()) } ?: error("Could not open backup file") }.onSuccess { imported -> onImport(imported) } }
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
