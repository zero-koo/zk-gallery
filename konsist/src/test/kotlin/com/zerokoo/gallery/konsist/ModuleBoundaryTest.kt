package com.zerokoo.gallery.konsist

import com.lemonappdev.konsist.api.Konsist
import com.lemonappdev.konsist.api.ext.list.withPackage
import com.lemonappdev.konsist.api.verify.assertFalse
import com.lemonappdev.konsist.api.verify.assertTrue
import org.junit.Test

class ModuleBoundaryTest {
    private val project = Konsist.scopeFromProject(moduleName = "app", sourceSetName = "main")

    @Test
    fun `feature packages may not import each other`() {
        val featureFiles = project.files.withPackage("com.zerokoo.gallery.feature..")
        featureFiles.assertFalse { file ->
            val ownFeature =
                checkNotNull(file.packagee)
                    .name
                    .removePrefix("com.zerokoo.gallery.feature.")
                    .substringBefore('.')
            file.imports.any { imp ->
                val fqn = imp.name
                fqn.startsWith("com.zerokoo.gallery.feature.") &&
                    !fqn.startsWith("com.zerokoo.gallery.feature.$ownFeature.")
            }
        }
    }

    @Test
    fun `feature may only depend on core, data_repository, and data_model`() {
        val featureFiles = project.files.withPackage("com.zerokoo.gallery.feature..")
        featureFiles.assertTrue { file ->
            val ownFeature =
                checkNotNull(file.packagee)
                    .name
                    .removePrefix("com.zerokoo.gallery.feature.")
                    .substringBefore('.')
            file.imports.all { imp ->
                val fqn = imp.name
                !fqn.startsWith("com.zerokoo.gallery.") ||
                    run {
                        fqn == "com.zerokoo.gallery.R" ||
                            fqn.startsWith("com.zerokoo.gallery.core.") ||
                            fqn.startsWith("com.zerokoo.gallery.data.repository.") ||
                            fqn.startsWith("com.zerokoo.gallery.data.model.") ||
                            fqn.startsWith("com.zerokoo.gallery.feature.$ownFeature.")
                    }
            }
        }
    }

    @Test
    fun `data_repository may import data_mediastore, data_room, data_indexer, data_model, and core`() {
        val repoFiles = project.files.withPackage("com.zerokoo.gallery.data.repository..")
        repoFiles.assertTrue { file ->
            file.imports.all { imp ->
                val fqn = imp.name
                !fqn.startsWith("com.zerokoo.gallery.") ||
                    run {
                        fqn.startsWith("com.zerokoo.gallery.core.") ||
                            fqn.startsWith("com.zerokoo.gallery.data.")
                    }
            }
        }
    }

    @Test
    fun `core has no upward imports`() {
        val coreFiles = project.files.withPackage("com.zerokoo.gallery.core..")
        coreFiles.assertFalse { file ->
            file.imports.any { imp ->
                val fqn = imp.name
                fqn.startsWith("com.zerokoo.gallery.data.") ||
                    fqn.startsWith("com.zerokoo.gallery.feature.") ||
                    fqn.startsWith("com.zerokoo.gallery.app.")
            }
        }
    }

    /** 광고의 코드가 아는 앱의 것 전부. 사진이나 이름을 다루는 것은 넣지 않는다. */
    private val seenByAds =
        listOf("BuildConfig", "R", "core.common.ScreenWidth", "core.ui.LocalIsCovered", "core.ui.LocalOnBarColor") +
            listOf("core.ui.currentScreenWidth", "core.ui.heldWhileCovered", "core.image.readApart")

    /** 광고 SDK 에 사진과 이름이 닿지 않는다. 광고를 부르는 코드는 자리와 크기만 안다. See docs/adr/0034. */
    @Test
    fun `only core_ads touches the ads SDK, and it knows nothing about photos`() {
        project.files.assertFalse { file ->
            file.packagee?.name != "com.zerokoo.gallery.core.ads" &&
                file.imports.any { it.name.startsWith("com.google.android.libraries.ads.") }
        }
        project.files.withPackage("com.zerokoo.gallery.core.ads..").assertTrue { file ->
            file.imports
                .map { it.name }
                .filter { it.startsWith("com.zerokoo.gallery.") }
                .all { it.removePrefix("com.zerokoo.gallery.") in seenByAds }
        }
    }

    @Test
    fun `only data_billing touches the billing library`() {
        project.files.assertFalse { file ->
            file.packagee?.name != "com.zerokoo.gallery.data.billing" &&
                file.imports.any { it.name.startsWith("com.android.billingclient.") }
        }
    }
}
