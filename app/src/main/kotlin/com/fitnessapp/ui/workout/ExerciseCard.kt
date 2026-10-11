package com.fitnessapp.ui.workout

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.fitnessapp.core.domain.calc.E1rm
import com.fitnessapp.core.domain.calc.ExerciseProgress
import com.fitnessapp.core.domain.calc.Loads
import com.fitnessapp.core.domain.calc.ProgressionAdvice
import com.fitnessapp.core.domain.calc.NextSetAdvice
import com.fitnessapp.core.domain.calc.NextSetAdvisor
import com.fitnessapp.core.domain.calc.ProgressionAdvisor
import com.fitnessapp.core.domain.model.EquipmentSetup
import com.fitnessapp.core.domain.model.Load
import com.fitnessapp.core.domain.model.LoadMode
import com.fitnessapp.core.domain.model.LoggedSet
import com.fitnessapp.core.domain.model.SessionExercise
import com.fitnessapp.core.domain.model.WeightUnit
import com.fitnessapp.ui.common.formatLoad
import com.fitnessapp.ui.common.formatLoadShort
import com.fitnessapp.ui.common.formatRpe
import com.fitnessapp.ui.common.formatWeight
import com.fitnessapp.ui.common.inputValueFor
import com.fitnessapp.ui.common.label
import com.fitnessapp.ui.common.other
import com.fitnessapp.ui.common.roundTo
import com.fitnessapp.ui.common.startUnitFor
import com.fitnessapp.ui.common.summary
import kotlin.math.roundToInt

