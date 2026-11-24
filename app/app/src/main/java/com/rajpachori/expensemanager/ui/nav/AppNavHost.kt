package com.rajpachori.expensemanager.ui.nav

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.rajpachori.expensemanager.ui.login.LoginScreen
import com.rajpachori.expensemanager.ui.terms.TermsScreen
import com.rajpachori.expensemanager.ui.tree.TreePlaceholder

private object Routes {
    const val Login = "login"
    const val Terms = "terms"
    const val Tree = "tree"
}

@Composable
fun AppNavHost() {
    val navController = rememberNavController()

    NavHost(navController = navController, startDestination = Routes.Login) {
        composable(Routes.Login) {
            LoginScreen(
                onAuthenticated = {
                    navController.navigate(Routes.Tree) {
                        // Login is not a back destination once authenticated (LOG-08).
                        popUpTo(Routes.Login) { inclusive = true }
                    }
                },
                onTermsClick = { navController.navigate(Routes.Terms) },
            )
        }
        composable(Routes.Terms) {
            TermsScreen(onBack = { navController.popBackStack() })
        }
        composable(Routes.Tree) {
            TreePlaceholder()
        }
    }
}
