package com.oknyhm.coclink

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.oknyhm.coclink.CocLinkConverter.Server
import com.oknyhm.coclink.ui.theme.Chicken1Theme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            Chicken1Theme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    ConverterApp()
                }
            }
        }
    }
}

private sealed interface Screen {
    data object Home : Screen
    data class Batch(val target: Server) : Screen
}

@Composable
private fun ConverterApp() {
    var screen by remember { mutableStateOf<Screen>(Screen.Home) }
    var showTargetPicker by remember { mutableStateOf(false) }

    BackHandler(enabled = screen !is Screen.Home) { screen = Screen.Home }

    when (val current = screen) {
        Screen.Home -> LinkConverterScreen(onBatchConvert = { showTargetPicker = true })
        is Screen.Batch -> BatchConverterScreen(target = current.target, onBack = { screen = Screen.Home })
    }

    if (showTargetPicker) {
        TargetServerDialog(
            onDismiss = { showTargetPicker = false },
            onSelected = { target ->
                showTargetPicker = false
                screen = Screen.Batch(target)
            }
        )
    }
}

@Composable
private fun TargetServerDialog(onDismiss: () -> Unit, onSelected: (Server) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("选择目标服务器") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("批量文本中的阵型链接将被转换为所选服务器。")
                Server.entries.forEach { server ->
                    TextButton(onClick = { onSelected(server) }, modifier = Modifier.fillMaxWidth()) {
                        Text(server.displayName, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LinkConverterScreen(onBatchConvert: () -> Unit) {
    val context = LocalContext.current
    var inputText by remember { mutableStateOf("") }
    val result = remember(inputText) { CocLinkConverter.convert(inputText) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("CoC Link Converter") },
                actions = {
                    TextButton(onClick = onBatchConvert) {
                        Icon(Icons.Default.SwapHoriz, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("批量转换")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("输入阵型链接", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("粘贴阵型链接到这里") },
                    singleLine = true,
                    trailingIcon = if (inputText.isNotEmpty()) {{
                        IconButton(onClick = { inputText = "" }) { Icon(Icons.Default.Close, "清除") }
                    }} else null
                )
                TextButton(onClick = {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    val text = clipboard.primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
                    if (text.isEmpty()) toast(context, "剪贴板为空") else inputText = text
                }) { Text("粘贴") }
            }

            if (result != null) {
                SourceNotice(source = result.sourceServer)
                if (result.isPrivateFormat) PrivateFormatNotice(origin = result.privateFormatOrigin)
                HorizontalDivider()
                Text("转换结果", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                result.links.forEach { (server, url) ->
                    ServerLinkCard(server.displayName, url, server == result.sourceServer, result.isUsable(server),
                        onCopy = { copyToClipboard(context, url, server.displayName) },
                        onOpen = { openInGame(context, server, result.id) })
                }
                if (!result.isPrivateFormat) {
                    Button(onClick = {
                        copyToClipboard(context, result.links.entries.joinToString("\n") { "${it.key.displayName}: ${it.value}" }, "全部阵型链接")
                    }, modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) { Text("复制全部") }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BatchConverterScreen(target: Server, onBack: () -> Unit) {
    val context = LocalContext.current
    var inputText by remember { mutableStateOf("") }
    val extracted = remember(inputText) { CocLinkConverter.extractLinks(inputText) }
    val results = remember(extracted, target) { extracted.mapNotNull { CocLinkConverter.convert(it) } }
    val usableResults = remember(results, target) { results.filter { it.isUsable(target) } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("批量转换 · ${target.displayName}", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.primaryContainer, titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer)
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("粘贴包含多个阵型链接的文本", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                modifier = Modifier.fillMaxWidth().height(170.dp),
                placeholder = { Text("支持长文本，应用会自动提取其中所有链接") },
                trailingIcon = if (inputText.isNotEmpty()) {{ IconButton(onClick = { inputText = "" }) { Icon(Icons.Default.Close, "清除") } }} else null
            )
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    "已提取 ${extracted.size} 个链接，其中 ${usableResults.size} 个可转换为 ${target.displayName}",
                    style = MaterialTheme.typography.bodyMedium
                )
                TextButton(
                    onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        val text = clipboard.primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
                        if (text.isEmpty()) toast(context, "剪贴板为空") else inputText = text
                    },
                    modifier = Modifier.align(Alignment.End)
                ) { Text("粘贴") }
            }
            if (extracted.isNotEmpty() && results.isEmpty()) {
                Text("未找到可转换的阵型链接，请确认链接中包含 id 参数。", color = MaterialTheme.colorScheme.error)
            }
            val unusableCount = results.size - usableResults.size
            if (unusableCount > 0) {
                Text(
                    "其中 $unusableCount 个链接来自私服分享的私有格式，只有原服务器能识别，已标记为不可用。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
            if (usableResults.isNotEmpty()) {
                Button(onClick = {
                    copyToClipboard(
                        context,
                        usableResults.mapIndexed { index, result -> "${index + 1}. ${result.links.getValue(target)}" }.joinToString("\n"),
                        "${target.displayName}阵型链接"
                    )
                }, modifier = Modifier.fillMaxWidth()) { Text("复制全部 ${usableResults.size} 个可用链接") }
            }
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 8.dp)) {
                itemsIndexed(results) { index, result ->
                    val targetUrl = result.links.getValue(target)
                    BatchResultCard(index + 1, result, target, targetUrl,
                        onCopy = { copyToClipboard(context, targetUrl, target.displayName) },
                        onOpen = { openInGame(context, target, result.id) })
                }
            }
        }
    }
}

@Composable
private fun SourceNotice(source: Server?) {
    val known = source != null
    Card(colors = CardDefaults.cardColors(containerColor = if (known) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.errorContainer)) {
        Text(
            text = if (known) "已识别为 ${source.displayName} 链接" else "未能识别服务器来源，但已提取阵型 ID",
            modifier = Modifier.padding(12.dp),
            color = if (known) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onErrorContainer
        )
    }
}

/**
 * 私有格式 ID 的警告。
 * @param origin 能确定来源的私服；为 null 表示域名不是私服（例如被改成了国际服），来源未知
 */
@Composable
private fun PrivateFormatNotice(origin: Server?) {
    val known = origin != null
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                if (known) "此链接无法转换到其他服务器" else "此 ID 是私服私有格式，转换结果全部不可用",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            Text(
                if (known) {
                    "${origin!!.displayName} 分享功能生成的是私有格式 ID，只有 ${origin.displayName} 自己能识别。" +
                        "转到其他服务器会提示「阵型无效」，请在目标服务器手动重新摆阵。"
                } else {
                    "ID 带 base64 补位符（=），是私服（Null / Atrasis）分享功能生成的私有格式，" +
                        "而国际服使用的是另一种格式，因此无法识别。" +
                        "私有格式只能在生成它的那个私服内使用 —— 请改用该私服原始分享的链接。"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
        }
    }
}

@Composable
private fun BatchResultCard(index: Int, result: CocLinkConverter.ConversionResult, target: Server, url: String, onCopy: () -> Unit, onOpen: () -> Unit) {
    val usable = result.isUsable(target)
    Card(
        modifier = Modifier.fillMaxWidth().alpha(if (usable) 1f else 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("#${index} · 来源：${result.sourceServer?.displayName ?: "未知"}  → 目标：${target.displayName}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            Text(url, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis)
            if (usable) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = onCopy) { Text("复制") }
                    TextButton(onClick = onOpen) { Text("跳转") }
                }
            } else {
                Text(
                    "私服分享的私有格式，${target.displayName} 无法识别，此链接不可用。",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
private fun ServerLinkCard(serverName: String, url: String, isSource: Boolean, usable: Boolean, onCopy: () -> Unit, onOpen: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().alpha(if (usable) 1f else 0.45f),
        border = if (isSource) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(serverName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    if (isSource) { Spacer(Modifier.width(6.dp)); SuggestionChip(onClick = {}, label = { Text("来源") }) }
                }
                if (usable) {
                    Row { TextButton(onClick = onCopy) { Text("复制") }; TextButton(onClick = onOpen) { Text("打开") } }
                } else {
                    Text("该服无法识别", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
                }
            }
            Text(url, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
    }
}

private fun copyToClipboard(context: Context, text: String, label: String) {
    (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText(label, text))
    toast(context, "已复制：$label")
}

private fun openInGame(context: Context, server: Server, layoutId: String) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(server.buildDeepLink(layoutId))).apply {
        addCategory(Intent.CATEGORY_BROWSABLE)
        setPackage(server.androidPackage)
    }

    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        toast(context, "未安装 ${server.displayName} 客户端")
    } catch (_: SecurityException) {
        toast(context, "${server.displayName} 客户端拒绝打开此链接")
    }
}

private fun toast(context: Context, message: String) = Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
