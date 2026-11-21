package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.bluetooth.BluetoothPrinterManager
import com.example.data.model.StoreSettings
import com.example.data.model.UiState
import com.example.ui.viewmodel.KasirViewModel

enum class PosDestination(
  val label: String,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
) {
  KASIR("Kasir", Icons.Rounded.PointOfSale, Icons.Outlined.PointOfSale),
  STOK("Stok", Icons.Rounded.Inventory2, Icons.Outlined.Inventory2),
  LAPORAN("Laporan", Icons.Rounded.Assessment, Icons.Outlined.Assessment),
  TOKO("Toko", Icons.Rounded.Storefront, Icons.Outlined.Storefront),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainPosScaffold(
  viewModel: KasirViewModel,
  userEmail: String,
  onSignOut: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val printerManager = remember(context) { BluetoothPrinterManager(context) }

  var currentDestination by rememberSaveable { mutableStateOf(PosDestination.KASIR) }

  val storeSettingsState by viewModel.storeSettingsState.collectAsStateWithLifecycle()
  val productsState by viewModel.productsState.collectAsStateWithLifecycle()
  val movementsState by viewModel.stockMovementsState.collectAsStateWithLifecycle()
  val cartItems by viewModel.cartItems.collectAsStateWithLifecycle()
  val savedPrinter by viewModel.savedPrinter.collectAsStateWithLifecycle()
  val selectedPeriod by viewModel.selectedPeriod.collectAsStateWithLifecycle()
  val financialSummary by viewModel.financialSummary.collectAsStateWithLifecycle()
  val isProcessing by viewModel.isProcessing.collectAsStateWithLifecycle()
  val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
  val receiptToShow by viewModel.receiptToShow.collectAsStateWithLifecycle()

  val storeSettings =
    (storeSettingsState as? UiState.Success)?.data ?: StoreSettings(storeName = "Toko Saya")

  val snackbarHostState = remember { SnackbarHostState() }
  LaunchedEffect(snackbarMessage) {
    val msg = snackbarMessage ?: return@LaunchedEffect
    snackbarHostState.showSnackbar(msg)
    viewModel.consumeSnackbar()
  }

  val pendingPrintLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
      val granted = results.values.any { it } || printerManager.hasBluetoothPermissions()
      val tx = receiptToShow
      if (granted && tx != null) {
        viewModel.printTransactionReceipt(tx)
      } else if (!granted) {
        viewModel.showMessage("Izin Bluetooth diperlukan untuk mencetak struk.")
      }
    }

  if (currentDestination != PosDestination.KASIR) {
    BackHandler { currentDestination = PosDestination.KASIR }
  }

  BoxWithConstraints(modifier = modifier.fillMaxSize()) {
    val useNavigationRail = maxWidth >= 700.dp

    Scaffold(
      contentWindowInsets = WindowInsets(0, 0, 0, 0),
      snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
      topBar = {
        TopAppBar(
          title = {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.size(36.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Storefront,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.padding(6.dp),
                )
              }
              Column {
                Text(
                  text = storeSettings.storeName.ifBlank { "Toko Saya" },
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = currentDestination.label,
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          },
          actions = {
            if (savedPrinter.isConfigured) {
              Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                shape = RoundedCornerShape(50),
                modifier = Modifier.padding(end = 4.dp),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Print,
                    contentDescription = "Printer aktif",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp),
                  )
                  Spacer(modifier = Modifier.width(4.dp))
                  Text(
                    text = savedPrinter.name.take(12),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                  )
                }
              }
            }
            if (currentDestination != PosDestination.TOKO) {
              IconButton(
                onClick = { currentDestination = PosDestination.TOKO },
                modifier = Modifier.testTag("top_edit_store_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Edit,
                  contentDescription = "Ubah nama toko & printer",
                )
              }
            }
          },
          colors =
            TopAppBarDefaults.topAppBarColors(
              containerColor = MaterialTheme.colorScheme.background,
              titleContentColor = MaterialTheme.colorScheme.onBackground,
            ),
        )
      },
      bottomBar = {
        if (!useNavigationRail) {
          NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 3.dp,
          ) {
            PosDestination.entries.forEach { dest ->
              val selected = currentDestination == dest
              NavigationBarItem(
                selected = selected,
                onClick = { currentDestination = dest },
                icon = {
                  Icon(
                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                    contentDescription = dest.label,
                  )
                },
                label = { Text(dest.label) },
                modifier = Modifier.testTag("nav_tab_${dest.name.lowercase()}"),
              )
            }
          }
        }
      },
    ) { innerPadding ->
      Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
        if (useNavigationRail) {
          NavigationRail(
            containerColor = MaterialTheme.colorScheme.surface,
            windowInsets = WindowInsets.navigationBars.only(WindowInsetsSides.Bottom),
            modifier = Modifier.fillMaxHeight(),
          ) {
            PosDestination.entries.forEach { dest ->
              val selected = currentDestination == dest
              NavigationRailItem(
                selected = selected,
                onClick = { currentDestination = dest },
                icon = {
                  Icon(
                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                    contentDescription = dest.label,
                  )
                },
                label = { Text(dest.label) },
                modifier = Modifier.testTag("rail_tab_${dest.name.lowercase()}"),
              )
            }
          }
        }

        Box(modifier = Modifier.weight(1f).fillMaxSize()) {
          when (currentDestination) {
            PosDestination.KASIR ->
              KasirScreen(
                productsState = productsState,
                cartItems = cartItems,
                isProcessing = isProcessing,
                onAddToCart = viewModel::addToCart,
                onDecrementCart = viewModel::decrementFromCart,
                onRemoveFromCart = viewModel::removeFromCart,
                onClearCart = viewModel::clearCart,
                onCheckout = viewModel::checkoutSale,
                onNavigateToStok = { currentDestination = PosDestination.STOK },
                onSeedStarterCatalog = viewModel::seedStarterCatalog,
              )
            PosDestination.STOK ->
              StokScreen(
                productsState = productsState,
                movementsState = movementsState,
                isProcessing = isProcessing,
                onAddProduct = viewModel::addProduct,
                onUpdateProduct = viewModel::updateProduct,
                onDeleteProduct = viewModel::deleteProduct,
                onRecordStockIn = viewModel::recordStockIn,
                onAdjustStock = viewModel::adjustStock,
                onSeedStarterCatalog = viewModel::seedStarterCatalog,
              )
            PosDestination.LAPORAN ->
              LaporanScreen(
                summary = financialSummary,
                selectedPeriod = selectedPeriod,
                onSelectPeriod = viewModel::setReportPeriod,
                onSelectTransaction = viewModel::showReceipt,
              )
            PosDestination.TOKO ->
              TokoSettingsScreen(
                storeSettings = storeSettings,
                savedPrinter = savedPrinter,
                userEmail = userEmail,
                printerManager = printerManager,
                isProcessing = isProcessing,
                onSaveStoreSettings = viewModel::saveStoreSettings,
                onSelectPrinter = viewModel::selectPrinter,
                onClearPrinter = viewModel::clearPrinter,
                onTestPrint = viewModel::printTestReceipt,
                onSignOut = onSignOut,
              )
          }
        }
      }
    }
  }

  receiptToShow?.let { tx ->
    ReceiptPreviewDialog(
      transaction = tx,
      storeSettings = storeSettings,
      savedPrinter = savedPrinter,
      plainReceiptText = viewModel.buildReceiptText(tx),
      isPrinting = isProcessing,
      onPrintBluetooth = {
        if (printerManager.hasBluetoothPermissions()) {
          viewModel.printTransactionReceipt(tx)
        } else {
          pendingPrintLauncher.launch(printerManager.requiredPermissions())
        }
      },
      onDismiss = viewModel::dismissReceipt,
    )
  }
}
