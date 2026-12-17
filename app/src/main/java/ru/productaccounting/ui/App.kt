package ru.productaccounting.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NorthEast
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.SouthWest
import androidx.compose.material.icons.filled.Warehouse
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.flow.flowOf
import ru.productaccounting.MainViewModel
import ru.productaccounting.data.ExpenseItem
import ru.productaccounting.data.MenuIngredient
import ru.productaccounting.data.MenuPosition
import ru.productaccounting.data.PaymentMethod
import ru.productaccounting.data.Product
import ru.productaccounting.data.ReceiptItem
import ru.productaccounting.data.StockBalance
import ru.productaccounting.data.TransferEntry
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

private data class Destination(val route: String, val title: String, val icon: ImageVector)
private data class FabAction(
    val contentDescription: String,
    val icon: ImageVector = Icons.Default.Add,
    val onClick: () -> Unit,
)
private data class FabRegistration(val owner: Any, val action: FabAction)
private typealias FabChange = (owner: Any, action: FabAction?) -> Unit
private enum class ReceiptPriceSource { UNIT, TOTAL }

private val destinations = listOf(
    Destination("products", "Товары", Icons.Default.Inventory2),
    Destination("stocks", "Остатки", Icons.Default.Warehouse),
    Destination("receipts", "Приход", Icons.Default.SouthWest),
    Destination("expenses", "Расход", Icons.Default.NorthEast),
    Destination("menu", "Меню", Icons.AutoMirrored.Filled.MenuBook),
    Destination("payments", "Оплата", Icons.Default.CreditCard),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductAccountingApp(viewModel: MainViewModel) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route ?: destinations.first().route
    val snackbar = remember { SnackbarHostState() }
    val fabRegistration = remember { mutableStateOf<FabRegistration?>(null) }
    val onFabChange: FabChange = remember {
        { owner, action ->
            if (action != null) {
                fabRegistration.value = FabRegistration(owner, action)
            } else if (fabRegistration.value?.owner === owner) {
                fabRegistration.value = null
            }
        }
    }
    val products by viewModel.products.collectAsStateWithLifecycle()
    val payments by viewModel.paymentMethods.collectAsStateWithLifecycle()
    val receiptDocuments by viewModel.receiptDocuments.collectAsStateWithLifecycle()
    val menuPositions by viewModel.menuPositions.collectAsStateWithLifecycle()
    val expenseDocuments by viewModel.expenseDocuments.collectAsStateWithLifecycle()
    val pendingImport by viewModel.pendingImport.collectAsStateWithLifecycle()
    var exportEntries by remember { mutableStateOf<List<TransferEntry>?>(null) }
    var exportSelection by remember { mutableStateOf<Set<String>>(emptySet()) }
    var clearRoute by remember { mutableStateOf<String?>(null) }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.loadImport(uri, currentRoute)
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) viewModel.exportTo(uri, currentRoute, exportSelection)
        exportSelection = emptySet()
    }
    fun currentEntries(): List<TransferEntry> = when (currentRoute) {
        "products" -> products.map { TransferEntry(it.guid, it.name) }
        "payments" -> payments.map { TransferEntry(it.guid, it.name) }
        "receipts" -> receiptDocuments.map { TransferEntry(it.guid, formatDocumentDate(it.date)) }
        "menu" -> menuPositions.map { TransferEntry(it.guid, it.name) }
        "expenses" -> expenseDocuments.map { TransferEntry(it.guid, formatDocumentDate(it.date)) }
        else -> emptyList()
    }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { snackbar.showSnackbar(it) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(destinations.first { it.route == currentRoute }.title) },
                actions = {
                    if (currentRoute != "stocks") {
                        IconButton(onClick = { importLauncher.launch(arrayOf("application/json", "text/json", "text/plain")) }) {
                            Icon(Icons.Default.FileDownload, contentDescription = "Импорт")
                        }
                        IconButton(onClick = { exportEntries = currentEntries() }) {
                            Icon(Icons.Default.FileUpload, contentDescription = "Экспорт")
                        }
                        if (currentRoute == "receipts" || currentRoute == "expenses") {
                            IconButton(onClick = { clearRoute = currentRoute }) {
                                Icon(Icons.Default.DeleteForever, contentDescription = "Очистить данные")
                            }
                        }
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            fabRegistration.value?.action?.let { action ->
                FloatingActionButton(onClick = action.onClick) {
                    Icon(action.icon, action.contentDescription)
                }
            }
        },
        bottomBar = {
            NavigationBar {
                destinations.forEach { destination ->
                    NavigationBarItem(
                        selected = currentRoute == destination.route,
                        onClick = {
                            navController.navigate(destination.route) {
                                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(destination.icon, destination.title) },
                        label = { Text(destination.title) },
                    )
                }
            }
        },
    ) { padding ->
        NavHost(navController, startDestination = "products", Modifier.padding(padding)) {
            composable("products") { ProductsScreen(viewModel, onFabChange) }
            composable("stocks") { StocksScreen(viewModel, onFabChange) }
            composable("receipts") { ReceiptsScreen(viewModel, onFabChange) }
            composable("expenses") { ExpensesScreen(viewModel, onFabChange) }
            composable("menu") { MenuScreen(viewModel, onFabChange) }
            composable("payments") { PaymentsScreen(viewModel, onFabChange) }
        }
    }
    exportEntries?.let { entries ->
        TransferSelectionDialog(
            title = "Экспорт",
            entries = entries,
            onDismiss = { exportEntries = null },
        ) { selected ->
            exportEntries = null
            exportSelection = selected
            exportLauncher.launch("product-accounting-$currentRoute.json")
        }
    }
    pendingImport?.let { file ->
        TransferSelectionDialog(
            title = "Импорт",
            entries = file.entries,
            onDismiss = viewModel::dismissImport,
            onConfirm = viewModel::applyImport,
        )
    }
    clearRoute?.let { route ->
        val isReceipts = route == "receipts"
        AlertDialog(
            onDismissRequest = { clearRoute = null },
            title = { Text(if (isReceipts) "Удалить все приходы?" else "Удалить все расходы?") },
            text = {
                Text(
                    if (isReceipts) {
                        "Все документы и строки прихода будут удалены. Связанные с партиями распределения расходов также будут удалены. Это действие нельзя отменить."
                    } else {
                        "Все документы и строки расхода будут удалены. Остатки товаров будут пересчитаны. Это действие нельзя отменить."
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (isReceipts) viewModel.clearReceipts() else viewModel.clearExpenses()
                    clearRoute = null
                }) { Text("Удалить") }
            },
            dismissButton = {
                TextButton(onClick = { clearRoute = null }) { Text("Отмена") }
            },
        )
    }
}

