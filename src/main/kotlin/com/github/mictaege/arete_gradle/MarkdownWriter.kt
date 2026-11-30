package com.github.mictaege.arete_gradle

import com.github.mictaege.arete.Describe
import com.github.mictaege.arete.ExampleCsv
import com.github.mictaege.arete.ExampleGrid
import com.github.mictaege.arete.Examples
import com.github.mictaege.arete.Feature
import com.github.mictaege.arete.Given
import com.github.mictaege.arete.ItShould
import com.github.mictaege.arete.Journey
import com.github.mictaege.arete.Scenario
import com.github.mictaege.arete.Spec
import com.github.mictaege.arete.Step
import com.github.mictaege.arete.Then
import com.github.mictaege.arete.When
import java.io.File

/**
 * Writes one Markdown file per [Spec]-annotated class as living documentation.
 *
 * The output contains structure only — names, descriptions, narratives, scenario steps and
 * reference links. Execution results, stdout/stderr, screenshots, attachments and history are
 * deliberately excluded, so a flaky test never changes the generated documentation.
 *
 * Active only when the plugin passed [AretePlugin.MARKDOWN_DOCS_DIR_PROPERTY]; otherwise every
 * method is a no-op.
 */
class MarkdownWriter : SpecificationWriter {

    private val docsDir: File? =
        System.getProperty(AretePlugin.MARKDOWN_DOCS_DIR_PROPERTY)?.takeIf { it.isNotBlank() }?.let(::File)

    private val module: String =
        System.getProperty(AretePlugin.MARKDOWN_DOCS_MODULE_PROPERTY)?.takeIf { it.isNotBlank() } ?: ""

    private val moduleDirName: String
        get() = module.removePrefix(":").replace(Regex("[^A-Za-z0-9._-]"), "_")

    private fun specDir(): File? {
        val dir = docsDir ?: return null
        return if (moduleDirName.isBlank()) dir else File(dir, moduleDirName)
    }

    override fun writeSpec(step: SpecificationStep) {
        if (step.type != StepType.SPEC) return
        if (step.cumulatedState().isFailure) return
        val dir = specDir() ?: return
        val file = File(dir, fileName(step))
        val content = render(step)
        if (file.exists() && file.readText().withoutWhitespace() == content.withoutWhitespace()) return
        dir.mkdirs()
        file.writeText(content)
    }

    private fun String.withoutWhitespace() = replace(Regex("\\s+"), "")

    override fun finishPlan(plan: SpecificationPlan) {
        val dir = docsDir ?: return
        val specs = plan.steps.filter { it.type == StepType.SPEC && !it.cumulatedState().isFailure }
        if (specs.isEmpty()) return
        val entries = specs.map {
            val file = fileName(it)
            IndexEntry(module, packageOf(it), classNameOf(it), it.displayName, if (moduleDirName.isBlank()) file else "$moduleDirName/$file")
        }
        writeIndex(dir, mergeEntries(readIndex(dir), entries))
    }

    private fun packageOf(step: SpecificationStep): String =
        step.testClass?.`package`?.name?.takeIf { it.isNotBlank() }
            ?: step.testClassName.removeSuffix(".${step.testClass?.simpleName ?: ""}").takeIf { it.isNotBlank() }
            ?: ""

    private fun classNameOf(step: SpecificationStep): String =
        step.testClass?.simpleName?.takeIf { it.isNotBlank() } ?: step.displayName

    private fun indexFile(dir: File) = File(dir, "index.md")

