package org.nullist.finbox.ui

import android.os.Environment
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import org.nullist.finbox.usecase.MoveConflictStrategy
import java.io.File

@Composable
fun MoveConflictDialog(vm: FinboxViewModel, imageId: Long, newState: UiImageState) {
    Dialog(onDismissRequest = { vm.closeDialog() }) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight(),
        ) {
            Column(modifier = Modifier.padding(24.dp)) {
                Surface(
                    shape = androidx.compose.foundation.shape.CircleShape,
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.size(48.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Warning,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text(text = "파일 이름 충돌", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "대상 위치에 같은 이름의 파일이 이미 있습니다. 어떻게 처리할까요?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(24.dp))
                Button(
                    onClick = { vm.retryChangeImageStateWithStrategy(imageId, newState, MoveConflictStrategy.OVERWRITE) },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("덮어쓰기") }
                Spacer(Modifier.height(8.dp))
                FilledTonalButton(
                    onClick = { vm.retryChangeImageStateWithStrategy(imageId, newState, MoveConflictStrategy.RENAME) },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("이름 변경") }
                Spacer(Modifier.height(8.dp))
                TextButton(
                    onClick = { vm.closeDialog() },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("취소") }
            }
        }
    }
}

@Composable
fun FolderManagerDialog(vm: FinboxViewModel) {
    Dialog(onDismissRequest = { vm.closeDialog() }) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight(),
        ) {
            Column(modifier = Modifier.padding(24.dp)) {
                Text(
                    text = "폴더 관리",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(bottom = 16.dp),
                )

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp),
                ) {
                    if (vm.state.directories.isEmpty()) {
                        item {
                            Text(
                                text = "관리 중인 폴더가 없습니다.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 16.dp),
                            )
                        }
                    }
                    items(vm.state.directories) { dir ->
                        val isActive = vm.state.currentDirectory?.id == dir.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .clickable {
                                    vm.switchDirectory(dir)
                                },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Default.Folder,
                                contentDescription = null,
                                tint = if (isActive) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.width(16.dp))
                            Text(
                                text = dir.name,
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (isActive) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(onClick = { vm.showDialog(DialogState.Delete(dir)) }) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "삭제",
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilledTonalButton(onClick = { vm.showDialog(DialogState.Add) }) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("폴더 추가")
                    }
                    TextButton(onClick = { vm.closeDialog() }) {
                        Text("닫기")
                    }
                }
            }
        }
    }
}

@Composable
fun AddFolderDialog(vm: FinboxViewModel) {
    val storageRoot = remember { Environment.getExternalStorageDirectory() }
    var currentDir by remember { mutableStateOf(storageRoot) }

    val subDirs = remember(currentDir) {
        currentDir.listFiles()
            ?.filter { it.isDirectory && !it.name.startsWith(".") }
            ?.sortedBy { it.name.lowercase() }
            ?: emptyList()
    }
    val canGoUp = currentDir.absolutePath != storageRoot.absolutePath && currentDir.parentFile != null

    Dialog(onDismissRequest = { vm.closeDialog() }) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight(),
        ) {
            Column(modifier = Modifier.padding(24.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { vm.showDialog(DialogState.Manager) },
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "뒤로")
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "폴더 선택",
                        style = MaterialTheme.typography.titleLarge,
                    )
                }

                Spacer(Modifier.height(8.dp))

                // Current path breadcrumb
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = currentDir.absolutePath,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(Modifier.height(8.dp))

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 300.dp),
                ) {
                    if (canGoUp) {
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .clickable { currentDir = currentDir.parentFile!! },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ArrowUpward,
                                    contentDescription = "상위 폴더",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = "..",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            HorizontalDivider()
                        }
                    }
                    if (subDirs.isEmpty()) {
                        item {
                            Text(
                                text = "하위 폴더가 없습니다.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 16.dp),
                            )
                        }
                    }
                    items(subDirs) { dir ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clickable { currentDir = dir },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Default.Folder,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = dir.name,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))

                Button(
                    onClick = { vm.submitAddDirectory(currentDir.absolutePath) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Default.Check, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("이 폴더 선택")
                }
                Spacer(Modifier.height(8.dp))
                TextButton(
                    onClick = { vm.showDialog(DialogState.Manager) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("취소")
                }
            }
        }
    }
}

@Composable
fun RestoreFolderDialog(vm: FinboxViewModel, directory: UiDirectory) {
    Dialog(onDismissRequest = { vm.closeDialog() }) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight(),
        ) {
            Column(modifier = Modifier.padding(24.dp)) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(48.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Restore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "과거 설정 불러오기",
                    style = MaterialTheme.typography.titleLarge,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "이전에 관리했던 기록이 있는 폴더입니다. 당시의 숨김 및 유지 설정을 그대로 적용할까요?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(24.dp))

                Button(
                    onClick = { vm.addDirectory(directory.path, restoreHistory = true) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("설정 복구 및 추가")
                }
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { vm.showDialog(DialogState.Add) },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("이전")
                    }
                    Spacer(Modifier.width(8.dp))
                    TextButton(
                        onClick = { vm.addDirectory(directory.path, restoreHistory = false) },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("새로 시작")
                    }
                }
            }
        }
    }
}

@Composable
fun DeleteFolderDialog(vm: FinboxViewModel, directory: UiDirectory) {
    Dialog(onDismissRequest = { vm.closeDialog() }) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight(),
        ) {
            Column(modifier = Modifier.padding(24.dp)) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.size(48.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "폴더 관리 해제",
                    style = MaterialTheme.typography.titleLarge,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "관리 목록에서 제거합니다. 숨겨둔 파일들의 숨김 상태를 모두 원상 복구(해제) 하시겠습니까?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(24.dp))

                Button(
                    onClick = { vm.removeDirectory(directory, restoreHidden = true) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("해제 후 삭제 (권장)")
                }
                Spacer(Modifier.height(8.dp))
                FilledTonalButton(
                    onClick = { vm.removeDirectory(directory, restoreHidden = false) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("숨김 유지하고 삭제")
                }
                Spacer(Modifier.height(8.dp))
                TextButton(
                    onClick = { vm.showDialog(DialogState.Manager) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("취소", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
fun FolderDialogsHost(vm: FinboxViewModel) {
    when (val dialog = vm.state.dialogState) {
        DialogState.Manager -> FolderManagerDialog(vm)
        DialogState.Add -> AddFolderDialog(vm)
        is DialogState.Restore -> RestoreFolderDialog(vm, dialog.directory)
        is DialogState.Delete -> DeleteFolderDialog(vm, dialog.directory)
        is DialogState.MoveConflict -> MoveConflictDialog(vm, dialog.imageId, dialog.newState)
        DialogState.None -> Unit
    }
}
