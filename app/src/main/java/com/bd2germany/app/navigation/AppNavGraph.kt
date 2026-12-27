package com.bd2germany.app.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.bd2germany.app.BD2GermanyApplication
import com.bd2germany.app.ui.about.AboutScreen
import com.bd2germany.app.ui.account.AccountScreen
import com.bd2germany.app.ui.applications.ApplicationsScreen
import com.bd2germany.app.ui.assistant.AssistantScreen
import com.bd2germany.app.ui.auth.AuthScreen
import com.bd2germany.app.ui.chances.ChancesScreen
import com.bd2germany.app.ui.costs.CostsScreen
import com.bd2germany.app.ui.deadlines.DeadlinesScreen
import com.bd2germany.app.ui.ects.EctsScreen
import com.bd2germany.app.ui.finder.FinderScreen
import com.bd2germany.app.ui.guides.GuideDetailScreen
import com.bd2germany.app.ui.guides.GuidesScreen
import com.bd2germany.app.ui.home.HomeScreen
import com.bd2germany.app.ui.map.MapScreen
import com.bd2germany.app.ui.phrases.PhrasesScreen
import com.bd2germany.app.ui.programs.ProgramDetailScreen
import com.bd2germany.app.ui.programs.ProgramsScreen
import com.bd2germany.app.ui.splash.SplashScreen
import com.bd2germany.app.ui.translator.TranslatorScreen
import com.bd2germany.app.ui.universities.UniversitiesScreen
import com.bd2germany.app.ui.universities.UniversityDetailScreen
import com.bd2germany.app.ui.vpd.VpdScreen
import com.bd2germany.app.ui.web.LocalOpenWeb
import com.bd2germany.app.ui.web.WebScreen
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

object Routes {
    const val SPLASH = "splash"
    const val AUTH = "auth"
    const val HOME = "home"
    const val ACCOUNT = "account"
    const val ASSISTANT = "assistant"
    const val PROGRAMS = "programs"
    const val PROGRAM = "program/{id}"
    const val FINDER = "finder"
    const val DEADLINES = "deadlines"
    const val VPD = "vpd"
    const val ECTS = "ects"
    const val COSTS = "costs"
    const val CHANCES = "chances?programId={programId}"
    const val GUIDES = "guides"
    const val GUIDE = "guide/{id}"
    const val TRANSLATOR = "translator"
    const val UNIVERSITIES = "universities"
    const val UNIVERSITY = "university/{id}"
    const val ABOUT = "about"
    const val PHRASES = "phrases"
    const val APPLICATIONS = "applications"
    const val MAP = "map?target={target}"
    const val WEB = "web?url={url}&title={title}"

    fun web(url: String, title: String) = "web?url=${Uri.encode(url)}&title=${Uri.encode(title)}"

    fun university(id: String) = "university/$id"
    fun map(target: String? = null) = if (target == null) "map" else "map?target=${Uri.encode(target)}"

    fun program(id: String) = "program/$id"
    fun guide(id: String) = "guide/$id"
    fun chances(programId: String? = null) = if (programId == null) "chances" else "chances?programId=$programId"
}