@Composable
fun ExerciseCard(
    sessionExercise: SessionExercise,
    isFirst: Boolean,
    isLast: Boolean,
    isActive: Boolean,
    /** Today's readiness is poor: start lighter than last time. */
    reduceWeights: Boolean,
    /** Today's readiness isn't good: don't suggest going up. */
    suppressAdvice: Boolean,
    /** Value, unit, reps, RPE, warm-up. */
    onLogSet: (Double, WeightUnit, Int, Double?, Boolean) -> Unit,
    onEditSet: (LoggedSet) -> Unit,
    onOpenExercise: () -> Unit,
    onMove: (Int) -> Unit,
    onRemove: () -> Unit,
    onChangeSetup: (EquipmentSetup) -> Unit,
    /** Edit a setup, or create one when null. */
    onEditSetup: (EquipmentSetup?) -> Unit,
) {
    val exercise = sessionExercise.exercise
    val setup = sessionExercise.setup
    val sets = sessionExercise.sets
    val previous = sessionExercise.previousSets
    val advice = sessionExercise.advice
        ?.takeIf { !suppressAdvice || it.kind == ProgressionAdvice.Kind.DECREASE }
    val prSetIds = remember(sets, sessionExercise.previousBest) {
        prSetIds(sets, sessionExercise.previousBest)
    }
    var menuOpen by remember { mutableStateOf(false) }
    var adviceApplied by rememberSaveable(sessionExercise.id) { mutableStateOf(false) }
    val nextSetAdvice = remember(sets, previous, isActive) {
        if (isActive) NextSetAdvisor.advise(sets, previous, exercise.equipment) else null
    }
    var nextSetApplied by rememberSaveable(sessionExercise.id, sets.size) { mutableStateOf(false) }

    // The next set mirrors last time's: a warm-up if last time's set at this position was one.
    var warmup by rememberSaveable(sessionExercise.id, sets.size) {
        mutableStateOf(previous.getOrNull(sets.size)?.isWarmup == true)
    }
    val workingSets = sets.filter { !it.isWarmup }
    val previousWorking = previous.filter { !it.isWarmup }
    // Prefill from the last set of the same kind today, otherwise the matching one from last time.
    val referenceSet = if (warmup) {
        sets.lastOrNull { it.isWarmup } ?: previous.filter { it.isWarmup }.let { it.getOrNull(sets.size) ?: it.lastOrNull() }
    } else {
        workingSets.lastOrNull() ?: previousWorking.getOrNull(workingSets.size) ?: previousWorking.lastOrNull()
    }
    val reference = referenceSet?.load
    val firstWorkingSet = !warmup && workingSets.isEmpty()
    val readinessLoad = reference?.takeIf { reduceWeights && firstWorkingSet }
        ?.let { Loads.reduce(it, exercise.equipment) }
    val overrideLoad = when {
        warmup -> null
        nextSetAdvice != null && nextSetApplied -> nextSetAdvice.suggested
        readinessLoad != null -> readinessLoad
        // Later sets follow the first working set, which already used the applied load.
        adviceApplied && firstWorkingSet -> advice?.suggested
        else -> null
    }

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).clickable(onClick = onOpenExercise)) {
                    Text(exercise.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${exercise.muscleGroup.label} · ${exercise.equipment.label}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Box {
                    IconButton(onClick = { menuOpen = true }) { Icon(Icons.Filled.MoreVert, contentDescription = "動作選項") }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(text = { Text("上移") }, enabled = !isFirst, onClick = {
                            menuOpen = false
                            onMove(-1)
                        })
                        DropdownMenuItem(text = { Text("下移") }, enabled = !isLast, onClick = {
                            menuOpen = false
                            onMove(1)
                        })
                        DropdownMenuItem(text = { Text("查看紀錄") }, onClick = {
                            menuOpen = false
                            onOpenExercise()
                        })
                        DropdownMenuItem(text = { Text("移除動作") }, onClick = {
                            menuOpen = false
                            onRemove()
                        })
                    }
                }
            }

            SetupSelector(
                setup = setup,
                setups = sessionExercise.setups,
                hasSets = sets.isNotEmpty(),
                onChange = onChangeSetup,
                onEdit = onEditSetup,
            )

            if (previous.isNotEmpty()) {
                Text(
                    "上次 ${previous.size} 組：" + previous.joinToString("、") { it.shortLabel() },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp, end = 8.dp),
                )
            } else {
                sessionExercise.otherSetupReference?.let { other ->
                    Text(
                        "「${setup.name}」還沒有紀錄｜「${other.setup.name}」上次：" +
                            other.sets.joinToString("、") { it.shortLabel() },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp, end = 8.dp),
                    )
                }
            }

            if (readinessLoad != null && reference != null) {
                Text(
                    "依今日狀態調降：上次 ${formatLoad(reference.asEnteredOn(setup))} → ${formatLoad(readinessLoad.asEnteredOn(setup))}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 4.dp, end = 8.dp),
                )
            }

            if (advice != null && workingSets.isEmpty()) {
                AdviceRow(
                    advice = advice,
                    setup = setup,
                    applied = adviceApplied,
                    onApply = { adviceApplied = true },
                    modifier = Modifier.padding(top = 8.dp, end = 8.dp),
                )
            }

            if (sets.isNotEmpty()) {
                SetRow(Modifier.padding(top = 8.dp), header = true, "組", "重量", "次數", "RPE", "e1RM")
                HorizontalDivider(Modifier.padding(end = 8.dp))
                var workingNumber = 0
                sets.forEach { set ->
                    val e1rm = if (set.isWarmup) 0.0 else set.e1rm()
                    SetRow(
                        Modifier.clickable { onEditSet(set) },
                        header = false,
                        if (set.isWarmup) "熱" else "${++workingNumber}",
                        formatLoadShort(set.load),
                        "${set.reps}",
                        set.rpe?.let(::formatRpe) ?: "-",
                        when {
                            set.id in prSetIds -> if (e1rm > 0) "PR ${e1rm.roundToInt()}" else "PR"
                            e1rm > 0 -> e1rm.roundToInt().toString()
                            else -> "-"
                        },
                    )
                }
            }

            nextSetAdvice?.let {
                NextSetRow(
                    advice = it,
                    setup = setup,
                    applied = nextSetApplied,
                    onApply = {
                        nextSetApplied = true
                        warmup = false
                    },
                    modifier = Modifier.padding(top = 8.dp, end = 8.dp),
                )
            }

            SetInputRow(
                key = "${sessionExercise.id}-${setup.id}-${setup.mode}-${sets.size}-$warmup-$overrideLoad",
                setup = setup,
                initialLoad = overrideLoad ?: reference,
                initialReps = referenceSet?.reps,
                warmup = warmup,
                onWarmupChange = { warmup = it },
                onSubmit = { v, unit, r, rpe -> onLogSet(v, unit, r, rpe, warmup) },
                modifier = Modifier.padding(top = 8.dp, end = 8.dp),
            )
        }
    }
}

