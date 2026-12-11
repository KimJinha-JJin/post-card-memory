package com.postcardmemory.ui.detail

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.compose.material3.TextField
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.CustomAccessibilityAction
import com.postcardmemory.utils.*
import kotlinx.coroutines.*

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.postcardmemory.ui.components.DecorationPresetTile
import com.postcardmemory.ui.components.EditorActionDivider
import com.postcardmemory.ui.components.EditorFlatPresetTile
import com.postcardmemory.ui.components.EditorQuietHint
import com.postcardmemory.ui.components.EditorSlider
import com.postcardmemory.ui.components.EditorTextAction
import com.postcardmemory.ui.components.EditorUndoRedoButtons
import com.postcardmemory.ui.components.MaskingTapeContent
import com.postcardmemory.ui.components.PostcardCustomColorPicker
import com.postcardmemory.ui.theme.BrutalBlack
import com.postcardmemory.ui.theme.GalleryDangerRed
import com.postcardmemory.ui.theme.GraphiteAccent
import com.postcardmemory.ui.theme.InkPrimary
import com.postcardmemory.ui.theme.PaperDivider
import com.postcardmemory.ui.theme.PaperSurface
import com.postcardmemory.ui.theme.SunsetGold
import kotlin.math.roundToInt

/**
 * 마스킹테이프 탭의 생성 방식(기본 디자인/커스텀/사진) 선택은 54일차부터
 * 스티커 탭의 사진/텍스트/라벨 선택과 같은 문법을 쓴다 — 패널 내부의
 * 서랍(구 isAddPanelExpanded/isCustomEditorExpanded)이 아니라, 호출부
 * (DetailScreen.kt)가 고정 하단 영역에서 [EditorSubcategoryNavBar]로
 * 선택하고 그 결과만 [creationTabIndex]로 받는다. 같은 이유로 가장자리
 * 모양·길이·굵기·회전 Property는 이 패널에 항상 펼쳐두지 않고 [편집] 액션이
 * 여는 [MaskingTapeEditDialog]의 local draft로 옮겼다 — 라벨 스티커
 * 편집(LabelStickerEditDialog)과 동일한 "저장 시점에만 실제 객체에 반영"
 * 구조라, Undo도 저장 1회당 1단계로 남는다.
 */
