package com.github.mictaege.arete_gradle

import com.github.mictaege.arete.Spec
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.api.extension.ExtensionContext
import org.junit.jupiter.api.extension.TestTemplateInvocationContextProvider
import org.junit.platform.commons.support.AnnotationSupport
import org.junit.platform.engine.discovery.DiscoverySelectors
import org.junit.platform.engine.TestDescriptor
import org.junit.platform.engine.TestSource
import org.junit.platform.engine.UniqueId
import org.junit.platform.engine.support.descriptor.AbstractTestDescriptor
import org.junit.platform.engine.support.descriptor.MethodSource
import org.junit.platform.launcher.TestIdentifier
import org.junit.platform.launcher.TestPlan
import org.junit.platform.launcher.core.LauncherDiscoveryRequestBuilder
import org.junit.platform.launcher.core.LauncherFactory
import java.io.File
import java.lang.reflect.Method
import java.util.Optional
import java.util.ServiceLoader

/**
 * Result of a discovery-only scan: the discovered [TestPlan], the binary names of all discovered
 * `@Spec` classes (the authoritative "alive" set for garbage collection), and for every
 * `@TestTemplate` node the display names of its individual invocation rows, enumerated by
 * invoking the [TestTemplateInvocationContextProvider] without executing any test body.
 */
data class SpecDiscoveryResult(
    val testPlan: TestPlan,
    val specClassNames: Set<String>,
    val templateRows: Map<String, List<String>>,
    val journeyVariants: Map<String, List<SyntheticVariant>> = emptyMap()
)

/** A synthesized `@VariableJourney` variant with its steps (discovery-only, nothing executed). */
data class SyntheticVariant(
    val displayName: String,
    val steps: List<SyntheticStep>
)

data class SyntheticStep(
    val displayName: String,
    val method: Method
)

/**
 * Shared discovery-only helper used by the `generateMarkdownDocs` task and by garbage collection.
 * The discovery request is deliberately UNFILTERED: a `--tests` filter limits execution, not the
 * classpath, so every spec class present on the classpath is discovered and counts as alive.
 */
object SpecDiscovery {

    /**
     * @param classpathRoots null → use this JVM's `java.class.path` (test-worker path);
     *   non-null → run discovery with a [java.net.URLClassLoader] over these roots as TCCL
     *   (Gradle daemon path, where the test engines are only on the given classpath).
     */
    fun discover(classpathRoots: Set<File>? = null): SpecDiscoveryResult {
        val roots = classpathRoots ?: defaultClasspathRoots()
        val loader = if (classpathRoots != null) {
            java.net.URLClassLoader(
                roots.map { it.toURI().toURL() }.toTypedArray(),
                SpecDiscovery::class.java.classLoader
            )
        } else {
            Thread.currentThread().contextClassLoader
        }
        val previous = Thread.currentThread().contextClassLoader
        Thread.currentThread().contextClassLoader = loader
        try {
            // Only spec classes are handed to the engines, as class selectors: classpath-root
            // scanning would load (and initialize) every class on the classpath, and spec classes
            // may have side effects in static initializers (e.g. JNDI lookups) that would hang the
            // docs task. Candidates are loaded with initialize=false and filtered by annotation.
            val selectors = specClassSelectors(roots.filter { it.isDirectory }.toSet(), loader)
            val request = LauncherDiscoveryRequestBuilder.request()
                .selectors(selectors)
                .build()
            val session = LauncherFactory.openSession()
            val testPlan = session.launcher.discover(request)

            val specClassNames = mutableSetOf<String>()
            val templateRows = mutableMapOf<String, List<String>>()
            val journeyVariants = mutableMapOf<String, List<SyntheticVariant>>()
            fun walk(id: TestIdentifier) {
                id.testClass()
                    ?.takeIf { isSpecClass(it) }
                    ?.let { specClassNames.add(it.name) }
                when (UniqueId.parse(id.uniqueId).lastSegment.type) {
                    "test-template" -> templateRows[id.uniqueId] = enumerateTemplateRows(id, needsSrcMethodTimeout(id)) ?: emptyList()
                    "nested-class-template", "class-template" -> journeyVariants[id.uniqueId] = enumerateJourneyVariants(id)
                }
                testPlan.getChildren(id).forEach(::walk)
            }
            testPlan.roots.forEach { root -> testPlan.getChildren(root).forEach(::walk) }
            return SpecDiscoveryResult(testPlan, specClassNames, templateRows, journeyVariants)
        } finally {
            Thread.currentThread().contextClassLoader = previous
        }
    }

