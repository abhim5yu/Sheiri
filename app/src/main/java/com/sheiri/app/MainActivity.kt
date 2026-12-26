package com.sheiri.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.drawBehind
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private data class SheiriPalette(
    val canvas: Color, val ink: Color, val lime: Color, val muted: Color,
    val searchFill: Color, val navFill: Color, val activePill: Color,
    val card: Color, val sheet: Color, val fieldFill: Color,
    val chip: Color, val chipSelected: Color, val divider: Color
)
private val LightPalette = SheiriPalette(
    Color(0xFFF5F4EE), Color(0xFF171914), Color(0xFF9BD33B), Color(0xFF77786F),
    Color(0xFFECEBE3), Color(0xFFF0EFE8), Color(0xFFDDF0B8),
    Color.White, Color(0xFFFAF9F4), Color(0xFFECEBE3),
    Color(0xFFECEBE3), Color(0xFFDDF0B8), Color(0xFFD9D8CE)
)
private val DarkPalette = SheiriPalette(
    Color(0xFF121311), Color(0xFFF1F3EE), Color(0xFF95D62D), Color(0xFF9DA297),
    Color(0xFF1D1F1B), Color(0xFF1D1F1B), Color(0xFF2C3B18),
    Color(0xFF1D1F1B), Color(0xFF1D1F1B), Color(0xFF292C25),
    Color(0xFF292C25), Color(0xFF2C3B18), Color(0xFF383C33)
)
private val LocalSheiriPalette = compositionLocalOf { LightPalette }
private val Canvas: Color @Composable get() = LocalSheiriPalette.current.canvas
private val Ink: Color @Composable get() = LocalSheiriPalette.current.ink
private val Lime: Color @Composable get() = LocalSheiriPalette.current.lime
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
        super.onCreate(savedInstanceState)
        setContent { SheiriApp() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SheiriApp() {
    var page by remember { mutableStateOf("Home") }
    var prompts by remember { mutableStateOf(emptyList<Prompt>()) }
    var search by remember { mutableStateOf("") }
    var showEditor by remember { mutableStateOf(false) }
    var editorCategory by remember { mutableStateOf("Writing") }
    val context = LocalContext.current

    val darkMode = androidx.compose.foundation.isSystemInDarkTheme()
    val palette = if (darkMode) DarkPalette else LightPalette
    CompositionLocalProvider(LocalSheiriPalette provides palette) {
    MaterialTheme(
        colorScheme = if (darkMode) darkColorScheme(
            primary = Lime, onPrimary = Ink, background = Canvas,
            surface = palette.card, onSurface = Ink, surfaceVariant = palette.fieldFill
        ) else lightColorScheme(
            primary = Lime, onPrimary = Ink, background = Canvas,
            surface = palette.card, onSurface = Ink, surfaceVariant = palette.fieldFill
        )
    ) {
        Scaffold(
            containerColor = Canvas,
            bottomBar = {
                NavigationBar(
                    containerColor = LocalSheiriPalette.current.navFill,
                    tonalElevation = 0.dp
                ) {
                    listOf("Home", "Collections", "Settings").forEach { item ->
                        NavigationBarItem(
                            selected = page == item,
                            onClick = { page = item },
                            icon = {
                                Icon(
                                    when (item) {
                                        "Home" -> Icons.Default.Home
                                        "Collections" -> Icons.Default.Folder
                                        else -> Icons.Default.Settings
                                    },
                                    contentDescription = item
                                )
                            },
                            label = { Text(item) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Ink,
                                selectedTextColor = Ink,
                                indicatorColor = LocalSheiriPalette.current.activePill,
                                unselectedIconColor = Muted,
                                unselectedTextColor = Muted
                            )
                        )
                    }
                }
            },
            floatingActionButton = {
                if (page == "Home") {
                    ExtendedFloatingActionButton(
                        onClick = { showEditor = true },
                        containerColor = Lime,
                        contentColor = Ink,
                        shape = RoundedCornerShape(24.dp),
                        elevation = FloatingActionButtonDefaults.elevation(3.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("New prompt", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        ) { padding ->
            when (page) {
                "Home" -> HomeScreen(
                    prompts = prompts,
                    search = search,
                    onSearchChange = { search = it },
                    onSettingsClick = { page = "Settings" },
                    onQuickCreate = { category ->
                        editorCategory = category
                        showEditor = true
                    },
                    onCopy = { prompt ->
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        val clip = ClipData.newPlainText(prompt.title, prompt.text)
                        clipboard.setPrimaryClip(clip)
                    },
                    modifier = Modifier.padding(padding)
                )
                "Collections" -> SimplePage("Collections", Modifier.padding(padding))
                else -> SettingsScreen(Modifier.padding(padding))
            }
        }

        if (showEditor) {
            PromptEditor(
                initialCategory = editorCategory,
                onDismiss = { showEditor = false },
                onSave = { title, text, category, images ->
                    prompts = prompts + Prompt(
                        System.currentTimeMillis(), title, text, category, images
                    )
                    showEditor = false
                }
            )
        }
    }
    }
}

@Composable
private fun HomeScreen(
    prompts: List<Prompt>,
    search: String,
    onSearchChange: (String) -> Unit,
    onSettingsClick: () -> Unit,
    onQuickCreate: (String) -> Unit,
    onCopy: (Prompt) -> Unit,
    modifier: Modifier = Modifier
) {
    val filtered = prompts.filter {
        it.title.contains(search, true) ||
            it.text.contains(search, true) ||
            it.category.contains(search, true)
    }

    Column(
        modifier.fillMaxSize().padding(horizontal = 20.dp).padding(top = 22.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "sheiri",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Black,
                color = Ink
            )
            IconButton(
                onClick = onSettingsClick,
                modifier = Modifier.size(48.dp).background(
                    LocalSheiriPalette.current.searchFill, CircleShape
                )
            ) {
                Icon(Icons.Default.Tune, contentDescription = "Settings", tint = Muted)
            }
        }
        Spacer(Modifier.height(22.dp))
        TextField(
            value = search,
            onValueChange = onSearchChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Search prompts", color = Muted) },
            leadingIcon = { Icon(Icons.Default.Search, null, tint = Muted) },
            trailingIcon = {
                if (search.isNotEmpty()) {
                    IconButton(onClick = { onSearchChange("") }) {
                        Icon(Icons.Default.Close, "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = CircleShape,
            colors = TextFieldDefaults.colors(
                unfocusedContainerColor = LocalSheiriPalette.current.searchFill,
                focusedContainerColor = LocalSheiriPalette.current.searchFill,
                disabledContainerColor = LocalSheiriPalette.current.searchFill,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                disabledIndicatorColor = Color.Transparent
            )
        )
        Spacer(Modifier.height(30.dp))
        Text(
            "Your prompt library",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Medium,
            color = Ink
        )
        Spacer(Modifier.height(14.dp))

        if (filtered.isEmpty() && prompts.isEmpty() && search.isBlank()) {
            Box(
                Modifier.fillMaxWidth().weight(1f).padding(bottom = 76.dp),
                contentAlignment = Alignment.Center
            ) {
                EmptyPromptLibraryCard(onQuickCreate)
            }
        } else if (filtered.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No prompts found", color = Muted)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 100.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(filtered, key = { it.id }) { prompt ->
                    PromptCard(prompt, onCopy)
                }
            }
        }
    }
}

@Composable
private fun EmptyPromptLibraryCard(onQuickCreate: (String) -> Unit) {
    val palette = LocalSheiriPalette.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = palette.card.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, palette.divider)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                Modifier.size(68.dp).clip(CircleShape).background(palette.chip),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.BookmarkBorder,
                    contentDescription = null,
                    tint = palette.lime,
                    modifier = Modifier.size(36.dp)
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                "Your saved prompts will appear here",
                color = palette.ink,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium
            )
            Text(
                "Create a prompt and attach reference images.",
                color = palette.muted,
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)
            ) {
                EmptyStateAction("Image generation", palette) {
                    onQuickCreate("Image generation")
                }
                EmptyStateAction("Writing assistant", palette) {
                    onQuickCreate("Writing assistant")
                }
            }
        }
    }
}

@Composable
private fun EmptyStateAction(
    label: String,
    palette: SheiriPalette,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = palette.chip,
        border = BorderStroke(1.dp, palette.divider)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Icon(Icons.Default.Add, contentDescription = null, tint = palette.lime,
                modifier = Modifier.size(19.dp))
            Text(label, color = palette.ink, style = MaterialTheme.typography.labelLarge,
                maxLines = 1)
        }
    }
}

