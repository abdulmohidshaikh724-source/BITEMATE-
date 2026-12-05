package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BakeryDining
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.DinnerDining
import androidx.compose.material.icons.filled.Fastfood
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Icecream
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.LocalDrink
import androidx.compose.material.icons.filled.LocalPizza
import androidx.compose.material.icons.filled.LunchDining
import androidx.compose.material.icons.filled.OutdoorGrill
import androidx.compose.material.icons.filled.RamenDining
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.RiceBowl
import androidx.compose.material.icons.filled.SoupKitchen
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import coil.compose.AsyncImage
import com.example.core.AppLanguage
import com.example.data.model.FoodType
import com.example.data.model.ItemReview
import com.example.data.model.MenuItem
import com.example.data.repository.AuthManager
import com.example.localization.AppStrings
import com.example.ui.theme.CardamomTertiary
import com.example.ui.theme.SaffronSecondary
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.TerracottaPrimary

fun foodVectorForKey(key: String): ImageVector = when (key.lowercase()) {
    "biryani", "pulao", "rice_bowl" -> Icons.Filled.RiceBowl
    "karahi", "dinner_dining" -> Icons.Filled.DinnerDining
    "bbq", "kabab", "outdoor_grill" -> Icons.Filled.OutdoorGrill
    "burger", "smash_burger", "lunch_dining" -> Icons.Filled.LunchDining
    "pizza", "local_pizza" -> Icons.Filled.LocalPizza
    "chinese", "ramen_dining" -> Icons.Filled.RamenDining
    "sandwich", "bakery_dining" -> Icons.Filled.BakeryDining
    "daal", "soup_kitchen" -> Icons.Filled.SoupKitchen
    "dessert", "cake" -> Icons.Filled.Cake
    "icecream" -> Icons.Filled.Icecream
    "drink", "local_drink" -> Icons.Filled.LocalDrink
    "chai" -> Icons.Filled.LocalCafe
    "fries", "samosa", "roll", "fastfood", "tapas" -> Icons.Filled.Fastfood
    else -> Icons.Filled.Restaurant
}

private fun gradientColorsForKey(key: String): Pair<Color, Color> = when (key.lowercase()) {
    "biryani", "pulao" -> Color(0xFFB43719) to Color(0xFFE69F24)
    "karahi", "daal" -> Color(0xFF9E2B14) to Color(0xFFD96B27)
    "bbq", "kabab" -> Color(0xFF6B2D1F) to Color(0xFFC84B31)
    "burger", "smash_burger", "fries", "roll" -> Color(0xFFC25E00) to Color(0xFFF4A236)
    "pizza" -> Color(0xFFA82C22) to Color(0xFFE07A5F)
    "chinese" -> Color(0xFF7D3228) to Color(0xFFD98218)
    "dessert", "icecream" -> Color(0xFF9E4770) to Color(0xFFE8998D)
    "drink", "chai" -> Color(0xFF1F6E4A) to Color(0xFF52B788)
    else -> TerracottaPrimary to SaffronSecondary
}

