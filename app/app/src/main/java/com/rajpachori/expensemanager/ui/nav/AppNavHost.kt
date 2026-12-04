package com.rajpachori.expensemanager.ui.nav

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import android.net.Uri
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
    const val Terms = "terms"
    const val Tree = "tree"
    const val AddTransaction = "add-transaction"
    const val BulkImport = "bulk-import"
    const val Reconcile = "reconcile"
    const val Accounts = "accounts"
    const val Search = "search"

    /**
     * `-1` means "not set", because navigation arguments cannot be null. Scope decides
     * which of year/month are read, so the unused one is ignored on the way in.
     */
    const val Transactions =
        "transactions?scope={scope}&year={year}&month={month}&openFilter={openFilter}"

    const val TransactionInfo = "transaction/{transactionId}"

    const val CategoryTransactions =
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

    NavHost(navController = navController, startDestination = Routes.Tree) {
        composable(Routes.Terms) {
            TermsScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.AddTransaction) {
            AddTransactionScreen(
                onBack = { navController.popBackStack() },
                onSaved = { navController.popBackStack() },
            )
        }
        composable(Routes.BulkImport) {
            BulkImportScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.Reconcile) {
            ReconcileScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.Accounts) {
            AccountsScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.Search) {
            SearchScreen(
                onBack = { navController.popBackStack() },
                onOpenTransaction = { transactionId ->
                    navController.navigate("transaction/$transactionId")
                },
            )
        }
        composable(Routes.Tree) {
            TreeScreen(
                onOpenPeriod = { period -> navController.navigate(Routes.transactions(period)) },
                onOpenCategory = { category, period ->
                    navController.navigate(Routes.category(category, period))
                },
                onAddTransaction = { navController.navigate(Routes.AddTransaction) },
                onBulkImport = { navController.navigate(Routes.BulkImport) },
                onReconcile = { navController.navigate(Routes.Reconcile) },
                onAccounts = { navController.navigate(Routes.Accounts) },
                onSearch = { navController.navigate(Routes.Search) },
                onFilter = {
                    navController.navigate(Routes.transactions(PeriodSelection.All, openFilter = true))
                },
                onShowTerms = { navController.navigate(Routes.Terms) },
            )
        }
        composable(
            route = Routes.Transactions,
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
                },
            ),
        ) { entry ->
            val arguments = entry.arguments
            val period = PeriodSelection(
                scope = arguments?.getString("scope")
                    ?.let { runCatching { Scope.valueOf(it) }.getOrNull() }
                    ?: Scope.ALL,
                year = arguments?.getInt("year")?.takeIf { it > 0 },
                month = arguments?.getInt("month")?.takeIf { it > 0 },
            )
            TransactionListScreen(
                period = period,
                initialFilterOpen = arguments?.getInt("openFilter") == 1,
                onBack = { navController.popBackStack() },
                onOpenTransaction = { transactionId ->
                    navController.navigate("transaction/$transactionId")
                },
                onAddTransaction = { navController.navigate(Routes.AddTransaction) },
                onBulkImport = { navController.navigate(Routes.BulkImport) },
            )
        }
        composable(
            route = Routes.CategoryTransactions,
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
                },
            ),
        ) { entry ->
            val arguments = entry.arguments
            val period = PeriodSelection(
                scope = arguments?.getString("scope")
                    ?.let { runCatching { Scope.valueOf(it) }.getOrNull() }
                    ?: Scope.ALL,
                year = arguments?.getInt("year")?.takeIf { it > 0 },
                month = arguments?.getInt("month")?.takeIf { it > 0 },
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
                onAddTransaction = { navController.navigate(Routes.AddTransaction) },
                onBulkImport = { navController.navigate(Routes.BulkImport) },
            )
        }
        composable(
            route = Routes.TransactionInfo,
            arguments = listOf(
                navArgument("transactionId") { type = NavType.StringType },
            ),
        ) { entry ->
            TransactionInfoScreen(
                transactionId = entry.arguments?.getString("transactionId").orEmpty(),
                onBack = { navController.popBackStack() },
            )
        }
    }
}