@Composable
private fun PromptCard(prompt: Prompt, onCopy: (Prompt) -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = LocalSheiriPalette.current.card),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(Modifier.padding(18.dp)) {
            Text(prompt.title, style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold, color = Ink)
            Spacer(Modifier.height(8.dp))
            Text(
                prompt.text,
                style = MaterialTheme.typography.bodyLarge,
                color = Ink,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (prompt.images.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(prompt.images) { uri ->
                        AsyncImage(
                            model = uri,
                            contentDescription = "Prompt reference image",
                            modifier = Modifier.size(76.dp).clip(RoundedCornerShape(12.dp))
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    color = LocalSheiriPalette.current.chip,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(prompt.category, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        style = MaterialTheme.typography.labelLarge, color = Ink)
                }
                if (prompt.images.isNotEmpty()) {
                    Spacer(Modifier.width(8.dp))
                    Icon(Icons.Default.Image, null, tint = Muted, modifier = Modifier.size(16.dp))
                    Text("${prompt.images.size}", color = Muted, style = MaterialTheme.typography.labelMedium)
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { onCopy(prompt) }) {
                    Icon(Icons.Default.ContentCopy, "Copy prompt", tint = Muted)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun PromptEditor(
    initialCategory: String = "Writing",
    onDismiss: () -> Unit,
    onSave: (String, String, String, List<Uri>) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var text by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(initialCategory) }
    var customCategory by remember { mutableStateOf("") }
    var showCustomCategory by remember { mutableStateOf(false) }
    var images by remember { mutableStateOf(emptyList<Uri>()) }
    val baseCategories = listOf("Writing", "Coding", "Marketing", "Image generation", "Design", "Productivity")
    val categories = if (initialCategory !in baseCategories && initialCategory != "Writing") {
        baseCategories + initialCategory
    } else baseCategories
    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(10)
    ) { selected -> images = (images + selected).distinct() }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val palette = LocalSheiriPalette.current
    val dark = androidx.compose.foundation.isSystemInDarkTheme()
    val selectedFill = if (dark) Color(0xFFE2E5D8) else palette.chipSelected
    val selectedText = if (dark) Color(0xFF1B1C17) else Ink
    val canSave = title.isNotBlank() && text.isNotBlank()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.sheet,
        contentColor = Ink,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            Box(
                Modifier.padding(top = 10.dp, bottom = 4.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(palette.divider)
            )
        }
    ) {
        Column(
            Modifier.fillMaxWidth()
                .fillMaxHeight(0.94f)
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Text(
                "New prompt",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = Ink
            )

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                TextField(
                    value = title,
                    onValueChange = { title = it },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    placeholder = { Text("Prompt title") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = editorFieldColors()
                )
                TextField(
                    value = text,
                    onValueChange = { text = it },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 132.dp),
                    placeholder = { Text("Prompt text") },
                    minLines = 5,
                    shape = RoundedCornerShape(14.dp),
                    colors = editorFieldColors()
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Category", fontWeight = FontWeight.SemiBold, color = Ink)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    categories.forEach { item ->
                        FilterChip(
                            selected = category == item,
                            onClick = { category = item },
                            label = { Text(item, fontWeight = FontWeight.Medium) },
                            leadingIcon = if (category == item) {
                                { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
                            } else null,
                            shape = CircleShape,
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = selectedFill,
                                selectedLabelColor = selectedText,
                                selectedLeadingIconColor = selectedText,
                                containerColor = palette.chip,
                                labelColor = Ink
                            ),
                            border = null
                        )
                    }
                    SuggestionChip(
                        onClick = { showCustomCategory = true },
                        label = { Text("+  New", fontWeight = FontWeight.Medium) },
                        shape = CircleShape,
                        colors = SuggestionChipDefaults.suggestionChipColors(
                            containerColor = palette.chip, labelColor = Ink
                        ),
                        border = null
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Reference images", fontWeight = FontWeight.SemiBold, color = Ink)
                Text(
                    "Attach images to keep them with this prompt when sharing with an AI app.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Muted
                )
                if (images.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        items(images) { uri ->
                            Box {
                                AsyncImage(
                                    model = uri,
                                    contentDescription = "Selected reference image",
                                    modifier = Modifier.size(82.dp).clip(RoundedCornerShape(12.dp))
                                )
                                IconButton(
                                    onClick = { images = images - uri },
                                    modifier = Modifier.align(Alignment.TopEnd).size(27.dp)
                                        .background(Color.Black.copy(alpha = 0.68f), CircleShape)
                                ) {
                                    Icon(Icons.Default.Close, "Remove image", tint = Color.White,
                                        modifier = Modifier.size(15.dp))
                                }
                            }
                        }
                    }
                }
                Box(
                    modifier = Modifier.fillMaxWidth().height(54.dp)
                        .clip(CircleShape)
                        .drawBehind {
                            drawRoundRect(
                                color = if (dark) Color(0xFF5A5D52) else palette.divider,
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2),
                                style = androidx.compose.ui.graphics.drawscope.Stroke(
                                    width = 1.dp.toPx(),
                                    pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(
                                        floatArrayOf(7.dp.toPx(), 5.dp.toPx())
                                    )
                                )
                            )
                        }
                        .clickable {
                            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Default.AddPhotoAlternate, null, tint = Ink)
                        Text(if (images.isEmpty()) "Add images" else "Add more images",
                            color = Ink, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            Row(
                Modifier.fillMaxWidth().padding(top = 0.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Cancel", color = Ink, fontWeight = FontWeight.Medium)
                }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = { onSave(title.trim(), text.trim(), category, images) },
                    enabled = canSave,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = selectedFill,
                        contentColor = selectedText,
                        disabledContainerColor = if (dark) Color(0xFF2D2F27) else Color(0xFFD8D8CF),
                        disabledContentColor = if (dark) Color(0xFF6E7166) else Muted
                    ),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp)
                ) { Text("Save prompt", fontWeight = FontWeight.SemiBold) }
            }
        }
    }

    if (showCustomCategory) {
        AlertDialog(
            onDismissRequest = { showCustomCategory = false },
            title = { Text("New category") },
            text = {
                TextField(
                    value = customCategory,
                    onValueChange = { customCategory = it },
                    singleLine = true,
                    placeholder = { Text("Category name") },
                    shape = RoundedCornerShape(14.dp),
                    colors = editorFieldColors()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (customCategory.isNotBlank()) category = customCategory.trim()
                    customCategory = ""
                    showCustomCategory = false
                }) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showCustomCategory = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun editorFieldColors() = TextFieldDefaults.colors(
    focusedTextColor = Ink,
    unfocusedTextColor = Ink,
    disabledTextColor = Muted,
    cursorColor = Lime,
    focusedPlaceholderColor = Muted,
    unfocusedPlaceholderColor = Muted,
    focusedContainerColor = if (androidx.compose.foundation.isSystemInDarkTheme()) Color(0xFF262821) else LocalSheiriPalette.current.fieldFill,
    unfocusedContainerColor = if (androidx.compose.foundation.isSystemInDarkTheme()) Color(0xFF262821) else LocalSheiriPalette.current.fieldFill,
    disabledContainerColor = if (androidx.compose.foundation.isSystemInDarkTheme()) Color(0xFF262821) else LocalSheiriPalette.current.fieldFill,
    focusedIndicatorColor = Color.Transparent,
    unfocusedIndicatorColor = Color.Transparent,
    disabledIndicatorColor = Color.Transparent
)

@Composable
private fun SimplePage(title: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().padding(22.dp)) {
        Text("sheiri", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Black)
        Spacer(Modifier.height(28.dp))
        Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun SettingsScreen(modifier: Modifier = Modifier) {
    var status by remember { mutableStateOf("Check whether a new version is available.") }
    var checking by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("sheiri", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Black)
        Spacer(Modifier.height(10.dp))
        Text("Settings", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = LocalSheiriPalette.current.card)) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("App updates", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("Installed version: ${BuildConfig.VERSION_NAME}")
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
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(result.downloadUrl)))
                                }.onFailure {
                                    status = "Update found, but the download link could not be opened."
                                }
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Lime, contentColor = Ink)
                ) {
                    if (checking) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    else Text("Check for updates")
                }
            }
        }
        Text("Sheiri · Prompt library", style = MaterialTheme.typography.bodySmall, color = Muted)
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
        val latestVersion = latestWithApk.first.optString("tag_name").removePrefix("v").substringBefore("-")
        val currentVersion = BuildConfig.VERSION_NAME
        fun parts(version: String) = version.split(".").map { it.toIntOrNull() ?: 0 }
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