@Composable
private fun StocksScreen(vm: MainViewModel, onFabChange: FabChange) {
    val balances by vm.stockBalances.collectAsStateWithLifecycle()
    val methods by vm.paymentMethods.collectAsStateWithLifecycle()
    var expenseDocumentId by remember { mutableLongStateOf(0) }
    var editedBalance by remember { mutableStateOf<StockBalance?>(null) }
    val editing = expenseDocumentId != 0L
    RegisterFab(
        onFabChange = onFabChange,
        visible = true,
        contentDescription = if (editing) "Завершить изменение склада" else "Начать изменение склада",
        icon = if (editing) Icons.Default.Check else Icons.Default.Add,
    ) {
        if (editing) {
            expenseDocumentId = 0
        } else {
            vm.beginStockAdjustment { expenseDocumentId = it }
        }
    }
    EntityList(emptyText = if (balances.isEmpty()) "Нет товаров с остатками" else null) {
        items(balances, key = { it.productId }) { balance ->
            StockBalanceCard(
                balance = balance,
                editEnabled = editing && methods.isNotEmpty(),
                onEdit = { editedBalance = balance },
            )
        }
    }
    editedBalance?.let { balance ->
        StockAdjustmentDialog(
            balance = balance,
            methods = methods,
            onDismiss = { editedBalance = null },
        ) { newQuantity, paymentMethodId ->
            vm.addStockAdjustment(
                documentId = expenseDocumentId,
                productId = balance.productId,
                currentQuantity = balance.quantity,
                newQuantity = newQuantity,
                paymentMethodId = paymentMethodId,
            )
            editedBalance = null
        }
    }
}

@Composable
private fun TransferSelectionDialog(
    title: String,
    entries: List<TransferEntry>,
    onDismiss: () -> Unit,
    onConfirm: (Set<String>) -> Unit,
) {
    var selected by remember(entries) { mutableStateOf(entries.mapTo(mutableSetOf()) { it.guid }.toSet()) }
    val allSelected = entries.isNotEmpty() && selected.size == entries.size
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 420.dp)) {
                item {
                    Row(
                        Modifier.fillMaxWidth().clickable {
                            selected = if (allSelected) emptySet() else entries.mapTo(mutableSetOf()) { it.guid }
                        },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = allSelected, onCheckedChange = null)
                        Text("Выбрать все")
                    }
                }
                items(entries, key = { it.guid }) { entry ->
                    Row(
                        Modifier.fillMaxWidth().clickable {
                            selected = selected.toMutableSet().apply {
                                if (!add(entry.guid)) remove(entry.guid)
                            }
                        },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = entry.guid in selected, onCheckedChange = null)
                        Text(entry.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(selected) }, enabled = selected.isNotEmpty()) { Text(title) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
}

