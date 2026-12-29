package com.onefilm.android.tv.compose.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.onefilm.android.tv.compose.bridge.ComposeDependencies
import com.onefilm.android.tv.compose.feature.config.TvSourcesScreen
import com.onefilm.android.tv.compose.feature.library.LibraryScreen
import com.onefilm.android.tv.compose.feature.netdisk.NetdiskScreen
import com.onefilm.android.tv.compose.feature.settings.TvosSettingsScreen

@Composable
fun OneFilmNavHost(
    navController: NavHostController,
    homeContent: @Composable () -> Unit,
    searchContent: @Composable (query: String?) -> Unit,
    libraryContent: @Composable (initialTab: Int) -> Unit,
    playerContent: @Composable () -> Unit,
    sourceContent: @Composable (title: String) -> Unit,
    resolveContent: @Composable (title: String) -> Unit,
    detailContent: @Composable (key: String, id: String, title: String, poster: String?) -> Unit,
    categoryContent: @Composable (key: String, tid: String, name: String) -> Unit,
    netdiskContent: @Composable () -> Unit = {},
    onConfigChanged: () -> Unit = {},
) {
    NavHost(
        navController = navController,
        startDestination = Routes.HOME,
        // 必须固定为窗口大小：否则 NavHost 会按「当前页面内容高度」测量，
        // 页面切换时容器高度在动画中变化（内容居中），表现为详情页从上方滑下来。
        modifier = Modifier.fillMaxSize(),
        enterTransition = { EnterTransition.None },
        exitTransition = { ExitTransition.None },
        popEnterTransition = { EnterTransition.None },
        popExitTransition = { ExitTransition.None },
    ) {
        composable(Routes.HOME) { homeContent() }
        composable(Routes.SEARCH) { searchContent(null) }
        composable(
            route = Routes.SEARCH_QUERY,
            arguments = listOf(navArgument("q") { type = NavType.StringType }),
        ) { entry ->
            searchContent(entry.arguments?.getString("q").orEmpty())
        }
        composable(Routes.LIBRARY) { libraryContent(0) }
        composable(Routes.HISTORY) { libraryContent(1) }
        // 「配置」与「线路」合并为统一的「片源」页；保留两个旧路由兼容历史跳转。
        composable(Routes.CONFIG) {
            TvSourcesScreen(
                dataSource = ComposeDependencies.settingsDataSource,
                onConfigChanged = onConfigChanged,
                onBack = { navController.popBackStack() },
            )
        }
        composable(Routes.LINES) {
            TvSourcesScreen(
                dataSource = ComposeDependencies.settingsDataSource,
                onConfigChanged = onConfigChanged,
                onBack = { navController.popBackStack() },
            )
        }
        composable(Routes.NETDISK) { netdiskContent() }
        composable(Routes.LOCAL_FILES) {
            com.onefilm.android.tv.compose.feature.local.TvLocalFilesScreen(
                onOpenPlayer = { navController.navigate(Routes.PLAYER) { launchSingleTop = true } },
                onExit = {
                    if (!navController.popBackStack(Routes.HOME, false)) {
                        navController.navigate(Routes.HOME) {
                            popUpTo(navController.graph.startDestinationId) { inclusive = false }
                            launchSingleTop = true
                        }
                    }
                },
            )
        }
        composable(Routes.SETTINGS) {
            // 设置整页：顶栏保留（中间显示「设置」），返回键交给 NavHost。
            androidx.activity.compose.BackHandler(enabled = true) { navController.popBackStack() }
            TvosSettingsScreen(onConfigChanged = onConfigChanged)
        }
        composable(Routes.PLAYER) { playerContent() }
        composable(
            route = Routes.SOURCES,
            arguments = listOf(navArgument("title") { type = NavType.StringType }),
        ) { entry ->
            sourceContent(entry.arguments?.getString("title").orEmpty())
        }
        composable(
            route = Routes.RESOLVE,
            arguments = listOf(navArgument("title") { type = NavType.StringType }),
        ) { entry ->
            resolveContent(entry.arguments?.getString("title").orEmpty())
        }
        composable(
            route = Routes.DETAIL,
            arguments = listOf(
                navArgument("key") { type = NavType.StringType },
                navArgument("id") { type = NavType.StringType },
                navArgument("title") { type = NavType.StringType },
                navArgument("poster") {
                    type = NavType.StringType
                    defaultValue = ""
                },
            ),
        ) { entry ->
            detailContent(
                entry.arguments?.getString("key").orEmpty(),
                entry.arguments?.getString("id").orEmpty(),
                entry.arguments?.getString("title").orEmpty(),
                entry.arguments?.getString("poster"),
            )
        }
        composable(
            route = Routes.CATEGORY,
            arguments = listOf(
                navArgument("key") { type = NavType.StringType },
                navArgument("tid") { type = NavType.StringType },
                navArgument("name") { type = NavType.StringType },
            ),
        ) { entry ->
            categoryContent(
                entry.arguments?.getString("key").orEmpty(),
                entry.arguments?.getString("tid").orEmpty(),
                entry.arguments?.getString("name").orEmpty(),
            )
        }
    }
}
