package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.AppLanguage
import com.example.data.model.FoodCategory
import com.example.data.model.FoodType
import com.example.data.model.ItemReview
import com.example.data.model.MenuItem
import com.example.data.model.PublicBusinessConfig
import com.example.data.model.SavedCart
import com.example.localization.AppStrings
import com.example.ui.components.DishArtworkBox
import com.example.ui.components.DishDetailSheet
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MenuItemCard
import com.example.ui.components.StatusPill
import com.example.ui.components.foodVectorForKey
import com.example.ui.viewmodel.MenuSortOption
import kotlin.math.roundToInt

@Composable
fun HomeScreen(
    config: PublicBusinessConfig,
    categories: List<FoodCategory>,
    menuItems: List<MenuItem>,
    favouriteIds: Set<String>,
    recentlyViewedIds: List<String>,
    savedCarts: List<SavedCart>,
    reviews: List<ItemReview>,
    language: AppLanguage,
    strings: AppStrings,
    onOpenMenuWithCategory: (String) -> Unit,
    onOpenCarts: () -> Unit,
    onOpenAiAssistant: () -> Unit,
    onToggleFavourite: (MenuItem, Boolean) -> Unit,
    onRecordViewed: (String) -> Unit,
    onAddToCart: (MenuItem, Int, String, String) -> Unit
) {
    var selectedDish by remember { mutableStateOf<MenuItem?>(null) }
    var homeSearch by remember { mutableStateOf("") }

    val visibleCategories = remember(categories) { categories.filter { it.visible } }
    val popularItems = remember(menuItems) { menuItems.filter { it.popular }.take(8) }
    val featuredItems = remember(menuItems) { menuItems.filter { it.featured }.take(6) }
    val offerItems = remember(menuItems) {
        menuItems.filter { it.promoBadge.isNotBlank() || it.originalPricePkr > it.pricePkr }
    }
    val favItems = remember(menuItems, favouriteIds) { menuItems.filter { it.id in favouriteIds } }
    val recentItems = remember(menuItems, recentlyViewedIds) {
        val map = menuItems.associateBy { it.id }
        recentlyViewedIds.mapNotNull { map[it] }
    }

    val quickSearchResults = remember(homeSearch, menuItems) {
        val q = homeSearch.trim().lowercase()
        if (q.isBlank()) emptyList()
        else menuItems.filter {
            it.nameEn.lowercase().contains(q) ||
                it.nameUr.contains(q) ||
                it.ingredients.lowercase().contains(q) ||
                it.keywords.any { k -> k.lowercase().contains(q) }
        }
    }

    val totalCartItems = remember(savedCarts) { savedCarts.sumOf { cart -> cart.items.sumOf { it.quantity } } }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Hero & Open/Closed Banner
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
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
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPill(
                                text = if (config.orderingOpen) strings.openNow else strings.closedNow,
                                isPositive = config.orderingOpen
                            )
                            Surface(
                                color = Color.White.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .clickable(onClick = onOpenCarts)
                                    .testTag("home_cart_badge")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Filled.ShoppingBag, contentDescription = "Carts", tint = Color.White, modifier = Modifier.size(16.dp))
                                    Text("$totalCartItems", color = Color.White, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }

                        Text(
                            text = config.tagline,
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White
                        )
                        Text(
                            text = config.outletAddress,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                        if (!config.orderingOpen) {
                            Surface(
                                color = Color.Black.copy(alpha = 0.35f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(
                                    text = listOf(config.closureNotice, config.nextOpeningText)
                                        .filter { it.isNotBlank() }
                                        .joinToString(" • ")
                                        .ifBlank { "Ordering is temporarily paused. You may browse and manage carts." },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            AssistChip(
                                onClick = { onOpenMenuWithCategory("ALL") },
                                label = { Text("Explore Menu", color = Color.White) },
                                leadingIcon = {
                                    Icon(Icons.Filled.RestaurantMenu, contentDescription = null, tint = Color.White)
                                }
                            )
                            AssistChip(
                                onClick = onOpenAiAssistant,
                                label = { Text(strings.aiFoodAssistant, color = Color.White) },
                                leadingIcon = {
                                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = Color.White)
                                }
                            )
                        }
                    }
                }
            }

            // Search Bar
            item {
                OutlinedTextField(
                    value = homeSearch,
                    onValueChange = { homeSearch = it },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    placeholder = { Text(strings.searchHint) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_search_input")
                )
            }

            if (homeSearch.isNotBlank()) {
                item {
                    Text(
                        text = "Search Results (${quickSearchResults.size})",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                if (quickSearchResults.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Filled.Search,
                            title = "No matching dishes",
                            subtitle = "Try searching biryani, burger, BBQ, or check all categories."
                        )
                    }
                } else {
                    items(quickSearchResults, key = { it.id }) { dish ->
                        MenuItemCard(
                            item = dish,
                            language = language,
                            strings = strings,
                            isFavourite = dish.id in favouriteIds,
                            onToggleFavourite = { onToggleFavourite(dish, dish.id in favouriteIds) },
                            onCardClick = {
                                onRecordViewed(dish.id)
                                selectedDish = dish
                            },
                            onQuickAdd = { onAddToCart(dish, 1, dish.customOptions.firstOrNull().orEmpty(), "") }
                        )
                    }
                }
            } else {
                // Categories Carousel
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(strings.categories, style = MaterialTheme.typography.titleLarge)
                        TextButton(onClick = { onOpenMenuWithCategory("ALL") }) {
                            Text("See All")
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(visibleCategories, key = { it.id }) { cat ->
                            Card(
                                modifier = Modifier
                                    .clickable { onOpenMenuWithCategory(cat.id) }
                                    .testTag("home_cat_${cat.id}"),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = foodVectorForKey(cat.iconKey),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = if (language == AppLanguage.UR) cat.nameUr else cat.nameEn,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                        }
                    }
                }

                // Special Offers
                if (offerItems.isNotEmpty()) {
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Filled.LocalOffer, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                            Text(strings.specialOffers, style = MaterialTheme.typography.titleLarge)
                        }
                        Spacer(Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(offerItems, key = { "offer_${it.id}" }) { dish ->
                                HorizontalDishCard(
                                    item = dish,
                                    language = language,
                                    onClick = {
                                        onRecordViewed(dish.id)
                                        selectedDish = dish
                                    }
                                )
                            }
                        }
                    }
                }

                // Chef's Featured
                if (featuredItems.isNotEmpty()) {
                    item {
                        Text(strings.featuredDishes, style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(featuredItems, key = { "feat_${it.id}" }) { dish ->
                                HorizontalDishCard(
                                    item = dish,
                                    language = language,
                                    onClick = {
                                        onRecordViewed(dish.id)
                                        selectedDish = dish
                                    }
                                )
                            }
                        }
                    }
                }

                // Favourites
                if (favItems.isNotEmpty()) {
                    item {
                        Text(strings.favourites, style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(favItems, key = { "fav_${it.id}" }) { dish ->
                                HorizontalDishCard(
                                    item = dish,
                                    language = language,
                                    onClick = {
                                        onRecordViewed(dish.id)
                                        selectedDish = dish
                                    }
                                )
                            }
                        }
                    }
                }

                // Recently Viewed
                if (recentItems.isNotEmpty()) {
                    item {
                        Text(strings.recentlyViewed, style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(recentItems, key = { "rec_${it.id}" }) { dish ->
                                HorizontalDishCard(
                                    item = dish,
                                    language = language,
                                    onClick = {
                                        onRecordViewed(dish.id)
                                        selectedDish = dish
                                    }
                                )
                            }
                        }
                    }
                }

                // Popular & Bestselling
                item {
                    Text(strings.popularDishes, style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = strings.taxInclusiveNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                items(popularItems, key = { it.id }) { dish ->
                    MenuItemCard(
                        item = dish,
                        language = language,
                        strings = strings,
                        isFavourite = dish.id in favouriteIds,
                        onToggleFavourite = { onToggleFavourite(dish, dish.id in favouriteIds) },
                        onCardClick = {
                            onRecordViewed(dish.id)
                            selectedDish = dish
                        },
                        onQuickAdd = { onAddToCart(dish, 1, dish.customOptions.firstOrNull().orEmpty(), "") }
                    )
                }
            }
        }
    }

    selectedDish?.let { dish ->
        val dishReviews = remember(reviews, dish.id) {
            reviews.filter { it.itemId == dish.id && !it.hiddenByOwner }
        }
        DishDetailSheet(
            item = dish,
            reviews = dishReviews,
            language = language,
            strings = strings,
            isFavourite = dish.id in favouriteIds,
            onToggleFavourite = { onToggleFavourite(dish, dish.id in favouriteIds) },
            onDismiss = { selectedDish = null },
            onAddToCart = { qty, opt, note -> onAddToCart(dish, qty, opt, note) }
        )
    }
}

