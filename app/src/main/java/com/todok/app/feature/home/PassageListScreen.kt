package com.todok.app.feature.home

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.todok.app.core.designsystem.*
import com.todok.app.core.ui.*
import com.todok.app.domain.model.*
import com.todok.app.domain.repository.PassageRepository
import com.todok.app.domain.repository.ReadingRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** 낭독 리스트(HM-10)와 청취 리스트(HM-20)가 공유하는 필터 상태. 화면에 들어올 때마다 초기화된다(H-04). */
data class FilterState(val category: PassageCategory? = null, val difficulties: Set<Difficulty> = emptySet())

// ---------------- 낭독 리스트 HM-10 ----------------

@HiltViewModel
class PassageListViewModel @Inject constructor(private val repo: PassageRepository) : BaseViewModel() {
    private val _filter = MutableStateFlow(FilterState())
    val filter: StateFlow<FilterState> = _filter.asStateFlow()
    private val _items = MutableStateFlow<Load<List<Passage>>>(Load.Loading)
    val items: StateFlow<Load<List<Passage>>> = _items.asStateFlow()

    init { reload() }

    fun setCategory(c: PassageCategory?) { _filter.value = _filter.value.copy(category = c); reload() }
    fun toggleDifficulty(d: Difficulty) {
        val cur = _filter.value.difficulties
        _filter.value = _filter.value.copy(difficulties = if (d in cur) cur - d else cur + d)
        reload()
    }

    /** 낭독 길이는 하나만 고른다(null 이면 전체). */
    fun setLength(d: Difficulty?) {
        _filter.value = _filter.value.copy(difficulties = if (d == null) emptySet() else setOf(d))
        reload()
    }

    fun reload() {
        _items.value = Load.Loading
        viewModelScope.launch {
            val f = _filter.value
            // TODO(시연 전용): 촬영 때 표지 있는 글 5종을 위에 보이려는 임시 정렬. 촬영 후 제거하고 정해진 정렬 규칙(PM 문서 확정)으로 바꾼다.
            _items.value = loadCatching { repo.passages(f.category, f.difficulties).sortedBy { it.coverUrl.isNullOrBlank() && it.coverRes == null } }
        }
    }
}

/** 카테고리(단일) + 난이도(복수) 칩 */
@Composable
fun FilterChips(filter: FilterState, onCategory: (PassageCategory?) -> Unit, onDifficulty: (Difficulty) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TodokChip("전체", filter.category == null) { onCategory(null) }
            PassageCategory.entries.forEach { c -> TodokChip(c.label, filter.category == c) { onCategory(c) } }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Difficulty.entries.forEach { d -> TodokChip(d.label, d in filter.difficulties) { onDifficulty(d) } }
        }
    }
}

// ---------------- 청취 리스트 HM-20 ----------------

@HiltViewModel
class ListenListViewModel @Inject constructor(private val repo: ReadingRepository) : BaseViewModel() {
    private val _filter = MutableStateFlow(FilterState())
    val filter: StateFlow<FilterState> = _filter.asStateFlow()
    private val _items = MutableStateFlow<Load<List<Reading>>>(Load.Loading)
    val items: StateFlow<Load<List<Reading>>> = _items.asStateFlow()

    init { reload() }

    fun setCategory(c: PassageCategory?) { _filter.value = _filter.value.copy(category = c); reload() }
    fun toggleDifficulty(d: Difficulty) {
        val cur = _filter.value.difficulties
        _filter.value = _filter.value.copy(difficulties = if (d in cur) cur - d else cur + d)
        reload()
    }

    /** 낭독 길이는 하나만 고른다(null 이면 전체). */
    fun setLength(d: Difficulty?) {
        _filter.value = _filter.value.copy(difficulties = if (d == null) emptySet() else setOf(d))
        reload()
    }

    fun reload() {
        _items.value = Load.Loading
        viewModelScope.launch {
            val f = _filter.value
            _items.value = loadCatching { repo.feed(f.category, f.difficulties) }
        }
    }
}
