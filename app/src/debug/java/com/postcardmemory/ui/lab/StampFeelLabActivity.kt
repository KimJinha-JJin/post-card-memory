package com.postcardmemory.ui.lab

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.flow.first
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.postcardmemory.R
import com.postcardmemory.ui.detail.inkpad.PressPhase
import com.postcardmemory.ui.detail.inkpad.InkLayerCache
import com.postcardmemory.ui.detail.inkpad.InkLook
import com.postcardmemory.ui.detail.inkpad.InkPadArt
import com.postcardmemory.ui.detail.inkpad.InkPadSpec
import com.postcardmemory.ui.detail.inkpad.InkStampArt
import com.postcardmemory.ui.detail.inkpad.InkpadGeo
import com.postcardmemory.ui.detail.inkpad.MINI_STAMP_SPEC
import com.postcardmemory.ui.detail.inkpad.InkpadStage
import com.postcardmemory.ui.detail.inkpad.PressCurve
import com.postcardmemory.ui.detail.inkpad.PressMotion
import com.postcardmemory.ui.detail.inkpad.PressTimeline
import com.postcardmemory.ui.detail.inkpad.drawInkpadBench
import com.postcardmemory.ui.detail.inkpad.inkpadPressPos
import kotlin.math.roundToInt

/**
 * 162일차 도장·인주 조작감 실험실. 디버그 빌드에만 있고(src/debug) 런처 아이콘이 없다.
 * 실행: adb shell am start -n com.postcardmemory/.ui.lab.StampFeelLabActivity
 *
 * Room·엽서 파일·설정을 읽거나 쓰지 않는다. 모든 조절값은 이 화면이 떠 있는 동안 메모리에만 있다.
 */
class StampFeelLabActivity : ComponentActivity() {
    private lateinit var haptics: StampFeelHaptics

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        haptics = StampFeelHaptics(this)
        setContent { MaterialTheme { StampFeelLabScreen(haptics) } }
    }

    override fun onPause() {
        super.onPause()
        haptics.cancel()
    }
}

private val STAMP_PATTERNS = listOf(R.drawable.seal_dog_paw, R.drawable.seal_heart, R.drawable.seal_star)
internal val STAMP_BENCH_POS = listOf(floatArrayOf(-62f, 4f), floatArrayOf(-33f, 4f), floatArrayOf(-4f, 4f))
internal val PAD_POS = floatArrayOf(36f, -4f)

private data class InkChoice(val name: String, val argb: Long)

private val INK_CHOICES =
    listOf(
        InkChoice("빨강", 0xFFB33A32),
        InkChoice("파스텔 분홍", 0xFFF2B8C3),
        InkChoice("파스텔 하늘", 0xFFB9D7EA),
        InkChoice("남색", 0xFF30415F),
        InkChoice("검정", 0xFF252525),
        InkChoice("저채도 세이지", 0xFF8C9A87),
        InkChoice("세피아", 0xFF704E38)
    )

private enum class LabTab(val label: String) { MOTION("모션"), HAPTIC("햅틱"), INK("인주·보기") }

private data class FireLog(val text: String)

// ---------------------------------------------------------------- 화면