@Composable
private fun SetupSelector(
    setup: EquipmentSetup,
    setups: List<EquipmentSetup>,
    hasSets: Boolean,
    onChange: (EquipmentSetup) -> Unit,
    onEdit: (EquipmentSetup?) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box(Modifier.padding(top = 4.dp)) {
        Row(
            Modifier.clickable { open = true }.padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "器材：${setup.name} · ${setup.summary}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Icon(Icons.Filled.ArrowDropDown, contentDescription = "切換器材", tint = MaterialTheme.colorScheme.primary)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            setups.forEach { option ->
                // Sets already logged keep their load, so only switch between comparable setups then.
                val compatible = !hasSets || (option.mode == LoadMode.LEVEL) == (setup.mode == LoadMode.LEVEL)
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(option.name)
                            Text(
                                option.summary,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    leadingIcon = { if (option.id == setup.id) Icon(Icons.Filled.Check, contentDescription = null) },
                    enabled = compatible,
                    onClick = {
                        open = false
                        if (option.id != setup.id) onChange(option)
                    },
                )
            }
            HorizontalDivider()
            DropdownMenuItem(text = { Text("編輯「${setup.name}」") }, onClick = {
                open = false
                onEdit(setup)
            })
            DropdownMenuItem(text = { Text("新增器材設定") }, onClick = {
                open = false
                onEdit(null)
            })
        }
    }
}

@Composable
private fun AdviceRow(advice: ProgressionAdvice, setup: EquipmentSetup, applied: Boolean, onApply: () -> Unit, modifier: Modifier = Modifier) {
    val suggested = formatLoad(advice.suggested.asEnteredOn(setup))
    val current = formatLoad(advice.current.asEnteredOn(setup))
    SuggestionRow(
        text = when (advice.kind) {
            ProgressionAdvice.Kind.INCREASE ->
                "建議加重到 $suggested：最近 ${advice.sessions} 次 $current 每組都做到 ${ProgressionAdvisor.REP_MAX} 下"
            ProgressionAdvice.Kind.DECREASE ->
                "建議降到 $suggested：上次 $current 每組都不到 ${ProgressionAdvisor.REP_MIN} 下"
        },
        lighter = advice.kind == ProgressionAdvice.Kind.DECREASE,
        applied = applied,
        onApply = onApply,
        modifier = modifier,
    )
}

@Composable
private fun NextSetRow(advice: NextSetAdvice, setup: EquipmentSetup, applied: Boolean, onApply: () -> Unit, modifier: Modifier = Modifier) {
    val last = advice.last
    val suggested = formatLoad(advice.suggested.asEnteredOn(setup))
    SuggestionRow(
        text = when (advice.reason) {
            NextSetAdvice.Reason.TOO_FEW_REPS ->
                "這組只做了 ${last.reps} 下（目標 ${ProgressionAdvisor.REP_MIN}–${ProgressionAdvisor.REP_MAX}），建議下一組降到 $suggested"
            NextSetAdvice.Reason.HARDER_THAN_USUAL ->
                "這組 RPE ${last.rpe?.let(::formatRpe)}，上次同樣 ${formatLoad(last.load.asEnteredOn(setup))} × ${last.reps} " +
                    "是 RPE ${advice.usualRpe?.let(::formatRpe)}，今天狀態可能較差。建議下一組 $suggested"
            NextSetAdvice.Reason.TOO_EASY ->
                if (last.reps >= NextSetAdvisor.EASY_REPS) "這組做了 ${last.reps} 下，還有餘力，建議下一組加到 $suggested"
                else "這組 ${last.reps} 下只有 RPE ${last.rpe?.let(::formatRpe)}，還有餘力，建議下一組加到 $suggested"
        },
        lighter = !advice.isIncrease,
        applied = applied,
        onApply = onApply,
        modifier = modifier,
    )
}

/** A suggestion with an apply button; red when it means going lighter. */
@Composable
private fun SuggestionRow(text: String, lighter: Boolean, applied: Boolean, onApply: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        color = if (lighter) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.tertiaryContainer,
        shape = MaterialTheme.shapes.small,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(start = 12.dp, top = 4.dp, bottom = 4.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text,
                style = MaterialTheme.typography.bodySmall,
                color = if (lighter) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onApply, enabled = !applied) { Text(if (applied) "已套用" else "套用") }
        }
    }
}

/** A load shown the way [setup] is entered, e.g. a total from before plates were recorded as plates per side. */
private fun Load.asEnteredOn(setup: EquipmentSetup): Load =
    if (setup.mode == LoadMode.PLATES && mode == LoadMode.WEIGHT) {
        inputValueFor(this, setup, unit)?.let { Load.of(LoadMode.PLATES, it, unit, setup.baseKg) } ?: this
    } else {
        this
    }

private fun LoggedSet.e1rm(): Double =
    if (load.mode == LoadMode.LEVEL || weightKg <= 0) 0.0 else E1rm.estimate(weightKg, reps, rpe)

