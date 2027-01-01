package com.xxxx.emby_tv.ui.viewmodel

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.xxxx.emby_tv.data.remote.ResumeWatch
import com.xxxx.emby_tv.data.repository.EmbyRepository
import com.xxxx.emby_tv.data.model.BaseItemDto
import com.xxxx.emby_tv.util.CollectionRefresh
import com.xxxx.emby_tv.util.ErrorHandler
import com.xxxx.emby_tv.util.HomeLaunch
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * 首页 ViewModel
 * 
 * 职责：
 * - 加载继续观看列表
 * - 加载媒体库最新内容
 */
class HomeViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = EmbyRepository.getInstance(application)

    // === 首页数据 ===
    var resumeItems by mutableStateOf<List<BaseItemDto>?>(null)
        private set
    var libraryLatestItems by mutableStateOf<List<BaseItemDto>?>(null)
        private set

    // === 加载状态 ===
    var isLoading by mutableStateOf(false)
        private set
    var errorMessage by mutableStateOf<String?>(null)
        private set

    init {
        showHome(CollectionRefresh.Visit.First)
    }

    /**
     * Reloads continue-watching and latest rows.
     * Returning from detail, library, or search uses this and does not scan box sets.
     */
    fun loadData() {
        showHome(CollectionRefresh.Visit.Return)
    }

    /**
     * Explicit reload. Also refreshes the box catalog once.
     */
    fun refresh() {
        showHome(CollectionRefresh.Visit.User)
    }

    private fun showHome(visit: CollectionRefresh.Visit) {
        if (!repository.isLoggedIn) {
            resumeItems = emptyList()
            libraryLatestItems = emptyList()
            return
        }
        val warm: (suspend () -> Unit)? = when (visit) {
            CollectionRefresh.Visit.Return -> null
            CollectionRefresh.Visit.First -> {
                { repository.warmCollectionCatalog(force = false) }
            }
            CollectionRefresh.Visit.User -> {
                { repository.warmCollectionCatalog(force = true) }
            }
        }
        HomeLaunch.start(
            viewModelScope,
            loadContent = { loadHomeContent(refreshLatest = visit != CollectionRefresh.Visit.Return || libraryLatestItems == null) },
            warmCollections = warm,
        )
    }

    private suspend fun loadHomeContent(refreshLatest: Boolean) {
        isLoading = true
        errorMessage = null

        try {
            coroutineScope {
                val resumeDeferred = async {
                    try { repository.getResumeItems() }
                    catch (e: Exception) { errorMessage = e.message; emptyList() }
                }
                if (refreshLatest) {
                    val latestDeferred = async {
                        try { repository.getLatestItems() }
                        catch (e: Exception) { errorMessage = e.message; emptyList() }
                    }
                    resumeItems = resumeDeferred.await()
                    libraryLatestItems = latestDeferred.await()
                } else {
                    // Returning to home, including from playback: keep the latest
                    // rows already on screen. Only continue-watching is fetched again.
                    resumeItems = resumeDeferred.await()
                }
            }
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            if (errorMessage == null) errorMessage = e.message
            if (refreshLatest) {
                resumeItems = emptyList()
                libraryLatestItems = emptyList()
            }
        } finally {
            isLoading = false
        }
    }

    /**
     * 获取下一集信息
     */
    fun playNextUp(seriesId: String, onResult: (BaseItemDto) -> Unit) {
        viewModelScope.launch {
            try {
                val itemsArray = repository.getShowsNextUp(seriesId)
                val items = itemsArray.ifEmpty {
                    repository.getSeriesList(seriesId)
                }
                if (items.isNotEmpty()) {
                    onResult(items.first())
                }
            } catch (e: Exception) {
                ErrorHandler.logError("HomeViewModel", "加载数据失败", e)
            }
        }
    }

    fun clearError() {
        errorMessage = null
    }

    /**
     * Removes one continue-watching card after the server accepts it.
     * A failed call leaves the list as it was.
     */
    fun clearResume(item: BaseItemDto, onResult: (Boolean) -> Unit) {
        val id = ResumeWatch.targetId(item)
        if (id == null) {
            onResult(false)
            return
        }
        viewModelScope.launch {
            val ok = try {
                repository.clearResume(id)
            } catch (e: Exception) {
                ErrorHandler.logError("HomeViewModel", "清除继续观看失败", e)
                false
            }
            if (ok) {
                resumeItems = resumeItems.orEmpty().filterNot { it.id == id }
            }
            onResult(ok)
        }
    }
}