@Composable
private fun ProductsScreen(vm: MainViewModel, onFabChange: FabChange) {
    val products by vm.products.collectAsStateWithLifecycle()
    var showDialog by remember { mutableStateOf(false) }
    var editedProduct by remember { mutableStateOf<Product?>(null) }
    RegisterFab(onFabChange, contentDescription = "Добавить") {
        editedProduct = null
        showDialog = true
    }
    EntityList(
        emptyText = null,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
    ) {
        val sortedProducts = products.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
        items(sortedProducts, key = { it.id }) { product ->
            ProductListCard(product.name, product.unit) {
                editedProduct = product
                showDialog = true
            }
        }
    }
    if (showDialog) {
        val product = editedProduct
        TwoFieldDialog(
            title = if (product == null) "Новый товар" else "Редактирование товара",
            firstLabel = "Название",
            secondLabel = "Единица измерения",
            initialFirst = product?.name.orEmpty(),
            initialSecond = product?.unit.orEmpty(),
            onDismiss = { showDialog = false },
        ) { name, unit ->
            if (product == null) vm.addProduct(name, unit) else vm.updateProduct(product.id, name, unit)
            showDialog = false
        }
    }
}

@Composable
private fun PaymentsScreen(vm: MainViewModel, onFabChange: FabChange) {
    val methods by vm.paymentMethods.collectAsStateWithLifecycle()
    var showDialog by remember { mutableStateOf(false) }
    var editedMethod by remember { mutableStateOf<PaymentMethod?>(null) }
    RegisterFab(onFabChange, contentDescription = "Добавить") {
        editedMethod = null
        showDialog = true
    }
    EntityList(
        emptyText = null,
    ) {
        val sortedMethods = methods.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
        items(sortedMethods, key = { it.id }) { method ->
            ListCard(
                title = method.name,
                subtitle = if (method.reportValueType == "PURCHASE") "В отчёте: закупочная стоимость" else "В отчёте: выходная стоимость",
                onClick = { editedMethod = method; showDialog = true },
            )
        }
    }
    if (showDialog) {
        val method = editedMethod
        PaymentMethodDialog(method, onDismiss = { showDialog = false }) { name, reportValueType ->
            if (method == null) vm.addPaymentMethod(name, reportValueType)
            else vm.updatePaymentMethod(method.id, name, reportValueType)
            showDialog = false
        }
    }
}

@Composable
private fun ReceiptsScreen(vm: MainViewModel, onFabChange: FabChange) {
    val documents by vm.receiptDocuments.collectAsStateWithLifecycle()
    val products by vm.products.collectAsStateWithLifecycle()
    var selectedId by remember { mutableLongStateOf(0) }
    var showLineDialog by remember { mutableStateOf(false) }
    var editedLine by remember { mutableStateOf<ReceiptItem?>(null) }
    val linesFlow = remember(selectedId) { if (selectedId == 0L) flowOf(emptyList()) else vm.receiptItems(selectedId) }
    val lines by linesFlow.collectAsStateWithLifecycle(emptyList())

    DocumentScreen(
        emptyText = "Добавьте первую дату прихода.",
        documents = documents.map { Triple(it.id, it.date, it.itemCount) },
        selectedId = selectedId,
        onSelect = { selectedId = if (selectedId == it) 0 else it },
        onCreate = vm::createReceiptDocument,
        addEnabled = selectedId != 0L && products.isNotEmpty(),
        onAddLine = { editedLine = null; showLineDialog = true },
        onFabChange = onFabChange,
    ) {
        lines.forEach { line ->
            val product = products.firstOrNull { it.id == line.productId }
            ListCard(
                product?.name ?: "Товар №${line.productId}",
                "${line.quantity} ${product?.unit.orEmpty()} · " +
                    "${formatMoney(line.unitPriceMinor)} за ед. · ${formatMoney(line.totalCostMinor)} всего",
            ) { editedLine = line; showLineDialog = true }
        }
    }
    if (showLineDialog) {
        val line = editedLine
        ReceiptLineDialog(products, line, onDismiss = { showLineDialog = false }) { productId, quantity, price, totalCost ->
            if (line == null) vm.addReceiptItem(selectedId, productId, quantity, price, totalCost)
            else vm.updateReceiptItem(line.id, line.documentId, productId, quantity, price, totalCost)
            showLineDialog = false
        }
    }
}

