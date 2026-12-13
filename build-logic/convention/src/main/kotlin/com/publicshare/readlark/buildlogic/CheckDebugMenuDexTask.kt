// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.buildlogic

import com.android.build.api.artifact.SingleArtifact
import com.android.build.api.variant.ApplicationAndroidComponentsExtension
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.register

/**
 * P1-08: scans the variant's APK. Release must contain no debug-menu class or activity; debug must
 * contain them, which shows the scan itself works.
 */
@CacheableTask
abstract class CheckDebugMenuDexTask : DefaultTask() {
    @get:InputDirectory @get:PathSensitive(PathSensitivity.RELATIVE) abstract val apkFolder: DirectoryProperty
    @get:InputFile @get:PathSensitive(PathSensitivity.RELATIVE) abstract val mergedManifest: RegularFileProperty
    @get:Input abstract val menuExpected: Property<Boolean>
    @get:OutputFile abstract val report: RegularFileProperty

    @TaskAction
    fun check() {
        val apks = apkFolder.get().asFile.walkTopDown().filter { it.extension == "apk" }.toList()
        if (apks.isEmpty()) throw GradleException("No APK in ${apkFolder.get().asFile}")
        val classes = apks.flatMap(DexScan::definedClassesInApk)
        val problems = DexScan.debugMenuProblems(classes, mergedManifest.get().asFile.readText(), menuExpected.get())
        val menuCount = classes.count { it.startsWith(DexScan.DEBUG_PACKAGE) }
        val out = report.get().asFile
        out.parentFile.mkdirs()
        out.writeText("classes ${classes.size}, debug-package classes $menuCount\n" + problems.joinToString("") { "$it\n" })
        if (problems.isNotEmpty()) throw GradleException("Debug menu dex check failed:\n- " + problems.joinToString("\n- "))
    }
}

internal fun Project.registerDebugMenuDexCheck() {
    extensions.configure<ApplicationAndroidComponentsExtension> {
        onVariants { variant ->
            val name = variant.name.replaceFirstChar { it.uppercase() }
            val task = tasks.register<CheckDebugMenuDexTask>("check${name}DebugMenuDex") {
                group = "verification"
                description = "Scans the ${variant.name} APK's dex for the debug demo menu (P1-08)."
                apkFolder.set(variant.artifacts.get(SingleArtifact.APK))
                mergedManifest.set(variant.artifacts.get(SingleArtifact.MERGED_MANIFEST))
                menuExpected.set(variant.buildType == "debug")
                report.set(layout.buildDirectory.file("reports/debug-menu-dex/${variant.name}.txt"))
            }
            tasks.named("check") { dependsOn(task) }
        }
    }
}
