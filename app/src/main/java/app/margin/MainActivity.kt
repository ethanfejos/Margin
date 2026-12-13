package app.margin

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import app.margin.ui.AddBookScreen
import app.margin.ui.BookScreen
import app.margin.ui.MainScreen
import app.margin.ui.KeepScreen
import app.margin.ui.RevisitScreen
import app.margin.ui.SessionScreen
import app.margin.ui.SettingsScreen
import app.margin.ui.theme.MarginTheme

class MainActivity : ComponentActivity() {

    private val pendingRoute = mutableStateOf<String?>(null)

    private val askNotifications =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        pendingRoute.value = intent?.getStringExtra(EXTRA_ROUTE)

        if (Build.VERSION.SDK_INT >= 33) {
            askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        setContent {
            MarginTheme {
                val nav = rememberNavController()
                val route = pendingRoute.value
                LaunchedEffect(route) {
                    if (route != null) {
                        nav.navigate(route) { launchSingleTop = true }
                        pendingRoute.value = null
                    }
                }
                NavHost(navController = nav, startDestination = "home") {
                    composable("home") {
                        MainScreen(
                            openBook = { nav.navigate("book/$it") },
                            openSession = { nav.navigate("session/$it") },
                            addBook = { nav.navigate("add") },
                            revisit = { nav.navigate("revisit") },
                            settings = { nav.navigate("settings") },
                        )
                    }
                    composable(
                        "session/{id}",
                        arguments = listOf(navArgument("id") { type = NavType.StringType }),
                    ) { entry ->
                        val id = entry.arguments?.getString("id").orEmpty()
                        SessionScreen(
                            bookId = id,
                            back = { nav.popBackStack() },
                            keep = { nav.navigate("keep/$id") },
                        )
                    }
                    composable("add") {
                        AddBookScreen(
                            back = { nav.popBackStack() },
                            added = { id ->
                                nav.navigate("book/$id") { popUpTo("home") }
                            },
                        )
                    }
                    composable(
                        "book/{id}",
                        arguments = listOf(navArgument("id") { type = NavType.StringType }),
                    ) { entry ->
                        val id = entry.arguments?.getString("id").orEmpty()
                        BookScreen(
                            bookId = id,
                            back = { nav.popBackStack() },
                            keep = { nav.navigate("keep/$id") },
                            read = { nav.navigate("session/$id") },
                            revisit = { nav.navigate("revisit") },
                        )
                    }
                    composable(
                        "keep/{id}",
                        arguments = listOf(navArgument("id") { type = NavType.StringType }),
                    ) { entry ->
                        KeepScreen(
                            bookId = entry.arguments?.getString("id").orEmpty(),
                            back = { nav.popBackStack() },
                        )
                    }
                    composable("revisit") {
                        RevisitScreen(back = { nav.popBackStack() })
                    }
                    composable("settings") {
                        SettingsScreen(back = { nav.popBackStack() })
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.getStringExtra(EXTRA_ROUTE)?.let { pendingRoute.value = it }
    }

    companion object {
        const val EXTRA_ROUTE = "route"
    }
}