/**
 * Sets that beat the best score from all earlier sessions on this setup and everything before
 * them today. Nothing counts as a PR the first time an exercise is logged on a setup.
 */
private fun prSetIds(sets: List<LoggedSet>, previousBest: Double): Set<String> {
    if (previousBest <= 0) return emptySet()
    var best = previousBest
    return buildSet {
        for (set in sets) {
            if (set.isWarmup) continue
            val score = ExerciseProgress.prScore(set.load, set.reps, set.rpe)
            if (score > best + 0.01) {
                add(set.id)
                best = score
            }
        }
    }
}

private fun LoggedSet.shortLabel(): String =
    "${formatLoadShort(load)}×$reps" + (rpe?.let { "@${formatRpe(it)}" } ?: "")

@Composable
private fun SetRow(modifier: Modifier, header: Boolean, vararg cells: String) {
    val style = if (header) MaterialTheme.typography.labelMedium else MaterialTheme.typography.bodyLarge
    val color = if (header) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
    Row(modifier.fillMaxWidth().padding(vertical = 6.dp, horizontal = 0.dp), verticalAlignment = Alignment.CenterVertically) {
        cells.forEachIndexed { i, text ->
            val isPr = !header && text.startsWith("PR")
            Cell(
                text,
                weight = when (i) {
                    0 -> 0.5f
                    1 -> 1.6f
                    else -> 1f
                },
                style = style,
                color = if (isPr) MaterialTheme.colorScheme.primary else color,
                bold = isPr || (!header && i in 1..2),
            )
        }
    }
}

@Composable
private fun RowScope.Cell(
    text: String,
    weight: Float,
    style: androidx.compose.ui.text.TextStyle,
    color: androidx.compose.ui.graphics.Color,
    bold: Boolean,
) {
    Text(
        text,
        modifier = Modifier.weight(weight),
        style = style,
        color = color,
        fontWeight = if (bold) FontWeight.SemiBold else null,
        textAlign = TextAlign.Center,
    )
}

/** Parsed set input, or null when the fields are invalid; RPE may only be blank when not [rpeRequired]. */
private fun parseSet(
    value: String,
    reps: String,
    rpe: String,
    mode: LoadMode,
    maxLevel: Int?,
    rpeRequired: Boolean = true,
): Triple<Double, Int, Double?>? {
    val v = value.toDoubleOrNull()?.takeIf { it >= 0 } ?: return null
    if (mode == LoadMode.LEVEL && (v < 1 || (maxLevel != null && v > maxLevel))) return null
    val r = reps.toIntOrNull()?.takeIf { it > 0 } ?: return null
    if (rpe.isBlank()) return if (rpeRequired) null else Triple(v, r, null)
    val p = rpe.toDoubleOrNull()?.takeIf { it in 1.0..10.0 } ?: return null
    return Triple(v, r, p)
}

/** The value converted to [to], rounded to a sensible step for typing. */
private fun convertInput(value: String, mode: LoadMode, from: WeightUnit, to: WeightUnit): String {
    val v = value.toDoubleOrNull() ?: return value
    val converted = Loads.fromKg(Loads.toKg(v, from), to)
    return formatWeight(roundTo(converted, if (mode == LoadMode.PLATES) 0.25 else 0.5))
}

/** "共 100 kg（空槓 20 kg）" under a plates input, or null when the value isn't a number. */
private fun platesTotal(value: String, unit: WeightUnit, setup: EquipmentSetup): String? {
    val v = value.toDoubleOrNull() ?: return null
    val total = Loads.fromKg(Load.of(LoadMode.PLATES, v, unit, setup.baseKg).totalKg, unit)
    return "共 ${formatWeight(roundTo(total, 0.25))} ${unit.label}（空槓 ${formatWeight(setup.baseWeight)} ${setup.baseUnit.label}）"
}