    /**
     * Walks directory classpath roots and returns class selectors for spec classes only
     * (`@Spec`-annotated or arete-ktx `Spec` subclasses). Classes are loaded with
     * `initialize=false`, so no static initializers run during candidate detection.
     */
    private fun specClassSelectors(
        directoryRoots: Set<File>,
        loader: ClassLoader
    ): List<org.junit.platform.engine.DiscoverySelector> =
        directoryRoots.flatMap { root ->
            root.walkTopDown()
                .filter { it.isFile && it.extension == "class" && it.name != "module-info.class" }
                .map { file ->
                    root.toPath().relativize(file.toPath()).toString()
                        .removeSuffix(".class").replace(File.separatorChar, '.')
                }
                .toList()
        }.mapNotNull { className ->
            val cls = runCatching { Class.forName(className, false, loader) }.getOrNull()
            if (cls != null && isSpecClass(cls)) {
                DiscoverySelectors.selectClass(cls)
            } else {
                null
            }
        }

    private fun isSpecClass(cls: Class<*>): Boolean =
        cls.isAnnotationPresent(Spec::class.java) ||
            (cls != com.github.mictaege.arete_ktx.Spec::class.java &&
                com.github.mictaege.arete_ktx.Spec::class.java.isAssignableFrom(cls))

    private fun defaultClasspathRoots(): Set<File> {
        val classpath = System.getProperty("java.class.path") ?: ""
        return classpath.split(File.pathSeparator).map(::File).filter { it.exists() }.toSet()
    }

    /**
     * Engine-based discovery restricted to explicit classes — used for arete-ktx specs, whose DSL
     * tree only exists after the engine instantiates them (bytecode alone cannot see it).
     */
    fun discoverClasses(classNames: Set<String>, classpathRoots: Set<File>): SpecDiscoveryResult {
        val roots = classpathRoots
        val loader = java.net.URLClassLoader(
            roots.map { it.toURI().toURL() }.toTypedArray(),
            SpecDiscovery::class.java.classLoader
        )
        val previous = Thread.currentThread().contextClassLoader
        Thread.currentThread().contextClassLoader = loader
        try {
            val request = LauncherDiscoveryRequestBuilder.request()
                .selectors(classNames.map { DiscoverySelectors.selectClass(it) })
                .build()
            val session = LauncherFactory.openSession()
            val testPlan = session.launcher.discover(request)
            val specClassNames = mutableSetOf<String>()
            val templateRows = mutableMapOf<String, List<String>>()
            val journeyVariants = mutableMapOf<String, List<SyntheticVariant>>()
            fun walk(id: TestIdentifier) {
                id.testClass()?.takeIf { isSpecClass(it) }?.let { specClassNames.add(it.name) }
                when (UniqueId.parse(id.uniqueId).lastSegment.type) {
                    "test-template" -> templateRows[id.uniqueId] = enumerateTemplateRows(id, needsSrcMethodTimeout(id)) ?: emptyList()
                    "nested-class-template", "class-template" -> journeyVariants[id.uniqueId] = enumerateJourneyVariants(id)
                }
                testPlan.getChildren(id).forEach(::walk)
            }
            testPlan.roots.forEach { root -> testPlan.getChildren(root).forEach(::walk) }
            return SpecDiscoveryResult(testPlan, specClassNames, templateRows, journeyVariants)
        } finally {
            Thread.currentThread().contextClassLoader = previous
        }
    }