@Composable
private fun MenuScreen(vm: MainViewModel, onFabChange: FabChange) {
    val positions by vm.menuPositions.collectAsStateWithLifecycle()
    val products by vm.products.collectAsStateWithLifecycle()
    var selectedId by remember { mutableLongStateOf(0) }
    var showPositionDialog by remember { mutableStateOf(false) }
    var showIngredientDialog by remember { mutableStateOf(false) }
    var editedPosition by remember { mutableStateOf<MenuPosition?>(null) }
    var editedIngredient by remember { mutableStateOf<MenuIngredient?>(null) }
    var ingredientToDelete by remember { mutableStateOf<MenuIngredient?>(null) }
    var positionToDelete by remember { mutableStateOf<MenuPosition?>(null) }
    val ingredientFlow = remember(selectedId) { if (selectedId == 0L) flowOf(emptyList()) else vm.ingredients(selectedId) }
    val ingredients by ingredientFlow.collectAsStateWithLifecycle(emptyList())

    RegisterFab(
        onFabChange = onFabChange,
        contentDescription = if (selectedId != 0L && products.isNotEmpty()) "Добавить товар" else "Добавить позицию",
    ) {
        if (selectedId == 0L || products.isEmpty()) {
            editedPosition = null
            showPositionDialog = true
        } else {
            editedIngredient = null
            showIngredientDialog = true
        }
    }
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
    ) {
        val sortedPositions = positions.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
        items(sortedPositions, key = { "menu-${it.id}" }) { position ->
            MenuPositionCard(
                position = position,
                expanded = position.id == selectedId,
                onToggle = { selectedId = if (selectedId == position.id) 0 else position.id },
                onEdit = { editedPosition = position; showPositionDialog = true },
                onDelete = { positionToDelete = position },
            )
            if (position.id == selectedId) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(start = 12.dp, top = 8.dp),
                ) {
                    ingredients.forEach { ingredient ->
                        val product = products.firstOrNull { it.id == ingredient.productId }
                        IngredientCard(
                            name = product?.name ?: "Товар №${ingredient.productId}",
                            amount = "${ingredient.quantity} ${product?.unit.orEmpty()}",
                            onEdit = {
                                editedIngredient = ingredient
                                showIngredientDialog = true
                            },
                            onDelete = { ingredientToDelete = ingredient },
                        )
                    }
                }
            }
        }
    }
    if (showPositionDialog) {
        val position = editedPosition
        TwoFieldDialog(
            title = if (position == null) "Новая позиция меню" else "Изменение позиции",
            firstLabel = "Название",
            secondLabel = "Стоимость, ₽",
            initialFirst = position?.name.orEmpty(),
            initialSecond = position?.price?.toString().orEmpty(),
            secondKeyboardType = KeyboardType.Number,
            onDismiss = { showPositionDialog = false },
        ) { name, price ->
            if (position == null) vm.addMenuPosition(name, price) else vm.updateMenuPosition(position.id, name, price)
            showPositionDialog = false
        }
    }
    if (showIngredientDialog) {
        IngredientDialog(products, ingredients, editedIngredient, onDismiss = { showIngredientDialog = false }) { productId, quantity, choiceGroup ->
            vm.setIngredient(selectedId, productId, quantity, choiceGroup); showIngredientDialog = false
        }
    }
    ingredientToDelete?.let { ingredient ->
        val productName = products.firstOrNull { it.id == ingredient.productId }?.name ?: "Товар №${ingredient.productId}"
        AlertDialog(
            onDismissRequest = { ingredientToDelete = null },
            title = { Text("Удалить товар из состава?") },
            text = { Text("Товар «$productName» будет удалён из состава позиции меню.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.deleteIngredient(ingredient.menuPositionId, ingredient.productId)
                    ingredientToDelete = null
                }) { Text("Удалить") }
            },
            dismissButton = { TextButton(onClick = { ingredientToDelete = null }) { Text("Отмена") } },
        )
    }
    positionToDelete?.let { position ->
        AlertDialog(
            onDismissRequest = { positionToDelete = null },
            title = { Text("Удалить позицию?") },
            text = { Text("Позиция «${position.name}» и её состав будут удалены.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.deleteMenuPosition(position.id)
                    if (selectedId == position.id) selectedId = 0
                    positionToDelete = null
                }) { Text("Удалить") }
            },
            dismissButton = { TextButton(onClick = { positionToDelete = null }) { Text("Отмена") } },
        )
    }
}

