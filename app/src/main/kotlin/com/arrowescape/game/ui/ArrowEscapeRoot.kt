package com.arrowescape.game.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.arrowescape.game.AppContainer
import com.arrowescape.game.ads.AdUnavailableReason
import com.arrowescape.game.data.RewardKind
import com.arrowescape.game.ui.game.GameMode
import com.arrowescape.game.ui.game.GameRoute
import com.arrowescape.game.ui.screens.AdErrorScreen
import com.arrowescape.game.ui.screens.CampaignScreen
import com.arrowescape.game.ui.screens.DailyScreen
import com.arrowescape.game.ui.screens.HomeScreen
import com.arrowescape.game.ui.screens.LEVELS_PER_PAGE
import com.arrowescape.game.ui.screens.LevelSelectScreen
import com.arrowescape.game.ui.screens.OnboardingScreen
import com.arrowescape.game.ui.screens.PrivacyPolicyScreen
import com.arrowescape.game.ui.screens.ProfileScreen
import com.arrowescape.game.ui.screens.SettingsScreen
import com.arrowescape.game.ui.screens.ShopScreen
import com.arrowescape.game.ui.screens.SplashScreen
import com.arrowescape.game.ui.theme.ArrowEscapeTheme

val LocalAppContainer = staticCompositionLocalOf<AppContainer> { error("AppContainer not provided") }

object Routes {
    const val SPLASH = "splash"
    const val ONBOARDING = "onboarding"
    const val HOME = "home"
    const val CAMPAIGN = "campaign"
    const val LEVELS = "levels/{page}"
    const val GAME = "game/{levelId}"
    const val DAILY = "daily"
    const val DAILY_GAME = "daily_game/{day}"
    const val SHOP = "shop"
    const val PROFILE = "profile"
    const val SETTINGS = "settings"
    const val PRIVACY = "privacy"
    const val AD_ERROR = "ad_error/{kind}/{reason}"

    fun levels(page: Int) = "levels/$page"
    fun game(levelId: Int) = "game/$levelId"
    fun dailyGame(day: Long) = "daily_game/$day"
    fun adError(kind: RewardKind, reason: String) = "ad_error/${kind.name}/$reason"

    const val REWARD_KEY = "reward_granted"
}

