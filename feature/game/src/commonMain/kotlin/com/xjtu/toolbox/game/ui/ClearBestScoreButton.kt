package com.xjtu.toolbox.game.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.xjtu.toolbox.game.GameStore
import com.xjtu.toolbox.game.LocalGameRecord
import com.xjtu.toolbox.ui.components.showReplacing
import com.xjtu.toolbox.ui.glass.CouiToolbarActionButton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.SnackbarDuration
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.SnackbarResult

@Composable
internal fun rememberBestScoreReset(): BestScoreReset {
    val scope = rememberCoroutineScope()
    return remember(scope) { BestScoreReset(scope) }
}

internal class BestScoreReset(private val scope: CoroutineScope) {
    val snackbar = SnackbarHostState()
    var undoAvailable by mutableStateOf(false)
        private set

    fun clear(record: LocalGameRecord, onScoreChanged: () -> Unit) {
        if (undoAvailable) return
        val previous = GameStore.clearBestScores(record)
        if (previous.isEmpty()) return
        undoAvailable = true
        onScoreChanged()
        scope.launch {
            try {
                val result = snackbar.showReplacing("最高分已清除", "撤销", SnackbarDuration.Long)
                if (result == SnackbarResult.ActionPerformed) {
                    GameStore.restoreBestScores(previous)
                    onScoreChanged()
                }
            } finally {
                undoAvailable = false
            }
        }
    }
}

@Composable
internal fun ClearBestScoreButton(
    record: LocalGameRecord,
    reset: BestScoreReset,
    enabled: Boolean = true,
    onScoreChanged: () -> Unit,
) {
    var confirming by remember { mutableStateOf(false) }
    val hasRecord = remember(record, GameStore.version) { GameStore.hasRecord(record) }
    CouiToolbarActionButton(
        enabled = enabled && hasRecord && !reset.undoAvailable,
        onClick = { confirming = true },
    ) {
        Icon(Icons.Default.DeleteOutline, contentDescription = "清除最高分")
    }
    if (confirming) {
        val scope = if (record == LocalGameRecord.BLOCKS) "所有玩法的" else ""
        ConfirmGameRecordClear(
            title = "清除本机最高分",
            summary = "清除「${record.label}」的${scope}本机最高分？清除后可短时间内撤销。",
            onDismiss = { confirming = false },
            onClear = {
                confirming = false
                if (enabled) reset.clear(record, onScoreChanged)
            },
        )
    }
}
