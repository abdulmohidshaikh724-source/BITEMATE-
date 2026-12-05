package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.MenuItem
import com.example.data.repository.AiDraftCartSuggestion
import com.example.ui.viewmodel.AiChatUiState
import com.example.ui.viewmodel.ChatBubble

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiAssistantScreen(
    messages: List<ChatBubble>,
    chatState: AiChatUiState,
    draftCart: AiDraftCartSuggestion?,
    menuItems: List<MenuItem>,
    onSendMessage: (String) -> Unit,
    onGenerateDraftCart: (String) -> Unit,
    onSaveDraftCart: (AiDraftCartSuggestion) -> Unit
) {
    var input by remember { mutableStateOf("") }
    val menuById = remember(menuItems) { menuItems.associateBy { it.id } }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Row(
                    Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text("BITEMATE AI Food Assistant", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Grounded in live menu & prices. Prepares draft carts for your review — never auto-orders or auto-pays.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AssistChip(
                    onClick = { onSendMessage("Recommend popular dishes under Rs. 700") },
                    label = { Text("Under Rs. 700") }
                )
                AssistChip(
                    onClick = { onSendMessage("What vegetarian dishes and allergens are on the menu?") },
                    label = { Text("Veg & Allergens") }
                )
                AssistChip(
                    onClick = { onSendMessage("Explain my latest order status and delivery fees") },
                    label = { Text("Order & Delivery Info") }
                )
                AssistChip(
                    onClick = { onGenerateDraftCart("Dinner combo for 2 people under Rs. 1500 with drinks") },
                    label = { Text("Build Rs.1500 Draft Cart") }
                )
            }

            if (draftCart != null) {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Draft Cart Suggestion: ${draftCart.cartName}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        if (draftCart.note.isNotBlank()) {
                            Text(draftCart.note, style = MaterialTheme.typography.bodySmall)
                        }
                        var estTotal = 0L
                        draftCart.items.forEach { (id, qty) ->
                            val dish = menuById[id]
                            if (dish != null) {
                                estTotal += dish.pricePkr * qty
                                Text("• ${qty}x ${dish.nameEn} — Rs. ${dish.pricePkr * qty}")
                            }
                        }
                        Text("Estimated Subtotal (tax incl.): Rs. $estTotal", fontWeight = FontWeight.Bold)
                        Button(onClick = { onSaveDraftCart(draftCart) }) {
                            Icon(Icons.Filled.AddShoppingCart, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Save as Draft Cart to Review & Checkout")
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(messages) { msg ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (msg.isUser) Arrangement.End else Arrangement.Start
                    ) {
                        Surface(
                            color = if (msg.isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.widthIn(max = 520.dp)
                        ) {
                            Text(
                                text = msg.text,
                                color = if (msg.isUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                when (chatState) {
                    is AiChatUiState.Loading -> {
                        item {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Text("Thinking with live BITEMATE menu...", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    is AiChatUiState.Streaming -> {
                        item {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.widthIn(max = 520.dp)
                            ) {
                                Text(
                                    text = chatState.partialText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }
                    is AiChatUiState.Error -> {
                        item {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(
                                    text = chatState.message,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }
                    AiChatUiState.Idle -> Unit
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    placeholder = { Text("Ask about dishes, budget, allergens, or draft cart...") },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ai_chat_input"),
                    maxLines = 3
                )
                IconButton(
                    onClick = {
                        val txt = input.trim()
                        if (txt.isNotBlank()) {
                            input = ""
                            onSendMessage(txt)
                        }
                    },
                    enabled = chatState !is AiChatUiState.Loading && chatState !is AiChatUiState.Streaming,
                    modifier = Modifier.testTag("ai_chat_send")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send")
                }
            }
        }
    }
}
