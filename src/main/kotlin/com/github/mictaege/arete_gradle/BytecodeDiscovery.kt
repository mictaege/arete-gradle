package com.github.mictaege.arete_gradle

import com.github.mictaege.arete_gradle.ClassFileParser.Annotation
import com.github.mictaege.arete_gradle.ClassFileParser.ClassInfo
import org.junit.platform.engine.TestDescriptor
import org.junit.platform.engine.UniqueId
import org.junit.platform.engine.support.descriptor.ClassSource
import org.junit.platform.engine.support.descriptor.MethodSource
import org.junit.platform.launcher.TestIdentifier
import java.io.File

/**
 * Builds the arete spec tree purely from bytecode (no class loading, no initialization) so that
 * spec classes with side effects in static initializers cannot hang documentation generation.
 * Unique ids mirror the jupiter engine's format so hashes match real test runs.
 */
object BytecodeDiscovery {

    private const val A_SPEC = "Lcom/github/mictaege/arete/Spec;"
    private const val A_FEATURE = "Lcom/github/mictaege/arete/Feature;"
    private const val A_SCENARIO = "Lcom/github/mictaege/arete/Scenario;"
    private const val A_JOURNEY = "Lcom/github/mictaege/arete/Journey;"
    private const val A_VAR_JOURNEY = "Lcom/github/mictaege/arete/VariableJourney;"
    private const val A_DESCRIBE = "Lcom/github/mictaege/arete/Describe;"
    private const val A_STEP = "Lcom/github/mictaege/arete/Step;"
    private const val A_GIVEN = "Lcom/github/mictaege/arete/Given;"
    private const val A_WHEN = "Lcom/github/mictaege/arete/When;"
    private const val A_THEN = "Lcom/github/mictaege/arete/Then;"
    private const val A_IT_SHOULD = "Lcom/github/mictaege/arete/ItShould;"
    private const val A_EXAMPLES = "Lcom/github/mictaege/arete/Examples;"
    private const val A_EXAMPLE_GRID = "Lcom/github/mictaege/arete/ExampleGrid;"
    private const val A_EXAMPLE_CSV = "Lcom/github/mictaege/arete/ExampleCsv;"
    private const val KTX_SPEC = "com/github/mictaege/arete_ktx/Spec"

    data class Node(
        val uniqueId: UniqueId,
        val displayName: String,
        val type: StepType,
        val className: String,
        val classInfo: ClassInfo,
        val methodName: String? = null,
        val children: MutableList<Node> = mutableListOf()
    )

    data class Result(
        val specs: List<Node>,
        val specClassNames: Set<String>,
        val ktlxSpecClassNames: Set<String> = emptySet()
    )

    fun discover(directoryRoots: Set<File>): Result {
        val classes = directoryRoots.flatMap { root ->
            root.walkTopDown().filter { it.isFile && it.extension == "class" }.mapNotNull { ClassFileParser.parse(it) }
        }.associateBy { it.name }
        val javaSpecs = classes.values.filter { it.annotations.any { a -> a.type == A_SPEC } }
        val ktlxSpecs = classes.values.filter { it.superName == KTX_SPEC || it.interfaces.contains(KTX_SPEC) }
        val specs = javaSpecs.map { buildSpecNode(it, classes) }
        return Result(
            specs,
            (javaSpecs + ktlxSpecs).map { it.name.replace('/', '.') }.toSet(),
            ktlxSpecs.map { it.name.replace('/', '.') }.toSet()
        )
    }

    private fun ann(info: ClassInfo, type: String): Annotation? = info.annotations.firstOrNull { it.type == type }
    private fun ann(m: ClassFileParser.MethodInfo, type: String): Annotation? = m.annotations.firstOrNull { it.type == type }
    private fun desc(a: Annotation?): String? = (a?.values?.get("desc") as? String)?.takeIf { it.isNotBlank() }
    private fun intVal(a: Annotation?, key: String, default: Int): Int = (a?.values?.get(key) as? Int) ?: default
    private fun strArr(a: Annotation?, key: String): List<String> =
        (a?.values?.get(key) as? List<*>)?.mapNotNull { it as? String } ?: emptyList()

    /** All member classes and methods of the class and its superclasses (inherited steps etc.). */
    private fun allInnerClasses(info: ClassInfo, classes: Map<String, ClassInfo>): List<ClassInfo> {
        val result = mutableListOf<String>()
        var current: ClassInfo? = info
        while (current != null) {
            result.addAll(current.innerClasses)
            current = current.superName?.let { classes[it] }
        }
        return result.distinct().mapNotNull { classes[it] }
    }