    /** Result of example-row enumeration; [failed] is true when the provider timed out or threw. */
    data class Rows(val displayNames: List<String>, val failed: Boolean = false)

    /** Public entry for example-row enumeration (used by the docs task); see [enumerateTemplateRows]. */
    fun enumerateRows(id: TestIdentifier, testClasspathLoader: ClassLoader? = null): Rows {
        val needsTimeout = needsSrcMethodTimeout(id)
        val rows = enumerateTemplateRows(id, needsTimeout, testClasspathLoader)
        return if (rows == null) Rows(emptyList(), failed = true) else Rows(rows)
    }

    private fun needsSrcMethodTimeout(id: TestIdentifier): Boolean {
        val source = id.source.orElse(null) as? MethodSource ?: return false
        val method = source.javaMethod
        return listOfNotNull(
            AnnotationSupport.findAnnotation(method, com.github.mictaege.arete.Examples::class.java).orElse(null)?.srcMethod,
            AnnotationSupport.findAnnotation(method, com.github.mictaege.arete.ExampleGrid::class.java).orElse(null)?.srcMethod,
            AnnotationSupport.findAnnotation(method, com.github.mictaege.arete.ExampleCsv::class.java).orElse(null)?.srcMethod
        ).any { !it.isNullOrBlank() }
    }

    /**
     * Enumerates the invocation display names of a `@TestTemplate` by invoking the registered
     * [TestTemplateInvocationContextProvider]s directly. No test body is executed.
     */
    /** Returns null when a bounded (srcMethod) provider call timed out. */
    private fun enumerateTemplateRows(
        id: TestIdentifier,
        needsTimeout: Boolean,
        testClasspathLoader: ClassLoader? = null
    ): List<String>? {
        val source = id.source.orElse(null) as? MethodSource ?: return emptyList()
        val providers = templateProviders(source.javaMethod, source.javaClass, testClasspathLoader)
        if (providers.isEmpty()) return emptyList()
        // The provider classes are loaded child-first from the test classpath (so their classloader
        // sees test resources like CSV example data). Reload the spec class + method through the same
        // child-first loader so annotation identity matches inside the provider. The plan's own
        // TestIdentifiers stay parent-first (plugin loader) so plugin-side annotation lookups match.
        val (method, testClass) = reloadChildFirst(source.javaMethod, source.javaClass, testClasspathLoader)
        val context = DryRunExtensionContext(testClass, method, id.displayName, id.uniqueId)
        // Only srcMethod-based examples instantiate the enclosing spec class (static initializers,
        // possibly JNDI etc.) — bound those with a timeout. srcClass-based sources instantiate only the
        // example source class and run unbounded. One timeout covers the whole row stream of a
        // template: if spec instantiation fails, all its rows fail, so no per-row retries.
        return providers.flatMap { provider ->
            val call: () -> List<org.junit.jupiter.api.extension.TestTemplateInvocationContext> = {
                runCatching { provider.provideTestTemplateInvocationContexts(context).toList() }
                    .getOrDefault(emptyList())
            }
            if (needsTimeout) withTimeout(PROVIDER_TIMEOUT_MS, call) ?: return null else call()
        }.mapIndexedNotNull { index, invocation ->
            runCatching { invocation.getDisplayName(index + 1) }.getOrNull()
        }
    }

    /**
     * Runs [block] on a daemon thread with a timeout. Provider invocation instantiates spec
     * classes, whose constructors/static initializers may block (e.g. JNDI lookups in E2E
     * specs) — a hang must never stall the docs task.
     */
    private fun <T> withTimeout(timeoutMs: Long, block: () -> T): T? {
        val executor = java.util.concurrent.Executors.newSingleThreadExecutor { r ->
            Thread(r).apply { isDaemon = true }
        }
        val future = executor.submit(block)
        return try {
            future.get(timeoutMs, java.util.concurrent.TimeUnit.MILLISECONDS)
        } catch (_: java.util.concurrent.TimeoutException) {
            null
        } finally {
            future.cancel(true)
            executor.shutdownNow()
        }
    }

