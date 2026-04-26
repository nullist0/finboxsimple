package org.nullist.finbox.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import java.io.File
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(vm: FinboxViewModel = hiltViewModel()) {
    val state = vm.state
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(state.snackbarMessage) {
        val msg = state.snackbarMessage ?: return@LaunchedEffect
        scope.launch {
            snackbarHostState.showSnackbar(msg)
            vm.dismissSnackbar()
        }
    }

    Scaffold(
        topBar = {
            if (state.isSelectionMode) {
                SelectionTopBar(vm)
            } else {
                NormalTopBar(vm)
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(modifier = Modifier.padding(padding)) {
            if (state.isLoading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            if (!state.isSelectionMode) {
                ImageTabRow(vm)
            }
            ImageContentArea(vm)
        }
    }

    FolderDialogsHost(vm)
    ImageViewerHost(vm)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NormalTopBar(vm: FinboxViewModel) {
    val state = vm.state
    TopAppBar(
        title = {
            Row(
                modifier = Modifier.combinedClickable(onClick = {
                    vm.showDialog(DialogState.Manager)
                }),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Default.FolderOpen,
                    contentDescription = null,
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = state.currentDirectory?.name ?: "폴더 없음",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        actions = {
            var menuExpanded by remember { mutableStateOf(false) }
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = "더보기")
                }
                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    DropdownMenuItem(
                        text = { Text("동기화") },
                        onClick = { menuExpanded = false; vm.syncCurrentDirectory() },
                        leadingIcon = { Icon(Icons.Default.Sync, contentDescription = null) },
                    )
                }
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SelectionTopBar(vm: FinboxViewModel) {
    val state = vm.state
    TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
        ),
        navigationIcon = {
            IconButton(onClick = { vm.clearSelection() }) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "선택 해제",
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        },
        title = {
            Text(
                text = "${state.selectedIds.size}개 선택됨",
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        },
        actions = {
            UiImageState.entries.filter { it != state.currentTab && it != UiImageState.CONFLICT }.forEach { targetState ->
                IconButton(onClick = { vm.bulkChangeState(targetState) }) {
                    Icon(
                        imageVector = stateActionIcon(targetState),
                        contentDescription = "${targetState.label()}로 변경",
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
        },
    )
}

@Composable
private fun ImageTabRow(vm: FinboxViewModel) {
    val state = vm.state
    val tabs = buildList {
        add(UiImageState.UNPROCESSED)
        add(UiImageState.KEPT)
        add(UiImageState.HIDDEN)
        if (state.hasConflicts) add(UiImageState.CONFLICT)
    }
    val selectedIndex = tabs.indexOf(state.currentTab).coerceAtLeast(0)

    TabRow(selectedTabIndex = selectedIndex) {
        tabs.forEachIndexed { index, tab ->
            Tab(
                selected = index == selectedIndex,
                onClick = { vm.changeTab(tab) },
                text = { Text(tab.label()) },
            )
        }
    }
}

@Composable
private fun ImageContentArea(vm: FinboxViewModel) {
    val state = vm.state

    if (state.currentDirectory == null) {
        EmptyDirectoryState(vm)
        return
    }

    if (state.filteredImages.isEmpty()) {
        EmptyTabState()
        return
    }

    if (state.currentTab == UiImageState.KEPT) {
        KeptImageGrid(vm)
    } else {
        ImageList(vm)
    }
}

@Composable
private fun EmptyDirectoryState(vm: FinboxViewModel) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Default.CreateNewFolder,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = "선택된 폴더가 없습니다.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))
            FilledTonalButton(onClick = { vm.showDialog(DialogState.Manager) }) {
                Text("폴더 관리")
            }
        }
    }
}

@Composable
private fun EmptyTabState() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Default.Image,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "항목이 없습니다.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun KeptImageGrid(vm: FinboxViewModel) {
    val state = vm.state
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        contentPadding = PaddingValues(8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        items(state.filteredImages, key = { it.id }) { image ->
            val isSelected = state.selectedIds.contains(image.id)
            Box(
                modifier = Modifier
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .combinedClickable(
                        onClick = {
                            if (state.isSelectionMode) vm.selectImage(image.id)
                            else vm.viewImage(image)
                        },
                        onLongClick = { vm.selectImage(image.id) },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                AsyncImage(
                    model = File(image.filePath),
                    contentDescription = image.fileName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                if (isSelected) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(32.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ImageList(vm: FinboxViewModel) {
    val state = vm.state
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        items(state.filteredImages, key = { it.id }) { image ->
            val isSelected = state.selectedIds.contains(image.id)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(72.dp)
                    .background(
                        if (isSelected) MaterialTheme.colorScheme.secondaryContainer
                        else Color.Transparent,
                    )
                    .combinedClickable(
                        onClick = {
                            if (state.isSelectionMode) vm.selectImage(image.id)
                            else vm.viewImage(image)
                        },
                        onLongClick = { vm.selectImage(image.id) },
                    )
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (isSelected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.size(40.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isSelected) Icons.Default.Check else Icons.Default.InsertDriveFile,
                            contentDescription = null,
                            tint = if (isSelected) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
                Spacer(Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = image.fileName,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = if (isSelected) MaterialTheme.colorScheme.onSecondaryContainer
                        else MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = image.state.label(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

private fun stateActionIcon(state: UiImageState) = when (state) {
    UiImageState.UNPROCESSED -> Icons.Default.Schedule
    UiImageState.KEPT -> Icons.Default.CheckCircle
    UiImageState.HIDDEN -> Icons.Default.VisibilityOff
    UiImageState.CONFLICT -> Icons.Default.Warning
}
