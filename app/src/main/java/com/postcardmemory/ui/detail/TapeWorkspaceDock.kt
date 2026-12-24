package com.postcardmemory.ui.detail

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.Modifier
import androidx.compose.runtime.Composable
import com.postcardmemory.ui.components.EditorTextAction
import com.postcardmemory.ui.components.EditorActionDivider
import com.postcardmemory.ui.theme.GalleryDangerRed

@Composable
internal fun TapeWorkspaceDock(state:TapeWorkspaceInteraction,enabled:Boolean) {
    Row(Modifier.horizontalScroll(rememberScrollState())) {
        if(state.arranging){
            EditorTextAction(text="취소",onClick={state.command="arrange-cancel"},enabled=enabled && !state.busy)
            EditorActionDivider()
            EditorTextAction(text="완료",onClick={state.command="arrange-save"},enabled=enabled && !state.busy)
        } else {
            EditorTextAction(text="테이프 만들기",onClick={state.command="create"},enabled=enabled && !state.locked)
            if(state.selectedKey!=null){
                EditorActionDivider()
                EditorTextAction(text="쓰기",onClick={state.command="use"},enabled=enabled && !state.locked)
                if(state.selectedBox==1){
                    EditorActionDivider()
                    EditorTextAction(text="이름 바꾸기",onClick={state.command="rename"},enabled=enabled && !state.locked)
                    EditorActionDivider()
                    EditorTextAction(text="빼기",onClick={state.command="delete"},enabled=enabled && !state.locked,contentColor=GalleryDangerRed)
                    EditorActionDivider()
                    EditorTextAction(text="순서 바꾸기",onClick={state.command="arrange"},enabled=enabled && !state.locked)
                }
            }
        }
    }
}