@Composable
private fun SetInputRow(
    key: String,
    setup: EquipmentSetup,
    initialLoad: Load?,
    initialReps: Int?,
    warmup: Boolean,
    onWarmupChange: (Boolean) -> Unit,
    onSubmit: (Double, WeightUnit, Int, Double?) -> Unit,
    modifier: Modifier = Modifier,
) {
    var unit by rememberSaveable(key) { mutableStateOf(startUnitFor(initialLoad, setup)) }
    var value by rememberSaveable(key) {
        mutableStateOf(initialLoad?.let { inputValueFor(it, setup, unit) }?.let(::formatWeight) ?: "")
    }
    var reps by rememberSaveable(key) { mutableStateOf(initialReps?.toString() ?: "") }
    // Never prefilled: RPE is required and should describe this set.
    var rpe by rememberSaveable(key) { mutableStateOf("") }
    val parsed = parseSet(value, reps, rpe, setup.mode, setup.maxLevel)

    Column(modifier.fillMaxWidth()) {
        // The three fields share the full width; the button sits on the row below.
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            LoadField(
                value = value,
                onValueChange = { value = it },
                mode = setup.mode,
                unit = unit,
                onToggleUnit = {
                    value = convertInput(value, setup.mode, unit, unit.other)
                    unit = unit.other
                },
                modifier = Modifier.weight(1.4f),
            )
            NumberField(reps, { reps = it }, "次", KeyboardType.Number, Modifier.weight(1f))
            NumberField(rpe, { rpe = it }, "RPE", KeyboardType.Decimal, Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            FilterChip(
                selected = warmup,
                onClick = { onWarmupChange(!warmup) },
                label = { Text("熱身組") },
            )
            Text(
                if (setup.mode == LoadMode.PLATES) platesTotal(value, unit, setup).orEmpty() else "",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
            )
            Button(
                onClick = { parsed?.let { (v, r, p) -> onSubmit(v, unit, r, p) } },
                enabled = parsed != null,
            ) {
                Icon(Icons.Filled.Check, contentDescription = null)
                Text("記錄這組", modifier = Modifier.padding(start = 4.dp))
            }
        }
    }
}

/** The weight / plates / level field; weights carry a kg⇄lb toggle. */
@Composable
private fun LoadField(
    value: String,
    onValueChange: (String) -> Unit,
    mode: LoadMode,
    unit: WeightUnit,
    onToggleUnit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (mode == LoadMode.LEVEL) {
        NumberField(value, onValueChange, "Lv", KeyboardType.Number, modifier)
        return
    }
    NumberField(
        value = value,
        onValueChange = onValueChange,
        label = if (mode == LoadMode.PLATES) "每邊" else "重量",
        keyboardType = KeyboardType.Decimal,
        modifier = modifier,
        trailing = {
            TextButton(onClick = onToggleUnit, contentPadding = PaddingValues(horizontal = 4.dp)) {
                Text(unit.label, fontWeight = FontWeight.SemiBold)
            }
        },
    )
}

@Composable
private fun NumberField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    keyboardType: KeyboardType,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { new -> if (new.all { it.isDigit() || it == '.' } && new.length <= 6) onValueChange(new) },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        trailingIcon = trailing,
        modifier = modifier,
    )
}

@Composable
fun EditSetDialog(
    set: LoggedSet,
    maxLevel: Int?,
    onDismiss: () -> Unit,
    /** Value, unit, reps, RPE, warm-up. */
    onSave: (Double, WeightUnit, Int, Double?, Boolean) -> Unit,
    onDelete: () -> Unit,
) {
    val mode = set.load.mode
    var unit by rememberSaveable(set.id) { mutableStateOf(set.load.unit) }
    var value by rememberSaveable(set.id) { mutableStateOf(formatWeight(set.load.value)) }
    var reps by rememberSaveable(set.id) { mutableStateOf(set.reps.toString()) }
    var rpe by rememberSaveable(set.id) { mutableStateOf(set.rpe?.let(::formatRpe) ?: "") }
    var warmup by rememberSaveable(set.id) { mutableStateOf(set.isWarmup) }
    // Sets from before RPE was required can still be saved without one.
    val parsed = parseSet(value, reps, rpe, mode, maxLevel, rpeRequired = set.rpe != null)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("編輯這組") },
        text = {
            Column {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LoadField(
                        value = value,
                        onValueChange = { value = it },
                        mode = mode,
                        unit = unit,
                        onToggleUnit = {
                            value = convertInput(value, mode, unit, unit.other)
                            unit = unit.other
                        },
                        modifier = Modifier.weight(1.4f),
                    )
                    NumberField(reps, { reps = it }, "次", KeyboardType.Number, Modifier.weight(1f))
                    NumberField(rpe, { rpe = it }, "RPE", KeyboardType.Decimal, Modifier.weight(1f))
                }
                FilterChip(
                    selected = warmup,
                    onClick = { warmup = !warmup },
                    label = { Text("熱身組") },
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { parsed?.let { (v, r, p) -> onSave(v, unit, r, p, warmup) } }, enabled = parsed != null) {
                Text("儲存")
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onDelete) { Text("刪除", color = MaterialTheme.colorScheme.error) }
                TextButton(onClick = onDismiss) { Text("取消") }
            }
        },
    )
}