    private fun writeIndex(dir: File, entries: List<IndexEntry>) {
        val content = buildString {
            append("# Specifications\n")
            entries.groupBy { it.module }.toSortedMap().forEach { (module, moduleEntries) ->
                append("\n## ${module.ifBlank { "(default module)" }}\n")
                moduleEntries.groupBy { it.packageName }.toSortedMap().forEach { (pkg, pkgEntries) ->
                    append("\n### ${pkg.ifBlank { "(default package)" }}\n")
                    pkgEntries.sortedBy { it.className }.forEach { e ->
                        append("- [${e.displayName}](${e.fileName}) <!-- module=${e.module} package=${e.packageName} class=${e.className} -->\n")
                    }
                }
            }
        }
        val file = indexFile(dir)
        if (file.exists() && file.readText() == content) return
        dir.mkdirs()
        file.writeText(content)
    }

    private fun readIndex(dir: File): List<IndexEntry> {
        val file = indexFile(dir)
        if (!file.exists()) return emptyList()
        val lineRegex = Regex("""^- \[(.+?)]\((.+?)\) <!-- module=(.*?) package=(.*?) class=(.*?) -->$""")
        return file.readLines().mapNotNull { line ->
            lineRegex.matchEntire(line.trim())?.let {
                IndexEntry(it.groupValues[3], it.groupValues[4], it.groupValues[5], it.groupValues[1], it.groupValues[2])
            }
        }
    }

    private fun mergeEntries(existing: List<IndexEntry>, current: List<IndexEntry>): List<IndexEntry> =
        (existing.filter { e -> current.none { it.fileName == e.fileName } } + current)

    private data class IndexEntry(
        val module: String,
        val packageName: String,
        val className: String,
        val displayName: String,
        val fileName: String
    )

    private fun fileName(step: SpecificationStep): String {
        val base = step.testClass?.simpleName?.takeIf { it.isNotBlank() } ?: step.displayName
        val safe = base.replace(Regex("[^A-Za-z0-9._-]"), "_")
        return "$safe-${step.uniqueHash.takeLast(8)}.md"
    }

    internal fun render(spec: SpecificationStep): String {
        val out = StringBuilder()
        out.append("# ${spec.displayName}\n")
        desc(spec)?.let { out.append("\n$it\n") }
        renderRefs(out, spec)
        spec.narrative?.let { renderNarrative(out, it) }
        spec.steps.forEach { renderNode(out, it, 2) }
        return out.toString()
    }