    private const val PROVIDER_TIMEOUT_MS = 1_000L

    /**
     * Enumerates the variants of a `@VariableJourney` (a `nested-class-template` node) by invoking
     * its [org.junit.jupiter.api.extension.ClassTemplateInvocationContextProvider] and grouping the
     * class's `@Step` methods by their `variant` attribute. No test body is executed.
     */
    private fun enumerateJourneyVariants(id: TestIdentifier): List<SyntheticVariant> {
        val source = id.source.orElse(null) as? org.junit.platform.engine.support.descriptor.ClassSource
            ?: return emptyList()
        val journeyClass = source.javaClass
        val providers = AnnotationSupport.findRepeatableAnnotations(journeyClass, ExtendWith::class.java)
            .flatMap { it.value.toList() }
            .mapNotNull { runCatching { it.java.getDeclaredConstructor().newInstance() }.getOrNull() }
            .filterIsInstance<org.junit.jupiter.api.extension.ClassTemplateInvocationContextProvider>()
        if (providers.isEmpty()) return emptyList()
        val context = DryRunExtensionContext(journeyClass, null, id.displayName, id.uniqueId)
        val nameGenerator = AnnotationSupport.findAnnotation(journeyClass, org.junit.jupiter.api.DisplayNameGeneration::class.java)
            .orElse(null)?.value?.let { runCatching { it.java.getDeclaredConstructor().newInstance() }.getOrNull() }
            as? org.junit.jupiter.api.DisplayNameGenerator
            ?: org.junit.jupiter.api.DisplayNameGenerator.Standard()
        fun methodsOf(type: Class<*>?): List<Method> = if (type == null || type == Object::class.java) {
            emptyList()
        } else {
            type.declaredMethods.toList() + methodsOf(type.superclass)
        }
        val stepMethods = methodsOf(journeyClass).filter { m ->
            AnnotationSupport.findAnnotation(m, com.github.mictaege.arete.Step::class.java).isPresent
        }
        return providers.flatMap { provider ->
            withTimeout(PROVIDER_TIMEOUT_MS) {
                runCatching { provider.provideClassTemplateInvocationContexts(context).toList() }
                    .getOrDefault(emptyList())
            } ?: emptyList()
        }.map { invocation ->
            val displayName = runCatching { invocation.getDisplayName(1) }.getOrDefault(id.displayName)
            val variantName = displayName.removePrefix("Variant: ").trim()
            val steps = stepMethods.filter { method ->
                val step = AnnotationSupport.findAnnotation(method, com.github.mictaege.arete.Step::class.java).orElse(null)!!
                val variants = step.variant.map(String::trim).filter { it.isNotEmpty() }
                variantName.isEmpty() || variants.isEmpty() || variantName in variants
            }.map { method ->
                SyntheticStep(
                    displayName = runCatching {
                        nameGenerator.generateDisplayNameForMethod(listOfNotNull(journeyClass.enclosingClass), journeyClass, method)
                    }.getOrNull()?.takeIf { it.isNotBlank() } ?: method.name,
                    method = method
                )
            }
            SyntheticVariant(displayName, steps)
        }
    }

    /** Reloads class + method via [providerLoader] (the shared child-first view of the test
     *  classpath) so provider-side annotation lookups match by identity. */
    private fun reloadChildFirst(
        method: Method,
        testClass: Class<*>,
        providerLoader: ClassLoader?
    ): Pair<Method, Class<*>> {
        if (providerLoader == null) return method to testClass
        val reloadedClass = runCatching { Class.forName(testClass.name, false, providerLoader) }.getOrNull()
            ?: return method to testClass
        val reloadedMethod = reloadedClass.declaredMethods.firstOrNull { it.name == method.name && it.parameterCount == method.parameterCount }
            ?: return method to testClass
        return reloadedMethod to reloadedClass
    }

