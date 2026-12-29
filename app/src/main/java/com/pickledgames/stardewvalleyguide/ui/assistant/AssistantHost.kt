package com.pickledgames.stardewvalleyguide.ui.assistant

import android.content.Context
import androidx.annotation.VisibleForTesting
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pickledgames.stardewvalleyguide.assistant.AssetKnowledgeSource
import com.pickledgames.stardewvalleyguide.assistant.AssistantEngine
import com.pickledgames.stardewvalleyguide.assistant.AssistantFarmContext
import com.pickledgames.stardewvalleyguide.assistant.AssistantLink
import com.pickledgames.stardewvalleyguide.assistant.KnowledgeBundle
import com.pickledgames.stardewvalleyguide.assistant.RetrievalEngine
import com.pickledgames.stardewvalleyguide.assistant.TodayAwareAssistantEngine
import com.pickledgames.stardewvalleyguide.checklists.ChecklistPlayer
import com.pickledgames.stardewvalleyguide.ui.shell.LocalShellEnvironment
import com.pickledgames.stardewvalleyguide.ui.shell.ShellEnvironment
import com.pickledgames.stardewvalleyguide.usage.RecordAction
import com.pickledgames.stardewvalleyguide.usage.UsageFeature

/** The app's one [KnowledgeBundle], so the corpus is read and indexed once for a process. */
internal object AssistantKnowledge {
    private var context: Context? = null
    private var bundle: KnowledgeBundle? = null

    /** A test's bundle for [context]'s application, so it can tell whose knowledge an answer came from. */
    @VisibleForTesting
    @Synchronized
    fun use(context: Context, knowledge: KnowledgeBundle) {
        this.context = context.applicationContext
        bundle = knowledge
    }

    @Synchronized
    fun of(context: Context): KnowledgeBundle {
        val app = context.applicationContext
        // Another application only in tests, whose assets the old one cannot read.
        return bundle?.takeIf { this.context === app }
            ?: KnowledgeBundle(AssetKnowledgeSource(app.assets)).also {
                this.context = app
                bundle = it
            }
    }
}

/** A test's [AssistantEngine]; null (the app) builds [assistantEngine]. */
val LocalAssistantEngine = staticCompositionLocalOf<AssistantEngine?> { null }

/** Guide Search over [bundle], answering "today" from [environment]'s current farm (iOS `makeAssistantChat`). */
fun assistantEngine(bundle: KnowledgeBundle, environment: ShellEnvironment): AssistantEngine {
    val farm = AssistantFarmContext(environment.farmStore, environment.guideData, ChecklistPlayer(environment.coop))
    return TodayAwareAssistantEngine(RetrievalEngine(bundle, environment.guideData)) { farm.context() }
}

/** The chat as the shell presents it, while it is open. [onClose] also precedes [onOpenLink]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssistantChat(
    onClose: () -> Unit,
    onOpenLink: (AssistantLink) -> Unit,
    /** Hands the shell the way to close the chat from outside (a deep link); null when the chat leaves. */
    onDismisser: ((() -> Unit)?) -> Unit = {},
) {
    RecordAction(UsageFeature.ASSISTANT, active = true)
    val context = LocalContext.current
    val provided = LocalAssistantEngine.current
    val environment = LocalShellEnvironment.current
    val engine = provided ?: remember(environment) { assistantEngine(AssistantKnowledge.of(context), environment) }
    val model = viewModel(key = "assistant") { AssistantViewModel(createSavedStateHandle()) }
    if (provided == null) {
        // Read at the first opening, off the main thread, so the first question does not wait for it.
        LaunchedEffect(Unit) { AssistantKnowledge.of(context).search() }
    }
    val close = {
        model.close()
        onClose()
    }
    DisposableEffect(model) {
        onDismisser(close)
        onDispose { onDismisser(null) }
    }
    AssistantSheet(
        model,
        engine,
        onClose = close,
        onOpenLink = { link ->
            close()
            onOpenLink(link)
        },
    )
}
