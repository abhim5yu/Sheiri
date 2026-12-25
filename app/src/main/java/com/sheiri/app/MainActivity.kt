package com.sheiri.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { SheiriApp() }
    }
}

@Composable
fun SheiriApp() {
    var page by remember { mutableStateOf("Home") }
    var prompts by remember { mutableStateOf(listOf<Pair<String,String>>()) }
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    val context = LocalContext.current
    MaterialTheme(colorScheme = lightColorScheme(primary = androidx.compose.ui.graphics.Color(0xFF9ACD32), background = androidx.compose.ui.graphics.Color(0xFFF7F7F3))) {
        Scaffold(
            bottomBar = { NavigationBar {
                listOf("Home", "Collections", "Settings").forEach { item ->
                    NavigationBarItem(selected = page == item, onClick = { page = item }, icon = { Icon(if(item=="Home") Icons.Default.Home else if(item=="Collections") Icons.Default.Folder else Icons.Default.Settings, null) }, label = { Text(item) })
                }
            } }
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(padding).padding(20.dp)) {
                Text("sheiri", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Black)
                when(page) {
                    "Home" -> {
                        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), placeholder = { Text("Search prompts") }, leadingIcon = { Icon(Icons.Default.Search, null) }, singleLine = true)
                        Spacer(Modifier.height(16.dp))
                        Text("Your prompt library", style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(12.dp))
                        LazyColumn(Modifier.weight(1f)) {
                            items(prompts.filter { it.first.contains(query,true) || it.second.contains(query,true) }) { p ->
                                Card(Modifier.fillMaxWidth().padding(vertical=5.dp), shape=RoundedCornerShape(18.dp)) {
                                    Row(Modifier.padding(16.dp), verticalAlignment=Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) { Text(p.first, fontWeight=FontWeight.Bold); Text(p.second, maxLines=2, style=MaterialTheme.typography.bodySmall) }
                                        IconButton(onClick={ val clip=android.content.ClipData.newPlainText(p.first,p.second); (context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(clip) }) { Icon(Icons.Default.ContentCopy,"Copy") }
                                    }
                                }
                            }
                        }
                        OutlinedTextField(title,{title=it},Modifier.fillMaxWidth(),label={Text("Prompt title")},singleLine=true)
                        OutlinedTextField(body,{body=it},Modifier.fillMaxWidth(),label={Text("Prompt text")},minLines=3)
                        Button(onClick={ if(title.isNotBlank() && body.isNotBlank()){prompts=prompts+ (title to body);title="";body=""} },Modifier.fillMaxWidth()) { Text("Save prompt") }
                    }
                    "Collections" -> Text("Collections", style=MaterialTheme.typography.titleLarge)
                    else -> SettingsScreen()
                }
            }
        }
    }
}

@Composable
fun SettingsScreen() {
    var status by remember { mutableStateOf("Check whether a new version is available.") }
    var checking by remember { mutableStateOf(false) }
    val context = LocalContext.current
    Column(verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Text("Settings", style=MaterialTheme.typography.headlineMedium, fontWeight=FontWeight.Bold)
        Card(shape=RoundedCornerShape(20.dp)) {
            Column(Modifier.padding(18.dp), verticalArrangement=Arrangement.spacedBy(10.dp)) {
                Text("App updates", style=MaterialTheme.typography.titleMedium, fontWeight=FontWeight.Bold)
                Text("Installed version: 1.0.0")
                Text(status, style=MaterialTheme.typography.bodyMedium)
                Button(enabled=!checking, onClick={
                    checking=true; status="Checking GitHub releases…"
                    kotlinx.coroutines.MainScope().launch {
                        val result=withContext(Dispatchers.IO) { checkLatestRelease() }
                        checking=false
                        status=result.message
                        if(result.downloadUrl!=null) {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(result.downloadUrl)))
                        }
                    }
                }) { if(checking) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth=2.dp) else Text("Check for updates") }
            }
        }
        Text("Sheiri · Prompt library", style=MaterialTheme.typography.bodySmall)
    }
}

private data class UpdateResult(val message:String, val downloadUrl:String?=null)

private fun checkLatestRelease(): UpdateResult {
    return try {
        val connection=URL("https://api.github.com/repos/abhim5yu/Sheiri/releases/latest").openConnection() as HttpURLConnection
        connection.connectTimeout=10000; connection.readTimeout=10000
        connection.setRequestProperty("Accept","application/vnd.github+json")
        connection.setRequestProperty("User-Agent","Sheiri-Android")
        if(connection.responseCode !in 200..299) return UpdateResult("No published release found yet.")
        val json=JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
        val latest=json.optString("tag_name").removePrefix("v")
        val current="1.0.0"
        val newer=latest.split(".").map { it.toIntOrNull() ?: 0 }.let { v ->
            val c=current.split(".").map { it.toIntOrNull() ?: 0 }
            (0 until maxOf(v.size,c.size)).firstNotNullOfOrNull { i -> (v.getOrElse(i){0}).compareTo(c.getOrElse(i){0}).takeIf { it!=0 } } ?: 0
        } > 0
        val apk=json.optJSONArray("assets")
        val link=(0 until (apk?.length() ?: 0)).map { apk!!.getJSONObject(it) }.firstOrNull { it.optString("name").endsWith(".apk",true) }?.optString("browser_download_url")
        when {
            !newer -> UpdateResult("You're using the latest version.")
            link.isNullOrBlank() -> UpdateResult("Version $latest is available, but no APK is attached to the release.")
            else -> UpdateResult("Version $latest is available. Opening download…",link)
        }
    } catch (_:Exception) { UpdateResult("Update check failed. Check your internet connection and try again.") }
}