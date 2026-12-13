// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.buildlogic

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.api.artifacts.ProjectDependency
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.provider.SetProperty
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.kotlin.dsl.register

/** Fails when this module's declared project dependencies (every configuration, tests included) break [LicenceBoundary]. */
@CacheableTask
abstract class CheckLicenceBoundaryTask : DefaultTask() {
    @get:Input abstract val modulePath: Property<String>
    @get:Input abstract val dependencyPaths: SetProperty<String>
    @get:InputFile @get:PathSensitive(PathSensitivity.RELATIVE) abstract val licenceFile: RegularFileProperty
    @get:OutputFile abstract val report: RegularFileProperty

    @TaskAction
    fun check() {
        val licences = LicenceBoundary.parse(licenceFile.get().asFile.readText())
        val problems = LicenceBoundary.violations(modulePath.get(), licences, dependencyPaths.get())
        val out = report.get().asFile
        out.parentFile.mkdirs()
        out.writeText(if (problems.isEmpty()) "ok\n" else problems.joinToString("\n", postfix = "\n"))
        if (problems.isNotEmpty()) throw GradleException("Licence boundary check failed:\n- " + problems.joinToString("\n- "))
    }
}

internal fun Project.registerLicenceBoundaryCheck() {
    val projectPath = path // inside the task block below, `path` would be the task's own path
    val task = tasks.register<CheckLicenceBoundaryTask>("checkLicenceBoundary") {
        group = "verification"
        description = "Fails if an Apache-2.0 module depends on a module that is not Apache-2.0 (ARCHITECTURE §2)."
        modulePath.set(projectPath)
        licenceFile.set(rootProject.layout.projectDirectory.file("gradle/module-licences.properties"))
        report.set(layout.buildDirectory.file("reports/licence-boundary.txt"))
        val configs = configurations
        dependencyPaths.set(provider {
            configs.flatMap { c -> c.dependencies.withType(ProjectDependency::class.java).map { it.path } }.toSet()
        })
    }
    tasks.named("check") { dependsOn(task) }
}
