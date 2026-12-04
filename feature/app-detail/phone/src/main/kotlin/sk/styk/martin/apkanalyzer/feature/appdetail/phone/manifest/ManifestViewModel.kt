package sk.styk.martin.apkanalyzer.feature.appdetail.phone.manifest

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import sk.styk.martin.apkanalyzer.core.apps.api.manifest.ManifestParser
import sk.styk.martin.apkanalyzer.core.apps.api.manifest.ParsedManifest
import sk.styk.martin.apkanalyzer.core.common.coroutines.DispatcherProvider
import sk.styk.martin.apkanalyzer.core.common.file.DocumentFileManager
import sk.styk.martin.apkanalyzer.core.common.file.ShareFileManager
import sk.styk.martin.apkanalyzer.core.common.logger.Logger
import sk.styk.martin.apkanalyzer.feature.appdetail.api.AppDetailInput
import sk.styk.martin.apkanalyzer.feature.appdetail.domain.liveReference
import java.util.UUID

private const val TAG = "ManifestViewModel"

@HiltViewModel(assistedFactory = ManifestViewModel.Factory::class)
internal class ManifestViewModel @AssistedInject constructor(
    @Assisted private val appDetailInput: AppDetailInput,
    private val manifestParser: ManifestParser,
    private val dispatcherProvider: DispatcherProvider,
    private val shareFileManager: ShareFileManager,
    private val documentFileManager: DocumentFileManager,
) : ViewModel() {

    @AssistedFactory
    interface Factory {
        fun create(target: AppDetailInput): ManifestViewModel
    }

    private val source = MutableStateFlow<ManifestSource>(ManifestSource.Loading)
    private val query = MutableStateFlow("")
    private val isSharing = MutableStateFlow(false)
    private val eventChannel = Channel<ManifestEvent>(Channel.BUFFERED)
    val events = eventChannel.receiveAsFlow()

    val state: StateFlow<ManifestState> = combine(source, query, isSharing) { source, query, isSharing ->
        when (source) {
            ManifestSource.Loading -> ManifestState.Loading
            ManifestSource.Error -> ManifestState.Error
            is ManifestSource.Ready -> source.filteredBy(query).copy(isSharing = isSharing)
        }
    }
        .flowOn(dispatcherProvider.default())
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ManifestState.Loading)

    init {
        loadManifest()
    }

    fun onAction(action: ManifestAction) {
        when (action) {
            ManifestAction.Retry -> loadManifest()
            ManifestAction.Share -> shareManifest()
            ManifestAction.ShareUnavailable -> eventChannel.trySend(ManifestEvent.ShareUnavailable)
            is ManifestAction.ChangeQuery -> query.value = action.query
        }
    }

    private fun shareManifest() {
        val manifest = source.value as? ManifestSource.Ready ?: return
        if (isSharing.value) return
        isSharing.value = true
        viewModelScope.launch {
            try {
                val result = shareFileManager.createShareFile("manifest/${UUID.randomUUID()}", "AndroidManifest.xml").fold(
                    onSuccess = { uri ->
                        documentFileManager.writeOrDeleteOnFailure(uri) { stream ->
                            stream.bufferedWriter(Charsets.UTF_8).use { it.write(manifest.xml) }
                        }.map { uri }
                    },
                    onFailure = { Result.failure(it) },
                )
                eventChannel.send(
                    result.fold(
                        onSuccess = { ManifestEvent.ShareFile(it) },
                        onFailure = {
                            Logger.e(TAG, it, "Can not share the manifest")
                            ManifestEvent.ShareFailed
                        },
                    ),
                )
            } finally {
                isSharing.value = false
            }
        }
    }

    private fun loadManifest() {
        source.value = ManifestSource.Loading
        query.value = ""
        viewModelScope.launch {
            val reference = appDetailInput.liveReference
            if (reference == null) {
                source.value = ManifestSource.Error
                return@launch
            }
            val result = manifestParser.manifest(reference)
            source.value = withContext(dispatcherProvider.default()) {
                result.fold(
                    onSuccess = { it.toSource() },
                    onFailure = { ManifestSource.Error },
                )
            }
        }
    }
}

private sealed interface ManifestSource {
    data object Loading : ManifestSource
    data object Error : ManifestSource
    data class Ready(
        val xml: String,
        val lines: List<String>,
        val additionalInstalledSplits: Int,
    ) : ManifestSource
}

private fun ParsedManifest.toSource() = ManifestSource.Ready(
    xml = xml,
    lines = xml.lineSequence().toList(),
    additionalInstalledSplits = additionalInstalledSplits,
)

private fun ManifestSource.Ready.filteredBy(query: String): ManifestState.Loaded {
    val matchingIndices = if (query.isBlank()) {
        lines.indices.toList()
    } else {
        lines.indices.filter { index -> lines[index].contains(query, ignoreCase = true) }
    }
    val displayedIndices = if (query.isBlank()) {
        matchingIndices
    } else {
        buildSet {
            matchingIndices.forEach { index ->
                addAll(lines.ownerElementRange(index))
                add(index)
            }
        }.sorted()
    }
    val matchingIndexSet = matchingIndices.toSet()
    return ManifestState.Loaded(
        query = query,
        displayedLines = displayedIndices.map { index ->
            ManifestLine(
                number = index + 1,
                text = lines[index],
                isMatch = query.isNotBlank() && index in matchingIndexSet,
            )
        },
        lineCount = lines.size,
        matchCount = if (query.isBlank()) 0 else matchingIndices.size,
        additionalInstalledSplits = additionalInstalledSplits,
    )
}

private fun List<String>.ownerElementRange(index: Int): IntRange {
    val matchIndent = get(index).leadingSpaceCount()
    val matchingLine = get(index).trimStart()
    val ownerIndex = if (matchingLine.startsWith("<") && !matchingLine.startsWith("</")) {
        index
    } else {
        (index downTo 0).firstOrNull { candidateIndex ->
            val candidate = get(candidateIndex)
            val trimmed = candidate.trimStart()
            candidate.leadingSpaceCount() < matchIndent &&
                trimmed.startsWith("<") &&
                !trimmed.startsWith("</")
        }
    } ?: return index..index
    val endIndex = (ownerIndex until size).firstOrNull { candidateIndex ->
        get(candidateIndex).trimEnd().endsWith(">")
    } ?: index
    return ownerIndex..endIndex
}

private fun String.leadingSpaceCount(): Int = indexOfFirst { !it.isWhitespace() }
    .takeIf { it >= 0 }
    ?: length
