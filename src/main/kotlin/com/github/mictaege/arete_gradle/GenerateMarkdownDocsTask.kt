package com.github.mictaege.arete_gradle

import org.gradle.api.DefaultTask
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.TaskAction
import org.gradle.api.file.FileCollection
import org.junit.platform.engine.TestDescriptor
import org.junit.platform.engine.UniqueId
import org.junit.platform.engine.support.descriptor.ClassSource
import org.junit.platform.engine.support.descriptor.MethodSource
import org.junit.platform.launcher.TestIdentifier
import java.io.File

/**
 * Generates the Markdown living documentation purely from bytecode analysis — spec classes are
 * never initialized, so static initializers with side effects (JNDI etc.) cannot hang the task.
 * Example rows of `@Examples`/`@ExampleGrid`/`@ExampleCsv` are still enumerated by invoking the
 * provider (bounded by a timeout in [SpecDiscovery]).
 */
abstract class GenerateMarkdownDocsTask : DefaultTask() {

    @Input
    var docsDirPath: String = File(project.rootDir, "docs/specs").absolutePath

    private val docsDir: File get() = File(docsDirPath)

    @Input
    var module: String = project.path

    @InputFiles
    lateinit var discoveryClasspath: FileCollection

    @TaskAction
    fun generate() {
        val result = BytecodeDiscovery.discover(discoveryClasspath.files.filter { it.isDirectory }.toSet())
        // Parent-first: spec classes and their annotations must come from the plugin classloader
        // so annotation identity matches (testId.getAnnotation(...) lookups). Child-first loading
        // is only used for provider classes inside SpecDiscovery.enumerateRows, which need access
        // to test resources (e.g. CSV example data) via their own classloader.
        val loader = java.net.URLClassLoader(
            discoveryClasspath.files.map { it.toURI().toURL() }.toTypedArray(),
            GenerateMarkdownDocsTask::class.java.classLoader
        )
        // One shared child-first view of the test classpath for provider classes AND the spec
        // classes seen by provider contexts — a single loader instance keeps annotation identity.
        val providerLoader = object : java.net.URLClassLoader(loader.urLs, loader.parent) {
            override fun loadClass(name: String, resolve: Boolean): Class<*> {
                if (name.startsWith("com.github.mictaege.arete")) {
                    findClass(name).let { if (resolve) resolveClass(it); return it }
                }
                return super.loadClass(name, resolve)
            }
        }
        val plan = SpecificationPlan(listOf(MarkdownWriter(docsDir, module))).apply { dryRun = true }

        fun addNode(node: BytecodeDiscovery.Node, parent: TestIdentifier?) {
            val testId = toTestIdentifier(node, parent, loader)
            plan.add(SpecificationStep(plan, testId, node.type))
            if (node.type == StepType.EXAMPLE_CONTAINER || node.type == StepType.EXAMPLE_GRID_CONTAINER) {
                val rows = SpecDiscovery.enumerateRows(testId, providerLoader)
                if (rows.failed) {
                    plan.add(
                        SpecificationStep(
                            plan,
                            SpecDiscovery.invocationIdentifier(testId, 0, "*Examples not available*"),
                            if (node.type == StepType.EXAMPLE_GRID_CONTAINER) StepType.EXAMPLE_GRID_INSTANCE else StepType.EXAMPLE_INSTANCE
                        )
                    )
                }
                rows.displayNames.forEachIndexed { index, displayName ->
                    plan.add(
                        SpecificationStep(
                            plan,
                            SpecDiscovery.invocationIdentifier(testId, index + 1, displayName),
                            if (node.type == StepType.EXAMPLE_GRID_CONTAINER) StepType.EXAMPLE_GRID_INSTANCE else StepType.EXAMPLE_INSTANCE
                        )
                    )
                }
            }
            if (node.type == StepType.JOURNEY) {
                // @VariableJourney variants are synthesized as nested-class-template invocations
            }
            node.children.forEach { addNode(it, testId) }
        }
        result.specs.forEach { addNode(it, null) }

        // ktlx specs: DSL tree only exists after engine instantiation — discover them via the engine
        if (result.ktlxSpecClassNames.isNotEmpty()) {
            val ktx = SpecDiscovery.discoverClasses(result.ktlxSpecClassNames, discoveryClasspath.files.toSet())
            fun addKtxNode(testId: TestIdentifier) {
                stepTypeFor(testId)?.let { plan.add(SpecificationStep(plan, testId, it)) }
                when (org.junit.platform.engine.UniqueId.parse(testId.uniqueId).lastSegment.type) {
                    "test-template" -> {
                        val rows = SpecDiscovery.enumerateRows(testId, providerLoader)
                        if (rows.failed) plan.add(SpecificationStep(plan, SpecDiscovery.invocationIdentifier(testId, 0, "*Examples not available*"), StepType.EXAMPLE_INSTANCE))
                        rows.displayNames.forEachIndexed { i, name ->
                            plan.add(SpecificationStep(plan, SpecDiscovery.invocationIdentifier(testId, i + 1, name), StepType.EXAMPLE_INSTANCE))
                        }
                    }
                    "nested-class-template", "class-template" ->
                        ktx.journeyVariants[testId.uniqueId].orEmpty().forEachIndexed { i, variant ->
                            val variantId = SpecDiscovery.variantIdentifier(testId, i, variant.displayName)
                            plan.add(SpecificationStep(plan, variantId, StepType.JOURNEY))
                            variant.steps.forEach { step ->
                                plan.add(SpecificationStep(plan, SpecDiscovery.variantStepIdentifier(variantId, step), StepType.STEP))
                            }
                        }
                }
                ktx.testPlan.getChildren(testId).forEach(::addKtxNode)
            }
            ktx.testPlan.roots.forEach { root -> ktx.testPlan.getChildren(root).forEach(::addKtxNode) }
        }

        plan.discoveredSpecClassNames = result.specClassNames
        plan.writeSpecs()
        plan.finishPlan()
        logger.lifecycle("Generated arete Markdown documentation in ${docsDir.absolutePath}")
    }

    private fun toTestIdentifier(node: BytecodeDiscovery.Node, parent: TestIdentifier?, loader: ClassLoader): TestIdentifier {
        val cls = Class.forName(node.className, false, loader)
        val source = node.methodName?.let { name ->
            cls.declaredMethods.firstOrNull { it.name == name }?.let { MethodSource.from(it) }
        } ?: ClassSource.from(cls)
        val descriptor = SimpleTestDescriptor(
            node.uniqueId,
            node.displayName,
            if (node.type.container) TestDescriptor.Type.CONTAINER else TestDescriptor.Type.TEST,
            source
        )
        if (parent != null) {
            descriptor.setParent(SimpleTestDescriptor(UniqueId.parse(parent.uniqueId), parent.displayName, TestDescriptor.Type.CONTAINER))
        }
        return TestIdentifier.from(descriptor)
    }
}
