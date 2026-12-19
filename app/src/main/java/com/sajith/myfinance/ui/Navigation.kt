package com.sajith.myfinance.ui

import android.net.Uri
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.sajith.myfinance.LaunchRequest
import com.sajith.myfinance.MyFinanceApp
import com.sajith.myfinance.R
import com.sajith.myfinance.ui.components.FittingText
import com.sajith.myfinance.domain.BankMessageParser
import com.sajith.myfinance.domain.plainAmount
import com.sajith.myfinance.models.TransactionType
import com.sajith.myfinance.ui.AddTransactionViewModel.Companion.ARG_AMOUNT
import com.sajith.myfinance.ui.AddTransactionViewModel.Companion.ARG_TITLE
import com.sajith.myfinance.ui.AddTransactionViewModel.Companion.ARG_TRANSACTION_ID
import com.sajith.myfinance.ui.AddTransactionViewModel.Companion.ARG_TYPE
import com.sajith.myfinance.ui.AddTransactionViewModel.Companion.NO_ID
import com.sajith.myfinance.ui.components.LocalMessages
import com.sajith.myfinance.ui.components.Messages
import com.sajith.myfinance.ui.screens.AccountsScreen
import com.sajith.myfinance.ui.screens.AddTransactionScreen
import com.sajith.myfinance.ui.screens.AnalysisScreen
import com.sajith.myfinance.ui.screens.BudgetScreen
import com.sajith.myfinance.ui.screens.CategoriesScreen
import com.sajith.myfinance.ui.screens.GoalsScreen
import com.sajith.myfinance.ui.screens.HomeScreen
import com.sajith.myfinance.ui.screens.LockScreen
import com.sajith.myfinance.ui.screens.MoreScreen
import com.sajith.myfinance.ui.screens.RecurringScreen
import com.sajith.myfinance.ui.screens.SearchScreen
import com.sajith.myfinance.ui.screens.SplitAddScreen
import com.sajith.myfinance.ui.screens.SplitScreen
import com.sajith.myfinance.ui.screens.WelcomeScreen
import kotlinx.coroutines.flow.StateFlow

object Routes {
    const val HOME = "home"
    const val ANALYSIS = "analysis"
    const val SPLIT = "split"
    const val BUDGET = "budget"
    const val MORE = "more"
    const val SEARCH = "search"
    const val ACCOUNTS = "accounts"
    const val CATEGORIES = "categories"
    const val RECURRING = "recurring"
    const val GOALS = "goals"
    const val SPLIT_ADD = "split/add"

    const val TRANSACTION = "transaction?$ARG_TRANSACTION_ID={$ARG_TRANSACTION_ID}" +
        "&$ARG_TYPE={$ARG_TYPE}&$ARG_TITLE={$ARG_TITLE}&$ARG_AMOUNT={$ARG_AMOUNT}"

    fun editTransaction(id: Long) = "transaction?$ARG_TRANSACTION_ID=$id"

    /** A new transaction, starting with these values. */
    fun addTransaction(
        type: TransactionType = TransactionType.EXPENSE,
        title: String = "",
        amount: String = ""
    ) = "transaction?$ARG_TYPE=$type&$ARG_TITLE=${Uri.encode(title)}&$ARG_AMOUNT=${Uri.encode(amount)}"
}

private enum class Tab(val route: String, @StringRes val label: Int, @DrawableRes val icon: Int) {
    HOME(Routes.HOME, R.string.home, R.drawable.ic_home),
    ANALYSIS(Routes.ANALYSIS, R.string.analysis, R.drawable.ic_analysis),
    SPLIT(Routes.SPLIT, R.string.split, R.drawable.ic_split),
    BUDGET(Routes.BUDGET, R.string.budget, R.drawable.ic_budget),
    MORE(Routes.MORE, R.string.more, R.drawable.ic_more)
}

/** The whole app: the lock, the welcome page, or the current screen with the bottom menu. */
@Composable
fun MyFinanceNavigation(
    launchRequest: StateFlow<LaunchRequest?>,
    onLaunchRequestHandled: () -> Unit,
    welcomeSeen: Boolean,
    onWelcomeDone: () -> Unit
) {
    val context = LocalContext.current
    val appLock = remember { (context.applicationContext as MyFinanceApp).appLock }
    val isLocked by appLock.isLocked.collectAsStateWithLifecycle()

    val navController = rememberNavController()
    val scope = rememberCoroutineScope()
    val messages = remember(context) { Messages(context, SnackbarHostState(), scope) }

    // While locked, the screens and any open dialogs are gone, not just covered.
    // This keeps what was on them for when the app is unlocked.
    val screens = rememberSaveableStateHolder()
    if (isLocked) {
        LockScreen(onUnlocked = appLock::unlock)
    } else if (!welcomeSeen) {
        WelcomeScreen(onStart = onWelcomeDone)
    } else {
        screens.SaveableStateProvider("screens") {
            CompositionLocalProvider(LocalMessages provides messages) {
                Screens(navController, launchRequest, onLaunchRequestHandled)
            }
        }
    }
}

