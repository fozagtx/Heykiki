package com.heykiki.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.heykiki.routines.Routine
import com.heykiki.routines.Routines
import java.util.UUID

private val Examples = listOf(
    "Tell me my unread messages",
    "Tidy my Downloads folder",
    "Sum up today's calendar",
)

/** Full-screen list of routines: tasks Kiki runs on a schedule. */
@Composable
fun RoutinesScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { Routines.load(ctx) }
    val routines by Routines.all.collectAsState()
    var editing by remember { mutableStateOf<Routine?>(null) }
    var draftTask by remember { mutableStateOf("") }
    BackHandler(onBack = onBack)

    fun newRoutine(task: String = "") {
        draftTask = task
        editing = Routine(id = UUID.randomUUID().toString(), task = task, hour = 9, minute = 0)
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(P.Paper)
            .systemBarsPadding(),
    ) {
        // Top bar
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(48.dp)
                    .background(K.Surface, CircleShape)
                    .border(1.dp, P.Line, CircleShape)
                    .clickable(MutableInteractionSource(), null, onClick = onBack),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Outlined.ArrowBack, contentDescription = "Back", tint = P.Ink) }
            Spacer(Modifier.width(14.dp))
            Text("Routines", color = P.Ink, fontFamily = Serif, fontSize = 34.sp)
        }

        if (routines.isEmpty()) {
            Column(
                Modifier.weight(1f).fillMaxWidth().padding(horizontal = 28.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                Mascot(Mood.IDLE, 96.dp)
                Spacer(Modifier.height(16.dp))
                Text("Let Kiki do it on time.", color = P.Ink, fontFamily = Serif, fontSize = 32.sp, lineHeight = 36.sp)
                Spacer(Modifier.height(10.dp))
                Text(
                    "Pick a task and a time. If your phone is locked, Kiki starts as soon as you unlock it.",
                    color = P.InkSoft, fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 23.sp,
                )
                Spacer(Modifier.height(20.dp))
                ExampleChips { newRoutine(it) }
            }
        } else {
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(routines, key = { it.id }) { r ->
                    RoutineCard(
                        r,
                        onToggle = { Routines.upsert(ctx, r.copy(enabled = it)) },
                        onEdit = { draftTask = r.task; editing = r },
                    )
                }
            }
        }

        // New routine
        Row(
            Modifier
                .padding(20.dp)
                .fillMaxWidth()
                .height(58.dp)
                .background(P.Ink, RoundedCornerShape(18.dp))
                .clickable { newRoutine() },
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Add, contentDescription = null, tint = P.Paper)
            Spacer(Modifier.width(8.dp))
            Text("New routine", color = P.Paper, fontFamily = Sans, fontWeight = FontWeight.Bold, fontSize = 17.sp)
        }
    }

    editing?.let { r ->
        RoutineEditor(
            start = r,
            initialTask = draftTask,
            isNew = routines.none { it.id == r.id },
            onDismiss = { editing = null },
            onSave = { Routines.upsert(ctx, it); editing = null },
            onDelete = { Routines.delete(ctx, r.id); editing = null },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExampleChips(onPick: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Examples.forEach { ex ->
            Text(
                ex, color = P.Ink, fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 15.sp,
                modifier = Modifier
                    .border(1.dp, P.Line, K.rFull)
                    .clickable { onPick(ex) }
                    .padding(horizontal = 16.dp, vertical = 11.dp),
            )
        }
    }
}

@Composable
private fun RoutineCard(r: Routine, onToggle: (Boolean) -> Unit, onEdit: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(K.Surface, RoundedCornerShape(26.dp))
            .border(1.dp, P.HairlineInk, RoundedCornerShape(26.dp))
            .clickable(onClick = onEdit)
            .padding(18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(r.timeLabel(), color = if (r.enabled) P.Ink else K.TextLo, fontFamily = Serif, fontSize = 36.sp)
                Spacer(Modifier.width(10.dp))
                Text(
                    r.daysLabel(), color = K.TextLo, fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 14.sp,
                    modifier = Modifier.padding(bottom = 7.dp),
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                r.task, color = if (r.enabled) P.Ink else K.TextLo, fontFamily = Sans,
                fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 22.sp, maxLines = 2,
            )
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = r.enabled,
            onCheckedChange = onToggle,
            colors = SwitchDefaults.colors(
                checkedThumbColor = P.Paper, checkedTrackColor = P.Ink,
                uncheckedThumbColor = K.TextLo, uncheckedTrackColor = K.Surface, uncheckedBorderColor = P.Line,
            ),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun RoutineEditor(
    start: Routine,
    initialTask: String,
    isNew: Boolean,
    onDismiss: () -> Unit,
    onSave: (Routine) -> Unit,
    onDelete: () -> Unit,
) {
    val ctx = LocalContext.current
    var task by remember { mutableStateOf(initialTask) }
    var days by remember { mutableStateOf(start.days) }
    val time = rememberTimePickerState(start.hour, start.minute, is24Hour = true)
    val notifyPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = P.Paper,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp).imePadding()) {
            Text(if (isNew) "New routine" else "Edit routine", color = P.Ink, fontFamily = Serif, fontSize = 32.sp)
            Spacer(Modifier.height(18.dp))

            Label("What should Kiki do?")
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(K.Surface, RoundedCornerShape(18.dp))
                    .border(1.dp, P.Line, RoundedCornerShape(18.dp))
                    .padding(16.dp),
            ) {
                if (task.isEmpty()) {
                    Text("Tidy my Downloads folder", color = K.TextLo, fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 16.sp)
                }
                BasicTextField(
                    value = task,
                    onValueChange = { task = it },
                    textStyle = TextStyle(color = P.Ink, fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 16.sp),
                    cursorBrush = SolidColor(P.Ink),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(Modifier.height(20.dp))
            Label("At")
            TimeInput(
                state = time,
                colors = TimePickerDefaults.colors(
                    timeSelectorSelectedContainerColor = P.Lavender,
                    timeSelectorSelectedContentColor = P.Ink,
                    timeSelectorUnselectedContainerColor = K.Surface,
                    timeSelectorUnselectedContentColor = P.Ink,
                ),
            )

            Label("Repeat")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("M", "T", "W", "T", "F", "S", "S").forEachIndexed { i, d ->
                    val day = i + 1
                    val on = days.isEmpty() || day in days
                    Box(
                        Modifier
                            .size(40.dp)
                            .background(if (on) P.Ink else K.Surface, CircleShape)
                            .border(1.dp, if (on) P.Ink else P.Line, CircleShape)
                            .clickable {
                                val current = if (days.isEmpty()) (1..7).toSet() else days
                                val next = if (day in current) current - day else current + day
                                days = if (next.size == 7) emptySet() else next
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(d, color = if (on) P.Paper else P.Ink, fontFamily = Sans, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Schedule, contentDescription = null, tint = K.TextLo, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    "If your phone is locked, Kiki starts when you unlock it.",
                    color = K.TextLo, fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 13.sp,
                )
            }

            Spacer(Modifier.height(22.dp))
            val canSave = task.isNotBlank()
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .background(if (canSave) P.Ink else P.Line, RoundedCornerShape(18.dp))
                    .clickable(enabled = canSave) {
                        if (Build.VERSION.SDK_INT >= 33 && !Routines.canNotify(ctx)) {
                            notifyPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                        onSave(start.copy(task = task.trim(), hour = time.hour, minute = time.minute, days = days, enabled = true, lastDay = -1))
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text("Save", color = P.Paper, fontFamily = Sans, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            }
            if (!isNew) {
                Row(
                    Modifier.fillMaxWidth().clickable(onClick = onDelete).padding(vertical = 16.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = P.Ink, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Delete routine", color = P.Ink, fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 15.sp)
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun Label(text: String) {
    Text(
        text, color = K.TextLo, fontFamily = Sans, fontWeight = FontWeight.Bold, fontSize = 13.sp,
        modifier = Modifier.padding(bottom = 8.dp),
    )
}