@Composable
private fun HorizontalDishCard(
    item: MenuItem,
    language: AppLanguage,
    onClick: () -> Unit
) {
    val name = if (language == AppLanguage.UR && item.nameUr.isNotBlank()) item.nameUr else item.nameEn
    Card(
        modifier = Modifier
            .width(172.dp)
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            DishArtworkBox(item = item, modifier = Modifier.fillMaxWidth().height(92.dp))
            Text(
                text = name,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Rs. ${item.pricePkr}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Text("★ ${item.ratingAvg}", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun MenuCatalogScreen(
    initialCategoryId: String,
    categories: List<FoodCategory>,
    menuItems: List<MenuItem>,
    favouriteIds: Set<String>,
    reviews: List<ItemReview>,
    language: AppLanguage,
    strings: AppStrings,
    onToggleFavourite: (MenuItem, Boolean) -> Unit,
    onRecordViewed: (String) -> Unit,
    onAddToCart: (MenuItem, Int, String, String) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategoryId by remember(initialCategoryId) { mutableStateOf(initialCategoryId) }
    var selectedFoodType by remember { mutableStateOf<String?>(null) }
    var maxPrice by remember { mutableFloatStateOf(2500f) }
    var sortOption by remember { mutableStateOf(MenuSortOption.POPULAR) }
    var selectedDish by remember { mutableStateOf<MenuItem?>(null) }

    val visibleCats = remember(categories) { categories.filter { it.visible } }
    val filteredItems = remember(searchQuery, selectedCategoryId, selectedFoodType, maxPrice, sortOption, menuItems) {
        val q = searchQuery.trim().lowercase()
        val list = menuItems.filter { item ->
            val catOk = selectedCategoryId == "ALL" || item.categoryId == selectedCategoryId
            val typeOk = selectedFoodType == null || item.foodType == selectedFoodType
            val priceOk = item.pricePkr <= maxPrice.roundToInt()
            val qOk = q.isBlank() ||
                item.nameEn.lowercase().contains(q) ||
                item.nameUr.contains(q) ||
                item.descriptionEn.lowercase().contains(q) ||
                item.ingredients.lowercase().contains(q) ||
                item.keywords.any { it.lowercase().contains(q) }
            catOk && typeOk && priceOk && qOk
        }
        when (sortOption) {
            MenuSortOption.POPULAR -> list.sortedByDescending { it.popularityScore }
            MenuSortOption.RATING -> list.sortedByDescending { it.ratingAvg }
            MenuSortOption.PRICE_ASC -> list.sortedBy { it.pricePkr }
            MenuSortOption.PRICE_DESC -> list.sortedByDescending { it.pricePkr }
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    placeholder = { Text(strings.searchHint) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("menu_search_input")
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
                    items(visibleCats, key = { it.id }) { cat ->
                        FilterChip(
                            selected = selectedCategoryId == cat.id,
                            onClick = { selectedCategoryId = cat.id },
                            label = { Text(if (language == AppLanguage.UR) cat.nameUr else cat.nameEn) }
                        )
                    }
                }
            }

            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                null to "All Types",
                                FoodType.NON_VEG.name to "Non-Veg",
                                FoodType.VEG.name to "Veg",
                                FoodType.BEVERAGE.name to "Drinks",
                                FoodType.DESSERT.name to "Desserts"
                            ).forEach { (typeKey, label) ->
                                FilterChip(
                                    selected = selectedFoodType == typeKey,
                                    onClick = { selectedFoodType = typeKey },
                                    label = { Text(label) }
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Max Price: Rs. ${maxPrice.roundToInt()}", style = MaterialTheme.typography.labelLarge)
                            Text("${filteredItems.size} dishes", style = MaterialTheme.typography.labelMedium)
                        }
                        Slider(
                            value = maxPrice,
                            onValueChange = { maxPrice = it },
                            valueRange = 250f..3000f
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                MenuSortOption.POPULAR to "Popular",
                                MenuSortOption.RATING to "Top Rated",
                                MenuSortOption.PRICE_ASC to "Price ↑",
                                MenuSortOption.PRICE_DESC to "Price ↓"
                            ).forEach { (opt, label) ->
                                FilterChip(
                                    selected = sortOption == opt,
                                    onClick = { sortOption = opt },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }
                }
            }

            if (filteredItems.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.RestaurantMenu,
                        title = "No dishes match your filters",
                        subtitle = "Adjust your price ceiling or category filter.",
                        actionLabel = "Reset Filters",
                        onAction = {
                            searchQuery = ""
                            selectedCategoryId = "ALL"
                            selectedFoodType = null
                            maxPrice = 2500f
                        }
                    )
                }
            } else {
                items(filteredItems, key = { it.id }) { dish ->
                    MenuItemCard(
                        item = dish,
                        language = language,
                        strings = strings,
                        isFavourite = dish.id in favouriteIds,
                        onToggleFavourite = { onToggleFavourite(dish, dish.id in favouriteIds) },
                        onCardClick = {
                            onRecordViewed(dish.id)
                            selectedDish = dish
                        },
                        onQuickAdd = { onAddToCart(dish, 1, dish.customOptions.firstOrNull().orEmpty(), "") }
                    )
                }
            }
        }
    }

    selectedDish?.let { dish ->
        val dishReviews = remember(reviews, dish.id) {
            reviews.filter { it.itemId == dish.id && !it.hiddenByOwner }
        }
        DishDetailSheet(
            item = dish,
            reviews = dishReviews,
            language = language,
            strings = strings,
            isFavourite = dish.id in favouriteIds,
            onToggleFavourite = { onToggleFavourite(dish, dish.id in favouriteIds) },
            onDismiss = { selectedDish = null },
            onAddToCart = { qty, opt, note -> onAddToCart(dish, qty, opt, note) }
        )
    }
}