@Composable
internal fun MaskingTapePickerPanel(
    photoMaskingTapes: List<MaskingTapeItem>,
    selectedMaskingTapeId: String?,
    workspace: TapeWorkspaceInteraction,
    active: Boolean,
    onSelectMaskingTape: (String) -> Unit,
    postcardId: Long,
    onUseDraft: (MaskingTapeItem) -> Unit,
    onDeleteMaskingTape: (String) -> Unit,
    onDuplicateMaskingTape: (String) -> Unit,
    onEditMaskingTapeProperties: (
        id: String,
        edgeStyle: MaskingTapeEdgeStyle,
        lengthScale: Float,
        thicknessScale: Float,
        rotationDegrees: Float
    ) -> Unit,
    onUndoMaskingTape: () -> Unit,
    onRedoMaskingTape: () -> Unit,
    canUndoMaskingTape: Boolean,
    canRedoMaskingTape: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    isPlaceAiming: Boolean = false,
    /** 조준 중인 새 테이프(각도는 조준 각도). 편집창이 이 값에서 시작한다. */
    placeAimTape: MaskingTapeItem? = null,
    onPlaceMaskingTape: () -> Unit = {},
    onCancelPlaceAim: () -> Unit = {},
    onEditPlaceAim: (
        edgeStyle: MaskingTapeEdgeStyle,
        lengthScale: Float,
        thicknessScale: Float,
        rotationDegrees: Float
    ) -> Unit = { _, _, _, _ -> }
) {
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    val currentActive by rememberUpdatedState(active && enabled)
    val currentUse by rememberUpdatedState(onUseDraft)
    val currentPostcardId by rememberUpdatedState(postcardId)
    val creation=remember(postcardId){TapePhotoCreation(context.applicationContext)}
    var snapshot by remember {mutableStateOf(TapeStashSnapshot(emptyList(),true))}
    var dialog by remember {mutableStateOf<String?>(null)}
    var draft by remember {mutableStateOf<MaskingTapeItem?>(null)}
    var nameValue by remember {mutableStateOf(TextFieldValue())}
    var namePrevious by remember {mutableStateOf("")}
    var aimEditOrigin by remember {mutableStateOf<String?>(null)}
    var error by remember {mutableStateOf<String?>(null)}
    var arrangeOriginal by remember {mutableStateOf(emptyList<String>())}
    var arrangeOrder by remember {mutableStateOf(emptyList<String>())}
    // 길게 눌러 옮긴 순서를 저장하는 동안에도 그 순서를 보여준다(저장 전 원래 순서로 깜빡이지 않게).
    var liftOrderSaving by remember {mutableStateOf(false)}
    val selectedTape=photoMaskingTapes.find {it.id==selectedMaskingTapeId}
    val selectedStored=snapshot.entries.find {it.id==workspace.selectedKey}
    val paper=remember(context){android.graphics.BitmapFactory.decodeResource(context.resources,com.postcardmemory.R.drawable.gallery_paper_tile)}
    val presets=remember {presetMaskingTapeStyles.map {TapeRollDesign.from(MaskingTapeItem(style=it))}}
    val ordered=if(workspace.arranging || workspace.lift!=null || liftOrderSaving)arrangeOrder.mapNotNull {id->snapshot.entries.find {it.id==id}} else snapshot.entries
    val mineDesigns=ordered.map {entry->key(entry.id){rememberTapeRoll(entry.asTape(context.filesDir),entry.name)}}
    fun abandon(){creation.clear();draft=null;dialog=null}
    fun operation(block:suspend ()->Unit){
        if(workspace.busy)return
        workspace.busy=true
        scope.launch {try{block()}catch(e:CancellationException){throw e}catch(_:Exception){error="저장하지 못했어. 기존 내용은 그대로야."}finally{workspace.busy=false}}
    }
    fun use(tape:MaskingTapeItem){
        val token=workspace.generation
        operation {
            if(useTapeWithIndependentPhoto(context,postcardId,tape,{currentActive && currentPostcardId==postcardId && token==workspace.generation},currentUse)){
                abandon();workspace.clearSelection()
            }
        }
    }
    /** 평소 상자에서 길게 눌러 띄우기 시작. 저장 중·읽기 전용·다른 모드면 띄우지 않는다. */
    fun startLift(key:String):Boolean {
        if(workspace.busy || workspace.arranging || liftOrderSaving || !snapshot.writable || snapshot.entries.none {it.id==key})return false
        arrangeOriginal=snapshot.entries.map {it.id};arrangeOrder=arrangeOriginal;workspace.clearSelection()
        return true
    }
    /** 손을 떼면 바뀐 순서를 바로 원자 저장. 실패·취소면 원래 순서로 돌아간다. */
    fun endLift(commit:Boolean){
        if(!commit || arrangeOrder==arrangeOriginal){arrangeOrder=emptyList();return}
        if(workspace.busy){arrangeOrder=emptyList();error="순서를 저장하지 못했어. 기존 순서를 유지했어.";return}
        liftOrderSaving=true
        val expected=arrangeOriginal;val order=arrangeOrder
        operation {
            try {
                val ok=withContext(Dispatchers.IO){MaskingTapeStashStorage.reorder(context.filesDir,expected,order)}
                snapshot=withContext(Dispatchers.IO){MaskingTapeStashStorage.read(context.filesDir)}
                if(!ok)error="순서를 저장하지 못했어. 기존 순서를 유지했어."
            } finally {liftOrderSaving=false;arrangeOrder=emptyList()}
        }
    }
    fun openName(previous:String,mode:String){namePrevious=previous;nameValue=TextFieldValue(previous);dialog=mode}
    LaunchedEffect(placeAimTape?.id){aimEditOrigin=if(placeAimTape!=null)"initial" else null}
    LaunchedEffect(active){if(active) snapshot=withContext(Dispatchers.IO){MaskingTapeStashStorage.read(context.filesDir)} else {workspace.invalidate();abandon();aimEditOrigin=null}}
    DisposableEffect(creation){onDispose{creation.clear();workspace.invalidate()}}
    BackHandler(enabled=workspace.arranging && !workspace.busy){workspace.arranging=false;arrangeOrder=emptyList()}
    LaunchedEffect(workspace.command){
        val command=workspace.command;workspace.command=null
        when(command){
            "create"-> {creation.clear();draft=null;dialog="create"}
            "use"-> if(workspace.selectedBox==0){presetMaskingTapeStyles.find {it.name==workspace.selectedKey}?.let {use(MaskingTapeItem(style=it))}}else selectedStored?.let {use(it.asTape(context.filesDir))}
            "rename"->selectedStored?.let {openName(it.name,"rename")}
            "delete"->if(selectedStored!=null)dialog="delete"
            "arrange"->{arrangeOriginal=snapshot.entries.map {it.id};arrangeOrder=arrangeOriginal;workspace.arranging=true}
            "arrange-cancel"->{workspace.arranging=false;arrangeOrder=emptyList()}
            "arrange-save"->operation {
                val ok=withContext(Dispatchers.IO){MaskingTapeStashStorage.reorder(context.filesDir,arrangeOriginal,arrangeOrder)}
                snapshot=withContext(Dispatchers.IO){MaskingTapeStashStorage.read(context.filesDir)}
                workspace.arranging=false;arrangeOrder=emptyList()
                if(!ok)error="순서를 저장하지 못했어. 기존 순서를 유지했어."
            }
        }
    }
    val pickerToken=remember {longArrayOf(0L)}
    val photoPicker=rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()){uri->
        workspace.pickingPhoto=false
        if(uri!=null && currentActive && pickerToken[0]==workspace.generation.toLong()){
            val token=workspace.generation
            operation {val made=creation.import(uri);if(currentActive && token==workspace.generation){draft=made;dialog="done"}else creation.clear()}
        }
    }
    val selectModifier=Modifier.semantics {customActions=listOf(CustomAccessibilityAction("붙인 테이프 선택"){dialog="placed-list";true})}
    Column(modifier.then(selectModifier)) {
        // 156일차 A3: 안내문을 실행취소 줄 왼쪽에 둔다(낙서 탭 DoodlePanel과 같은 문법). 줄 높이는
        // 실행취소 터치 칸 48dp 그대로이고, 안내문이 길거나 글꼴이 크면 줄바꿈되며 줄이 늘어난다.
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy((-4).dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically
        ) {
            EditorQuietHint(
                text = when {
                    isPlaceAiming -> "엽서를 눌러 자리를 고르고, 길이·각도는 편집에서 바꿔봐."
                    workspace.arranging -> "옮겨서 순서를 바꾸고 완료를 눌러줘"
                    else -> "좌우로 고르고, 아래로 당겨 써봐"
                },
                modifier = Modifier.weight(1f)
            )
            EditorUndoRedoButtons(canUndoMaskingTape,canRedoMaskingTape,onUndoMaskingTape,onRedoMaskingTape,enabled && !isPlaceAiming,"실행 취소","다시 실행")
        }
        if(error!=null){EditorQuietHint(error!!);TextButton(onClick={error=null}){Text("닫기")}}
        if(!snapshot.writable)EditorQuietHint("보관 목록을 읽지 못했어. 기존 자료를 보호하려고 변경을 멈췄어.")
        if(isPlaceAiming){
            Spacer(Modifier.height(8.dp))
            Row {EditorTextAction("취소",onCancelPlaceAim,enabled);EditorActionDivider();EditorTextAction("편집",{aimEditOrigin="reopened"},enabled);EditorActionDivider();EditorTextAction("붙이기",onPlaceMaskingTape,enabled)}
        } else {
            if(selectedTape!=null)Row {
                EditorTextAction("편집",{dialog="placed-edit"},enabled);EditorActionDivider();EditorTextAction("복제",{onDuplicateMaskingTape(selectedTape.id)},enabled);EditorActionDivider();EditorTextAction("삭제",{onDeleteMaskingTape(selectedTape.id)},enabled,contentColor=GalleryDangerRed)
            }
            // 156일차: 상자 위·사이 간격 10→6dp(이 두 곳에만 적용).
            Spacer(Modifier.height(6.dp))
            InteractiveTapeBox(0,presets,presetMaskingTapeStyles.map {it.name},workspace,enabled && active && !workspace.arranging,paper,{i->use(MaskingTapeItem(style=presetMaskingTapeStyles[i]))})
            Spacer(Modifier.height(6.dp))
            InteractiveTapeBox(1,mineDesigns,ordered.map {it.id},workspace,enabled && active && snapshot.writable,paper,{i->ordered.getOrNull(i)?.let {use(it.asTape(context.filesDir))}},
                onReorder={id,to->arrangeOrder=movedTapeOrder(arrangeOrder,id,to)},
                onLiftStart={key->startLift(key)},onLiftEnd={commit->endLift(commit)})
            Spacer(Modifier.height(80.dp))
        }
    }
    fun dismiss(){if(!workspace.busy){if(dialog=="stash-name")dialog="done" else if(dialog in listOf("create","custom","done","full"))abandon() else dialog=null}}
    if(dialog=="custom")MaskingTapeCustomCreateDialog(draft?.takeIf {it.style==MaskingTapeStyle.CUSTOM},!workspace.busy,{dismiss()}){base,pattern,kind->draft=(draft?:MaskingTapeItem(style=MaskingTapeStyle.CUSTOM)).copy(style=MaskingTapeStyle.CUSTOM,customBaseColorArgb=base,customPatternColorArgb=pattern,customPatternKind=kind);dialog="done"}
    if(dialog=="placed-edit" && selectedTape!=null)MaskingTapeEditDialog(selectedTape,enabled,{dialog=null}){edge,len,thick,rot->onEditMaskingTapeProperties(selectedTape.id,edge,len,thick,rot);dialog=null}
    if(aimEditOrigin!=null && placeAimTape!=null){val initial=aimEditOrigin=="initial"
        MaskingTapeEditDialog(placeAimTape,enabled,{aimEditOrigin=null;if(initial)onCancelPlaceAim()}){edge,len,thick,rot->onEditPlaceAim(edge,len,thick,rot);aimEditOrigin=null}
    }
    if(dialog in listOf("create","done","full","stash-name","rename","delete","placed-list")){
        val kind=dialog
        AlertDialog(onDismissRequest={dismiss()},shape=RectangleShape,containerColor=PaperSurface,
            title={Text(when(kind){"create"->"테이프 만들기";"done"->"테이프 완성";"full"->"상자가 가득 찼어";"stash-name"->"테이프 이름 짓기";"rename"->"이름 바꾸기";"delete"->"이 테이프를 상자에서 뺄까?";else->"붙인 테이프"})},
            text={Column(Modifier.verticalScroll(rememberScrollState())){
                val preview=if(kind in listOf("delete","rename"))selectedStored?.asTape(context.filesDir) else draft
                if(preview!=null)MaskingTapeContent(preview,Modifier.size(220.dp,40.dp))
                when(kind){
                    "create"->{TextButton(onClick={dialog="custom"},enabled=!workspace.busy){Text("직접 디자인")};TextButton(onClick={dialog=null;workspace.pickingPhoto=true;pickerToken[0]=workspace.generation.toLong();photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))},enabled=!workspace.busy){Text("사진으로 제작")}}
                    "done","full"->{if(kind=="full")Text("10개까지 담을 수 있어. 이번에만 쓸 수 있어.")
                        TextButton(onClick={draft?.let(::use)},enabled=!workspace.busy){Text("이번에만 쓰기")}
                        if(kind=="done")TextButton(onClick={if(snapshot.entries.size>=10)dialog="full" else openName("나만의 테이프","stash-name")},enabled=!workspace.busy && snapshot.writable){Text("상자에 담기")}
                        // 사진 테이프는 직접 디자인 초안이 없으므로 보이지 않는다.
                        if(kind=="done" && draft?.style==MaskingTapeStyle.CUSTOM)TextButton(onClick={dialog="custom"},enabled=!workspace.busy){Text("디자인 고치기")}}
                    "stash-name","rename"->{TextField(value=nameValue,onValueChange={nameValue=it},singleLine=true,shape=RectangleShape,label={Text("테이프 이름")});Text("${TapeNamePolicy.count(nameValue.text)} / 12")}
                    "delete"->{Text(selectedStored?.name.orEmpty());Text("엽서에 붙인 테이프는 그대로 남아 있어.")}
                    "placed-list"->photoMaskingTapes.asReversed().forEachIndexed {i,t->TextButton(onClick={if(selectedMaskingTapeId!=t.id)onSelectMaskingTape(t.id);dialog=null}){Text("${i+1}. ${t.style.label}")}}
                }
                if(error!=null)Text(error!!,color=GalleryDangerRed)
            }},
            dismissButton={TextButton(onClick={dismiss()},enabled=!workspace.busy){Text("취소")}},
            confirmButton={if(kind in listOf("stash-name","rename","delete"))TextButton(enabled=!workspace.busy && (kind=="delete" || (TapeNamePolicy.saved(nameValue.text,namePrevious)!=null)),onClick={
                nameValue=nameValue.copy(composition=null)
                val name=TapeNamePolicy.saved(nameValue.text,namePrevious)
                operation {
                    val result=withContext(Dispatchers.IO){when(kind){
                        "rename"->selectedStored?.let {MaskingTapeStashStorage.rename(context.filesDir,it.id,name!!)}==true
                        "delete"->selectedStored?.let {MaskingTapeStashStorage.remove(context.filesDir,it.id)}==true
                        else->{val d=draft!!;val design=StashedTape("",name!!,d.style,d.effectiveBaseColorArgb(),d.effectivePatternColorArgb(),d.effectivePatternKind(),d.style.alpha)
                            val photo=d.photoUri
                            when(MaskingTapeStashStorage.stash(context.filesDir,design,openPhoto=photo?.let {uri->{context.contentResolver.openInputStream(uri)}},readable=::isDecodableStashImage)){
                                is TapeStashResult.Saved->true
                                TapeStashResult.Full->false
                                TapeStashResult.Failed->false
                            }
                        }
                    }}
                    if(result){snapshot=withContext(Dispatchers.IO){MaskingTapeStashStorage.read(context.filesDir)};if(kind=="delete")workspace.clearSelection();if(kind=="stash-name")abandon() else dialog=null}
                    else error="저장하지 못했어. 입력과 기존 내용은 그대로야."
                }
            }){Text(if(kind=="delete")"삭제" else if(kind=="stash-name")"담기" else "저장")}})
    }
}

