package com.example.businessmanagement2.ui.auth

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController

sealed class AuthScreen(val route: String) {
    object Login : AuthScreen("login")
    object Register : AuthScreen("register")
    object ForgotPassword : AuthScreen("forgot_password")
    object VerifyEmail : AuthScreen("verify_email")
}

@Composable
fun AuthNavGraph(viewModel: AuthViewModel) {
    val navController = rememberNavController()

    NavHost(navController = navController, startDestination = AuthScreen.Login.route) {
        composable(AuthScreen.Login.route) {
            LoginScreen(
                viewModel = viewModel,
                onNavigateToRegister = { navController.navigate(AuthScreen.Register.route) },
                onNavigateToVerify = { navController.navigate(AuthScreen.VerifyEmail.route) },
                onNavigateToForgotPassword = { navController.navigate(AuthScreen.ForgotPassword.route) }
            )
        }
        composable(AuthScreen.Register.route) {
            RegisterScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() }
            )
        }
        composable(AuthScreen.VerifyEmail.route) {
            VerifyEmailScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() }
            )
        }
        composable(AuthScreen.ForgotPassword.route) {
            ForgotPasswordScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() }
            )
        }
    }
}
