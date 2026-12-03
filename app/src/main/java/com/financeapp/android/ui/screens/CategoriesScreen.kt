package com.financeapp.android.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.financeapp.android.data.Category
import com.financeapp.android.data.FinanceData
import com.financeapp.android.ui.components.AppTopBar
import com.financeapp.android.ui.components.CategoryAvatar
import com.financeapp.android.ui.components.ChoiceChips
import com.financeapp.android.ui.components.ConfirmDialog
import com.financeapp.android.ui.components.EmptyState

@Composable
fun CategoriesScreen(
    data: FinanceData,
    onBack: () -> Unit,
    onSaveCategory: (name: String, income: Boolean, editing: Category?, onDone: () -> Unit) -> Unit,
    onDeleteCategory: (Category, income: Boolean) -> Unit,
) {
    var incomeTab by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Category?>(null) }
    var adding by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Category?>(null) }
    val list = if (incomeTab) data.incomeCategories else data.categories

    Scaffold(
        topBar = {
            AppTopBar(
                title = "Categories",
                subtitle = "${list.size} ${if (incomeTab) "income" else "expense"} categories",
                onBack = onBack,
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { adding = true },
                shape = RoundedCornerShape(18.dp),
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Add category")
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                ChoiceChips(
                    options = listOf("expense" to "Expense", "income" to "Income"),
                    selected = if (incomeTab) "income" else "expense",
                    onSelect = { incomeTab = it == "income" },
                )
            }
            item {
                Text(
                    if (incomeTab) {
                        "Categories used when recording money you receive."
                    } else {
                        "Categories used for spending. Budgets are linked to these."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (list.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Filled.Category,
                        title = "No categories",
                        message = "Add one to start organising your transactions.",
                        actionLabel = "Add category",
                        onAction = { adding = true },
                    )
                }
            } else {
                items(list.size) { index ->
                    val category = list[index]
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CategoryAvatar(category.name, category.colorIndex, size = 38)
                            Spacer(Modifier.width(12.dp))
                            Text(
                                category.name,
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { editing = category },
                            )
                            IconButton(onClick = { editing = category }) {
                                Icon(Icons.Filled.Edit, contentDescription = "Edit", modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { deleting = category }) {
                                Icon(
                                    Icons.Filled.Delete,
                                    contentDescription = "Delete",
                                    modifier = Modifier.size(18.dp),
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (adding || editing != null) {
        CategoryDialog(
            initial = editing,
            income = incomeTab,
            onDismiss = {
                adding = false
                editing = null
            },
            onSave = { name ->
                onSaveCategory(name, incomeTab, editing) {
                    adding = false
                    editing = null
                }
            },
        )
    }

    deleting?.let { category ->
        ConfirmDialog(
            title = "Delete category?",
            message = "You can only delete a category that is not used by any transaction or recurring entry.",
            confirmLabel = "Delete",
            onConfirm = {
                onDeleteCategory(category, incomeTab)
                deleting = null
            },
            onDismiss = { deleting = null },
        )
    }
}

@Composable
private fun CategoryDialog(
    initial: Category?,
    income: Boolean,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var name by remember(initial) { mutableStateOf(initial?.name.orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "New category" else "Rename category") },
        text = {
            Column {
                Text(
                    if (income) "Income categories" else "Expense categories",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        error = null
                    },
                    label = { Text("Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    isError = error != null,
                    supportingText = if (error != null) {
                        { Text(error.orEmpty()) }
                    } else {
                        null
                    },
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (name.isBlank()) {
                    error = "Enter a category name."
                } else {
                    onSave(name.trim())
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