@Composable
fun ArrowEscapeRoot(nav: NavHostController = rememberNavController()) {
    ArrowEscapeTheme {
      Surface(color = MaterialTheme.colorScheme.background, contentColor = MaterialTheme.colorScheme.onBackground) {
        NavHost(
            navController = nav,
            startDestination = Routes.SPLASH,
            modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).semantics { testTagsAsResourceId = true },
        ) {
            composable(Routes.SPLASH) {
                SplashScreen { onboardingDone ->
                    nav.navigate(if (onboardingDone) Routes.HOME else Routes.ONBOARDING) { popUpTo(Routes.SPLASH) { inclusive = true } }
                }
            }
            composable(Routes.ONBOARDING) {
                OnboardingScreen { nav.navigate(Routes.HOME) { popUpTo(Routes.ONBOARDING) { inclusive = true } } }
            }
            composable(Routes.HOME) {
                HomeScreen(
                    onPlayLevel = { nav.navigate(Routes.game(it)) },
                    onCampaign = { nav.navigate(Routes.CAMPAIGN) },
                    onDaily = { nav.navigate(Routes.DAILY) },
                    onProfile = { nav.navigate(Routes.PROFILE) },
                    onSettings = { nav.navigate(Routes.SETTINGS) },
                    onShop = { nav.navigate(Routes.SHOP) },
                )
            }
            composable(Routes.CAMPAIGN) {
                CampaignScreen(
                    onBack = { nav.popBackStack() },
                    onOpenPage = { nav.navigate(Routes.levels(it)) },
                    onPlayLevel = { nav.navigate(Routes.game(it)) },
                )
            }
            composable(Routes.LEVELS, arguments = listOf(navArgument("page") { type = NavType.IntType })) { entry ->
                LevelSelectScreen(
                    initialPage = entry.arguments?.getInt("page") ?: 0,
                    onBack = { nav.popBackStack() },
                    onPlayLevel = { nav.navigate(Routes.game(it)) },
                )
            }
            composable(Routes.GAME, arguments = listOf(navArgument("levelId") { type = NavType.IntType })) { entry ->
                val levelId = entry.arguments?.getInt("levelId") ?: 1
                val handle = entry.savedStateHandle
                GameRoute(
                    mode = GameMode.Campaign(levelId),
                    rewardGranted = handle.getStateFlow(Routes.REWARD_KEY, false),
                    onRewardConsumed = { handle[Routes.REWARD_KEY] = false },
                    onExitHome = { nav.popBackStack(Routes.HOME, inclusive = false) },
                    onLevelMap = {
                        nav.navigate(Routes.levels((levelId - 1) / LEVELS_PER_PAGE)) { popUpTo(Routes.HOME) }
                    },
                    onNextLevel = { next -> nav.navigate(Routes.game(next)) { popUpTo(Routes.GAME) { inclusive = true } } },
                    onAdUnavailable = { reason -> nav.navigate(Routes.adError(RewardKind.HINT, reason)) },
                )
            }
            composable(Routes.DAILY) {
                DailyScreen(onBack = { nav.popBackStack() }, onPlay = { nav.navigate(Routes.dailyGame(it)) })
            }
            composable(Routes.DAILY_GAME, arguments = listOf(navArgument("day") { type = NavType.LongType })) { entry ->
                val day = entry.arguments?.getLong("day") ?: 0L
                val handle = entry.savedStateHandle
                GameRoute(
                    mode = GameMode.Daily(day),
                    rewardGranted = handle.getStateFlow(Routes.REWARD_KEY, false),
                    onRewardConsumed = { handle[Routes.REWARD_KEY] = false },
                    onExitHome = { nav.popBackStack(Routes.HOME, inclusive = false) },
                    onLevelMap = { nav.popBackStack(Routes.DAILY, inclusive = false) },
                    onNextLevel = {},
                    onAdUnavailable = { reason -> nav.navigate(Routes.adError(RewardKind.HINT, reason)) },
                )
            }
            composable(Routes.SHOP) { entry ->
                val handle = entry.savedStateHandle
                ShopScreen(
                    rewardGranted = handle.getStateFlow(Routes.REWARD_KEY, false),
                    onRewardConsumed = { handle[Routes.REWARD_KEY] = false },
                    onBack = { nav.popBackStack() },
                    onAdUnavailable = { reason -> nav.navigate(Routes.adError(RewardKind.COINS, reason)) },
                )
            }
            composable(Routes.PROFILE) { ProfileScreen(onBack = { nav.popBackStack() }) }
            composable(Routes.SETTINGS) {
                SettingsScreen(
                    onBack = { nav.popBackStack() },
                    onPrivacyPolicy = { nav.navigate(Routes.PRIVACY) },
                    onDataDeleted = { nav.navigate(Routes.SPLASH) { popUpTo(0) { inclusive = true } } },
                )
            }
            composable(Routes.PRIVACY) { PrivacyPolicyScreen(onBack = { nav.popBackStack() }) }
            composable(
                Routes.AD_ERROR,
                arguments = listOf(navArgument("kind") { type = NavType.StringType }, navArgument("reason") { type = NavType.StringType }),
            ) { entry ->
                val kind = runCatching { RewardKind.valueOf(entry.arguments?.getString("kind").orEmpty()) }.getOrDefault(RewardKind.HINT)
                val reason = runCatching { AdUnavailableReason.valueOf(entry.arguments?.getString("reason").orEmpty()) }
                    .getOrDefault(AdUnavailableReason.NO_FILL)
                AdErrorScreen(
                    kind = kind,
                    initialReason = reason,
                    onRewarded = {
                        nav.previousBackStackEntry?.savedStateHandle?.set(Routes.REWARD_KEY, true)
                        nav.popBackStack()
                    },
                    onContinue = { nav.popBackStack() },
                )
            }
        }
      }
    }
}
