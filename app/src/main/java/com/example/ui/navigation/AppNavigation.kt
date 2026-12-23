package com.example.ui.navigation

import android.net.Uri
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.app.ResumeAppContainer
import com.example.ui.screens.assistant.AiAssistantScreen
import com.example.ui.screens.assistant.AiAssistantViewModel
import com.example.ui.screens.ats.AtsCheckerScreen
import com.example.ui.screens.ats.AtsCheckerViewModel
import com.example.ui.screens.coverletter.CoverLetterScreen
import com.example.ui.screens.coverletter.CoverLetterViewModel
import com.example.ui.screens.editor.ResumeEditorScreen
import com.example.ui.screens.editor.ResumeEditorViewModel
import com.example.ui.screens.home.HomeScreen
import com.example.ui.screens.home.HomeViewModel
import com.example.ui.screens.importer.ImportResumeScreen
import com.example.ui.screens.importer.ImportResumeViewModel
import com.example.ui.screens.preview.ResumePreviewScreen
import com.example.ui.screens.preview.ResumePreviewViewModel
import com.example.ui.screens.resumes.MyResumesScreen
import com.example.ui.screens.resumes.MyResumesViewModel
import com.example.ui.screens.settings.SettingsScreen
import com.example.ui.screens.settings.SettingsViewModel
import com.example.ui.screens.templates.TemplatesScreen
import com.example.ui.screens.templates.TemplatesViewModel

object Routes {
    const val HOME = "home"
    const val MY_RESUMES = "my_resumes"
    const val TEMPLATES = "templates"
    const val SETTINGS = "settings"
    const val ATS_CHECKER = "ats_checker"
    const val AI_ASSISTANT = "ai_assistant"
    const val IMPORT_RESUME = "import_resume"
    const val COVER_LETTER = "cover_letter?resumeId={resumeId}"
    const val EDITOR = "editor/{resumeId}"
    const val PREVIEW = "preview/{resumeId}"

    fun coverLetter(resumeId: String? = null): String =
        if (resumeId.isNullOrBlank()) "cover_letter" else "cover_letter?resumeId=${Uri.encode(resumeId)}"
    fun editor(id: String) = "editor/${Uri.encode(id)}"
    fun preview(id: String) = "preview/${Uri.encode(id)}"
}

private data class TopLevelTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val topLevelTabs = listOf(
    TopLevelTab(Routes.HOME, "Home", Icons.Filled.Home, Icons.Outlined.Home),
    TopLevelTab(Routes.MY_RESUMES, "My Resumes", Icons.Filled.Description, Icons.Outlined.Description),
    TopLevelTab(Routes.TEMPLATES, "Templates", Icons.Filled.Style, Icons.Outlined.Style),
    TopLevelTab(Routes.SETTINGS, "Settings", Icons.Filled.Settings, Icons.Outlined.Settings)
)

