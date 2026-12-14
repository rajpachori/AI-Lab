package com.rajpachori.expensemanager.ui.nav

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.rajpachori.expensemanager.model.Category
import com.rajpachori.expensemanager.model.PeriodSelection
import com.rajpachori.expensemanager.model.Scope
import com.rajpachori.expensemanager.ui.accounts.AccountsScreen
import com.rajpachori.expensemanager.ui.add.AddTransactionScreen
import com.rajpachori.expensemanager.ui.bulk.BulkImportScreen
import com.rajpachori.expensemanager.ui.detail.TransactionInfoScreen
import com.rajpachori.expensemanager.ui.format.periodLabel
import com.rajpachori.expensemanager.ui.reconcile.ReconcileScreen
import com.rajpachori.expensemanager.ui.search.SearchScreen
import com.rajpachori.expensemanager.ui.terms.TermsScreen
import com.rajpachori.expensemanager.ui.transactions.TransactionListScreen
import com.rajpachori.expensemanager.ui.tree.TreeScreen

private object Routes {
    const val TERMS = "terms"
    const val TREE = "tree"
    const val ADD_TRANSACTION = "add-transaction"
    const val BULK_IMPORT = "bulk-import"
    const val RECONCILE = "reconcile"
    const val ACCOUNTS = "accounts"
    const val SEARCH = "search"

    /**
     * `-1` means "not set", because navigation arguments cannot be null. Scope decides
     * which of year/month are read, so the unused one is ignored on the way in.
     */
    const val TRANSACTIONS =
        "transactions?scope={scope}&year={year}&month={month}&openFilter={openFilter}"

    const val TRANSACTION_INFO = "transaction/{transactionId}"

    const val CATEGORY_TRANSACTIONS =
        "category-transactions?categoryId={categoryId}&categoryName={categoryName}" +
            "&scope={scope}&year={year}&month={month}"

    fun category(category: Category, period: PeriodSelection): String {
        val year = period.year ?: -1
        val month = period.month ?: -1
        return "category-transactions?categoryId=${Uri.encode(category.id)}" +
            "&categoryName=${Uri.encode(category.name)}" +
            "&scope=${period.scope.name}&year=$year&month=$month"
    }

    fun transactions(period: PeriodSelection, openFilter: Boolean = false): String {
        val year = period.year ?: -1
        val month = period.month ?: -1
        return "transactions?scope=${period.scope.name}&year=$year&month=$month" +
            "&openFilter=${if (openFilter) 1 else 0}"
    }
}

@Composable
fun AppNavHost() {
    val navController = rememberNavController()

    NavHost(navController = navController, startDestination = Routes.TREE) {
        composable(Routes.TERMS) {
            TermsScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.ADD_TRANSACTION) {
            AddTransactionScreen(
                onBack = { navController.popBackStack() },
                onSaved = { navController.popBackStack() }
            )
        }
        composable(Routes.BULK_IMPORT) {
            BulkImportScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.RECONCILE) {
            ReconcileScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.ACCOUNTS) {
            AccountsScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.SEARCH) {
            SearchScreen(
                onBack = { navController.popBackStack() },
                onOpenTransaction = { transactionId ->
                    navController.navigate("transaction/$transactionId")
                }
            )
        }
        composable(Routes.TREE) {
            TreeScreen(
                onOpenPeriod = { period -> navController.navigate(Routes.transactions(period)) },
                onOpenCategory = { category, period ->
                    navController.navigate(Routes.category(category, period))
                },
                onAddTransaction = { navController.navigate(Routes.ADD_TRANSACTION) },
                onBulkImport = { navController.navigate(Routes.BULK_IMPORT) },
                onReconcile = { navController.navigate(Routes.RECONCILE) },
                onAccounts = { navController.navigate(Routes.ACCOUNTS) },
                onSearch = { navController.navigate(Routes.SEARCH) },
                onFilter = {
                    navController.navigate(Routes.transactions(PeriodSelection.All, openFilter = true))
                },
                onShowTerms = { navController.navigate(Routes.TERMS) }
            )
        }
        composable(
            route = Routes.TRANSACTIONS,
            arguments = listOf(
                navArgument("scope") {
                    type = NavType.StringType
                    defaultValue = Scope.ALL.name
                },
                navArgument("year") {
                    type = NavType.IntType
                    defaultValue = -1
                },
                navArgument("month") {
                    type = NavType.IntType
                    defaultValue = -1
                },
                navArgument("openFilter") {
                    type = NavType.IntType
                    defaultValue = 0
                }
            )
        ) { entry ->
            val arguments = entry.arguments
            val period = PeriodSelection(
                scope = arguments?.getString("scope")
                    ?.let { runCatching { Scope.valueOf(it) }.getOrNull() }
                    ?: Scope.ALL,
                year = arguments?.getInt("year")?.takeIf { it > 0 },
                month = arguments?.getInt("month")?.takeIf { it > 0 }
            )
            TransactionListScreen(
                period = period,
                initialFilterOpen = arguments?.getInt("openFilter") == 1,
                onBack = { navController.popBackStack() },
                onOpenTransaction = { transactionId ->
                    navController.navigate("transaction/$transactionId")
                },
                onAddTransaction = { navController.navigate(Routes.ADD_TRANSACTION) },
                onBulkImport = { navController.navigate(Routes.BULK_IMPORT) }
            )
        }
        composable(
            route = Routes.CATEGORY_TRANSACTIONS,
            arguments = listOf(
                navArgument("categoryId") { type = NavType.StringType },
                navArgument("categoryName") { type = NavType.StringType },
                navArgument("scope") {
                    type = NavType.StringType
                    defaultValue = Scope.ALL.name
                },
                navArgument("year") {
                    type = NavType.IntType
                    defaultValue = -1
                },
                navArgument("month") {
                    type = NavType.IntType
                    defaultValue = -1
                }
            )
        ) { entry ->
            val arguments = entry.arguments
            val period = PeriodSelection(
                scope = arguments?.getString("scope")
                    ?.let { runCatching { Scope.valueOf(it) }.getOrNull() }
                    ?: Scope.ALL,
                year = arguments?.getInt("year")?.takeIf { it > 0 },
                month = arguments?.getInt("month")?.takeIf { it > 0 }
            )
            val categoryName = arguments?.getString("categoryName").orEmpty()
            TransactionListScreen(
                period = period,
                categoryId = arguments?.getString("categoryId").orEmpty(),
                categoryName = "$categoryName · ${periodLabel(period)}",
                onBack = { navController.popBackStack() },
                onOpenTransaction = { transactionId ->
                    navController.navigate("transaction/$transactionId")
                },
                onAddTransaction = { navController.navigate(Routes.ADD_TRANSACTION) },
                onBulkImport = { navController.navigate(Routes.BULK_IMPORT) }
            )
        }
        composable(
            route = Routes.TRANSACTION_INFO,
            arguments = listOf(
                navArgument("transactionId") { type = NavType.StringType }
            )
        ) { entry ->
            TransactionInfoScreen(
                transactionId = entry.arguments?.getString("transactionId").orEmpty(),
                onBack = { navController.popBackStack() }
            )
        }
    }
}
