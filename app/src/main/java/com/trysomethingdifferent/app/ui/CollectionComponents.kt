package com.trysomethingdifferent.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@Composable
internal fun CollectionSearch(
    value: String,
    hint: String,
    onValueChange: (String) -> Unit,
) {
    val focus = LocalFocusManager.current
    OutlinedTextField(
        value = value,
        onValueChange = { onValueChange(it.take(80)) },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedContainerColor = WhitePaper,
            focusedContainerColor = WhitePaper,
            unfocusedBorderColor = Line,
        ),
        singleLine = true,
        placeholder = {
            Text(hint, color = Muted, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        leadingIcon = { Mark(Glyph.Search, color = Muted) },
        trailingIcon = if (value.isEmpty()) null else {
            {
                IconButton(
                    onClick = { onValueChange("") },
                    modifier = Modifier.semantics { contentDescription = "清空搜索" },
                ) { Mark(Glyph.Close, color = Forest) }
            }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
    )
}

@Composable
internal fun CollectionList(state: LazyListState, content: LazyListScope.() -> Unit) {
    val scope = rememberCoroutineScope()
    val showTop by remember(state) { derivedStateOf { state.firstVisibleItemIndex >= 4 } }
    Box(Modifier.fillMaxSize().imePadding()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = state,
            contentPadding = PaddingValues(bottom = 80.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
        AnimatedVisibility(visible = showTop, modifier = Modifier.align(Alignment.BottomEnd).padding(bottom = 16.dp)) {
            FloatingActionButton(
                onClick = { scope.launch { state.animateScrollToItem(0) } },
                modifier = Modifier.size(48.dp).semantics { contentDescription = "回到顶部" },
                shape = CircleShape,
                containerColor = Forest,
            ) { Mark(Glyph.Arrow, Modifier.rotate(-90f), WhitePaper) }
        }
    }
}

@Composable
internal fun CollectionMessage(
    title: String,
    description: String,
    action: String,
    onClick: () -> Unit,
    art: @Composable () -> Unit = { Mark(Glyph.Search, Modifier.size(36.dp), Forest) },
) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        art()
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center, color = Ink)
        Text(description, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, color = Muted)
        Primary(action, onClick, Modifier.padding(top = 6.dp))
    }
}
