package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.AppLanguage
import com.example.data.model.MenuCatalogDefaults
import com.example.data.model.MenuItem
import com.example.localization.AppStrings
import com.example.ui.components.DishDetailSheet
import com.example.ui.components.GoogleSignInButton
import com.example.ui.components.MenuItemCard
import com.example.ui.components.StatusPill
import kotlinx.coroutines.launch

/**
 * Unauthenticated guest menu browsing screen.
 * Strictly reads ONLY bundled MenuCatalogDefaults (zero Firestore queries/listeners while unauthenticated).
 * Gates cart/checkout/orders/account behind Google Sign-In via CredentialManager.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GuestBrowseScreen(
    language: AppLanguage,
    strings: AppStrings,
    onToggleLanguage: () -> Unit,
    onAuthSuccess: () -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategoryId by remember { mutableStateOf("ALL") }
    var selectedDish by remember { mutableStateOf<MenuItem?>(null) }

    val categories = MenuCatalogDefaults.categories
    val config = MenuCatalogDefaults.defaultPublicConfig
    val filteredItems = remember(searchQuery, selectedCategoryId) {
        MenuCatalogDefaults.menuItems.filter { item ->
            val catMatch = selectedCategoryId == "ALL" || item.categoryId == selectedCategoryId
            val q = searchQuery.trim().lowercase()
            val qMatch = q.isBlank() ||
                item.nameEn.lowercase().contains(q) ||
                item.nameUr.contains(q) ||
                item.ingredients.lowercase().contains(q) ||
                item.keywords.any { it.lowercase().contains(q) }
            catMatch && qMatch
        }
    }

    fun promptSignInMessage() {
        scope.launch {
            snackbarHostState.showSnackbar(strings.signInRequiredCheckout)
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(strings.brandName, style = MaterialTheme.typography.headlineSmall)
                        Text(
                            strings.tagline,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = onToggleLanguage,
                        modifier = Modifier.testTag("guest_language_toggle")
                    ) {
                        Icon(Icons.Filled.Language, contentDescription = "Switch Language")
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            MaterialTheme.colorScheme.primary,
                                            MaterialTheme.colorScheme.secondary
                                        )
                                    )
                                )
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StatusPill(
                                text = if (config.orderingOpen) strings.openNow else strings.closedNow,
                                isPositive = config.orderingOpen
                            )
                            Text(
                                text = strings.browseMenuFirst,
                                style = MaterialTheme.typography.headlineSmall,
                                color = Color.White
                            )
                            Text(
                                text = strings.signInRequiredCheckout,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.92f)
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Filled.LocationOn,
                                    contentDescription = null,
                                    tint = Color.White
                                )
                                Text(
                                    text = " ${config.outletAddress}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            GoogleSignInButton(
                                label = strings.signInWithGoogle,
                                onAuthSuccess = onAuthSuccess,
                                onAuthError = { msg ->
                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        placeholder = { Text(strings.searchHint) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("guest_search_input"),
                        shape = RoundedCornerShape(14.dp)
                    )
                }

                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = selectedCategoryId == "ALL",
                                onClick = { selectedCategoryId = "ALL" },
                                label = { Text(strings.allItems) }
                            )
                        }
                        items(categories, key = { it.id }) { cat ->
                            FilterChip(
                                selected = selectedCategoryId == cat.id,
                                onClick = { selectedCategoryId = cat.id },
                                label = { Text(if (language == AppLanguage.UR) cat.nameUr else cat.nameEn) }
                            )
                        }
                    }
                }

                item {
                    Text(
                        text = strings.taxInclusiveNote,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                items(filteredItems, key = { it.id }) { dish ->
                    MenuItemCard(
                        item = dish,
                        language = language,
                        strings = strings,
                        isFavourite = false,
                        onToggleFavourite = { promptSignInMessage() },
                        onCardClick = { selectedDish = dish },
                        onQuickAdd = { promptSignInMessage() }
                    )
                }
            }
        }
    }

    selectedDish?.let { dish ->
        DishDetailSheet(
            item = dish,
            reviews = emptyList(),
            language = language,
            strings = strings,
            isFavourite = false,
            onToggleFavourite = { promptSignInMessage() },
            onDismiss = { selectedDish = null },
            onAddToCart = { _, _, _ -> promptSignInMessage() }
        )
    }
}