@Composable
fun DishArtworkBox(
    item: MenuItem,
    modifier: Modifier = Modifier,
    showIllustrativeBadge: Boolean = false
) {
    val (startColor, endColor) = gradientColorsForKey(item.imageKey)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.linearGradient(listOf(startColor, endColor))),
        contentAlignment = Alignment.Center
    ) {
        if (item.imageUrl.isNotBlank()) {
            AsyncImage(
                model = item.imageUrl,
                contentDescription = item.nameEn,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Icon(
                imageVector = foodVectorForKey(item.imageKey),
                contentDescription = "${item.nameEn} illustration",
                tint = Color.White.copy(alpha = 0.92f),
                modifier = Modifier.size(44.dp)
            )
            if (showIllustrativeBadge) {
                Surface(
                    color = Color.Black.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(8.dp)
                ) {
                    Text(
                        text = "Illustrative dish art",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }
        if (!item.available) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.55f)),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = StatusError,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "SOLD OUT",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun FoodTypeBadge(foodType: String) {
    val (label, color) = when (foodType) {
        FoodType.VEG.name -> "VEG" to CardamomTertiary
        FoodType.BEVERAGE.name -> "DRINK" to Color(0xFF0E7490)
        FoodType.DESSERT.name -> "SWEET" to Color(0xFF9E4770)
        else -> "NON-VEG" to TerracottaPrimary
    }
    Surface(
        color = color.copy(alpha = 0.14f),
        shape = RoundedCornerShape(6.dp),
        modifier = Modifier.border(1.dp, color.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun MenuItemCard(
    item: MenuItem,
    language: AppLanguage,
    strings: AppStrings,
    isFavourite: Boolean,
    onToggleFavourite: () -> Unit,
    onCardClick: () -> Unit,
    onQuickAdd: () -> Unit,
    modifier: Modifier = Modifier
) {
    val title = if (language == AppLanguage.UR && item.nameUr.isNotBlank()) item.nameUr else item.nameEn
    val desc = if (language == AppLanguage.UR && item.descriptionUr.isNotBlank()) item.descriptionUr else item.descriptionEn

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onCardClick)
            .testTag("menu_item_card_${item.id}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.size(96.dp)) {
                DishArtworkBox(item = item, modifier = Modifier.fillMaxSize())
                if (item.promoBadge.isNotBlank() && item.available) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondary,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(4.dp)
                    ) {
                        Text(
                            text = item.promoBadge,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    FoodTypeBadge(item.foodType)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = "Rating",
                            tint = SaffronSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(2.dp))
                        Text(
                            text = "${item.ratingAvg} (${item.ratingCount})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = desc,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Rs. ${item.pricePkr}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        if (item.originalPricePkr > item.pricePkr) {
                            Text(
                                text = "Rs. ${item.originalPricePkr}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textDecoration = TextDecoration.LineThrough
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onToggleFavourite,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("fav_button_${item.id}")
                        ) {
                            Icon(
                                imageVector = if (isFavourite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                contentDescription = if (isFavourite) "Remove favourite" else "Add favourite",
                                tint = if (isFavourite) StatusError else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (item.available) {
                            Button(
                                onClick = onQuickAdd,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("quick_add_${item.id}"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Add")
                            }
                        } else {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    text = strings.soldOut,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DishDetailSheet(
    item: MenuItem,
    reviews: List<ItemReview>,
    language: AppLanguage,
    strings: AppStrings,
    isFavourite: Boolean,
    onToggleFavourite: () -> Unit,
    onDismiss: () -> Unit,
    onAddToCart: (qty: Int, selectedOption: String, instructions: String) -> Unit
) {
    var quantity by remember { mutableIntStateOf(1) }
    var selectedOption by remember(item.id) { mutableStateOf(item.customOptions.firstOrNull().orEmpty()) }
    var instructions by remember(item.id) { mutableStateOf("") }

    val title = if (language == AppLanguage.UR && item.nameUr.isNotBlank()) item.nameUr else item.nameEn
    val desc = if (language == AppLanguage.UR && item.descriptionUr.isNotBlank()) item.descriptionUr else item.descriptionEn

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            DishArtworkBox(
                item = item,
                showIllustrativeBadge = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    FoodTypeBadge(item.foodType)
                    Text(
                        text = "★ ${item.ratingAvg} (${item.ratingCount})",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
                IconButton(onClick = onToggleFavourite) {
                    Icon(
                        imageVector = if (isFavourite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = "Favourite",
                        tint = if (isFavourite) StatusError else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Text(text = title, style = MaterialTheme.typography.headlineSmall)
            Text(text = desc, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Rs. ${item.pricePkr}",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = strings.taxInclusiveNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (item.ingredients.isNotBlank()) {
                Text(
                    text = "Ingredients: ${item.ingredients}",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            if (item.allergens.isNotBlank()) {
                Text(
                    text = "Allergens: ${item.allergens}",
                    style = MaterialTheme.typography.bodySmall,
                    color = StatusError
                )
            }

            if (item.customOptions.isNotEmpty()) {
                Text("Customize", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item.customOptions.forEach { option ->
                        FilterChip(
                            selected = selectedOption == option,
                            onClick = { selectedOption = option },
                            label = { Text(option) }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = instructions,
                onValueChange = { instructions = it.take(250) },
                label = { Text(strings.specialInstructionsHint) },
                modifier = Modifier.fillMaxWidth(),
                maxLines = 3
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(
                        onClick = { if (quantity > 1) quantity-- },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Filled.Remove, contentDescription = "Decrease quantity")
                    }
                    Text(
                        text = "$quantity",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    OutlinedButton(
                        onClick = { if (quantity < 20) quantity++ },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Increase quantity")
                    }
                }

                Button(
                    onClick = {
                        onAddToCart(quantity, selectedOption, instructions)
                        onDismiss()
                    },
                    enabled = item.available,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("sheet_add_to_cart")
                ) {
                    Text(if (item.available) "${strings.addToCart} • Rs. ${item.pricePkr * quantity}" else strings.soldOut)
                }
            }

            if (reviews.isNotEmpty()) {
                HorizontalDivider()
                Text("Verified Customer Reviews", style = MaterialTheme.typography.titleSmall)
                reviews.take(5).forEach { rev ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(rev.authorName, style = MaterialTheme.typography.labelLarge)
                                Text("★ ${rev.rating}/5", color = SaffronSecondary, style = MaterialTheme.typography.labelMedium)
                            }
                            if (rev.comment.isNotBlank()) {
                                Text(rev.comment, style = MaterialTheme.typography.bodyMedium)
                            }
                            if (rev.ownerReply.isNotBlank()) {
                                Text(
                                    text = "BITEMATE Reply: ${rev.ownerReply}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
fun GoogleSignInButton(
    label: String,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isLoading by remember { mutableStateOf(false) }

    Button(
        onClick = {
            isLoading = true
            val credentialManager = CredentialManager.create(context)
            AuthManager.onGoogleSignInClicked(
                context = context,
                credentialManager = credentialManager,
                scope = scope,
                onAuthSuccess = {
                    isLoading = false
                    onAuthSuccess()
                },
                onAuthError = { msg ->
                    isLoading = false
                    onAuthError(msg)
                },
                onAuthCancelled = {
                    isLoading = false
                }
            )
        },
        enabled = !isLoading,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .testTag("google_sign_in_button"),
        shape = RoundedCornerShape(14.dp)
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                color = MaterialTheme.colorScheme.onPrimary,
                strokeWidth = 2.dp
            )
        } else {
            Text(label)
        }
    }
}

@Composable
fun StatusPill(text: String, isPositive: Boolean = true, isWarning: Boolean = false) {
    val bg = when {
        isWarning -> Color(0xFFFFE7C2)
        isPositive -> Color(0xFFD5F5DF)
        else -> Color(0xFFFFDAD6)
    }
    val fg = when {
        isWarning -> Color(0xFF784300)
        isPositive -> StatusSuccess
        else -> StatusError
    }
    Surface(color = bg, shape = CircleShape) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = fg,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(40.dp)
            )
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(4.dp))
                AssistChip(onClick = onAction, label = { Text(actionLabel) })
            }
        }
    }
}