@Composable
private fun Screens(
    navController: NavHostController,
    launchRequest: StateFlow<LaunchRequest?>,
    onLaunchRequestHandled: () -> Unit
) {
    var showQuickAdd by rememberSaveable { mutableStateOf(false) }
    val request by launchRequest.collectAsStateWithLifecycle()
    val messages = LocalMessages.current
    LaunchedEffect(request) {
        when (val current = request) {
            null -> return@LaunchedEffect
            LaunchRequest.QuickAdd -> {
                navController.popBackStack(Routes.HOME, inclusive = false)
                showQuickAdd = true
            }
            is LaunchRequest.SharedText -> {
                val payment = BankMessageParser.parse(current.text)
                if (payment == null) messages.show(UiMessage(R.string.share_no_amount))
                navController.navigate(
                    if (payment == null) {
                        Routes.addTransaction()
                    } else {
                        Routes.addTransaction(payment.type, payment.merchant.orEmpty(), plainAmount(payment.amount))
                    }
                )
            }
        }
        onLaunchRequestHandled()
    }

    val route = navController.currentBackStackEntryAsState().value?.destination?.route
    val showTabs = Tab.entries.any { it.route == route }
    Column {
        Box(
            Modifier
                .weight(1f)
                // The bottom menu makes room for the system's navigation bar itself
                .then(if (showTabs) Modifier.consumeWindowInsets(WindowInsets.navigationBars) else Modifier)
        ) {
            AppNavHost(navController, showQuickAdd, onQuickAdd = { showQuickAdd = it })
        }
        if (showTabs) {
            NavigationBar {
                Tab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = tab.route == route,
                        onClick = { navController.openTab(tab.route) },
                        icon = { Icon(painterResource(tab.icon), null) },
                        label = { FittingText(stringResource(tab.label), LocalTextStyle.current) }
                    )
                }
            }
        }
    }
}

/** Back from any tab goes to Home, and each tab keeps its own state. */
private fun NavHostController.openTab(route: String) = navigate(route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

@Composable
private fun AppNavHost(
    navController: NavHostController,
    showQuickAdd: Boolean,
    onQuickAdd: (Boolean) -> Unit
) {
    // Closes that screen only: a second tap while it's closing mustn't close the one behind it too
    fun close(route: String): () -> Unit = { navController.popBackStack(route, inclusive = true) }
    val openTransaction: (Long) -> Unit = { navController.navigate(Routes.editTransaction(it)) }

    NavHost(navController, startDestination = Routes.HOME) {
        composable(Routes.HOME) {
            HomeScreen(
                showQuickAdd = showQuickAdd,
                onQuickAdd = onQuickAdd,
                onMoreDetails = { amount -> navController.navigate(Routes.addTransaction(amount = amount)) },
                onSearch = { navController.navigate(Routes.SEARCH) },
                onAccounts = { navController.navigate(Routes.ACCOUNTS) },
                onBudget = { navController.openTab(Routes.BUDGET) },
                onTransaction = openTransaction
            )
        }
        composable(Routes.ANALYSIS) { AnalysisScreen() }
        composable(Routes.SPLIT) { SplitScreen(onAdd = { navController.navigate(Routes.SPLIT_ADD) }) }
        composable(Routes.BUDGET) { BudgetScreen() }
        composable(Routes.MORE) { MoreScreen(onOpen = navController::navigate) }
        composable(Routes.SEARCH) { SearchScreen(close(Routes.SEARCH), openTransaction) }
        composable(Routes.ACCOUNTS) {
            AccountsScreen(
                close(Routes.ACCOUNTS),
                onTransfer = { navController.navigate(Routes.addTransaction(TransactionType.TRANSFER)) }
            )
        }
        composable(Routes.CATEGORIES) { CategoriesScreen(close(Routes.CATEGORIES)) }
        composable(Routes.RECURRING) {
            RecurringScreen(
                close(Routes.RECURRING),
                onAdd = { navController.navigate(Routes.addTransaction()) }
            )
        }
        composable(Routes.GOALS) { GoalsScreen(close(Routes.GOALS)) }
        composable(Routes.SPLIT_ADD) { SplitAddScreen(close(Routes.SPLIT_ADD)) }
        composable(
            Routes.TRANSACTION,
            arguments = listOf(
                navArgument(ARG_TRANSACTION_ID) { type = NavType.LongType; defaultValue = NO_ID },
                navArgument(ARG_TYPE) { defaultValue = TransactionType.EXPENSE.name },
                navArgument(ARG_TITLE) { defaultValue = "" },
                navArgument(ARG_AMOUNT) { defaultValue = "" }
            )
        ) { AddTransactionScreen(close(Routes.TRANSACTION)) }
    }
}
