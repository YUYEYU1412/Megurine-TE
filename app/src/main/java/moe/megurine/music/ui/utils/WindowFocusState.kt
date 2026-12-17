package moe.megurine.music.ui.utils
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

internal object WindowFocusState {
    var focused: Boolean by mutableStateOf(true)
}
