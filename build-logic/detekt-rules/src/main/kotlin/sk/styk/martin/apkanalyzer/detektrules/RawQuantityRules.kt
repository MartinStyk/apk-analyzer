package sk.styk.martin.apkanalyzer.detektrules

import dev.detekt.api.Config
import dev.detekt.api.Entity
import dev.detekt.api.Finding
import dev.detekt.api.Rule
import org.jetbrains.kotlin.KtNodeTypes
import org.jetbrains.kotlin.psi.KtBinaryExpression
import org.jetbrains.kotlin.psi.KtClassOrObject
import org.jetbrains.kotlin.psi.KtConstantExpression
import org.jetbrains.kotlin.psi.KtExpression
import org.jetbrains.kotlin.psi.KtNamedDeclaration
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtParameter
import org.jetbrains.kotlin.psi.KtParenthesizedExpression
import org.jetbrains.kotlin.psi.KtPrefixExpression
import org.jetbrains.kotlin.psi.KtPrimaryConstructor
import org.jetbrains.kotlin.psi.KtProperty
import org.jetbrains.kotlin.psi.KtSecondaryConstructor
import org.jetbrains.kotlin.psi.KtTypeReference
import org.jetbrains.kotlin.psi.psiUtil.getStrictParentOfType

class NoRawTimeQuantity(config: Config) :
    RawQuantityRule(
        config,
        "Time is a kotlin.time.Duration or a java.time point in time, never a raw number of time units.",
        UnitNames(
            camelCase = Regex("[a-z0-9](Ms|Millis|Milliseconds|Us|Micros|Microseconds|Ns|Nanos|Nanoseconds|Sec|Secs|Seconds|Mins|Minutes|Hours)$"),
            constant = Regex("_(MS|MILLIS|MILLISECONDS|US|MICROS|MICROSECONDS|NS|NANOS|NANOSECONDS|SEC|SECS|SECONDS|MINS|MINUTES|HOURS)$"),
            bare = setOf("ms", "millis", "milliseconds", "micros", "nanos", "seconds", "minutes", "hours"),
        ),
    ) {

    override fun message(name: String): String = "'$name' holds time as a raw number. Use kotlin.time.Duration for a span, or " +
        "java.time.Instant or LocalDate for a point in time, and convert only where an API needs a number (AGENTS.md > Conventions)."
}

class NoRawByteSize(config: Config) :
    RawQuantityRule(
        config,
        "A byte size is an AppSize, never a raw number of bytes, kilobytes, megabytes, or gigabytes.",
        UnitNames(
            camelCase = Regex("[a-z0-9](Bytes|Kb|Mb|Gb|Kib|Mib|Gib)$"),
            constant = Regex("_(BYTES|KB|MB|GB|KIB|MIB|GIB)$"),
            bare = setOf("bytes"),
        ),
    ) {

    override fun message(name: String): String = "'$name' holds a byte size as a raw number. Use AppSize from core.common.model, " +
        "and convert only where an API needs a number (AGENTS.md > Conventions)."
}

class UnitNames(
    private val camelCase: Regex,
    private val constant: Regex,
    private val bare: Set<String>,
) {
    fun matches(name: String): Boolean = camelCase.containsMatchIn(name) || constant.containsMatchIn(name) || name in bare
}

sealed class RawQuantityRule(
    config: Config,
    description: String,
    private val unitNames: UnitNames,
) : Rule(config, description) {

    protected abstract fun message(name: String): String

    override fun visitParameter(parameter: KtParameter) {
        super.visitParameter(parameter)
        if (parameter.isInSignature() && parameter.typeReference.isRawNumber() && parameter.hasUnitName()) {
            reportRawQuantity(parameter)
        }
    }

    override fun visitProperty(property: KtProperty) {
        super.visitProperty(property)
        if (property.isLocal || !property.hasUnitName()) return
        val typeReference = property.typeReference
        val isRawNumber = if (typeReference == null) property.initializer.isNumberLiteral() else typeReference.isRawNumber()
        if (isRawNumber) reportRawQuantity(property)
    }

    private fun KtParameter.isInSignature(): Boolean = when (val owner = ownerDeclaration) {
        is KtNamedFunction -> !owner.isOverride()
        is KtPrimaryConstructor, is KtSecondaryConstructor -> true
        else -> false
    }

    private fun KtNamedDeclaration.hasUnitName(): Boolean {
        val name = name ?: return false
        return unitNames.matches(name) && !isAppFunctionSchema()
    }

    private fun KtNamedDeclaration.isAppFunctionSchema(): Boolean {
        val owningClass = when (this) {
            is KtParameter -> when (val owner = ownerDeclaration) {
                is KtNamedFunction -> return owner.hasAnnotation("AppFunctionDeclaration")
                is KtPrimaryConstructor -> owner.getContainingClassOrObject()
                else -> null
            }

            else -> getStrictParentOfType<KtClassOrObject>()
        }
        return owningClass?.hasAnnotation("AppFunctionSerializable") == true
    }

    private fun reportRawQuantity(declaration: KtNamedDeclaration) {
        report(Finding(Entity.atName(declaration), message(declaration.nameAsSafeName.asString())))
    }
}

private val rawNumberTypes = setOf("Int", "Long", "Double", "Float", "Short")

private fun KtTypeReference?.isRawNumber(): Boolean = this != null && text.removeSuffix("?").trim() in rawNumberTypes

private fun KtExpression?.isNumberLiteral(): Boolean = when (this) {
    is KtConstantExpression -> node.elementType == KtNodeTypes.INTEGER_CONSTANT || node.elementType == KtNodeTypes.FLOAT_CONSTANT
    is KtParenthesizedExpression -> expression.isNumberLiteral()
    is KtPrefixExpression -> baseExpression.isNumberLiteral()
    is KtBinaryExpression -> left.isNumberLiteral() && right.isNumberLiteral()
    else -> false
}
