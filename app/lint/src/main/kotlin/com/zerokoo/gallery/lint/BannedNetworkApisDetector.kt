package com.zerokoo.gallery.lint

import com.android.tools.lint.client.api.UElementHandler
import com.android.tools.lint.detector.api.Category
import com.android.tools.lint.detector.api.Detector
import com.android.tools.lint.detector.api.Implementation
import com.android.tools.lint.detector.api.Issue
import com.android.tools.lint.detector.api.JavaContext
import com.android.tools.lint.detector.api.Scope
import com.android.tools.lint.detector.api.Severity
import com.android.tools.lint.detector.api.SourceCodeScanner
import org.jetbrains.uast.UElement
import org.jetbrains.uast.UImportStatement

class BannedNetworkApisDetector :
    Detector(),
    SourceCodeScanner {
    override fun getApplicableUastTypes(): List<Class<out UElement>> = listOf(UImportStatement::class.java)

    override fun createUastHandler(context: JavaContext) =
        object : UElementHandler() {
            override fun visitImportStatement(node: UImportStatement) {
                val name = node.importReference?.asSourceString().orEmpty()
                val banned = BANNED.any { prefix -> name.startsWith(prefix) }
                if (banned) {
                    context.report(
                        ISSUE,
                        node,
                        context.getLocation(node),
                        "Network APIs are banned in zk-gallery (only the Google Maps, ads, and billing SDKs may connect). " +
                            "Banned import: '$name'.",
                    )
                }
            }
        }

    companion object {
        private val BANNED =
            listOf(
                "okhttp3.",
                "retrofit2.",
                "io.ktor.",
                "java.net.URL",
                "java.net.HttpURLConnection",
                "android.net.ConnectivityManager",
                "android.net.http.",
            )

        @JvmField
        val ISSUE: Issue =
            Issue.create(
                id = "BannedNetworkApi",
                briefDescription = "Banned network API used",
                explanation =
                    "zk-gallery promises that photos never leave the device. Only the Google Maps, ads, " +
                        "and billing SDKs may connect, and the app must not contain any networking code. This includes transitive use via tests.",
                category = Category.SECURITY,
                priority = 10,
                severity = Severity.ERROR,
                implementation =
                    Implementation(
                        BannedNetworkApisDetector::class.java,
                        Scope.JAVA_FILE_SCOPE,
                    ),
            )
    }
}
