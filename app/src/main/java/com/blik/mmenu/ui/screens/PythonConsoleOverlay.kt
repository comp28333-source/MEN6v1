package com.blik.mmenu.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blik.mmenu.model.AppPresets
import com.blik.mmenu.model.MenuItem
import com.blik.mmenu.ui.components.NeuActionPill
import com.blik.mmenu.ui.theme.NeuThemeTokens
import com.blik.mmenu.ui.theme.neuInset
import com.blik.mmenu.ui.theme.neuRaised
import com.blik.mmenu.util.ImageAndFileUtils
import com.blik.mmenu.viewmodel.MenuViewModel

@Composable
fun PythonConsoleOverlay(
    vm: MenuViewModel,
    tokens: NeuThemeTokens,
    item: MenuItem,
    output: String,
    isRunning: Boolean,
    waitingInput: Boolean
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()
    var inputDraft by remember { mutableStateOf("") }

    LaunchedEffect(output.length) {
        scrollState.animateScrollTo(scrollState.maxValue)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(tokens.bg)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // TopBar консоли Python
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(tokens.surface)
                    .border(1.dp, tokens.borderColor)
                    .padding(horizontal = 8.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .neuRaised(tokens, cornerRadius = 10.dp, depthScale = 0.6f)
                        .clickable { vm.closePythonConsole() }
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                ) {
                    Text("← Назад", color = tokens.text, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                    Text(
                        text = tokens.formatText(item.title.ifBlank { "PYTHON" }),
                        color = tokens.text,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = when {
                            waitingInput -> "⏳ Ожидается ввод..."
                            isRunning -> "▶ Выполняется (${if (item.pythonMode == "termux_bg") "Termux" else "Python 3.11"})"
                            else -> if (item.pythonMode == "termux_bg") "💻 Termux (окно)" else "🐍 Python 3.11"
                        },
                        color = if (waitingInput || isRunning) tokens.accent else tokens.textMuted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                PyBarIconBtn(Icons.Rounded.ContentCopy, tokens) {
                    ImageAndFileUtils.copyToClipboard(context, output)
                    vm.showToast("Вывод скопирован")
                }
                PyBarIconBtn(Icons.Rounded.Edit, tokens) {
                    vm.editingPythonId.value = item.id
                    vm.pythonEditorParentId.value = item.parentId
                    vm.showPythonEditor.value = true
                }
                PyBarIconBtn(Icons.Rounded.Refresh, tokens) {
                    vm.runPythonConsoleScript(item)
                }
                PyBarIconBtn(Icons.Rounded.Close, tokens, tint = tokens.danger) {
                    vm.closePythonConsole()
                }
            }

            if (item.pythonMode == "termux_bg") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(tokens.surfaceAlt)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Сервер Termux (127.0.0.1:8765)", color = tokens.textMuted, fontSize = 11.sp)
                    Text(
                        text = "📋 Команда для Termux",
                        color = tokens.accent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable {
                            ImageAndFileUtils.copyToClipboard(context, AppPresets.TERMUX_HTTP_RUNNER_CMD)
                            vm.showToast("Команда скопирована — вставьте в Termux")
                        }
                    )
                }
            }

            // Вывод консоли
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(10.dp)
                    .neuInset(tokens)
                    .verticalScroll(scrollState)
                    .padding(12.dp)
            ) {
                SelectionContainer {
                    Text(
                        text = output,
                        color = tokens.text,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }

            // Поле ввода для Python input()
            if (waitingInput) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(tokens.surface)
                        .border(1.dp, tokens.accent.copy(alpha = 0.45f))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .neuInset(tokens)
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        if (inputDraft.isEmpty()) {
                            Text("Введите ответ для input()...", color = tokens.textMuted.copy(alpha = 0.65f), fontSize = 13.sp)
                        }
                        BasicTextField(
                            value = inputDraft,
                            onValueChange = { inputDraft = it },
                            singleLine = true,
                            textStyle = TextStyle(color = tokens.text, fontSize = 14.sp, fontFamily = FontFamily.Monospace),
                            cursorBrush = SolidColor(tokens.accent),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = {
                                val line = inputDraft
                                inputDraft = ""
                                vm.submitPythonInput(line)
                            }),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    NeuActionPill("Ввод", tokens, isPrimary = true) {
                        val line = inputDraft
                        inputDraft = ""
                        vm.submitPythonInput(line)
                    }
                }
            }
        }
    }
}

@Composable
private fun PyBarIconBtn(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tokens: NeuThemeTokens,
    tint: Color = tokens.text,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .neuRaised(tokens, cornerRadius = 10.dp, depthScale = 0.6f)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(16.dp))
    }
}