    private fun allMethods(info: ClassInfo, classes: Map<String, ClassInfo>): List<Pair<ClassInfo, ClassFileParser.MethodInfo>> {
        val result = mutableListOf<Pair<ClassInfo, ClassFileParser.MethodInfo>>()
        var current: ClassInfo? = info
        while (current != null) {
            result.addAll(current.methods.map { current to it })
            current = current.superName?.let { classes[it] }
        }
        return result
    }

    private fun buildSpecNode(spec: ClassInfo, classes: Map<String, ClassInfo>): Node {
        val specId = UniqueId.forEngine("junit-jupiter").append("class", spec.name.replace('/', '.'))
        val node = Node(specId, desc(ann(spec, A_SPEC)) ?: toWords(simpleName(spec.name), Capitalize.ALL), StepType.SPEC, spec.name.replace('/', '.'), spec)
        allInnerClasses(spec, classes).forEach { inner ->
            buildContainer(inner, specId, node, classes)
        }
        allMethods(spec, classes).forEach { (owner, m) -> stepNode(m, owner, specId)?.let { node.children.add(it) } }
        return node
    }

    private fun buildContainer(inner: ClassInfo, parentId: UniqueId, parent: Node, classes: Map<String, ClassInfo>) {
        val simple = simpleName(inner.name)
        val (segmentType, type, display) = when {
            ann(inner, A_FEATURE) != null -> Triple("nested-class", StepType.FEATURE, desc(ann(inner, A_FEATURE)) ?: "Feature: " + toWords(simple, Capitalize.ALL))
            ann(inner, A_SCENARIO) != null -> Triple("nested-class", StepType.SCENARIO, desc(ann(inner, A_SCENARIO)) ?: "Scenario: " + toWords(simple, Capitalize.ALL))
            ann(inner, A_JOURNEY) != null -> Triple("nested-class", StepType.JOURNEY, desc(ann(inner, A_JOURNEY)) ?: "Journey: " + toWords(simple, Capitalize.ALL))
            ann(inner, A_VAR_JOURNEY) != null -> Triple("nested-class-template", StepType.JOURNEY, desc(ann(inner, A_VAR_JOURNEY)) ?: "Journey: " + toWords(simple, Capitalize.ALL))
            ann(inner, A_DESCRIBE) != null -> Triple("nested-class", StepType.DESCRIBE, desc(ann(inner, A_DESCRIBE)) ?: "Describe: " + toWords(simple, Capitalize.ALL))
            else -> return
        }
        val id = parentId.append(segmentType, simple)
        val node = Node(id, display, type, inner.name.replace('/', '.'), inner)
        parent.children.add(node)
        allInnerClasses(inner, classes).forEach { child ->
            buildContainer(child, id, node, classes)
        }
        if (ann(inner, A_VAR_JOURNEY) != null) {
            addVariantNodes(inner, id, node, classes)
        } else {
            allMethods(inner, classes).forEach { (owner, m) -> stepNode(m, owner, id)?.let { node.children.add(it) } }
        }
    }

    /** Synthesizes one container per distinct @Step variant, with the variant's steps. */
    private fun addVariantNodes(journey: ClassInfo, journeyId: UniqueId, journeyNode: Node, classes: Map<String, ClassInfo>) {
        val stepMethods = allMethods(journey, classes).filter { ann(it.second, A_STEP) != null }
        val variants = stepMethods.flatMap { strArr(ann(it.second, A_STEP), "variant") }
            .map(String::trim).filter { it.isNotEmpty() }.distinct().sorted()
        val effective = if (variants.isEmpty()) listOf("") else variants
        effective.forEachIndexed { index, variant ->
            val variantId = journeyId.append("nested-class-template-invocation", "#${index + 1}")
            val display = if (variant.isEmpty()) journeyNode.displayName else "Variant: $variant"
            val variantNode = Node(variantId, display, StepType.JOURNEY, journey.name.replace('/', '.'), journey)
            journeyNode.children.add(variantNode)
            stepMethods.filter { (_, m) ->
                val vs = strArr(ann(m, A_STEP), "variant").map(String::trim).filter { it.isNotEmpty() }
                variant.isEmpty() || vs.isEmpty() || variant in vs
            }.forEach { (owner, m) -> stepNode(m, owner, variantId)?.let { variantNode.children.add(it) } }
        }
    }

    private fun stepNode(m: ClassFileParser.MethodInfo, owner: ClassInfo, parentId: UniqueId): Node? {
        val stepAnn = ann(m, A_STEP)
        val type = when {
            ann(m, A_GIVEN) != null -> StepType.GIVEN
            ann(m, A_WHEN) != null -> StepType.WHEN
            ann(m, A_THEN) != null -> StepType.THEN
            ann(m, A_IT_SHOULD) != null -> StepType.IT_SHOULD
            ann(m, A_EXAMPLES) != null -> StepType.EXAMPLE_CONTAINER
            ann(m, A_EXAMPLE_GRID) != null || ann(m, A_EXAMPLE_CSV) != null -> StepType.EXAMPLE_GRID_CONTAINER
            stepAnn != null -> StepType.STEP
            else -> return null
        }
        val segment = if (type == StepType.EXAMPLE_CONTAINER || type == StepType.EXAMPLE_GRID_CONTAINER) "test-template" else "method"
        val value = if (segment == "method") "${m.name}${paramTypes(m.descriptor)}" else m.name + "()"
        val id = parentId.append(segment, value)
        val display = methodDisplayName(m, type, owner)
        return Node(id, display, type, owner.name.replace('/', '.'), owner, methodName = m.name)
    }

