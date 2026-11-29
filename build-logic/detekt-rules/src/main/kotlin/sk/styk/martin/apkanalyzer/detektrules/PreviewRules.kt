package sk.styk.martin.apkanalyzer.detektrules

import com.intellij.psi.util.PsiTreeUtil
import dev.detekt.api.Config
import dev.detekt.api.Rule
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtFile
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtQualifiedExpression

class PreviewShape(config: Config) :
    Rule(
        config,
        "Previews are suffixed Preview and wrapped in the app theme.",
    ) {

    override fun visitNamedFunction(function: KtNamedFunction) {
        super.visitNamedFunction(function)
        if (!function.isComposable() || !function.isPreview()) return
        val target = function.nameIdentifier ?: function
        if (function.name?.endsWith("Preview") != true) {
            report(target, "Suffix preview '${function.name.orEmpty()}' with Preview (AGENTS.md > Compose).")
        }
        val usesTheme = PsiTreeUtil.collectElementsOfType(function, KtCallExpression::class.java)
            .any { it.calleeName().isAppTheme() }
        if (!usesTheme) {
            report(target, "Wrap preview '${function.name.orEmpty()}' in ApkAnalyzerTheme { } or ApkAnalyzerTvTheme { } (AGENTS.md > Compose).")
        }
    }

    private fun String?.isAppTheme(): Boolean = this != null && startsWith("ApkAnalyzer") && "Theme" in this
}

class PreviewPresence(config: Config) :
    Rule(
        config,
        "Every file that declares a non-private composable that draws UI also declares a @Preview.",
    ) {

    override fun visit(root: KtFile) {
        super.visit(root)
        val functions = root.declarations.filterIsInstance<KtNamedFunction>()
        val drawingComposables = functions.filter { function ->
            function.isComposable() && !function.isPreview() && !function.isPrivateDeclaration() &&
                function.receiverTypeReference == null && function.name?.firstOrNull()?.isUpperCase() == true &&
                function.drawsUi()
        }
        if (drawingComposables.isEmpty() || functions.any { it.isPreview() }) return
        val first = drawingComposables.first()
        report(
            first.nameIdentifier ?: first,
            "Add a private @Preview for the stateless composables in this file, wrapped in the app theme with " +
                "realistic sample data (AGENTS.md > Compose).",
        )
    }
}

private fun KtNamedFunction.drawsUi(): Boolean {
    val body = bodyExpression ?: return false
    val composableSlots = valueParameters
        .filter { it.typeReference?.text?.contains("@Composable") == true }
        .mapNotNull { it.name }
        .toSet()
    return PsiTreeUtil.collectElementsOfType(body, KtCallExpression::class.java)
        .any { call -> call.emitsUi(composableSlots) && !call.isInsideEffect() }
}

private fun KtCallExpression.emitsUi(composableSlots: Set<String>): Boolean {
    val name = calleeName() ?: return false
    return name in composableSlots || (!hasExplicitReceiver() && name.first().isUpperCase() && !name.isEffect())
}

private fun KtCallExpression.hasExplicitReceiver(): Boolean = (parent as? KtQualifiedExpression)?.selectorExpression == this

private fun KtCallExpression.isInsideEffect(): Boolean = generateSequence(PsiTreeUtil.getParentOfType(this, KtCallExpression::class.java)) { call ->
    PsiTreeUtil.getParentOfType(call, KtCallExpression::class.java)
}.any { it.calleeName()?.isEffect() == true }

private fun String.isEffect(): Boolean = endsWith("Effect")
