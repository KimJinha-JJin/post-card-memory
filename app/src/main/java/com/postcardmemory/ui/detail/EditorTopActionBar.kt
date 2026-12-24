package com.postcardmemory.ui.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.postcardmemory.ui.theme.BrutalBlack
import com.postcardmemory.ui.theme.GalleryDangerRed
import com.postcardmemory.ui.theme.GalleryPaperWhite
import com.postcardmemory.ui.theme.PaperSurface
import com.postcardmemory.ui.theme.SunsetGold

/**
 * 편집 화면 맨 위 기능바: 뒤로, 앞뒤 뒤집기, 저장, 공유, 내보내기, 더보기 메뉴. 버튼의 모양·순서·
 * 활성 여부만 맡고, 눌렀을 때 하는 일과 메뉴 열림 상태는 DetailScreen이 갖는다.
 * (171일차 DetailScreen에서 분리)
 */
@Composable
internal fun EditorTopActionBar(
    enabled: Boolean,
    isBackFace: Boolean,
    isFlipAnimating: Boolean,
    sharePreparing: Boolean,
    exporting: Boolean,
    hasBookmark: Boolean,
    canOpenBookmark: Boolean,
    menuExpanded: Boolean,
    onMenuExpandedChange: (Boolean) -> Unit,
    onBack: () -> Unit,
    onFlip: () -> Unit,
    onSave: () -> Unit,
    onShare: () -> Unit,
    onExport: () -> Unit,
    onOpenBookmark: () -> Unit,
    onSendToFuture: () -> Unit,
    onDelete: () -> Unit
) {
    // 125일차: 화면에 보이는 제목은 없앴지만 접근성 서비스가 이 화면의 목적을
    // 알 수 있게 상단바에 같은 이름을 paneTitle로 남긴다.
    // 높이 56dp = 버튼 터치 칸 48dp + 위아래 4dp(실기기 비교 후 64dp에서 축소).
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(GalleryPaperWhite)
            .semantics { paneTitle = "엽서 꾸미기" }
            .padding(
                horizontal = 8.dp,
                vertical = 4.dp
            ),
        verticalAlignment =
            Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onBack,
            enabled = enabled
        ) {
            Icon(
                imageVector =
                    Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "뒤로",
                tint = BrutalBlack
            )
        }

        // 뒤로가기와 오른쪽 기능 묶음을 양끝으로 나눈다.
        Spacer(modifier = Modifier.weight(1f))

        IconButton(
            onClick = onFlip,
            enabled = enabled && !isFlipAnimating
        ) {
            Icon(
                imageVector = EditorTopBarIcons.Flip,
                contentDescription =
                    if (isBackFace) {
                        "앞면으로 뒤집기"
                    } else {
                        "뒷면으로 뒤집기"
                    },
                tint = BrutalBlack
            )
        }

        IconButton(
            onClick = onSave,
            enabled = enabled
        ) {
            Icon(
                imageVector = EditorTopBarIcons.Save,
                contentDescription = "꾸미기 완료 저장",
                tint = SunsetGold
            )
        }

        // 125일차: 공유·파일 내보내기는 케밥 메뉴에서 상단바로 옮겼다. 실행 블록은
        // 메뉴에 있던 그대로다(뒷면 분기 → 크기 미측정 안내 → 공통 조립 진입점).
        // 준비 중에는 controlsEnabled가 꺼져 다시 누를 수 없고, 아이콘 자리에
        // 같은 크기의 진행 표시를 보여 준다(버튼 칸 48dp는 그대로).
        IconButton(
            onClick = onShare,
            enabled = enabled
        ) {
            if (sharePreparing) {
                CircularProgressIndicator(
                    color = BrutalBlack,
                    strokeWidth = 2.dp,
                    modifier = Modifier
                        .size(18.dp)
                        .semantics { contentDescription = "공유 준비 중" }
                )
            } else {
                Icon(
                    imageVector = EditorTopBarIcons.Share,
                    contentDescription = "공유",
                    tint = BrutalBlack
                )
            }
        }

        IconButton(
            onClick = onExport,
            enabled = enabled
        ) {
            if (exporting) {
                CircularProgressIndicator(
                    color = BrutalBlack,
                    strokeWidth = 2.dp,
                    modifier = Modifier
                        .size(18.dp)
                        .semantics { contentDescription = "파일 내보내는 중" }
                )
            } else {
                Icon(
                    imageVector = EditorTopBarIcons.Export,
                    contentDescription = "파일 내보내기",
                    tint = BrutalBlack
                )
            }
        }

        Box {
            IconButton(
                onClick = { onMenuExpandedChange(true) },
                enabled = enabled
            ) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = "더보기",
                    tint = BrutalBlack
                )
            }

            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { onMenuExpandedChange(false) },
                shape = RectangleShape,
                containerColor = PaperSurface
            ) {
                DropdownMenuItem(
                    text = {
                        Text(
                            text = if (hasBookmark) "기억 책갈피 다시 꾸미기" else "기억 책갈피 만들기",
                            color = BrutalBlack
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = EditorTopBarIcons.Bookmark,
                            contentDescription = null,
                            tint = BrutalBlack
                        )
                    },
                    enabled = enabled && canOpenBookmark,
                    onClick = {
                        onMenuExpandedChange(false)
                        onOpenBookmark()
                    }
                )

                DropdownMenuItem(
                    text = {
                        Text(text = "미래 우체통", color = BrutalBlack)
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = EditorTopBarIcons.FutureMail,
                            contentDescription = null,
                            tint = BrutalBlack
                        )
                    },
                    enabled = enabled,
                    onClick = {
                        onMenuExpandedChange(false)
                        onSendToFuture()
                    }
                )

                DropdownMenuItem(
                    text = {
                        Text(
                            text = "삭제",
                            color = GalleryDangerRed
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = EditorTopBarIcons.Delete,
                            contentDescription = null,
                            tint = GalleryDangerRed
                        )
                    },
                    onClick = {
                        onMenuExpandedChange(false)
                        onDelete()
                    }
                )
            }
        }
    }
}
