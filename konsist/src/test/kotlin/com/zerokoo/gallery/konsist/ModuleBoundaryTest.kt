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
}