@Composable
private fun ExpensesScreen(vm: MainViewModel, onFabChange: FabChange) {
    val documents by vm.expenseDocuments.collectAsStateWithLifecycle()
    val positions by vm.menuPositions.collectAsStateWithLifecycle()
    val methods by vm.paymentMethods.collectAsStateWithLifecycle()
    val products by vm.products.collectAsStateWithLifecycle()
    var selectedId by remember { mutableLongStateOf(0) }
    var showLineDialog by remember { mutableStateOf(false) }
    var editedLine by remember { mutableStateOf<ExpenseItem?>(null) }
    var reportDocumentId by remember { mutableLongStateOf(0) }
    val reportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null && reportDocumentId != 0L) vm.writeExpenseReport(uri, reportDocumentId)
        reportDocumentId = 0
    }
    val linesFlow = remember(selectedId) { if (selectedId == 0L) flowOf(emptyList()) else vm.expenseItems(selectedId) }
    val lines by linesFlow.collectAsStateWithLifecycle(emptyList())
    val stockLinesFlow = remember(selectedId) { if (selectedId == 0L) flowOf(emptyList()) else vm.stockAdjustments(selectedId) }
    val stockLines by stockLinesFlow.collectAsStateWithLifecycle(emptyList())

    DocumentScreen(
        emptyText = "Добавьте первую дату расхода.",
        documents = documents.map { Triple(it.id, it.date, it.itemCount) },
        selectedId = selectedId,
        onSelect = { selectedId = if (selectedId == it) 0 else it },
        onCreate = vm::createExpenseDocument,
        addEnabled = selectedId != 0L && positions.isNotEmpty() && methods.isNotEmpty(),
        onAddLine = { editedLine = null; showLineDialog = true },
        onFabChange = onFabChange,
        onReport = { documentId ->
            reportDocumentId = documentId
            reportLauncher.launch("expense-report.pdf")
        },
    ) {
        lines.forEach { line ->
            val menu = positions.firstOrNull { it.id == line.menuPositionId }?.name ?: "Позиция №${line.menuPositionId}"
            val payment = methods.firstOrNull { it.id == line.paymentMethodId }?.name ?: "Оплата №${line.paymentMethodId}"
            val details = "Количество: ${line.quantity} · $payment" +
                if (line.comment.isBlank()) "" else " · ${line.comment}"
            ListCard(menu, details) { editedLine = line; showLineDialog = true }
        }
        stockLines.forEach { line ->
            val product = products.firstOrNull { it.id == line.productId }?.name ?: "Товар №${line.productId}"
            val payment = methods.firstOrNull { it.id == line.paymentMethodId }?.name ?: "Оплата №${line.paymentMethodId}"
            ListCard(product, "Списано со склада: ${line.quantity} · $payment")
        }
    }
    if (showLineDialog) {
        val line = editedLine
        ExpenseLineDialog(vm, positions, methods, products, line, onDismiss = { showLineDialog = false }) { menuId, quantity, paymentId, comment, choices ->
            if (line == null) vm.addExpenseItem(selectedId, menuId, quantity, paymentId, comment, choices)
            else vm.updateExpenseItem(line.id, line.documentId, menuId, quantity, paymentId, comment, choices)
            showLineDialog = false
        }
    }
}

@Composable
private fun EntityList(
    emptyText: String?,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (emptyText != null) item { Text(emptyText, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        content()
    }
}

@Composable
private fun DocumentScreen(
    emptyText: String,
    documents: List<Triple<Long, String, Int>>,
    selectedId: Long,
    onSelect: (Long) -> Unit,
    onCreate: () -> Unit,
    addEnabled: Boolean,
    onAddLine: () -> Unit,
    onFabChange: FabChange,
    onReport: ((Long) -> Unit)? = null,
    lines: @Composable () -> Unit,
) {
    val canAddLine = selectedId != 0L && addEnabled
    RegisterFab(
        onFabChange = onFabChange,
        contentDescription = if (canAddLine) "Добавить запись" else "Добавить дату",
        onClick = if (canAddLine) onAddLine else onCreate,
    )
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
    ) {
            if (documents.isEmpty()) item { Text(emptyText, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            items(documents, key = { "doc-${it.first}" }) { document ->
                val reportAction: (@Composable () -> Unit)? = onReport?.let { report ->
                    {
                        IconButton(onClick = { report(document.first) }) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = "PDF-отчёт")
                        }
                    }
                }
                SelectableCard(
                    title = formatDocumentDate(document.second),
                    selected = document.first == selectedId,
                    trailing = reportAction,
                ) {
                    onSelect(document.first)
                }
                if (document.first == selectedId) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(start = 12.dp, top = 8.dp),
                    ) { lines() }
                }
            }
    }
}

@Composable
private fun RegisterFab(
    onFabChange: FabChange,
    visible: Boolean = true,
    contentDescription: String = "",
    icon: ImageVector = Icons.Default.Add,
    onClick: () -> Unit = {},
) {
    val owner = remember { Any() }
    val currentOnClick by rememberUpdatedState(onClick)
    DisposableEffect(onFabChange, visible, contentDescription, icon) {
        val action = if (visible) FabAction(contentDescription, icon) { currentOnClick() } else null
        onFabChange(owner, action)
        onDispose { onFabChange(owner, null) }
    }
}

@Composable
private fun IngredientCard(
    name: String,
    amount: String,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleMedium)
                Text(amount, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = onEdit, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Default.MoreVert, contentDescription = "Изменить количество")
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Default.Close, contentDescription = "Удалить из состава")
            }
        }
    }
}