@Composable
internal fun StampFeelLabScreen(haptics: StampFeelHaptics) {
    val session = remember { StampBenchSession(STAMP_PATTERNS.size) }
    val slots = remember { mutableStateListOf(LabConfig(), LabConfig()) }
    var activeSlot by remember { mutableIntStateOf(0) }
    var tab by remember { mutableStateOf(LabTab.MOTION) }
    var inkLook by remember { mutableStateOf(InkLook()) }
    var bigView by remember { mutableStateOf(false) }
    // 프레임 시각은 그리기 단계와 상태 줄에서만 읽는다(화면 전체를 매 프레임 다시 구성하지 않음)
    val nowState = remember { mutableFloatStateOf(0f) }
    val redraw = remember { mutableIntStateOf(0) }
    val wake = remember { mutableIntStateOf(0) }
    val actions = remember { ArrayDeque<(Float) -> Unit>() }
    val logs = remember { mutableStateListOf<FireLog>() }
    var frameStats by remember { mutableStateOf("") }
    var repeatLeft by remember { mutableIntStateOf(0) }
    var message by remember { mutableStateOf("작업대의 도장을 눌러 골라 봐.") }

    val fBody = ImageBitmap.imageResource(R.drawable.stamp_lab_f_body)
    val padBody = ImageBitmap.imageResource(R.drawable.stamp_lab_p1_body)
    val inkShade = ImageBitmap.imageResource(R.drawable.stamp_lab_p1_ink_shade)
    val inkGloss = ImageBitmap.imageResource(R.drawable.stamp_lab_p1_ink_gloss)
    val patterns = STAMP_PATTERNS.map { ImageBitmap.imageResource(it) }
    val inkLayerCache = remember(inkShade, inkGloss) { InkLayerCache(inkShade, inkGloss) }

    val config = slots[activeSlot]
    fun update(c: LabConfig) {
        slots[activeSlot] = c
    }

    /** 누름·선택은 다음 프레임 시각으로 실행한다 — 화면·햅틱·상태가 같은 시계를 쓰게. */
    fun act(block: (Float) -> Unit) {
        actions.addLast(block)
        wake.intValue++
    }

    DisposableEffect(Unit) { onDispose { haptics.cancel() } }

    // 프레임 루프: 움직이는 동안만 돈다. 상태 전이 + 햅틱을 "접촉이 처음 그려지는 프레임"에서 호출
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        var firedForPress = -1
        var nextGroup = 0
        var groups: List<List<HapticPulse>> = emptyList()
        var lastFrame = start
        var deltas = mutableListOf<Float>()
        var readySince = -1f
        var pressSlot = "A"
        while (true) {
            var idle = false
            withFrameNanos { frame ->
                val t = (frame - start) / 1_000_000f
                nowState.floatValue = t
                while (actions.isNotEmpty()) actions.removeFirst()(t)
                if (session.update(t)) {
                    redraw.intValue++
                    if (session.state != BenchState.PRESSING && deltas.isNotEmpty()) {
                        frameStats = "지난 누르기 프레임 간격: 평균 ${"%.1f".format(deltas.average())}ms · " +
                            "최대 ${"%.1f".format(deltas.max())}ms · ${deltas.size}프레임"
                        deltas = mutableListOf()
                    }
                }
                if (session.state == BenchState.PRESSING) {
                    if (firedForPress != session.pressCount) {
                        firedForPress = session.pressCount
                        val cfg = session.pressConfig ?: LabConfig()
                        pressSlot = if (cfg == slots[1] && cfg != slots[0]) "B" else if (cfg == slots[0]) "A" else "?"
                        groups = hapticGroups(hapticPlan(session.pressTimeline!!, cfg.haptic))
                        nextGroup = 0
                        deltas = mutableListOf()
                        logs.clear()
                        logs += FireLog("${session.pressCount}번째 · $pressSlot 설정 · 햅틱 ${cfg.haptic.variant.label}")
                    } else {
                        deltas += (frame - lastFrame) / 1_000_000f
                    }
                    val local = t - session.pressStartMs
                    while (nextGroup < groups.size && local >= groups[nextGroup].first().atMs) {
                        val g = groups[nextGroup]
                        val cfg = session.pressConfig ?: LabConfig()
                        val before = System.nanoTime()
                        val r = haptics.play(g, cfg.haptic)
                        val callDelay = (before - frame) / 1_000_000f
                        val callText = if (callDelay in 0f..100f) "프레임 뒤 호출 ${"%.1f".format(callDelay)}ms" else "프레임 뒤 호출 측정 불가(시계 다름)"
                        val events = g.map { it.event }.distinct().joinToString("+") { e ->
                            val n = g.count { it.event == e }
                            if (n > 1) "${e.label}×$n" else e.label
                        }
                        logs +=
                            FireLog(
                                "$events: 계획 ${g.first().atMs.roundToInt()}ms · 그린 프레임 ${local.roundToInt()}ms · " +
                                    "$callText\n  → ${r.method}${if (r.note.isNotEmpty()) " · ${r.note}" else ""}"
                            )
                        nextGroup++
                    }
                }
                if (session.state == BenchState.READY && repeatLeft > 0) {
                    if (readySince < 0f) readySince = t
                    if (t - readySince > 450f) {
                        readySince = -1f
                        repeatLeft--
                        session.repeatPress(t, slots[activeSlot])
                    }
                } else {
                    readySince = -1f
                }
                lastFrame = frame
                val recovering =
                    session.state == BenchState.READY &&
                        (session.pressTimeline?.let { t - session.pressStartMs < it.totalMs + 100f } ?: false)
                idle = !session.busy && !recovering && repeatLeft == 0 && actions.isEmpty()
            }
            if (idle) {
                redraw.intValue++
                val seen = wake.intValue
                snapshotFlow { wake.intValue }.first { it != seen }
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().background(Color(0xFFF4ECDE))
    ) {
        // 작업대 무대: 조절 영역과 분리된 고정 높이라 움직임이 잘리지 않는다
        val density = LocalDensity.current
        val dpPerMm = if (bigView) 3.5f else 2f
        val stageHeightDp = (if (bigView) 66f else 72f) * dpPerMm + 24f
        Box(
            modifier = Modifier.fillMaxWidth().height(stageHeightDp.dp)
        ) {
            val pxPerMm = with(density) { dpPerMm.dp.toPx() }
            Canvas(
                modifier =
                    Modifier.fillMaxSize().pointerInput(bigView) {
                        detectTapGestures { pos ->
                            val stage = StageLayout(size.width.toFloat(), size.height.toFloat(), pxPerMm, bigView)
                            val hit = stage.hitStamp(pos, session)
                            when {
                                hit != null -> act { now ->
                                    val r = session.tapStamp(hit, now, slots[activeSlot])
                                    message =
                                        when (r) {
                                            TapResult.STARTED -> "도장을 들어 인주로 옮기는 중"
                                            TapResult.IGNORED_BUSY -> "움직이는 중이라 무시했어(연타 방지)"
                                            TapResult.IGNORED_SAME -> "이미 든 도장이야. 인주통을 누르면 다시 눌러."
                                        }
                                }
                                stage.hitPad(pos) -> act { now ->
                                    val r = session.repeatPress(now, slots[activeSlot])
                                    if (r == TapResult.IGNORED_BUSY) message = "움직이는 중이라 무시했어"
                                }
                            }
                        }
                    }
            ) {
                redraw.intValue
                val stage = StageLayout(size.width, size.height, pxPerMm, bigView)
                val inkLayer = inkLayerCache.get(session.inkArgb, inkLook)
                drawStage(stage, session, nowState.floatValue, fBody, padBody, inkLayer, patterns, Color(session.inkArgb))
            }
            StageStatus(session, nowState, Modifier.align(Alignment.TopStart).padding(10.dp))
        }

        // 상태 + 실행 단추(조절 탭과 분리)
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
            Text(message, fontSize = 12.sp, color = Color(0xFF6B5A47))
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                LabButton("A로 누르기", selected = activeSlot == 0) {
                    activeSlot = 0
                    act { now -> if (session.repeatPress(now, slots[0]) == TapResult.IGNORED_SAME) message = "먼저 도장을 골라 인주 위로 올려 줘." }
                }
                LabButton("B로 누르기", selected = activeSlot == 1) {
                    activeSlot = 1
                    act { now -> if (session.repeatPress(now, slots[1]) == TapResult.IGNORED_SAME) message = "먼저 도장을 골라 인주 위로 올려 줘." }
                }
                LabButton("같은 설정 5회 연속") {
                    act { now ->
                        if (session.state == BenchState.READY) {
                            repeatLeft = 4
                            session.repeatPress(now, slots[activeSlot])
                        } else {
                            message = "인주 위에 도장이 있을 때 쓸 수 있어."
                        }
                    }
                }
                LabButton("작업대로") { act { now -> session.putBack(now) } }
            }
            Text(
                text = "A: ${slots[0].motion.summary()}\n   ${slots[0].haptic.summary()}\n" +
                    "B: ${slots[1].motion.summary()}\n   ${slots[1].haptic.summary()}",
                fontSize = 10.sp,
                lineHeight = 13.sp,
                color = Color(0xFF4A3B2C),
                modifier = Modifier.padding(top = 6.dp)
            )
            Column(
                modifier =
                    Modifier.fillMaxWidth().padding(top = 6.dp).background(Color(0xFFEDE3D2), RoundedCornerShape(4.dp)).padding(8.dp)
            ) {
                Text("최근 실행 기록(호출 시각 기준 — 실제 떨림 시각은 앱에서 측정 불가)", fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                if (logs.isEmpty()) Text("아직 없음", fontSize = 10.sp)
                logs.takeLast(6).forEach { Text(it.text, fontSize = 10.sp, lineHeight = 13.sp) }
                if (frameStats.isNotEmpty()) Text(frameStats, fontSize = 10.sp)
            }
            Row(
                modifier = Modifier.padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("편집 중:", fontSize = 12.sp, modifier = Modifier.align(Alignment.CenterVertically))
                LabButton("A", selected = activeSlot == 0) { activeSlot = 0 }
                LabButton("B", selected = activeSlot == 1) { activeSlot = 1 }
                LabTab.entries.forEach { t -> LabButton(t.label, selected = tab == t) { tab = t } }
            }
        }

        // 조절 영역(스크롤)
        Column(
            modifier = Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(12.dp)
        ) {
            when (tab) {
                LabTab.MOTION -> MotionControls(config.motion, onChange = { update(config.copy(motion = it)) }, onCopy = {
                    val other = 1 - activeSlot
                    slots[other] = slots[other].copy(motion = config.motion)
                    message = "모션을 ${if (other == 0) "A" else "B"}에 복사했어(햅틱은 그대로)."
                })
                LabTab.HAPTIC -> HapticControls(config.haptic, haptics, onChange = { update(config.copy(haptic = it)) }, onCopy = {
                    val other = 1 - activeSlot
                    slots[other] = slots[other].copy(haptic = config.haptic)
                    message = "햅틱을 ${if (other == 0) "A" else "B"}에 복사했어(모션은 그대로)."
                })
                LabTab.INK -> InkControls(
                    session = session,
                    look = inkLook,
                    bigView = bigView,
                    onLook = { inkLook = it },
                    onBigView = { bigView = it },
                    onInk = { argb ->
                        val applied = session.setInk(argb)
                        message = if (applied) "인주색을 바꿨어." else "움직임이 끝나면 바꿀게."
                        redraw.intValue++
                    }
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun StageStatus(session: StampBenchSession, nowState: androidx.compose.runtime.MutableFloatState, modifier: Modifier) {
    val now = nowState.floatValue
    Text(
        text = "${session.state.label}${pressPhaseText(session, now)}",
        modifier = modifier,
        fontSize = 12.sp,
        color = Color(0xFF4A3B2C)
    )
}

private fun pressPhaseText(session: StampBenchSession, nowMs: Float): String {
    val tl = session.pressTimeline ?: return ""
    if (session.state != BenchState.PRESSING && session.state != BenchState.READY) return ""
    val local = nowMs - session.pressStartMs
    if (local > tl.totalMs + 200f) return ""
    val phase = tl.poseAt(local).phase
    if (phase == PressPhase.DONE) return ""
    return " · ${phase.label}"
}

// ---------------------------------------------------------------- 조절 UI

@Composable
private fun MotionControls(m: PressMotion, onChange: (PressMotion) -> Unit, onCopy: () -> Unit) {
    LabSlider("하강(인주에 닿기까지)", m.descentMs, PressMotion.MIN_DESCENT_MS, PressMotion.MAX_DESCENT_MS, 5, "ms") { onChange(m.copy(descentMs = it)) }
    LabSlider("최대 깊이 도달", m.reachMs, PressMotion.MIN_REACH_MS, PressMotion.MAX_REACH_MS, 10, "ms") { onChange(m.copy(reachMs = it)) }
    LabSlider("최대 깊이 유지", m.holdMs, 0, PressMotion.MAX_HOLD_MS, 10, "ms") { onChange(m.copy(holdMs = it)) }
    LabSlider("압착 깊이", m.depthPct, 0, 100, 1, "%") { onChange(m.copy(depthPct = it)) }
    LabSlider("상승", m.riseMs, PressMotion.MIN_RISE_MS, PressMotion.MAX_RISE_MS, 5, "ms") { onChange(m.copy(riseMs = it)) }
    LabSlider("인주 표면 복원", m.recoverMs, 0, PressMotion.MAX_RECOVER_MS, 10, "ms") { onChange(m.copy(recoverMs = it)) }
    LabSlider("분리 점착", m.stickPct, 0, 100, 1, "%") { onChange(m.copy(stickPct = it)) }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        PressCurve.entries.forEach { c -> LabButton(c.label, selected = m.curve == c) { onChange(m.copy(curve = c)) } }
    }
    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        LabButton("모션 기본값(H4)") { onChange(PressMotion()) }
        LabButton("이 모션을 다른 칸에 복사") { onCopy() }
    }
}

@Composable
private fun HapticControls(h: HapticSettings, haptics: StampFeelHaptics, onChange: (HapticSettings) -> Unit, onCopy: () -> Unit) {
    Text(haptics.capabilitySummary(), fontSize = 10.sp, lineHeight = 13.sp, color = Color(0xFF4A3B2C))
    Spacer(Modifier.height(6.dp))
    Text("시안", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        HapticVariant.entries.forEach { v -> LabButton(v.label, selected = h.variant == v) { onChange(h.copy(variant = v)) } }
    }
    Text(h.variant.note, fontSize = 10.sp, color = Color(0xFF6B5A47))
    LabSlider("세기", h.intensityPct, 0, 100, 1, "%") { onChange(h.copy(intensityPct = it)) }
    Text("접촉 프리미티브", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(HapticPrimitive.LOW_TICK, HapticPrimitive.TICK, HapticPrimitive.CLICK, HapticPrimitive.THUD).forEach { p ->
            LabButton(p.label + if (haptics.isSupported(p)) "" else "(미지원)", selected = h.contactPrimitive == p) { onChange(h.copy(contactPrimitive = p)) }
        }
    }
    Text("압착 질감(V2·V4)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        PressTexture.entries.forEach { t -> LabButton(t.label, selected = h.texture == t) { onChange(h.copy(texture = t)) } }
    }
    if (h.texture == PressTexture.TICKS) LabSlider("틱 개수", h.pressTicks, 1, 12, 1, "개") { onChange(h.copy(pressTicks = it)) }
    Text("방식", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        HapticMode.entries.forEach { m -> LabButton(m.label, selected = h.mode == m) { onChange(h.copy(mode = m)) } }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 6.dp)) {
        LabButton("TOUCH 용도(시스템 설정 따름)", selected = h.touchUsage) { onChange(h.copy(touchUsage = true)) }
        LabButton("용도 지정 없음(기존 앱 방식)", selected = !h.touchUsage) { onChange(h.copy(touchUsage = false)) }
    }
    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        LabButton("햅틱 기본값") { onChange(HapticSettings()) }
        LabButton("이 햅틱을 다른 칸에 복사") { onCopy() }
    }
}

@Composable
private fun InkControls(
    session: StampBenchSession,
    look: InkLook,
    bigView: Boolean,
    onLook: (InkLook) -> Unit,
    onBigView: (Boolean) -> Unit,
    onInk: (Long) -> Unit
) {
    Text("인주색(원본 ARGB 그대로 칠함)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        INK_CHOICES.forEach { c ->
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { onInk(c.argb) }) {
                Box(
                    Modifier.size(30.dp).background(Color(c.argb), CircleShape)
                        .border(if (session.inkArgb == c.argb) 2.dp else 1.dp, Color(0xFF4A3B2C), CircleShape)
                )
                Text(c.name, fontSize = 9.sp)
            }
        }
    }
    session.pendingInkArgb?.let { Text("대기 중인 색: #%08X".format(it), fontSize = 10.sp) }
    LabSlider("인주 요철 세기(A3 110% 기준)", look.strengthPct, 0, 150, 1, "%") { onLook(look.copy(strengthPct = it)) }
    LabSlider("광택", look.glossPct, 0, 100, 1, "%") { onLook(look.copy(glossPct = it)) }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        LabButton("어두운 색 요철 보정 켬", selected = look.darkLift) { onLook(look.copy(darkLift = true)) }
        LabButton("끔", selected = !look.darkLift) { onLook(look.copy(darkLift = false)) }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 6.dp)) {
        LabButton("패널 크기(2dp/mm)", selected = !bigView) { onBigView(false) }
        LabButton("크게(3.5dp/mm, 인주통 중심)", selected = bigView) { onBigView(true) }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 6.dp)) {
        LabButton("인주 기본값") { onLook(InkLook()) }
    }
}