    private fun renderNode(out: StringBuilder, step: SpecificationStep, depth: Int) {
        if (step.type.container) {
            val level = minOf(depth, 6)
            out.append("\n${"#".repeat(level)} ${step.displayName}\n")
            desc(step)?.let { out.append("\n$it\n") }
            renderRefs(out, step)
            if (step.type == StepType.EXAMPLE_GRID_CONTAINER) {
                renderGrid(out, step)
            } else {
                visibleChildren(step).forEach { renderNode(out, it, depth + 1) }
            }
        } else if (step.type == StepType.EXAMPLE_INSTANCE || step.type == StepType.EXAMPLE_GRID_INSTANCE) {
            out.append("- ${step.displayName}\n")
        } else {
            out.append("- **${step.type.label}** ${step.displayName}\n")
        }
    }

    private fun renderGrid(out: StringBuilder, step: SpecificationStep) {
        val columns = step.gridColumns
        val instances = step.steps.filter { !it.resultState.hidden }
        if (columns.isEmpty()) {
            instances.forEach { out.append("- ${it.displayName}\n") }
            return
        }
        out.append("\n| ${columns.joinToString(" | ")} |\n")
        out.append("| ${columns.joinToString(" | ") { "---" }} |\n")
        instances.forEach { instance ->
            out.append("| ${instance.gridRowData.joinToString(" | ")} |\n")
        }
    }

    private data class OrderKey(val parts: List<Int>) : Comparable<OrderKey> {
        override fun compareTo(other: OrderKey): Int {
            val len = minOf(parts.size, other.parts.size)
            for (i in 0 until len) {
                val c = parts[i].compareTo(other.parts[i])
                if (c != 0) return c
            }
            return parts.size.compareTo(other.parts.size)
        }
    }

    private val defaultOrderKey = OrderKey(listOf(Int.MAX_VALUE, Int.MAX_VALUE, 0))

    private fun visibleChildren(step: SpecificationStep): List<SpecificationStep> =
        step.steps.filter { !it.resultState.hidden }
            .sortedWith(compareBy<SpecificationStep> { orderKey(it) }
                .thenBy { if (orderKey(it) == defaultOrderKey) it.displayName else "" })

    private fun orderKey(step: SpecificationStep): OrderKey {
        val id = step.testId
        id.getAnnotation(Given::class.java)?.let { return OrderKey(listOf(it.seq, 1, maxOf(it.value, it.step))) }
        id.getAnnotation(When::class.java)?.let { return OrderKey(listOf(it.seq, 2, maxOf(it.value, it.step))) }
        id.getAnnotation(Then::class.java)?.let { return OrderKey(listOf(it.seq, 3, maxOf(it.value, it.step))) }
        id.getAnnotation(Step::class.java)?.let { return OrderKey(listOf(Int.MAX_VALUE, Int.MAX_VALUE, maxOf(it.value, it.order))) }
        id.getAnnotation(ItShould::class.java)?.let { return OrderKey(listOf(Int.MAX_VALUE, Int.MAX_VALUE, maxOf(it.value, it.order))) }
        id.getAnnotation(Feature::class.java)?.let { return OrderKey(listOf(Int.MAX_VALUE, Int.MAX_VALUE, maxOf(it.value, it.order))) }
        id.getAnnotation(Scenario::class.java)?.let { return OrderKey(listOf(Int.MAX_VALUE, Int.MAX_VALUE, maxOf(it.value, it.order))) }
        id.getAnnotation(Journey::class.java)?.let { return OrderKey(listOf(Int.MAX_VALUE, Int.MAX_VALUE, maxOf(it.value, it.order))) }
        id.getAnnotation(Describe::class.java)?.let { return OrderKey(listOf(Int.MAX_VALUE, Int.MAX_VALUE, maxOf(it.value, it.order))) }
        id.getAnnotation(Examples::class.java)?.let { return OrderKey(listOf(Int.MAX_VALUE, Int.MAX_VALUE, maxOf(it.value, it.order))) }
        id.getAnnotation(ExampleGrid::class.java)?.let { return OrderKey(listOf(Int.MAX_VALUE, Int.MAX_VALUE, maxOf(it.value, it.order))) }
        id.getAnnotation(ExampleCsv::class.java)?.let { return OrderKey(listOf(Int.MAX_VALUE, Int.MAX_VALUE, maxOf(it.value, it.order))) }
        return defaultOrderKey
    }

    private fun renderNarrative(out: StringBuilder, narrative: NarrativeSection) {
        out.append("\n> ${narrative.header}\n")
        narrative.lines.forEach { out.append("> $it\n") }
        narrative.diagrams.forEach {
            out.append("\n```plantuml\n${it.diagramSrc}\n```\n")
        }
    }

    private fun renderRefs(out: StringBuilder, step: SpecificationStep) {
        if (!step.hasRefLinks) return
        val links = step.refLinks.sorted().joinToString(", ") { r ->
            if (r.hasUrl) "[${r.value}](${r.url})" else r.value
        }
        out.append("\nRefs: $links\n")
    }

    private fun desc(step: SpecificationStep): String? = when (step.type) {
        StepType.SPEC -> step.testId.getAnnotation(Spec::class.java)?.desc
        StepType.FEATURE -> step.testId.getAnnotation(Feature::class.java)?.desc
        StepType.JOURNEY -> step.testId.getAnnotation(Journey::class.java)?.desc
        StepType.SCENARIO -> step.testId.getAnnotation(Scenario::class.java)?.desc
        StepType.DESCRIBE -> step.testId.getAnnotation(Describe::class.java)?.desc
        else -> null
    }?.takeIf { it.isNotBlank() }

}