@Composable
private fun StockBalanceCard(
    balance: StockBalance,
    editEnabled: Boolean,
    onEdit: () -> Unit,
) {
    Card(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = balance.productName,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = "${balance.quantity} ${balance.unit}",
                modifier = Modifier.padding(horizontal = 8.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            IconButton(onClick = onEdit, enabled = editEnabled) {
                Icon(Icons.Default.MoreVert, contentDescription = "Изменить остаток")
            }
        }
    }
}

@Composable
private fun StockAdjustmentDialog(
    balance: StockBalance,
    methods: List<PaymentMethod>,
    onDismiss: () -> Unit,
    onConfirm: (String, Long) -> Unit,
) {
    var quantity by remember(balance.productId, balance.quantity) { mutableStateOf(balance.quantity) }
    var paymentId by remember(balance.productId, methods) { mutableLongStateOf(methods.first().id) }
    val parsedQuantity = quantity.trim().replace(',', '.').toBigDecimalOrNull()
    val currentQuantity = balance.quantity.toBigDecimal()
    val validQuantity = parsedQuantity != null && parsedQuantity >= BigDecimal.ZERO && parsedQuantity < currentQuantity
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Изменение остатка") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("${balance.productName}: ${balance.quantity} ${balance.unit}")
                OutlinedTextField(
                    value = quantity,
                    onValueChange = { quantity = it },
                    label = { Text("Новое количество") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = quantity.isNotBlank() && !validQuantity,
                    supportingText = {
                        if (!validQuantity) Text("Укажите значение от 0 до ${balance.quantity}, не включая текущее")
                    },
                )
                ChoiceField(
                    label = "Способ оплаты",
                    values = methods,
                    selectedId = paymentId,
                    id = { it.id },
                    name = { it.name },
                    onSelect = { paymentId = it },
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(quantity, paymentId) },
                enabled = validQuantity,
            ) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
}

@Composable
private fun ProductListCard(title: String, unit: String, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                modifier = Modifier.weight(1f).padding(end = 12.dp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = "ед. изм.: $unit",
                maxLines = 1,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ListCard(title: String, subtitle: String? = null, onClick: (() -> Unit)? = null) {
    val modifier = if (onClick == null) Modifier.fillMaxWidth() else Modifier.fillMaxWidth().clickable(onClick = onClick)
    Card(modifier) {
        Column(Modifier.padding(16.dp)) {
            Text(
                text = title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleMedium,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SelectableCard(title: String, selected: Boolean, subtitle: String? = null, trailing: (@Composable () -> Unit)? = null, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, top = 4.dp, end = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                if (subtitle != null) Text(subtitle)
            }
            trailing?.invoke()
        }
    }
}

@Composable
private fun MenuPositionCard(
    position: MenuPosition,
    expanded: Boolean,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onToggle)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = position.name,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleMedium,
                color = if (expanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            )
            Text("${position.price} ₽", color = MaterialTheme.colorScheme.onSurfaceVariant)
            IconButton(onClick = onEdit, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Default.MoreVert, contentDescription = "Изменить")
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Default.Close, contentDescription = "Удалить")
            }
        }
    }
}

@Composable
private fun OneFieldDialog(
    title: String,
    label: String,
    onDismiss: () -> Unit,
    initialValue: String = "",
    onSave: (String) -> Unit,
) {
    var value by remember(initialValue) { mutableStateOf(initialValue) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { OutlinedTextField(value, { value = it }, label = { Text(label) }, singleLine = true) },
        confirmButton = { TextButton(onClick = { onSave(value) }) { Text("Сохранить") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
}

@Composable
private fun PaymentMethodDialog(
    initial: PaymentMethod?,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit,
) {
    var name by remember(initial) { mutableStateOf(initial?.name.orEmpty()) }
    var reportValueType by remember(initial) { mutableStateOf(initial?.reportValueType ?: "SALE") }
    val valueTypes = listOf(
        "PURCHASE" to "Закупочная стоимость",
        "SALE" to "Выходная стоимость",
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Новый способ оплаты" else "Редактирование способа оплаты") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Название") }, singleLine = true)
                ChoiceField(
                    label = "Итоговая сумма в отчёте",
                    values = valueTypes,
                    selectedId = if (reportValueType == "PURCHASE") 0L else 1L,
                    id = { if (it.first == "PURCHASE") 0L else 1L },
                    name = { it.second },
                ) { selected -> reportValueType = if (selected == 0L) "PURCHASE" else "SALE" }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(name, reportValueType) }) { Text("Сохранить") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
}