@Composable
private fun LabSlider(label: String, value: Int, min: Int, max: Int, step: Int, unit: String, onChange: (Int) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text("$label  $value$unit", fontSize = 12.sp, color = Color(0xFF3A2E22))
        Slider(
            value = value.toFloat(),
            onValueChange = { v -> onChange(((v / step).roundToInt() * step).coerceIn(min, max)) },
            valueRange = min.toFloat()..max.toFloat(),
            modifier = Modifier.height(28.dp)
        )
    }
}

@Composable
private fun LabButton(text: String, selected: Boolean = false, onClick: () -> Unit) {
    Box(
        modifier =
            Modifier
                .background(if (selected) Color(0xFF3A2E22) else Color(0xFFFFFAF0), RoundedCornerShape(4.dp))
                .border(1.dp, Color(0xFF8A7760), RoundedCornerShape(4.dp))
                .clickable { onClick() }
                .padding(horizontal = 10.dp, vertical = 7.dp)
    ) {
        Text(text, fontSize = 12.sp, color = if (selected) Color(0xFFFFFAF0) else Color(0xFF3A2E22))
    }
}

// ---------------------------------------------------------------- 무대 계산·그리기

internal class StageLayout(width: Float, height: Float, pxPerMm: Float, big: Boolean) :
    InkpadStage(
        width,
        height,
        pxPerMm,
        if (big) floatArrayOf(PAD_POS[0] - 6f, 12f, PAD_POS[1]) else floatArrayOf(-12f, 8f, 0f),
        PAD_POS
    ) {
    fun hitStamp(pos: Offset, session: StampBenchSession): Int? {
        STAMP_BENCH_POS.forEachIndexed { i, p ->
            if (session.activeStamp == i) return@forEachIndexed
            val r = stampBounds(p)
            if (pos.x in r.left - 8f..r.right + 8f && pos.y in r.top - 8f..r.bottom + 8f) return i
        }
        return null
    }

    fun hitPad(pos: Offset): Boolean {
        val c = project(PAD_POS[0], InkpadGeo.INK_TOP_MM, PAD_POS[1])
        return (pos - c).getDistance() < 22f * pxPerMm
    }
}