/**
 * 기본 디자인 탭의 `+ 추가`가 여는 생성창. 프리셋을 탭하는 것은 아직 선택일
 * 뿐이고(local draft), 실제 테이프는 `저장`을 눌러야 만들어진다 — 취소/Back/
 * 바깥 dismiss로 닫으면 아무것도 생성되지 않는다. 커스텀 생성창과 같은 골격을
 * 써서 두 생성 방식이 같은 문법으로 읽히게 한다. 프리셋 데이터·색상·모양은
 * 그대로 두고 고르는 자리만 옮긴 것이다.
 */
@Composable
private fun MaskingTapePresetCreateDialog(
    enabled: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (MaskingTapeStyle) -> Unit
) {
    var selectedStyleDraft by remember {
        mutableStateOf(presetMaskingTapeStyles.first())
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PaperSurface,
        titleContentColor = InkPrimary,
        textContentColor = InkPrimary,
        shape = RectangleShape,
        title = {
            Text(
                text = "기본 디자인으로 만들기",
                color = InkPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    MaskingTapeContent(
                        style = selectedStyleDraft,
                        modifier = Modifier.size(width = 160.dp, height = 40.dp)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "디자인",
                    color = BrutalBlack,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    presetMaskingTapeStyles.forEach { style ->
                        DecorationPresetTile(
                            onClick = { selectedStyleDraft = style },
                            enabled = enabled,
                            backgroundColor = Color.Transparent,
                            label = style.label,
                            selected = style == selectedStyleDraft
                        ) {
                            MaskingTapeContent(
                                style = style,
                                modifier = Modifier.size(width = 64.dp, height = 26.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(selectedStyleDraft) }
            ) {
                Text(
                    text = "저장",
                    color = SunsetGold,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = "취소",
                    color = BrutalBlack,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    )
}

/** 직접 디자인에서 고르는 두 색과 각 색 바의 정지점(배경 12색·낙서 9색 그대로). */
private enum class MaskingTapeCustomColorTarget(val label: String, val stops: List<Long>) {
    BASE("바탕색", BACKGROUND_GRADIENT_STOPS),
    PATTERN("무늬색", DOODLE_INK_GRADIENT_STOPS)
}

/**
 * 커스텀 탭의 `+ 추가`가 여는 생성창. 배경 커스텀 색상 편집
 * (PostcardCustomColorPicker)과 같은 방식으로 베이스·패턴 색상을 자유롭게
 * 고르고, 무늬 종류를 선택해 새 마스킹테이프를 만든다. 사용자에게 opacity
 * 조절은 제공하지 않는다(고정 alpha 정책 유지).
 *
 * 무늬·색상·색상 타깃은 전부 이 창 안의 local draft라, 여러 번 바꿔도 실제
 * 테이프는 생기지 않는다 — `다음`을 누르면 완성 창으로 넘어가고, 거기서 쓰거나 담는다. 원래 패널 안에
 * 인라인으로 펼쳐져 있던 편집기를 그대로 옮겨온 것이라 기능은 동일하고,
 * 자체 스크롤 높이 제한(구 CONTROLS_MAX_HEIGHT)만 Dialog 스크롤로 대체됐다.
 */
@Composable
private fun MaskingTapeCustomCreateDialog(
    /** `디자인 고치기`로 돌아왔을 때 이어서 고칠 초안. 처음 만들 때는 null. */
    initial: MaskingTapeItem?,
    enabled: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (
        baseColorArgb: Long,
        patternColorArgb: Long,
        patternKind: MaskingTapePatternKind
    ) -> Unit
) {
    var baseColorArgb by remember {
        mutableStateOf(initial?.effectiveBaseColorArgb() ?: MaskingTapeStyle.CUSTOM.baseColorArgb)
    }
    var patternColorArgb by remember {
        mutableStateOf(initial?.effectivePatternColorArgb() ?: MaskingTapeStyle.CUSTOM.patternColorArgb)
    }
    var patternKind by remember {
        mutableStateOf(initial?.effectivePatternKind() ?: MaskingTapePatternKind.DOT)
    }
    // 색 바를 끄는 동안만 미리보기에 쓰는 임시 색. 손을 떼면 확정되고, 끌기가 취소되면 버린다.
    var basePreviewArgb by remember { mutableStateOf<Long?>(null) }
    var patternPreviewArgb by remember { mutableStateOf<Long?>(null) }
    var pickerTarget by remember { mutableStateOf<MaskingTapeCustomColorTarget?>(null) }

    fun tape(base: Long, pattern: Long) =
        MaskingTapeItem(
            style = MaskingTapeStyle.CUSTOM,
            customBaseColorArgb = base,
            customPatternColorArgb = pattern,
            customPatternKind = patternKind
        )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PaperSurface,
        titleContentColor = InkPrimary,
        textContentColor = InkPrimary,
        shape = RectangleShape,
        title = {
            Text(
                text = "커스텀 마스킹테이프 만들기",
                color = InkPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column {
                // 미리보기는 스크롤 밖에 둬서 아래쪽 색을 고르는 동안에도 계속 보인다.
                MaskingTapeContent(
                    tape = tape(
                        basePreviewArgb ?: baseColorArgb,
                        patternPreviewArgb ?: patternColorArgb
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp)
                )

                Spacer(modifier = Modifier.height(16.dp))

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = "무늬",
                        color = BrutalBlack,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    MaskingTapeCheckGrid(
                        options = MaskingTapePatternKind.entries,
                        selected = patternKind,
                        label = ::maskingTapePatternKindLabel,
                        enabled = enabled,
                        onSelect = { kind -> patternKind = kind }
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    MaskingTapeColorSection(
                        target = MaskingTapeCustomColorTarget.BASE,
                        colorArgb = basePreviewArgb ?: baseColorArgb,
                        enabled = enabled,
                        onPreview = { basePreviewArgb = it },
                        onCommit = { baseColorArgb = it; basePreviewArgb = null },
                        onCancel = { basePreviewArgb = null },
                        onOpenPicker = { pickerTarget = MaskingTapeCustomColorTarget.BASE }
                    )

                    // '무늬 없음'에서도 무늬색은 종이 결 색으로 쓰이므로 그대로 고를 수 있다.
                    MaskingTapeColorSection(
                        target = MaskingTapeCustomColorTarget.PATTERN,
                        colorArgb = patternPreviewArgb ?: patternColorArgb,
                        enabled = enabled,
                        onPreview = { patternPreviewArgb = it },
                        onCommit = { patternColorArgb = it; patternPreviewArgb = null },
                        onCancel = { patternPreviewArgb = null },
                        onOpenPicker = { pickerTarget = MaskingTapeCustomColorTarget.PATTERN }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(baseColorArgb, patternColorArgb, patternKind) }
            ) {
                Text(
                    text = "다음",
                    color = SunsetGold,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = "취소",
                    color = BrutalBlack,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    )

    pickerTarget?.let { target ->
        val editsBase = target == MaskingTapeCustomColorTarget.BASE
        MaskingTapeColorPickerDialog(
            title = "${target.label} 직접 고르기",
            initialColorArgb = if (editsBase) baseColorArgb else patternColorArgb,
            enabled = enabled,
            previewTape = { color ->
                if (editsBase) tape(color, patternColorArgb) else tape(baseColorArgb, color)
            },
            onDismiss = { pickerTarget = null },
            onApply = { color ->
                if (editsBase) baseColorArgb = color else patternColorArgb = color
                pickerTarget = null
            }
        )
    }
}

/** 색 하나의 이름·지금 색·팔레트+ 줄과 그 아래 연속 색 바. 배경 탭과 같은 바를 쓴다. */
@Composable
private fun MaskingTapeColorSection(
    target: MaskingTapeCustomColorTarget,
    colorArgb: Long,
    enabled: Boolean,
    onPreview: (Long) -> Unit,
    onCommit: (Long) -> Unit,
    onCancel: () -> Unit,
    onOpenPicker: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = target.label,
            color = BrutalBlack,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium
        )
        Spacer(modifier = Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .size(16.dp)
                .background(Color(colorArgb))
                .border(1.dp, BrutalBlack.copy(alpha = 0.45f))
                .semantics { contentDescription = "지금 ${target.label}" }
        )
        Spacer(modifier = Modifier.weight(1f))
        PalettePlusButton(
            contentDescription = "${target.label} 직접 고르기",
            enabled = enabled,
            onClick = onOpenPicker
        )
    }
    BackgroundColorGradientBar(
        colorArgb = colorArgb,
        enabled = enabled,
        onPreview = onPreview,
        onCommit = onCommit,
        onCancel = onCancel,
        stops = target.stops,
        label = target.label
    )
}

/** 테이프 색 직접 고르기. `적용`을 눌러야 바뀌고 취소·뒤로가기·바깥 누르기는 원래 색을 지킨다. */
@Composable
private fun MaskingTapeColorPickerDialog(
    title: String,
    initialColorArgb: Long,
    enabled: Boolean,
    previewTape: (Long) -> MaskingTapeItem,
    onDismiss: () -> Unit,
    onApply: (Long) -> Unit
) {
    var colorArgb by remember { mutableStateOf(initialColorArgb) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PaperSurface,
        titleContentColor = InkPrimary,
        textContentColor = InkPrimary,
        shape = RectangleShape,
        title = {
            Text(
                text = title,
                color = InkPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column {
                MaskingTapeContent(
                    tape = previewTape(colorArgb),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp)
                )

                Spacer(modifier = Modifier.height(16.dp))

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                ) {
                    PostcardCustomColorPicker(
                        selectedColorArgb = colorArgb,
                        enabled = enabled,
                        onColorSelected = { colorArgb = it }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onApply(colorArgb) }) {
                Text(
                    text = "적용",
                    color = SunsetGold,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = "취소",
                    color = BrutalBlack,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    )
}

private val MASKING_TAPE_EDIT_PREVIEW_BASE_WIDTH = 96.dp
private val MASKING_TAPE_EDIT_PREVIEW_BASE_HEIGHT = 28.dp
private val MASKING_TAPE_EDIT_PREVIEW_MAX_WIDTH = 220.dp
private val MASKING_TAPE_EDIT_PREVIEW_MAX_HEIGHT = 84.dp

/**
 * 기존 메인 패널에 항상 펼쳐져 있던 가장자리 모양·길이·굵기·회전을 옮겨온
 * 상세 편집창. `LabelStickerEditDialog`와 동일하게 local draft로만 값을
 * 들고 있다가 `저장`을 눌렀을 때만 [onConfirm]으로 한 번에 넘긴다 —
 * 취소/바깥 dismiss는 [tape]를 전혀 바꾸지 않는다. 미리보기는 실제 캔버스
 * 크기 상수(DetailScreen.kt의 MASKING_TAPE_BASE_WIDTH/HEIGHT, private)를
 * 가져오지 않고, 이 Dialog 전용 기준값을 draft 배율만큼 키워 보여준다 —
 * 저장·Export 렌더 계산식과는 무관한, 편집 중 형태 확인용 미리보기다.
 */
@Composable
private fun MaskingTapeEditDialog(
    tape: MaskingTapeItem,
    enabled: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (
        edgeStyle: MaskingTapeEdgeStyle,
        lengthScale: Float,
        thicknessScale: Float,
        rotationDegrees: Float
    ) -> Unit
) {
    var edgeStyleDraft by remember { mutableStateOf(tape.edgeStyle) }
    var lengthScaleDraft by remember { mutableStateOf(tape.lengthScale) }
    var thicknessScaleDraft by remember { mutableStateOf(tape.thicknessScale) }
    var rotationDegreesDraft by remember { mutableStateOf(tape.rotationDegrees) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PaperSurface,
        titleContentColor = InkPrimary,
        textContentColor = InkPrimary,
        shape = RectangleShape,
        title = {
            Text(
                text = "마스킹테이프 편집",
                color = InkPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    MaskingTapeContent(
                        tape = tape.copy(edgeStyle = edgeStyleDraft),
                        modifier = Modifier
                            .size(
                                width = (MASKING_TAPE_EDIT_PREVIEW_BASE_WIDTH * lengthScaleDraft)
                                    .coerceAtMost(MASKING_TAPE_EDIT_PREVIEW_MAX_WIDTH),
                                height = (MASKING_TAPE_EDIT_PREVIEW_BASE_HEIGHT * thicknessScaleDraft)
                                    .coerceAtMost(MASKING_TAPE_EDIT_PREVIEW_MAX_HEIGHT)
                            )
                            .graphicsLayer {
                                rotationZ = rotationDegreesDraft
                            }
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "가장자리 모양",
                    color = BrutalBlack,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )

                Spacer(modifier = Modifier.height(8.dp))

                MaskingTapeCheckGrid(
                    options = MaskingTapeEdgeStyle.entries,
                    selected = edgeStyleDraft,
                    label = { edgeStyle -> edgeStyle.label },
                    enabled = enabled,
                    onSelect = { edgeStyle -> edgeStyleDraft = edgeStyle }
                )

                Spacer(modifier = Modifier.height(16.dp))

                MaskingTapeAdjustSlider(
                    label = "길이",
                    value = lengthScaleDraft,
                    valueRange = MASKING_TAPE_MIN_LENGTH_SCALE..MASKING_TAPE_MAX_LENGTH_SCALE,
                    enabled = enabled,
                    onValueChange = { lengthScaleDraft = it },
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(16.dp))

                MaskingTapeAdjustSlider(
                    label = "굵기",
                    value = thicknessScaleDraft,
                    valueRange = MASKING_TAPE_MIN_THICKNESS_SCALE..MASKING_TAPE_MAX_THICKNESS_SCALE,
                    enabled = enabled,
                    onValueChange = { thicknessScaleDraft = it },
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(16.dp))

                MaskingTapeAdjustSlider(
                    label = "회전",
                    value = rotationDegreesDraft,
                    valueRange = MASKING_TAPE_MIN_ROTATION_DEGREES..MASKING_TAPE_MAX_ROTATION_DEGREES,
                    valueLabel = "${rotationDegreesDraft.roundToInt()}°",
                    enabled = enabled,
                    onValueChange = { rotationDegreesDraft = it },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirm(
                        edgeStyleDraft,
                        lengthScaleDraft,
                        thicknessScaleDraft,
                        rotationDegreesDraft
                    )
                }
            ) {
                Text(
                    text = "저장",
                    color = SunsetGold,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = "취소",
                    color = BrutalBlack,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    )
}

/**
 * 길이·굵기·회전이 공유하는 편집 패널 slider 한 줄. 라벨과(있다면) 보조
 * 값 표시를 위에 두고 그 아래 공용 EditorSlider를 그린다. 숫자 입력창은
 * 만들지 않는다 — 사용자는 결과를 보고 조절한다.
 */
@Composable
private fun MaskingTapeAdjustSlider(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    enabled: Boolean,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    onValueChangeFinished: () -> Unit = {},
    valueLabel: String? = null
) {
    Column(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = label,
                color = BrutalBlack,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
            )

            if (valueLabel != null) {
                Text(
                    text = valueLabel,
                    color = BrutalBlack,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        EditorSlider(
            value = value,
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            valueRange = valueRange,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/**
 * 147일차 D-C안 "사각 체크 목록형": 테이프 무늬·가장자리 선택을 상자 칩 대신
 * 레이아웃 선택(PostcardLayoutPicker)과 같은 왼쪽 사각 체크 + 글자 행으로 고른다.
 * 세로 길이를 아끼려고 두 열로 나눈다. 저장되는 값(enum)은 그대로다.
 */
@Composable
private fun <T> MaskingTapeCheckGrid(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    enabled: Boolean,
    onSelect: (T) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        options.chunked(MASKING_TAPE_CHECK_GRID_COLUMNS).forEach { rowOptions ->
            Row(modifier = Modifier.fillMaxWidth()) {
                rowOptions.forEach { option ->
                    val isSelected = option == selected
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clickable(enabled = enabled) { onSelect(option) }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val checkShape = RoundedCornerShape(4.dp)
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .background(
                                    color = if (isSelected) SunsetGold else Color.Transparent,
                                    shape = checkShape
                                )
                                .border(
                                    width = 1.5.dp,
                                    color = if (isSelected) SunsetGold else PaperDivider,
                                    shape = checkShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = label(option),
                            color = BrutalBlack,
                            fontSize = 13.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
                repeat(MASKING_TAPE_CHECK_GRID_COLUMNS - rowOptions.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

private const val MASKING_TAPE_CHECK_GRID_COLUMNS = 2

private fun maskingTapePatternKindLabel(kind: MaskingTapePatternKind): String =
    when (kind) {
        MaskingTapePatternKind.GRID -> "격자"
        MaskingTapePatternKind.DOT -> "도트"
        MaskingTapePatternKind.STAR -> "별"
        MaskingTapePatternKind.HEART -> "하트"
        MaskingTapePatternKind.STRIPE -> "사선"
        MaskingTapePatternKind.PLAIN -> "무늬 없음"
    }
