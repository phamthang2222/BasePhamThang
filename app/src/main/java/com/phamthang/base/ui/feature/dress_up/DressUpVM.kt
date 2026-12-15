package com.phamthang.base.ui.feature.dress_up

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.phamthang.base.model.outfit.DressUpCharacter
import com.phamthang.base.model.outfit.Outfit
import com.phamthang.base.model.outfit.OutfitCatalog
import com.phamthang.base.model.outfit.OutfitCategory
import com.phamthang.base.model.outfit.OutfitItem
import com.phamthang.base.repository.DressUpRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface DressUpUiState {
    data object Loading : DressUpUiState

    data class Ready(
        val character: DressUpCharacter,
        val selectedCategory: OutfitCategory,
        val outfit: Outfit
    ) : DressUpUiState {
        val categories: List<OutfitCategory>
            get() = OutfitCategory.entries.filter { !character.catalog.items[it].isNullOrEmpty() }

        val visibleItems: List<OutfitItem>
            get() = character.catalog.items[selectedCategory].orEmpty()
    }

    data class Error(val message: String) : DressUpUiState
}

@HiltViewModel
class DressUpVM @Inject constructor(
    private val repository: DressUpRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<DressUpUiState>(DressUpUiState.Loading)
    val uiState: StateFlow<DressUpUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun load() {
        _uiState.value = DressUpUiState.Loading
        viewModelScope.launch {
            repository.loadCharacter()
                .onSuccess { character ->
                    _uiState.value = DressUpUiState.Ready(
                        character = character,
                        selectedCategory = OutfitCategory.CLOTHES,
                        outfit = defaultOutfit(character.catalog)
                    )
                }
                .onFailure { _uiState.value = DressUpUiState.Error(it.message.orEmpty()) }
        }
    }

    fun selectCategory(category: OutfitCategory) = updateReady { it.copy(selectedCategory = category) }

    /** Wears [item]; tapping the worn item again takes it off if its slot is optional. */
    fun toggleItem(item: OutfitItem) = updateReady { state ->
        val worn = state.outfit[item.category] == item.skinName
        val newSkin = if (worn && item.category.optional) null else item.skinName
        state.copy(outfit = state.outfit + (item.category to newSkin))
    }

    fun randomize() = updateReady { state ->
        val outfit = state.character.catalog.items.mapValues { (category, items) ->
            val pool = items.map { it.skinName } + if (category.optional) listOf(null) else emptyList()
            pool.randomOrNull()
        }
        state.copy(outfit = outfit)
    }

    private fun updateReady(transform: (DressUpUiState.Ready) -> DressUpUiState.Ready) {
        _uiState.update { state -> if (state is DressUpUiState.Ready) transform(state) else state }
    }

    private fun defaultOutfit(catalog: OutfitCatalog): Outfit =
        catalog.items.mapValues { (category, items) ->
            val preferred = DEFAULT_SKINS.firstOrNull { name -> items.any { it.skinName == name } }
            when {
                preferred != null -> preferred
                category.optional -> null
                else -> items.firstOrNull()?.skinName
            }
        }

    private companion object {
        val DEFAULT_SKINS = listOf(
            "clothes/dress-blue",
            "legs/boots-pink",
            "hair/long-blue-with-scarf",
            "eyes/violet",
            "eyelids/girly",
            "nose/short"
        )
    }
}