    private fun templateProviders(
        method: Method,
        testClass: Class<*>,
        testClasspathLoader: ClassLoader? = null
    ): List<TestTemplateInvocationContextProvider> {
        val annotations: List<ExtendWith> = AnnotationSupport.findRepeatableAnnotations(method, ExtendWith::class.java) +
            AnnotationSupport.findRepeatableAnnotations(testClass, ExtendWith::class.java)
        val providerClasses: List<kotlin.reflect.KClass<out Any>> = annotations.flatMap { ann -> ann.value.toList() }
        return providerClasses.mapNotNull { providerClass ->
            runCatching {
                // Load the provider from the TEST classpath (child-first) so that its classloader
                // can see test resources (e.g. CSV example data); annotation identity is unaffected
                // because spec classes themselves are loaded parent-first.
                val providerName = providerClass.java.name
                val loader: ClassLoader = testClasspathLoader ?: providerClass.java.classLoader
                Class.forName(providerName, true, loader).getDeclaredConstructor().newInstance()
            }.getOrNull()
        }.filterIsInstance<TestTemplateInvocationContextProvider>()
    }

    /** Synthesizes the [TestIdentifier] of a `@VariableJourney` variant container below the journey template. */
    fun variantIdentifier(journeyTemplate: TestIdentifier, index: Int, displayName: String): TestIdentifier {
        val variantId = UniqueId.parse(journeyTemplate.uniqueId).append("nested-class-template-invocation", "#${index + 1}")
        return TestIdentifier.from(
            SimpleTestDescriptor(variantId, displayName, TestDescriptor.Type.CONTAINER, journeyTemplate.source.orElse(null))
                .apply { setParent(SimpleTestDescriptor(UniqueId.parse(journeyTemplate.uniqueId), journeyTemplate.displayName, TestDescriptor.Type.CONTAINER)) }
        )
    }

    /** Synthesizes the [TestIdentifier] of one `@Step` below a variant container. */
    fun variantStepIdentifier(variant: TestIdentifier, step: SyntheticStep): TestIdentifier {
        val stepId = UniqueId.parse(variant.uniqueId).append("method", "${step.method.name}()")
        return TestIdentifier.from(
            SimpleTestDescriptor(stepId, step.displayName, TestDescriptor.Type.TEST, MethodSource.from(step.method))
                .apply { setParent(SimpleTestDescriptor(UniqueId.parse(variant.uniqueId), variant.displayName, TestDescriptor.Type.CONTAINER)) }
        )
    }

    /** Synthesizes the [TestIdentifier] of one example invocation row below a template node. */
    fun invocationIdentifier(template: TestIdentifier, index: Int, displayName: String): TestIdentifier {
        val templateSource = template.source.orElse(null) as? MethodSource
        val invocationId = UniqueId.parse(template.uniqueId).append("test-template-invocation", "#${index + 1}")
        return TestIdentifier.from(
            SimpleTestDescriptor(
                invocationId,
                displayName,
                TestDescriptor.Type.TEST,
                templateSource?.javaMethod?.let { MethodSource.from(it) }
            ).apply { setParent(SimpleTestDescriptor(UniqueId.parse(template.uniqueId), template.displayName, TestDescriptor.Type.CONTAINER)) }
        )
    }
}

/** Minimal [TestDescriptor] for synthesized invocation nodes. */
internal class SimpleTestDescriptor(
    uniqueId: UniqueId,
    displayName: String,
    private val type: TestDescriptor.Type,
    source: TestSource? = null
) : AbstractTestDescriptor(uniqueId, displayName, source) {
    override fun getType(): TestDescriptor.Type = type
}

