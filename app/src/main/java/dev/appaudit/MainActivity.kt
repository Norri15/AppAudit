package dev.appaudit

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import dev.appaudit.ui.AppDetailScreen
import dev.appaudit.ui.AppListScreen
import dev.appaudit.ui.AuditViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(color = MaterialTheme.colorScheme.background) {
                    val vm: AuditViewModel = viewModel()
                    val state by vm.state.collectAsState()
                    val nav = rememberNavController()
                    NavHost(navController = nav, startDestination = "list") {
                        composable("list") {
                            AppListScreen(state) { pkg -> nav.navigate("detail/$pkg") }
                        }
                        composable("detail/{pkg}") { entry ->
                            val pkg = entry.arguments?.getString("pkg") ?: ""
                            AppDetailScreen(
                                row = vm.rowFor(pkg),
                                hasRoot = state.hasRoot,
                                onBack = { nav.popBackStack() },
                            )
                        }
                    }
                }
            }
        }
    }
}