@Composable
private fun TwoFieldDialog(
    title: String,
    firstLabel: String,
    secondLabel: String,
    onDismiss: () -> Unit,
    initialFirst: String = "",
    initialSecond: String = "",
    secondKeyboardType: KeyboardType = KeyboardType.Text,
    onSave: (String, String) -> Unit,
) {
    var first by remember(initialFirst) { mutableStateOf(initialFirst) }
    var second by remember(initialSecond) { mutableStateOf(initialSecond) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(first, { first = it }, label = { Text(firstLabel) }, singleLine = true)
            OutlinedTextField(
                second,
                { second = it },
                label = { Text(secondLabel) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = secondKeyboardType),
            )
        } },
        confirmButton = { TextButton(onClick = { onSave(first, second) }) { Text("Сохранить") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
}

@Composable
private fun ReceiptLineDialog(
    products: List<Product>,
    initial: ReceiptItem? = null,
    onDismiss: () -> Unit,
    onSave: (Long, String, String, String) -> Unit,
) {
    var productId by remember(initial) { mutableLongStateOf(initial?.productId ?: 0L) }
    var quantity by remember(initial) { mutableStateOf(initial?.quantity.orEmpty()) }
    var price by remember(initial) { mutableStateOf(initial?.unitPriceMinor?.moneyInput().orEmpty()) }
    var totalCost by remember(initial) { mutableStateOf(initial?.totalCostMinor?.moneyInput().orEmpty()) }
    var priceSource by remember(initial) {
        mutableStateOf<ReceiptPriceSource?>(if (initial == null) null else ReceiptPriceSource.UNIT)
    }

    fun recalculate() {
        val parsedQuantity = quantity.decimalOrNull()?.takeIf { it > BigDecimal.ZERO } ?: return
        when (priceSource) {
            ReceiptPriceSource.UNIT -> price.decimalOrNull()?.let {
                totalCost = (it * parsedQuantity).moneyInput()
            }
            ReceiptPriceSource.TOTAL -> totalCost.decimalOrNull()?.let {
                price = it.divide(parsedQuantity, 2, RoundingMode.HALF_UP).moneyInput()
            }
            null -> Unit
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Новая запись прихода" else "Редактирование прихода") },
        text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ChoiceField("Товар", products, productId, { it.id }, { "${it.name}, ${it.unit}" }) { productId = it }
            OutlinedTextField(
                quantity,
                { quantity = it; recalculate() },
                label = { Text("Количество") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            )
            OutlinedTextField(price, {
                price = it
                priceSource = ReceiptPriceSource.UNIT
                recalculate()
            }, label = { Text("Цена за единицу") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            OutlinedTextField(totalCost, {
                totalCost = it
                priceSource = ReceiptPriceSource.TOTAL
                recalculate()
            }, label = { Text("Общая стоимость") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
        } },
        confirmButton = {
            TextButton(
                onClick = { onSave(productId, quantity, price, totalCost) },
                enabled = productId != 0L,
            ) { Text("Сохранить") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
}

private fun String.decimalOrNull(): BigDecimal? = trim().replace(',', '.').toBigDecimalOrNull()

private fun BigDecimal.moneyInput(): String = setScale(2, RoundingMode.HALF_UP).toPlainString()

@Composable
private fun IngredientDialog(
    products: List<Product>,
    ingredients: List<MenuIngredient>,
    initial: MenuIngredient? = null,
    onDismiss: () -> Unit,
    onSave: (Long, String, String?) -> Unit,
) {
    var productId by remember(initial) { mutableLongStateOf(initial?.productId ?: products.first().id) }
    var quantity by remember(initial) { mutableStateOf(initial?.quantity.orEmpty()) }
    var choiceGroup by remember(initial) { mutableStateOf(initial?.choiceGroup) }
    val groups = ingredients.groupBy { it.choiceGroup }.values
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Товар в составе" else "Количество товара") },
        text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (initial == null) {
                ChoiceField("Товар", products, productId, { it.id }, { it.name }) { productId = it }
            } else {
                Text(products.firstOrNull { it.id == productId }?.name ?: "Товар №$productId")
            }
            OutlinedTextField(
                quantity,
                { quantity = it },
                label = { Text("Количество на одну позицию") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            )
            if (initial == null) ChoiceField(
                label = "Использование",
                values = listOf(null) + groups.map { it.first().choiceGroup },
                selectedId = choiceGroup?.hashCode()?.toLong() ?: 0L,
                id = { it?.hashCode()?.toLong() ?: 0L },
                name = { groupId ->
                    if (groupId == null) "Обязательный ингредиент"
                    else {
                        val names = ingredients.filter { it.choiceGroup == groupId }.mapNotNull { ingredient ->
                            products.firstOrNull { it.id == ingredient.productId }?.name
                        }
                        "Вариант для: ${names.joinToString(" / ")}"
                    }
                },
            ) { selected ->
                choiceGroup = groups.firstOrNull { it.first().choiceGroup.hashCode().toLong() == selected }?.first()?.choiceGroup
            }
        } },
        confirmButton = { TextButton(onClick = { onSave(productId, quantity, choiceGroup) }) { Text("Сохранить") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
}

@Composable
private fun ExpenseLineDialog(
    vm: MainViewModel,
    positions: List<MenuPosition>,
    methods: List<PaymentMethod>,
    products: List<Product>,
    initial: ExpenseItem? = null,
    onDismiss: () -> Unit,
    onSave: (Long, String, Long, String, Map<String, Long>) -> Unit,
) {
    var menuId by remember(initial) { mutableLongStateOf(initial?.menuPositionId ?: positions.first().id) }
    var paymentId by remember(initial) { mutableLongStateOf(initial?.paymentMethodId ?: methods.first().id) }
    var quantity by remember(initial) {
        mutableLongStateOf(initial?.quantity?.toLongOrNull()?.takeIf { it in 1L..10L } ?: 1L)
    }
    var comment by remember(initial) { mutableStateOf(initial?.comment.orEmpty()) }
    val ingredientsFlow = remember(menuId) { vm.ingredients(menuId) }
    val ingredients by ingredientsFlow.collectAsStateWithLifecycle(emptyList())
    var choices by remember(initial) { mutableStateOf(decodeChoices(initial?.ingredientChoices.orEmpty())) }
    LaunchedEffect(menuId, ingredients) {
        choices = ingredients.groupBy { it.choiceGroup }.mapValues { (groupId, group) ->
            choices[groupId]?.takeIf { selected -> group.any { it.productId == selected } } ?: group.first().productId
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Новая запись расхода" else "Редактирование расхода") },
        text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ChoiceField("Позиция меню", positions, menuId, { it.id }, { it.name }) { menuId = it }
            ingredients.groupBy { it.choiceGroup }.values.filter { it.size > 1 }.forEach { group ->
                val selectedIndex = group.indexOfFirst { it.productId == choices[group.first().choiceGroup] }.coerceAtLeast(0)
                Text("Ингредиент на выбор", style = MaterialTheme.typography.labelMedium)
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    IconButton(onClick = {
                        val next = if (selectedIndex == 0) group.lastIndex else selectedIndex - 1
                        choices = choices + (group.first().choiceGroup to group[next].productId)
                    }) { Icon(Icons.Default.ChevronLeft, "Предыдущий товар") }
                    Text(
                        products.firstOrNull { it.id == group[selectedIndex].productId }?.name ?: "Товар №${group[selectedIndex].productId}",
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    IconButton(onClick = {
                        val next = if (selectedIndex == group.lastIndex) 0 else selectedIndex + 1
                        choices = choices + (group.first().choiceGroup to group[next].productId)
                    }) { Icon(Icons.Default.ChevronRight, "Следующий товар") }
                }
            }
            ChoiceField("Количество", (1..10).toList(), quantity, { it.toLong() }, { it.toString() }) { quantity = it }
            ChoiceField("Способ оплаты", methods, paymentId, { it.id }, { it.name }) { paymentId = it }
            OutlinedTextField(comment, { comment = it }, label = { Text("Комментарий") }, modifier = Modifier.fillMaxWidth())
        } },
        confirmButton = { TextButton(onClick = { onSave(menuId, quantity.toString(), paymentId, comment, choices) }) { Text("Сохранить") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } },
    )
}

private fun decodeChoices(value: String): Map<String, Long> = value.split(',').mapNotNull { pair ->
    val parts = pair.split(':', limit = 2)
    if (parts.size == 2) parts[1].toLongOrNull()?.let { parts[0] to it } else null
}.toMap()

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> ChoiceField(label: String, values: List<T>, selectedId: Long, id: (T) -> Long, name: (T) -> String, onSelect: (Long) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded },
    ) {
        OutlinedTextField(
            value = values.firstOrNull { id(it) == selectedId }?.let(name).orEmpty(),
            onValueChange = {},
            modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
            readOnly = true,
            label = { Text(label) },
            placeholder = { Text("Выберите") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            singleLine = true,
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            values.forEach { value ->
                DropdownMenuItem(text = { Text(name(value)) }, onClick = { onSelect(id(value)); expanded = false })
            }
        }
    }
}

private fun formatMoney(value: Long): String = "%d,%02d ₽".format(value / 100, value % 100)

private fun Long.moneyInput(): String = BigDecimal.valueOf(this, 2).moneyInput()

private fun formatDocumentDate(value: String): String = runCatching {
    LocalDateTime.parse(value).format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm"))
}.recoverCatching {
    LocalDate.parse(value).atStartOfDay().format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm"))
}.getOrDefault(value)
