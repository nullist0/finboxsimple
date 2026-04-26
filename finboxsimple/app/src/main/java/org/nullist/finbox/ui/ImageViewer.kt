package org.nullist.finbox.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import java.io.File

@Composable
fun FullScreenImageViewer(image: UiImageFile, vm: FinboxViewModel) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { vm.closeImageViewer() }) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "닫기",
                        tint = Color.White,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = image.fileName,
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.White,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                AsyncImage(
                    model = File(image.filePath),
                    contentDescription = image.fileName,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                    error = androidx.compose.ui.graphics.painter.ColorPainter(Color.DarkGray),
                    placeholder = androidx.compose.ui.graphics.painter.ColorPainter(Color.Black),
                )
            }
        }

        Surface(
            modifier = Modifier.align(Alignment.BottomCenter),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                UiImageState.entries
                    .filter { it != UiImageState.CONFLICT }
                    .forEach { targetState ->
                        val isCurrentState = image.state == targetState
                        OutlinedButton(
                            onClick = { if (!isCurrentState) vm.changeImageState(image.id, targetState) },
                            colors = if (isCurrentState)
                                ButtonDefaults.outlinedButtonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                )
                            else ButtonDefaults.outlinedButtonColors(),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(targetState.label())
                        }
                    }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImageBottomSheet(image: UiImageFile, vm: FinboxViewModel) {
    ModalBottomSheet(
        onDismissRequest = { vm.closeImageViewer() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 32.dp),
        ) {
            Text(
                text = image.fileName,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 8.dp),
                maxLines = 1,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "이미지가 보호되어 표시되지 않습니다.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
            Spacer(Modifier.height(16.dp))

            UiImageState.entries
                .filter { it != image.state && it != UiImageState.CONFLICT }
                .forEach { targetState ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = stateContainerColor(targetState),
                            modifier = Modifier.size(40.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = stateIcon(targetState),
                                    contentDescription = null,
                                    tint = stateIconTint(targetState),
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                        }
                        Spacer(Modifier.width(16.dp))
                        Text(
                            text = "${targetState.label()} 상태로 변경",
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .wrapContentHeight(Alignment.CenterVertically),
                        )
                        if (targetState == UiImageState.KEPT) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                            ) {
                                Text(
                                    text = "이미지 표시됨",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        IconButton(onClick = { vm.changeImageState(image.id, targetState) }) {
                            Icon(Icons.Default.ChevronRight, contentDescription = null)
                        }
                    }
                }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConflictResolveBottomSheet(image: UiImageFile, vm: FinboxViewModel) {
    val pair = vm.state.images.find { it.id != image.id && it.fileName == image.fileName && it.state == UiImageState.CONFLICT }

    ModalBottomSheet(
        onDismissRequest = { vm.closeImageViewer() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 32.dp),
        ) {
            Text(
                text = "충돌 파일: ${image.fileName}",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 8.dp),
                maxLines = 1,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "내용이 동일한 두 파일이 충돌 중입니다. 유지할 파일을 선택하면 나머지는 삭제됩니다.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
            Spacer(Modifier.height(16.dp))

            ConflictFileRow(
                label = if (image.state == UiImageState.CONFLICT && !image.filePath.contains("/.finbox/")) "일반 폴더" else ".finbox (숨김)",
                fileName = image.fileName,
                onKeep = { vm.resolveConflict(image.id) },
            )
            if (pair != null) {
                Spacer(Modifier.height(8.dp))
                ConflictFileRow(
                    label = if (pair.filePath.contains("/.finbox/")) ".finbox (숨김)" else "일반 폴더",
                    fileName = pair.fileName,
                    onKeep = { vm.resolveConflict(pair.id) },
                )
            }
        }
    }
}

@Composable
private fun ConflictFileRow(label: String, fileName: String, onKeep: () -> Unit) {
    Surface(
        shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(text = fileName, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
            }
            Spacer(Modifier.width(8.dp))
            Button(onClick = onKeep) { Text("이 파일 유지") }
        }
    }
}

@Composable
fun ImageViewerHost(vm: FinboxViewModel) {
    val image = vm.state.viewingImage ?: return
    when (image.state) {
        UiImageState.KEPT, UiImageState.UNPROCESSED -> FullScreenImageViewer(image = image, vm = vm)
        UiImageState.HIDDEN -> ImageBottomSheet(image = image, vm = vm)
        UiImageState.CONFLICT -> ConflictResolveBottomSheet(image = image, vm = vm)
    }
}

@Composable
private fun stateContainerColor(state: UiImageState) = when (state) {
    UiImageState.UNPROCESSED -> MaterialTheme.colorScheme.secondaryContainer
    UiImageState.KEPT -> MaterialTheme.colorScheme.tertiaryContainer
    UiImageState.HIDDEN -> MaterialTheme.colorScheme.surfaceVariant
    UiImageState.CONFLICT -> MaterialTheme.colorScheme.errorContainer
}

@Composable
private fun stateIconTint(state: UiImageState) = when (state) {
    UiImageState.UNPROCESSED -> MaterialTheme.colorScheme.onSecondaryContainer
    UiImageState.KEPT -> MaterialTheme.colorScheme.onTertiaryContainer
    UiImageState.HIDDEN -> MaterialTheme.colorScheme.onSurfaceVariant
    UiImageState.CONFLICT -> MaterialTheme.colorScheme.onErrorContainer
}

private fun stateIcon(state: UiImageState): ImageVector = when (state) {
    UiImageState.UNPROCESSED -> Icons.Default.Schedule
    UiImageState.KEPT -> Icons.Default.CheckCircle
    UiImageState.HIDDEN -> Icons.Default.VisibilityOff
    UiImageState.CONFLICT -> Icons.Default.Warning
}
