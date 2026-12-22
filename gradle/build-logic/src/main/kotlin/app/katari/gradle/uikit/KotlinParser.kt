package app.katari.gradle.uikit

import org.jetbrains.kotlin.cli.jvm.compiler.setupIdeaStandaloneExecution
import org.jetbrains.kotlin.com.intellij.core.CoreApplicationEnvironment
import org.jetbrains.kotlin.com.intellij.core.CoreProjectEnvironment
import org.jetbrains.kotlin.com.intellij.openapi.util.Disposer
import org.jetbrains.kotlin.com.intellij.openapi.util.text.StringUtil
import org.jetbrains.kotlin.com.intellij.psi.PsiElement
import org.jetbrains.kotlin.com.intellij.psi.PsiFileFactory
import org.jetbrains.kotlin.idea.KotlinFileType
import org.jetbrains.kotlin.idea.KotlinLanguage
import org.jetbrains.kotlin.parsing.KotlinParserDefinition
import org.jetbrains.kotlin.psi.KtFile

internal class SourceText(val relativePath: String, val content: String)

internal class ParsedSource(val relativePath: String, val kt: KtFile) {
    fun lineOf(element: PsiElement): Int = StringUtil.offsetToLineNumber(kt.text, element.textRange.startOffset) + 1

    fun finding(element: PsiElement, reason: String) = UiKitFinding(relativePath, lineOf(element), reason)
}

/** Parses Kotlin sources without type resolution. What it parses lives only as long as [withKotlinParser]'s block. */
internal class KotlinParser(private val factory: PsiFileFactory) {
    fun parse(source: SourceText) = ParsedSource(
        source.relativePath,
        factory.createFileFromText(
            source.relativePath.substringAfterLast('/'),
            KotlinLanguage.INSTANCE,
            source.content.replace("\r\n", "\n"),
        ) as KtFile,
    )
}

internal fun <T> withKotlinParser(use: (KotlinParser) -> T): T {
    // Points the platform's configuration at nowhere, as the compiler does, since no IDE is installed
    setupIdeaStandaloneExecution()
    val disposable = Disposer.newDisposable()
    try {
        val application = CoreApplicationEnvironment(disposable)
        application.registerFileType(KotlinFileType.INSTANCE, "kt")
        application.registerParserDefinition(KotlinParserDefinition())
        return use(KotlinParser(PsiFileFactory.getInstance(CoreProjectEnvironment(disposable, application).project)))
    } finally {
        Disposer.dispose(disposable)
    }
}