/**
 * Minimal [ExtensionContext] for provider invocation during discovery-only enumeration. Only the
 * accessors used by arete's example providers are meaningful; everything else throws.
 */
private class DryRunExtensionContext(
    private val testClass: Class<*>,
    private val testMethod: Method?,
    private val displayName: String,
    private val uniqueId: String
) : ExtensionContext {

    override fun getTestClass(): Optional<Class<*>> = Optional.of(testClass)
    override fun getTestMethod(): Optional<Method> = Optional.ofNullable(testMethod)
    override fun getDisplayName(): String = displayName
    override fun getUniqueId(): String = uniqueId
    override fun getTestInstance(): Optional<Any> = Optional.empty()
    override fun getTestInstances(): Optional<org.junit.jupiter.api.extension.TestInstances> = Optional.empty()
    override fun getTestInstanceLifecycle(): Optional<TestInstance.Lifecycle> = Optional.empty()
    override fun getTags(): Set<String> = emptySet()
    override fun getElement(): Optional<java.lang.reflect.AnnotatedElement> = Optional.ofNullable(testMethod)
    override fun getEnclosingTestClasses(): List<Class<*>> = listOf(testClass)
    override fun getExecutionException(): Optional<Throwable> = Optional.empty()
    override fun publishReportEntry(map: Map<String, String>) {}
    override fun publishFile(name: String, mediaType: org.junit.jupiter.api.MediaType, action: org.junit.jupiter.api.function.ThrowingConsumer<java.nio.file.Path>) {
        throw UnsupportedOperationException("dry-run")
    }
    override fun getExecutionMode(): org.junit.jupiter.api.parallel.ExecutionMode =
        org.junit.jupiter.api.parallel.ExecutionMode.SAME_THREAD
    override fun getParent(): Optional<ExtensionContext> = Optional.empty()
    override fun getRoot(): ExtensionContext = this

    override fun getConfigurationParameter(key: String): Optional<String> = Optional.empty()
    override fun <T : Any> getConfigurationParameter(
        key: String,
        transformer: java.util.function.Function<in String, out T?>
    ): Optional<T> = Optional.empty()

    override fun publishDirectory(name: String, action: org.junit.jupiter.api.function.ThrowingConsumer<java.nio.file.Path>) {
        throw UnsupportedOperationException("dry-run")
    }

    override fun getExecutableInvoker(): org.junit.jupiter.api.extension.ExecutableInvoker =
        throw UnsupportedOperationException("dry-run")

    override fun getStore(scope: ExtensionContext.StoreScope, namespace: ExtensionContext.Namespace): ExtensionContext.Store =
        getStore(namespace)

    override fun getStore(namespace: ExtensionContext.Namespace): ExtensionContext.Store =
        object : ExtensionContext.Store {
            override fun get(key: Any): Any? = null
            override fun <V : Any> get(key: Any, requiredType: Class<V>): V? = null
            override fun <V : Any> getOrComputeIfAbsent(type: Class<V>): V = throw UnsupportedOperationException("dry-run")
            override fun <K : Any, V> getOrComputeIfAbsent(key: K, defaultCreator: java.util.function.Function<in K, out V>): Any? = null
            override fun <K : Any, V> getOrComputeIfAbsent(key: K, defaultCreator: java.util.function.Function<in K, out V>, requiredType: Class<V>): V? = null
            override fun put(key: Any, value: Any?) {}
            override fun remove(key: Any): Any? = null
            override fun <V : Any> remove(key: Any, requiredType: Class<V>): V? = null
            override fun <K : Any, V : Any> computeIfAbsent(key: K, defaultCreator: java.util.function.Function<in K, out V>): V = defaultCreator.apply(key)
            override fun <K : Any, V : Any> computeIfAbsent(key: K, defaultCreator: java.util.function.Function<in K, out V>, requiredType: Class<V>): V = defaultCreator.apply(key)
        }
}