/** 162일차 조작감 QA 때의 경로(정식 앱은 먼저 들어 올린 뒤 옮긴다). 작업대 자리 → 인주 위 떠 있는 자리로 들어 올려 옮기는 호(0..1). */
private fun labTravelPos(bench: FloatArray, padPos: FloatArray, fraction: Float): FloatArray {
    val hover = InkpadGeo.INK_TOP_MM + com.postcardmemory.ui.detail.inkpad.PressTimeline.HOVER_MM
    val e = com.postcardmemory.ui.detail.inkpad.cosineEase(fraction)
    val arc = 9f * kotlin.math.sin(kotlin.math.PI * e).toFloat()
    return floatArrayOf(
        bench[0] + (padPos[0] - bench[0]) * e,
        hover * e + arc,
        bench[1] + (padPos[1] - bench[1]) * e
    )
}

private fun stampWorldPos(i: Int, session: StampBenchSession, nowMs: Float): FloatArray {
    val bench = STAMP_BENCH_POS[i]
    if (session.activeStamp != i) return floatArrayOf(bench[0], 0f, bench[1])
    val elapsed = nowMs - session.stateStartMs
    return when (session.state) {
        BenchState.TRAVEL -> labTravelPos(bench, PAD_POS, elapsed / StampBenchSession.TRAVEL_MS)
        BenchState.RETURNING -> labTravelPos(bench, PAD_POS, 1f - elapsed / StampBenchSession.RETURN_MS)
        BenchState.PRESSING -> inkpadPressPos(PAD_POS, session.pressTimeline!!.poseAt(nowMs - session.pressStartMs))
        BenchState.READY -> inkpadPressPos(PAD_POS, null)
        BenchState.RESTING -> floatArrayOf(bench[0], 0f, bench[1])
    }
}

internal fun DrawScope.drawStage(
    stage: StageLayout,
    session: StampBenchSession,
    nowMs: Float,
    fBody: ImageBitmap,
    padBody: ImageBitmap,
    inkLayer: ImageBitmap,
    patterns: List<ImageBitmap>,
    ink: Color
) {
    val pose =
        if (session.state == BenchState.PRESSING || session.state == BenchState.READY) {
            session.pressTimeline?.poseAt(nowMs - session.pressStartMs)
        } else {
            null
        }
    val active = session.activeStamp
    drawInkpadBench(
        stage,
        patterns.map { InkStampArt(MINI_STAMP_SPEC, fBody, it) },
        STAMP_BENCH_POS,
        active,
        active?.let { stampWorldPos(it, session, nowMs) },
        pose,
        InkPadArt(InkPadSpec.P1, padBody, inkLayer),
        ink
    )
}
