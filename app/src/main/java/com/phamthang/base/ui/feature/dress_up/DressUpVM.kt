package com.phamthang.base.ui.feature.dress_up

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.phamthang.base.model.outfit.DressUpCharacter
import com.phamthang.base.model.outfit.DressUpCharacterSpec
import com.phamthang.base.model.outfit.Outfit
import com.phamthang.base.model.outfit.OutfitCatalog
import com.phamthang.base.model.outfit.OutfitCategory
import com.phamthang.base.model.outfit.OutfitItem
import com.phamthang.base.repository.DressUpRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface DressUpUiState {
    val spec: DressUpCharacterSpec

    data class Loading(override val spec: DressUpCharacterSpec) : DressUpUiState

    data class Ready(
        val character: DressUpCharacter,
        val selectedCategory: OutfitCategory,
        val outfit: Outfit
    ) : DressUpUiState {
        override val spec: DressUpCharacterSpec get() = character.spec

        val categories: List<OutfitCategory>
            get() = OutfitCategory.entries.filter { !character.catalog.items[it].isNullOrEmpty() }

        val visibleItems: List<OutfitItem>
            get() = character.catalog.items[selectedCategory].orEmpty()

        val wornItems: List<OutfitItem>
            get() = outfit.values.mapNotNull { character.catalog.find(it) }
    }

    data class Error(override val spec: DressUpCharacterSpec, val message: String) : DressUpUiState
}

@HiltViewModel
class DressUpVM @Inject constructor(
    private val repository: DressUpRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<DressUpUiState>(DressUpUiState.Loading(DressUpCharacterSpec.FRONT_VIEW))
    val uiState: StateFlow<DressUpUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

    init {
        load(DressUpCharacterSpec.FRONT_VIEW)
    }

    fun retry() = load(_uiState.value.spec)

    fun selectCharacter(spec: DressUpCharacterSpec) {
        if (spec != _uiState.value.spec) load(spec)
    }

    private fun load(spec: DressUpCharacterSpec) {
        loadJob?.cancel()
        _uiState.value = DressUpUiState.Loading(spec)
        loadJob = viewModelScope.launch {
            repository.loadCharacter(spec)
                .onSuccess { character ->
                    val categories = OutfitCategory.entries.filter { !character.catalog.items[it].isNullOrEmpty() }
                    _uiState.value = DressUpUiState.Ready(
                        character = character,
                        selectedCategory = categories.firstOrNull() ?: OutfitCategory.CLOTHES,
                        outfit = defaultOutfit(character.catalog, spec.defaultItemIds)
                    )
                }
                .onFailure { _uiState.value = DressUpUiState.Error(spec, it.message.orEmpty()) }
        }
    }

    fun selectCategory(category: OutfitCategory) = updateReady { it.copy(selectedCategory = category) }

    /** Wears [item]; tapping the worn item again takes it off if its category is optional. */
    fun toggleItem(item: OutfitItem) = updateReady { state ->
        val worn = state.outfit[item.category] == item.id
        val newId = if (worn && item.category.optional) null else item.id
        state.copy(outfit = state.outfit + (item.category to newId))
    }

    fun randomize() = updateReady { state ->
        val outfit = state.character.catalog.items.mapValues { (category, items) ->
            val pool = items.map { it.id } + if (category.optional) listOf(null) else emptyList()
            pool.randomOrNull()
        }
        state.copy(outfit = outfit)
    }

    private fun updateReady(transform: (DressUpUiState.Ready) -> DressUpUiState.Ready) {
        _uiState.update { state -> if (state is DressUpUiState.Ready) transform(state) else state }
    }

    private fun defaultOutfit(catalog: OutfitCatalog, defaultIds: List<String>): Outfit =
        catalog.items.mapValues { (category, items) ->
            val preferred = items.firstOrNull { it.id in defaultIds }?.id
            when {
                preferred != null -> preferred
                category.optional -> null
                else -> items.firstOrNull()?.id
            }
        }
}
