/*
 * Copyright 2025-2026 The FairScan authors
 *
 * This program is free software: you can redistribute it and/or modify it
 * under the terms of the GNU General Public License as published by the Free
 * Software Foundation, either version 3 of the License, or (at your option)
 * any later version.
 * This program is distributed in the hope that it will be useful, but WITHOUT
 * ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or
 * FITNESS FOR A PARTICULAR PURPOSE. See the GNU General Public License for
 * more details.
 * You should have received a copy of the GNU General Public License along with
 * this program. If not, see <https://www.gnu.org/licenses/>.
 */
package org.fairscan.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import org.fairscan.app.data.ImageRepository
import org.fairscan.app.data.Logger
import org.fairscan.app.data.ScanHistoryItem
import org.fairscan.app.data.ScanHistoryRepository
import org.fairscan.app.domain.CapturedPage
import org.fairscan.app.domain.EncodedImage
import org.fairscan.app.domain.PageViewKey
import org.fairscan.app.domain.Rotation
import org.fairscan.app.domain.ScanPage
import java.util.concurrent.ConcurrentHashMap
import org.fairscan.app.ui.NavigationState
import org.fairscan.app.ui.Screen
import org.fairscan.app.ui.screens.crop.CropInitState
import org.fairscan.app.ui.screens.document.CurrentPageUiState
import org.fairscan.app.ui.screens.document.DocumentUiState
import org.fairscan.app.ui.state.DocumentUiModel
import org.fairscan.app.ui.state.PageThumbnail
import org.fairscan.imageprocessing.ColorMode
import org.fairscan.imageprocessing.ImageSize
import org.fairscan.imageprocessing.Quad
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.math.min

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(val imageRepository: ImageRepository, logger: Logger): ViewModel() {

    private val _navigationState = MutableStateFlow<NavigationState?>(null)
    val currentScreen: StateFlow<Screen?> = _navigationState.map { it?.current }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _pages = MutableStateFlow<List<ScanPage>>(emptyList())

    enum class DuplexPhase { OFF, FRONT, BACK }

    data class DuplexState(
        val phase: DuplexPhase = DuplexPhase.OFF,
        val frontPageIds: List<String> = emptyList(),
        val backPageIds: List<String> = emptyList(),
    )

    private val duplexFile = File(imageRepository.scanRootDir, "duplex.json")
    private val activeSessionFile = File(imageRepository.scanRootDir, "active_session_id.txt")
    private val _activeSessionId = MutableStateFlow<String?>(
        if (activeSessionFile.exists()) activeSessionFile.readText().trim().ifEmpty { null } else null
    )
    val activeSessionId: StateFlow<String?> = _activeSessionId

    private val _duplexState = MutableStateFlow(loadDuplexState())
    val duplexState: StateFlow<DuplexState> = _duplexState
    private val _rescanPageIndex = MutableStateFlow<Int?>(null)
    val rescanPageIndex: StateFlow<Int?> = _rescanPageIndex
    private var pendingCaptureJob: Job? = null

    private fun updateDuplexState(transform: (DuplexState) -> DuplexState) {
        _duplexState.update { current ->
            transform(current).also { saveDuplexState(it) }
        }
    }

    private fun saveDuplexState(state: DuplexState) {
        runCatching {
            if (state.phase == DuplexPhase.OFF) {
                duplexFile.delete()
            } else {
                val obj = JSONObject().apply {
                    put("phase", state.phase.name)
                    put("frontPageIds", JSONArray(state.frontPageIds))
                    put("backPageIds", JSONArray(state.backPageIds))
                }
                duplexFile.writeText(obj.toString())
            }
        }
    }

    private fun loadDuplexState(): DuplexState {
        if (!duplexFile.exists()) return DuplexState()
        return runCatching {
            val obj = JSONObject(duplexFile.readText())
            val phase = DuplexPhase.valueOf(obj.optString("phase", DuplexPhase.OFF.name))
            val fronts = obj.optJSONArray("frontPageIds")?.let { arr ->
                List(arr.length()) { arr.getString(it) }
            } ?: emptyList()
            val backs = obj.optJSONArray("backPageIds")?.let { arr ->
                List(arr.length()) { arr.getString(it) }
            } ?: emptyList()
            DuplexState(phase = phase, frontPageIds = fronts, backPageIds = backs)
        }.getOrDefault(DuplexState())
    }


    init {
        viewModelScope.launch {
            val pages = imageRepository.pages()
            _pages.value = pages
            _navigationState.value = NavigationState.initial()
        }
    }

    private val thumbnailCache = ConcurrentHashMap<PageViewKey, EncodedImage?>()

    val documentUiModel: StateFlow<DocumentUiModel> =
        _pages.map { pages ->
            pages.map {
                val key = it.key()
                val jpeg = thumbnailCache.getOrPut(key) {
                    imageRepository.getThumbnail(key)
                }
                PageThumbnail(key, jpeg)
            }.toImmutableList()
        }
        .flowOn(Dispatchers.IO)
        .map { DocumentUiModel(it) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = DocumentUiModel()
        )

    private val _currentPageIndex = MutableStateFlow(0)
    private val _loadingPageId = MutableStateFlow<String?>(null)
    private val currentPageUiState: Flow<CurrentPageUiState?> =
        combine(_currentPageIndex, _pages, _loadingPageId) { index, pages, loadingId ->
            val page = pages.getOrNull(index)
            Pair(page, loadingId)
        }
            .mapLatest { (page,loadingId) ->
                page?.let {
                    val isLoading = (it.id == loadingId)
                    val canBeCropped = page.metadata != null
                    val bitmap = try {
                         imageRepository.image(it.key())?.toBitmap()
                    } catch (e: Exception) {
                        logger.e("MainViewModel", "Failed to load image for ${it.id}", e)
                        null
                    }
                    CurrentPageUiState(it.key(), bitmap, it.colorMode, canBeCropped, isLoading)
                }
            }
            .flowOn(Dispatchers.IO)

    val documentUiState: StateFlow<DocumentUiState> =
        combine(_currentPageIndex, currentPageUiState, documentUiModel) { index, page, document ->
            DocumentUiState(index, page, document)
        }
            .stateIn(
                viewModelScope, SharingStarted.Eagerly,
                DocumentUiState(0, null, DocumentUiModel())
            )

    fun onPageSelected(index: Int) {
        _currentPageIndex.value = index
    }

    fun navigateTo(destination: Screen) {
        if (destination is Screen.Main.Document) {
            require(_pages.value.isNotEmpty()) {
                "Cannot navigate to DocumentScreen with zero pages"
            }
            _currentPageIndex.value = min(_pages.value.size - 1, destination.initialPage)
        }
        _navigationState.update { it?.navigateTo(destination) }
    }

    fun navigateBack() {
        _navigationState.update { stack -> stack?.navigateBack() }
    }

    fun rotateCurrentPage(clockwise: Boolean, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            val pages = withContext(Dispatchers.IO) {
                imageRepository.rotate(currentPage().id, clockwise)
                imageRepository.pages()
            }
            _pages.value = pages
            onDone()
        }
    }

    fun movePage(id: String, newIndex: Int) {
        viewModelScope.launch {
            val pages = withContext(Dispatchers.IO) {
                imageRepository.movePage(id, newIndex)
                imageRepository.pages()
            }
            _pages.value = pages
        }
    }

    fun deleteCurrentPage(onDone: () -> Unit = {}) {
        viewModelScope.launch {
            val deletedId = currentPage().id
            val pages = withContext(Dispatchers.IO) {
                imageRepository.delete(deletedId)
                imageRepository.pages()
            }
            updateDuplexState { state ->
                state.copy(
                    frontPageIds = state.frontPageIds.filterNot { it == deletedId },
                    backPageIds = state.backPageIds.filterNot { it == deletedId },
                )
            }

            if (pages.isEmpty()) {
                navigateTo(Screen.Main.Camera)
                _currentPageIndex.value = 0
            } else if (_currentPageIndex.value >= pages.size) {
                _currentPageIndex.value = pages.size - 1
            }
            _pages.value = pages
            if (pages.isNotEmpty()) onDone()
        }
    }

    fun setCurrentPageColorMode(colorMode: ColorMode, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            val currentPage = currentPage()
            if (currentPage.colorMode != colorMode) {
                _loadingPageId.value = currentPage.id
                val pages = withContext(Dispatchers.IO) {
                    imageRepository.setColorMode(currentPage.id, colorMode)
                    imageRepository.pages()
                }
                _pages.value = pages
                _loadingPageId.value = null
                onDone()
            }
        }
    }

    fun setCurrentPageUserQuad(userQuad: Quad, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            val currentPage = currentPage()
            val totalRotation = currentPage.totalRotation()
            val rotateIterations = (4 - totalRotation.degrees / 90) % 4
            val newQuad = userQuad.rotate90(rotateIterations, ImageSize(1, 1))
            _loadingPageId.value = currentPage.id
            val pages = withContext(Dispatchers.IO) {
                imageRepository.setUserQuad(currentPage.id, newQuad)
                imageRepository.pages()
            }
            _pages.value = pages
            _loadingPageId.value = null
            onDone()
        }
    }

    fun autoCropCurrentPage(
        detectQuad: suspend (Bitmap) -> Quad?,
        onDone: () -> Unit = {},
    ) {
        viewModelScope.launch {
            val currentPage = currentPage()
            val rotation = currentPage.totalRotation()
            _loadingPageId.value = currentPage.id
            val detected = withContext(Dispatchers.IO) {
                val source = imageRepository.source(currentPage.id)
                val bytes = source?.bytes ?: return@withContext null
                val original = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@withContext null
                val rotated = if (rotation != Rotation.R0) {
                    val matrix = Matrix().apply { postRotate(rotation.degrees.toFloat()) }
                    Bitmap.createBitmap(original, 0, 0, original.width, original.height, matrix, true)
                } else {
                    original
                }
                detectQuad(rotated)
            }
            if (detected != null) {
                val rotateIterations = (4 - rotation.degrees / 90) % 4
                val newQuad = detected.rotate90(rotateIterations, ImageSize(1, 1))
                val pages = withContext(Dispatchers.IO) {
                    imageRepository.setUserQuad(currentPage.id, newQuad)
                    imageRepository.pages()
                }
                _pages.value = pages
            }
            _loadingPageId.value = null
            onDone()
        }
    }

    private fun currentPage(): ScanPage {
        val index = _currentPageIndex.value
        val pages = _pages.value
        return pages.getOrNull(index) ?: throw IllegalStateException(
            "No current page for index $index (${pages.size} pages)")
    }

    fun handleImageCaptured(capturedPage: CapturedPage) {
        val previousJob = pendingCaptureJob
        pendingCaptureJob = viewModelScope.launch {
            previousJob?.join()
            val phaseAtCapture = _duplexState.value.phase
            val replaceIndex = _rescanPageIndex.value
            var replacedIndexResult: Int? = null
            val pages = withContext(Dispatchers.IO) {
                val sourceJpeg = capturedPage.sourceJpeg.await()
                val beforePages = imageRepository.pages()
                val beforeIds = beforePages.map { it.id }.toSet()
                imageRepository.add(
                    capturedPage.pageImage,
                    sourceJpeg,
                    capturedPage.metadata,
                    capturedPage.colorMode,
                )
                val afterPages = imageRepository.pages()
                val addedId = afterPages.firstOrNull { it.id !in beforeIds }?.id
                if (addedId != null && replaceIndex != null && replaceIndex in beforePages.indices) {
                    val oldPageId = beforePages[replaceIndex].id
                    imageRepository.movePage(addedId, replaceIndex)
                    imageRepository.delete(oldPageId)
                    updateDuplexState { state ->
                        state.copy(
                            frontPageIds = state.frontPageIds.map { if (it == oldPageId) addedId else it },
                            backPageIds = state.backPageIds.map { if (it == oldPageId) addedId else it },
                        )
                    }
                    replacedIndexResult = replaceIndex
                    imageRepository.pages()
                } else {
                    if (addedId != null) {
                        when (phaseAtCapture) {
                            DuplexPhase.FRONT -> updateDuplexState {
                                it.copy(frontPageIds = it.frontPageIds + addedId)
                            }
                            DuplexPhase.BACK -> updateDuplexState {
                                it.copy(backPageIds = it.backPageIds + addedId)
                            }
                            DuplexPhase.OFF -> Unit
                        }
                    }
                    afterPages
                }
            }
            _pages.value = pages
            if (replacedIndexResult != null) {
                _rescanPageIndex.value = null
                _currentPageIndex.value = replacedIndexResult!!
                navigateTo(Screen.Main.Document(replacedIndexResult!!))
            }
        }
    }

    fun startRescanPage(pageIndex: Int) {
        _rescanPageIndex.value = pageIndex
        navigateTo(Screen.Main.Camera)
    }

    fun cancelRescanPage() {
        val idx = _rescanPageIndex.value
        _rescanPageIndex.value = null
        if (idx != null && _pages.value.isNotEmpty()) {
            navigateTo(Screen.Main.Document(idx.coerceIn(0, _pages.value.size - 1)))
        }
    }

    fun startNewDocument() {
        updateDuplexState { DuplexState() }
        _rescanPageIndex.value = null
        _activeSessionId.value = null
        activeSessionFile.delete()
        _pages.value = persistentListOf()
        thumbnailCache.clear()
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                imageRepository.clear()
            }
        }
    }

    fun syncActiveSessionToHistory(
        repository: ScanHistoryRepository,
        folderId: String?,
        titleOverride: String? = null,
    ) {
        val currentPages = _pages.value
        if (currentPages.isEmpty()) return
        viewModelScope.launch {
            val savedId = withContext(Dispatchers.IO) {
                val firstThumb = currentPages.firstOrNull()?.let { firstPage ->
                    val jpeg = imageRepository.getThumbnail(firstPage.key())
                    jpeg?.bytes
                }
                val item = repository.saveSession(
                    sessionId = _activeSessionId.value,
                    title = titleOverride ?: "",
                    activeScanRootDir = imageRepository.scanRootDir,
                    pageCount = currentPages.size,
                    folderId = folderId,
                    thumbnailBytes = firstThumb,
                )
                activeSessionFile.writeText(item.id)
                item.id
            }
            _activeSessionId.value = savedId
        }
    }

    fun openSavedDocument(
        item: ScanHistoryItem,
        repository: ScanHistoryRepository,
        onFallbackReadOnlyPdf: () -> Unit,
    ) {
        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                if (repository.loadSessionInto(item, imageRepository.scanRootDir)) {
                    imageRepository.reloadFromDisk()
                } else {
                    null
                }
            }
            if (loaded != null) {
                thumbnailCache.clear()
                _activeSessionId.value = item.id
                _duplexState.value = loadDuplexState()
                _pages.value = loaded
                _currentPageIndex.value = 0
                navigateTo(Screen.Main.Document(0))
            } else {
                onFallbackReadOnlyPdf()
            }
        }
    }

    fun deleteAllPages() {
        startNewDocument()
        _currentPageIndex.value = 0
        navigateTo(Screen.Main.Camera)
    }

    fun deleteLastPage() {
        viewModelScope.launch {
            yield()
            pendingCaptureJob?.join()
            val lastId = _pages.value.lastOrNull()?.id ?: return@launch
            val pages = withContext(Dispatchers.IO) {
                imageRepository.delete(lastId)
                imageRepository.pages()
            }
            updateDuplexState { state ->
                state.copy(
                    frontPageIds = state.frontPageIds.filterNot { it == lastId },
                    backPageIds = state.backPageIds.filterNot { it == lastId },
                )
            }
            _pages.value = pages
            if (_currentPageIndex.value >= pages.size) {
                _currentPageIndex.value = (pages.size - 1).coerceAtLeast(0)
            }
        }
    }

    fun toggleDuplexMode() {
        val current = _duplexState.value
        when (current.phase) {
            DuplexPhase.OFF -> updateDuplexState { DuplexState(phase = DuplexPhase.FRONT) }
            DuplexPhase.FRONT -> updateDuplexState { DuplexState() }
            DuplexPhase.BACK -> finishDuplexAndArrange {}
        }
    }

    fun startDuplexBackPhase() {
        viewModelScope.launch {
            yield()
            pendingCaptureJob?.join()
            val current = _duplexState.value
            if (current.phase == DuplexPhase.FRONT && current.frontPageIds.isNotEmpty()) {
                updateDuplexState { it.copy(phase = DuplexPhase.BACK) }
            }
        }
    }

    fun finishDuplexAndArrange(onComplete: () -> Unit) {
        viewModelScope.launch {
            yield()
            pendingCaptureJob?.join()
            val state = _duplexState.value
            if (state.phase == DuplexPhase.BACK && state.frontPageIds.isNotEmpty() && state.backPageIds.isNotEmpty()) {
                val pages = withContext(Dispatchers.IO) {
                    val allPages = imageRepository.pages()
                    val firstFrontId = state.frontPageIds.firstOrNull()
                    val startIndex = allPages.indexOfFirst { it.id == firstFrontId }.coerceAtLeast(0)
                    val existingIds = allPages.map { it.id }.toSet()
                    val validFronts = state.frontPageIds.filter { it in existingIds }
                    val validBacks = state.backPageIds.filter { it in existingIds }
                    val interleaved = interleaveDuplexIds(validFronts, validBacks)
                    interleaved.forEachIndexed { offset, id ->
                        imageRepository.movePage(id, startIndex + offset)
                    }
                    imageRepository.pages()
                }
                _pages.value = pages
            }
            updateDuplexState { DuplexState() }
            onComplete()
        }
    }

    // handled above in handleImageCaptured

    private val _cropInitState = MutableStateFlow<CropInitState>(CropInitState.Loading)
    val cropInitState: StateFlow<CropInitState> = _cropInitState

    private var cropInitialStateJob: Job? = null
    fun onClickOnCropButton() {
        cropInitialStateJob?.cancel()
        cropInitialStateJob = viewModelScope.launch {
            _cropInitState.value = CropInitState.Loading

            val page = currentPage()

            val metadata = page.metadata
            val rotation = page.totalRotation()

            val bitmap = withContext(Dispatchers.IO) {
                val source = imageRepository.source(page.id)
                val bytes = source?.bytes ?: return@withContext null

                val original = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                if (original != null && rotation != Rotation.R0) {
                    val matrix = Matrix().apply { postRotate(rotation.degrees.toFloat()) }
                    Bitmap.createBitmap(
                        original, 0, 0, original.width, original.height, matrix, true
                    )
                } else {
                    original
                }
            }

            val quad = metadata?.normalizedQuad?.rotate90(
                rotation.degrees / 90,
                ImageSize(1, 1)
            )

            _cropInitState.value = if (bitmap == null || quad == null)
                CropInitState.Error
            else
                CropInitState.Ready(page.id, bitmap, quad)
            navigateTo(Screen.Main.EditImage)
        }

    }

    companion object {
        fun interleaveDuplexIds(frontIds: List<String>, backIds: List<String>): List<String> {
            return buildList(frontIds.size + backIds.size) {
                val maxLen = maxOf(frontIds.size, backIds.size)
                for (i in 0 until maxLen) {
                    if (i < frontIds.size) add(frontIds[i])
                    if (i < backIds.size) add(backIds[i])
                }
            }
        }
    }
}