@Composable
fun AppNavGraph(navController: NavHostController = rememberNavController()) {
    val app = LocalContext.current.applicationContext as BD2GermanyApplication
    val scope = rememberCoroutineScope()
    val back: () -> Unit = { navController.popBackStack() }
    val openWeb: (String, String) -> Unit = { url, title -> navController.navigate(Routes.web(url, title)) }

    CompositionLocalProvider(LocalOpenWeb provides openWeb) {
        NavHost(
            navController = navController,
            startDestination = Routes.SPLASH,
            enterTransition = { fadeIn(tween(300)) + slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Start, tween(350)) },
            exitTransition = { fadeOut(tween(250)) },
            popEnterTransition = { fadeIn(tween(300)) },
            popExitTransition = { fadeOut(tween(250)) + slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.End, tween(350)) },
        ) {
            composable(Routes.SPLASH, enterTransition = { fadeIn(tween(400)) }) {
                SplashScreen(onFinished = {
                    scope.launch {
                        // Skip the login page if the student is already signed in
                        val next = if (app.authRepository.currentUser.first() != null) Routes.HOME else Routes.AUTH
                        navController.navigate(next) { popUpTo(Routes.SPLASH) { inclusive = true } }
                    }
                })
            }
            composable(Routes.AUTH, enterTransition = { fadeIn(tween(500)) }) {
                AuthScreen(onSignedIn = {
                    // Opened from the account page, the home page is still underneath.
                    if (!navController.popBackStack(Routes.HOME, inclusive = false)) {
                        navController.navigate(Routes.HOME) { popUpTo(Routes.AUTH) { inclusive = true } }
                    }
                })
            }
            composable(Routes.HOME, enterTransition = { fadeIn(tween(500)) }) {
                HomeScreen(
                    onOpen = { route ->
                        navController.navigate(
                            when (route) {
                                "chances" -> Routes.chances()
                                "map" -> Routes.map()
                                else -> route
                            },
                        )
                    },
                )
            }
            composable(Routes.ACCOUNT) {
                AccountScreen(
                    onBack = back,
                    onSignIn = { navController.navigate(Routes.AUTH) },
                    onSignedOut = { navController.navigate(Routes.AUTH) { popUpTo(Routes.HOME) { inclusive = true } } },
                )
            }
            composable(Routes.PROGRAMS) {
                ProgramsScreen(onBack = back, onOpenProgram = { navController.navigate(Routes.program(it)) })
            }
            composable(Routes.PROGRAM, arguments = listOf(navArgument("id") { type = NavType.StringType })) { entry ->
                val id = entry.arguments?.getString("id").orEmpty()
                ProgramDetailScreen(programId = id, onBack = back, onCheckChances = { navController.navigate(Routes.chances(id)) })
            }
            composable(Routes.FINDER) { FinderScreen(onBack = back, onOpenProgram = { navController.navigate(Routes.program(it)) }) }
            composable(Routes.DEADLINES) { DeadlinesScreen(onBack = back, onOpenProgram = { navController.navigate(Routes.program(it)) }) }
            composable(Routes.ASSISTANT) {
                AssistantScreen(
                    onBack = back,
                    onOpenProgram = { navController.navigate(Routes.program(it)) },
                    onOpenGuide = { navController.navigate(Routes.guide(it)) },
                )
            }
            composable(Routes.VPD) { VpdScreen(onBack = back) }
            composable(Routes.ECTS) { EctsScreen(onBack = back) }
            composable(Routes.COSTS) { CostsScreen(onBack = back) }
            composable(
                Routes.CHANCES,
                arguments = listOf(navArgument("programId") { type = NavType.StringType; nullable = true; defaultValue = null }),
            ) { entry ->
                ChancesScreen(
                    onBack = back,
                    onOpenProgram = { navController.navigate(Routes.program(it)) },
                    highlightProgramId = entry.arguments?.getString("programId"),
                )
            }
            composable(Routes.GUIDES) { GuidesScreen(onBack = back, onOpenGuide = { navController.navigate(Routes.guide(it)) }) }
            composable(Routes.GUIDE, arguments = listOf(navArgument("id") { type = NavType.StringType })) { entry ->
                GuideDetailScreen(guideId = entry.arguments?.getString("id").orEmpty(), onBack = back)
            }
            composable(Routes.TRANSLATOR) { TranslatorScreen(onBack = back) }
            composable(Routes.UNIVERSITIES) {
                UniversitiesScreen(onBack = back, onOpenUniversity = { navController.navigate(Routes.university(it)) })
            }
            composable(Routes.UNIVERSITY, arguments = listOf(navArgument("id") { type = NavType.StringType })) { entry ->
                UniversityDetailScreen(
                    universityId = entry.arguments?.getString("id").orEmpty(),
                    onBack = back,
                    onOpenProgram = { navController.navigate(Routes.program(it)) },
                    onShowOnMap = { navController.navigate(Routes.map("uni/$it")) },
                )
            }
            composable(
                Routes.MAP,
                arguments = listOf(navArgument("target") { type = NavType.StringType; nullable = true; defaultValue = null }),
            ) { entry ->
                MapScreen(
                    onBack = back,
                    onOpenUniversity = { navController.navigate(Routes.university(it)) },
                    target = entry.arguments?.getString("target"),
                    onOpenGuide = { navController.navigate(Routes.guide(it)) },
                )
            }
            composable(Routes.ABOUT) { AboutScreen(onBack = back) }
            composable(Routes.PHRASES) { PhrasesScreen(onBack = back) }
            composable(Routes.APPLICATIONS) {
                ApplicationsScreen(
                    onBack = back,
                    onOpenProgram = { navController.navigate(Routes.program(it)) },
                    onFindPrograms = { navController.navigate(Routes.PROGRAMS) },
                )
            }
            composable(
                Routes.WEB,
                arguments = listOf(
                    navArgument("url") { type = NavType.StringType },
                    navArgument("title") { type = NavType.StringType; defaultValue = "" },
                ),
            ) { entry ->
                WebScreen(
                    url = entry.arguments?.getString("url").orEmpty(),
                    title = entry.arguments?.getString("title").orEmpty(),
                    onBack = back,
                )
            }
        }
    }
}
