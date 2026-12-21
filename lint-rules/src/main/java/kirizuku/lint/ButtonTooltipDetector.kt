package kirizuku.lint

import com.android.tools.lint.detector.api.Category
import com.android.tools.lint.detector.api.Detector
import com.android.tools.lint.detector.api.Implementation
import com.android.tools.lint.detector.api.Issue
import com.android.tools.lint.detector.api.JavaContext
import com.android.tools.lint.detector.api.Scope
import com.android.tools.lint.detector.api.Severity
import com.android.tools.lint.detector.api.SourceCodeScanner
import com.intellij.psi.PsiMethod
import org.jetbrains.uast.UCallExpression
import org.jetbrains.uast.UElement
import org.jetbrains.uast.UMethod
import org.jetbrains.uast.getContainingUFile

/** Bans icon-only and FAB buttons without a long-press tooltip (`WithTooltip` or `TooltipBox`). */
class ButtonTooltipDetector : Detector(), SourceCodeScanner {

    override fun getApplicableMethodNames(): List<String> = BUTTON_NAMES.toList()

    override fun visitMethodCall(context: JavaContext, node: UCallExpression, method: PsiMethod) {
        val pkg = method.containingClass?.qualifiedName?.substringBeforeLast('.', "") ?: return
        if (pkg != MATERIAL3_PACKAGE) return
        if (hasTooltipWrapper(node)) return
        context.report(ISSUE, node, context.getLocation(node), MESSAGE)
    }

    private fun hasTooltipWrapper(node: UElement): Boolean {
        var current = node.uastParent
        while (current != null && current !is UMethod) {
            if (current is UCallExpression && isTooltipCall(current)) return true
            current = current.uastParent
        }
        return false
    }

    private fun isTooltipCall(call: UCallExpression): Boolean {
        val name = call.methodName ?: return false
        val ownerPkg = call.resolve()?.containingClass?.qualifiedName?.substringBeforeLast('.', "")
        return when (name) {
            "TooltipBox" -> ownerPkg == null || ownerPkg == MATERIAL3_PACKAGE
            "WithTooltip" ->
                ownerPkg == COMPONENT_PACKAGE ||
                    (ownerPkg == null && call.getContainingUFile()?.packageName == COMPONENT_PACKAGE)
            else -> false
        }
    }

    companion object {
        @JvmField
        val ISSUE: Issue =
            Issue.create(
                id = "ButtonTooltip",
                briefDescription = "Icon or floating action button without a tooltip",
                explanation =
                    "Every icon-only button and floating action button must be wrapped in `WithTooltip` " +
                        "(or `TooltipBox`) so long-pressing reveals what the button does.",
                category = Category.A11Y,
                priority = 7,
                severity = Severity.ERROR,
                implementation = Implementation(ButtonTooltipDetector::class.java, Scope.JAVA_FILE_SCOPE),
            )

        private const val MATERIAL3_PACKAGE = "androidx.compose.material3"
        private const val COMPONENT_PACKAGE = "moe.shizuku.manager.ui.component"

        private const val MESSAGE =
            "Wrap this button in `WithTooltip(label = ...)` (or `TooltipBox`) so long-pressing shows its label"

        private val BUTTON_NAMES =
            setOf(
                "IconButton",
                "IconToggleButton",
                "FilledIconButton",
                "FilledTonalIconButton",
                "OutlinedIconButton",
                "FloatingActionButton",
                "SmallFloatingActionButton",
                "LargeFloatingActionButton",
            )
    }
}