@Composable
fun ResumeCraftApp(container: ResumeAppContainer) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val isTopLevel = topLevelTabs.any { tab ->
        currentDestination?.hierarchy?.any { it.route == tab.route } == true
    }

    fun navigateTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 680.dp

        Scaffold(
            bottomBar = {
                if (isTopLevel && !useRail) {
                    NavigationBar {
                        topLevelTabs.forEach { tab ->
                            val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) }
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isTopLevel && useRail) {
                    NavigationRail {
                        topLevelTabs.forEach { tab ->
                            val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) }
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = Routes.HOME,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(Routes.HOME) {
                        val vm: HomeViewModel = viewModel(
                            factory = singleFactory { HomeViewModel(container.resumeRepository, container.settingsDataStore) }
                        )
                        HomeScreen(
                            viewModel = vm,
                            onOpenEditor = { navController.navigate(Routes.editor(it)) },
                            onOpenPreview = { navController.navigate(Routes.preview(it)) },
                            onOpenAtsChecker = { navController.navigate(Routes.ATS_CHECKER) },
                            onOpenAiAssistant = { navController.navigate(Routes.AI_ASSISTANT) },
                            onOpenImportResume = { navController.navigate(Routes.IMPORT_RESUME) },
                            onOpenCoverLetter = { navController.navigate(Routes.coverLetter()) },
                            onOpenMyResumes = { navigateTab(Routes.MY_RESUMES) },
                            onOpenTemplates = { navigateTab(Routes.TEMPLATES) }
                        )
                    }
                    composable(Routes.MY_RESUMES) {
                        val vm: MyResumesViewModel = viewModel(
                            factory = singleFactory { MyResumesViewModel(container.resumeRepository, container.settingsDataStore) }
                        )
                        MyResumesScreen(
                            viewModel = vm,
                            onOpenEditor = { navController.navigate(Routes.editor(it)) },
                            onOpenPreview = { navController.navigate(Routes.preview(it)) },
                            onOpenImportResume = { navController.navigate(Routes.IMPORT_RESUME) }
                        )
                    }
                    composable(Routes.TEMPLATES) {
                        val vm: TemplatesViewModel = viewModel(
                            factory = singleFactory { TemplatesViewModel(container.resumeRepository, container.settingsDataStore) }
                        )
                        TemplatesScreen(
                            viewModel = vm,
                            onOpenEditor = { navController.navigate(Routes.editor(it)) },
                            onOpenPreview = { navController.navigate(Routes.preview(it)) }
                        )
                    }
                    composable(Routes.SETTINGS) {
                        val vm: SettingsViewModel = viewModel(
                            factory = singleFactory {
                                SettingsViewModel(
                                    container.resumeRepository,
                                    container.settingsDataStore,
                                    container.aiResumeService
                                )
                            }
                        )
                        SettingsScreen(viewModel = vm)
                    }
                    composable(Routes.ATS_CHECKER) {
                        val vm: AtsCheckerViewModel = viewModel(
                            factory = singleFactory { AtsCheckerViewModel(container.resumeRepository, container.aiResumeService) }
                        )
                        AtsCheckerScreen(
                            viewModel = vm,
                            onBack = { navController.popBackStack() },
                            onOpenResumes = { navigateTab(Routes.MY_RESUMES) },
                            onEditResume = { navController.navigate(Routes.editor(it)) }
                        )
                    }
                    composable(Routes.AI_ASSISTANT) {
                        val vm: AiAssistantViewModel = viewModel(
                            factory = singleFactory { AiAssistantViewModel(container.resumeRepository, container.aiResumeService) }
                        )
                        AiAssistantScreen(
                            viewModel = vm,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable(Routes.IMPORT_RESUME) {
                        val vm: ImportResumeViewModel = viewModel(
                            factory = singleFactory {
                                ImportResumeViewModel(
                                    container.resumeRepository,
                                    container.settingsDataStore,
                                    container.aiResumeService
                                )
                            }
                        )
                        ImportResumeScreen(
                            viewModel = vm,
                            onBack = { navController.popBackStack() },
                            onOpenEditor = { navController.navigate(Routes.editor(it)) }
                        )
                    }
                    composable(
                        route = Routes.COVER_LETTER,
                        arguments = listOf(
                            navArgument("resumeId") {
                                type = NavType.StringType
                                nullable = true
                                defaultValue = null
                            }
                        )
                    ) { entry ->
                        val initialResumeId = entry.arguments?.getString("resumeId")
                        val vm: CoverLetterViewModel = viewModel(
                            key = "cover_letter_${initialResumeId.orEmpty()}",
                            factory = singleFactory {
                                CoverLetterViewModel(
                                    container.coverLetterRepository,
                                    container.resumeRepository,
                                    container.aiResumeService,
                                    initialResumeId
                                )
                            }
                        )
                        CoverLetterScreen(
                            viewModel = vm,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable(
                        route = Routes.EDITOR,
                        arguments = listOf(navArgument("resumeId") { type = NavType.StringType })
                    ) { entry ->
                        val resumeId = entry.arguments?.getString("resumeId").orEmpty()
                        val vm: ResumeEditorViewModel = viewModel(
                            key = "editor_$resumeId",
                            factory = singleFactory {
                                ResumeEditorViewModel(resumeId, container.resumeRepository, container.aiResumeService)
                            }
                        )
                        ResumeEditorScreen(
                            viewModel = vm,
                            onBack = { navController.popBackStack() },
                            onOpenPreview = { navController.navigate(Routes.preview(it)) }
                        )
                    }
                    composable(
                        route = Routes.PREVIEW,
                        arguments = listOf(navArgument("resumeId") { type = NavType.StringType })
                    ) { entry ->
                        val resumeId = entry.arguments?.getString("resumeId").orEmpty()
                        val vm: ResumePreviewViewModel = viewModel(
                            key = "preview_$resumeId",
                            factory = singleFactory {
                                ResumePreviewViewModel(resumeId, container.resumeRepository, container.settingsDataStore)
                            }
                        )
                        ResumePreviewScreen(
                            viewModel = vm,
                            onBack = { navController.popBackStack() },
                            onEdit = { navController.navigate(Routes.editor(it)) },
                            onOpenCoverLetter = { navController.navigate(Routes.coverLetter(it)) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun <T : ViewModel> singleFactory(creator: () -> T): ViewModelProvider.Factory = remember {
    object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <VM : ViewModel> create(modelClass: Class<VM>): VM = creator() as VM
    }
}
