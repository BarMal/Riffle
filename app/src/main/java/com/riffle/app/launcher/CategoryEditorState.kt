package com.riffle.app.launcher

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.riffle.core.domain.launcher.summon.SummonCollectionId

private const val PATH_SEPARATOR = "\n"

/** What the category editor has open, as plain strings so it survives rotation. */
@Stable
internal class CategoryEditorState(
    private val pathState: MutableState<String>,
    private val intoState: MutableState<String?>,
    selectedState: MutableState<String?>,
    otherOpenState: MutableState<Boolean>,
    addingToState: MutableState<String?>,
    renamingState: MutableState<String?>,
) {
    /** The categories open, outermost first. */
    var path: List<SummonCollectionId>
        get() = pathState.value.split(PATH_SEPARATOR).filter(String::isNotEmpty).map(::SummonCollectionId)
        set(value) {
            pathState.value = value.joinToString(PATH_SEPARATOR) { it.value }
        }

    /** The category the move ring is asking about ("itself or one of those inside it"), when it is. */
    var into: SummonCollectionId?
        get() = intoState.value?.let(::SummonCollectionId)
        set(value) {
            intoState.value = value?.value
        }

    /** The selected app, as its identity's text. */
    var selected: String? by selectedState
    var otherOpen: Boolean by otherOpenState

    /** The category a new one is being named inside; the empty text means among the roots. */
    var addingTo: String? by addingToState

    /** The category being renamed. */
    var renaming: String? by renamingState
}

@Composable
internal fun rememberCategoryEditorState(): CategoryEditorState =
    CategoryEditorState(
        pathState = rememberSaveable { mutableStateOf("") },
        intoState = rememberSaveable { mutableStateOf<String?>(null) },
        selectedState = rememberSaveable { mutableStateOf<String?>(null) },
        otherOpenState = rememberSaveable { mutableStateOf(false) },
        addingToState = rememberSaveable { mutableStateOf<String?>(null) },
        renamingState = rememberSaveable { mutableStateOf<String?>(null) },
    )