    private fun methodDisplayName(m: ClassFileParser.MethodInfo, type: StepType, owner: ClassInfo): String {
        val ownerIsJourney = ann(owner, A_JOURNEY) != null || ann(owner, A_VAR_JOURNEY) != null
        val a = ann(m, A_STEP) ?: ann(m, A_GIVEN) ?: ann(m, A_WHEN) ?: ann(m, A_THEN) ?: ann(m, A_IT_SHOULD) ?: ann(m, A_EXAMPLES) ?: ann(m, A_EXAMPLE_GRID) ?: ann(m, A_EXAMPLE_CSV)
        desc(a)?.let { return if (ownerIsJourney) journeyPrefix(m) + it else keywordPrefix(m, type) + it }
        return when {
            ownerIsJourney -> journeyPrefix(m) + toWords(m.name, Capitalize.FIRST)
            type == StepType.EXAMPLE_CONTAINER || type == StepType.EXAMPLE_GRID_CONTAINER -> "Examples: " + toWords(m.name, Capitalize.FIRST)
            else -> keywordPrefix(m, type) + toWords(m.name, Capitalize.UNCAP_ALL)
        }
    }

    private fun journeyPrefix(m: ClassFileParser.MethodInfo): String {
        val phase = (ann(m, A_STEP)?.values?.get("phase") as? String)?.takeIf { it.isNotBlank() }
        return (phase?.let { "$it " } ?: "") + "⏵️ "
    }

    private fun keywordPrefix(m: ClassFileParser.MethodInfo, type: StepType): String {
        fun max1(a: Annotation?): Boolean = maxOf(intVal(a, "value", 1), intVal(a, "step", 1)) == 1
        return when (type) {
            StepType.GIVEN -> if (max1(ann(m, A_GIVEN))) "Given " else "And "
            StepType.WHEN -> if (max1(ann(m, A_WHEN))) "When " else "And "
            StepType.THEN -> if (max1(ann(m, A_THEN))) "Then " else "And "
            StepType.IT_SHOULD -> "It should "
            else -> ""
        }
    }

    private fun paramTypes(descriptor: String): String {
        val params = descriptor.removePrefix("(").substringBefore(")")
        if (params.isEmpty()) return "()"
        val types = mutableListOf<String>()
        var i = 0
        while (i < params.length) {
            var dims = 0
            while (params[i] == '[') { dims++; i++ }
            val c = params[i]
            val name = when (c) {
                'L' -> params.substring(i + 1, params.indexOf(';', i)).replace('/', '.')
                'I' -> "int"; 'Z' -> "boolean"; 'J' -> "long"; 'D' -> "double"; 'F' -> "float"
                'B' -> "byte"; 'C' -> "char"; 'S' -> "short"
                else -> "java.lang.Object"
            }
            types.add(name + "[]".repeat(dims))
            i += if (c == 'L') params.indexOf(';', i) + 1 else 1
        }
        return "(" + types.joinToString(",") + ")"
    }

    private fun simpleName(binary: String): String = binary.substringAfterLast('$').substringAfterLast('/')

    enum class Capitalize { ALL, FIRST, UNCAP_ALL }

    /** Replicates arete's NamingTools.toWords: camelCase/underscore split + capitalization. */
    fun toWords(raw: String, mode: Capitalize): String {
        val words = if (raw.contains('_')) raw.split('_') else splitCamel(raw)
        return when (mode) {
            Capitalize.ALL -> words.joinToString(" ") { it.replaceFirstChar { c -> c.uppercase() } }
            Capitalize.FIRST -> words.joinToString(" ") { it.replaceFirstChar { c -> c.lowercase() } }.replaceFirstChar { it.uppercase() }
            Capitalize.UNCAP_ALL -> words.joinToString(" ") { it.lowercase() }
        }
    }

    private fun splitCamel(s: String): List<String> {
        val out = mutableListOf<String>()
        var cur = StringBuilder()
        for (ch in s) {
            if (ch.isUpperCase() && cur.isNotEmpty()) {
                out.add(cur.toString()); cur = StringBuilder()
            }
            cur.append(ch)
        }
        if (cur.isNotEmpty()) out.add(cur.toString())
        return out
    }
}
