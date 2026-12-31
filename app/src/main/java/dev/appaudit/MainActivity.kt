package dev.appaudit

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import dev.appaudit.ui.AppDetailScreen
import dev.appaudit.ui.AppListScreen
import dev.appaudit.ui.AuditViewModel
import dev.appaudit.ui.DetailState
import dev.appaudit.ui.ReportScreen
import dev.appaudit.ui.ShizukuSetupScreen
import dev.appaudit.ui.TimelineScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(color = MaterialTheme.colorScheme.background) {
                    val vm: AuditViewModel = viewModel()
                    val nav = rememberNavController()
                    val backStack by nav.currentBackStackEntryAsState()
                    val route = backStack?.destination?.route ?: "apps"

                    val state by vm.state.collectAsState()
                    val detail by vm.detail.collectAsState()
                    val timeline by vm.timeline.collectAsState()
                    val report by vm.report.collectAsState()
                    val sampling by vm.sampling.collectAsState()

                    // Re-probe capabilities whenever we come back to the foreground
                    // (e.g. returning from Shizuku or wireless-debugging settings).
                    val lifecycleOwner = LocalLifecycleOwner.current
                    DisposableEffect(lifecycleOwner) {
                        val observer = LifecycleEventObserver { _, event ->
                            if (event == Lifecycle.Event.ON_RESUME) vm.refreshCaps()
                        }
                        lifecycleOwner.lifecycle.addObserver(observer)
                        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                    }

                    val showBottomBar = route == "apps" || route == "timeline" || route == "report"
                    Scaffold(
                        bottomBar = {
                            if (showBottomBar) {
                                NavigationBar {
                                    NavigationBarItem(
                                        selected = route == "apps",
                                        onClick = { nav.navigateTop("apps") },
                                        icon = { Icon(Icons.Filled.List, contentDescription = null) },
                                        label = { Text("Apps") },
                                    )
                                    NavigationBarItem(
                                        selected = route == "timeline",
                                        onClick = { nav.navigateTop("timeline") },
                                        icon = { Icon(Icons.Filled.DateRange, contentDescription = null) },
                                        label = { Text("Timeline") },
                                    )
                                    NavigationBarItem(
                                        selected = route == "report",
                                        onClick = { nav.navigateTop("report") },
                                        icon = { Icon(Icons.Filled.Share, contentDescription = null) },
                                        label = { Text("Report") },
                                    )
                                }
                            }
                        }
                    ) { padding ->
                        NavHost(
                            navController = nav,
                            startDestination = "apps",
                            modifier = Modifier.padding(padding),
                        ) {
                            composable("apps") {
                                AppListScreen(
                                    state = state,
                                    onAppClick = { pkg -> nav.navigate("detail/$pkg") },
                                    onSetupShizuku = { nav.navigate("shizuku") },
                                )
                            }
                            composable("timeline") {
                                TimelineScreen(
                                    state = state,
                                    timeline = timeline,
                                    sampling = sampling,
                                    onSampleNow = { vm.sampleNow() },
                                )
                            }
                            composable("report") {
                                ReportScreen(
                                    state = state,
                                    report = report,
                                    onLoad = { vm.loadReport() },
                                )
                            }
                            composable("detail/{pkg}") { entry ->
                                val pkg = entry.arguments?.getString("pkg") ?: ""
                                LaunchedEffect(pkg) { vm.loadDetail(pkg) }
                                AppDetailScreen(
                                    row = vm.rowFor(pkg),
                                    detail = if (detail.packageName == pkg) detail
                                    else DetailState(packageName = pkg, loading = true),
                                    caps = state.caps,
                                    onBack = { nav.popBackStack() },
                                    onSetupShizuku = { nav.navigate("shizuku") },
                                )
                            }
                            composable("shizuku") {
                                ShizukuSetupScreen(
                                    caps = state.caps,
                                    onBack = { nav.popBackStack() },
                                    onRequestPermission = { vm.requestShizukuPermission() },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun NavHostController.navigateTop(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
