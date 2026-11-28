package com.sumanonline.hisabkhata.feature.navigation

import java.net.URLEncoder

sealed class Screen(val route: String) {
    data object Splash : Screen("splash")
    data object Login : Screen("login")
    data object Register : Screen("register")
    data object ForgotPassword : Screen("forgot_password")

    data object Customers : Screen("customers")
    data object CustomerLedger : Screen("customer_ledger/{customerId}?isShare={isShare}") {
        fun createRoute(customerId: String, isShare: Boolean = false): String {
            val encodedId = URLEncoder.encode(customerId, "UTF-8").replace("+", "%20")
            return "customer_ledger/$encodedId?isShare=$isShare"
        }
    }
    data object PublicShareStatement : Screen("public_share_statement/{customerId}") {
        fun createRoute(customerId: String): String {
            val encodedId = URLEncoder.encode(customerId, "UTF-8").replace("+", "%20")
            return "public_share_statement/$encodedId"
        }
    }
    data object Reports : Screen("reports")
    data object CustomerReport : Screen("customer_report/{customerId}") {
        fun createRoute(customerId: String) = "customer_report/$customerId"
    }
    data object Payments : Screen("payments")
    data object PaymentVerification : Screen("payment_verification/{paymentId}") {
        fun createRoute(paymentId: String) = "payment_verification/$paymentId"
    }
    data object Reminders : Screen("reminders")
    data object AutoReminder : Screen("auto_reminder")
    data object Profile : Screen("profile")
    data object AccountSettings : Screen("account_settings")
    data object ApplicationSettings : Screen("application_settings")
    data object PreferencesSettings : Screen("preferences_settings")
    data object AboutProject : Screen("about_project")
}
