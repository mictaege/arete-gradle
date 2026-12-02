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
        writeManifest(dir, specs)
        writeAgentsEntry(dir)
    }

    private fun SpecificationStep.fileNameOf(): String =
        if (moduleDirName.isBlank()) fileName(this) else "$moduleDirName/${fileName(this)}"

    private fun writeManifest(dir: File, specs: List<SpecificationStep>) {
        val current = specs.map { spec ->
            ManifestEntry(
                id = spec.uniqueHash,
                path = spec.fileNameOf(),
                displayName = spec.displayName,
                module = module,
                packageName = packageOf(spec),
                className = classNameOf(spec),
                tags = spec.allTestTags.map { it.tagName },
                refs = spec.allRefLinks.map { it.label }.filter { it.isNotBlank() },
                seeAlso = spec.flatFilter { !it.resultState.hidden }
                    .filter { it.hasSeeAlsoRefs }
                    .flatMap { it.seeAlsoRefs?.refs.orEmpty() }
                    .filter { it.className.isNotBlank() }
                    .distinctBy { it.className }
                    .map { it.className },
            )
        }
        val merged = (readManifest(dir) + current).distinctBy { it.id }
        val content = buildString {
            append("{\n  \"specs\": [\n")
            merged.forEachIndexed { i, e ->
                append("    {")
                append("\"id\": ${json(e.id)}, \"path\": ${json(e.path)}, \"name\": ${json(e.displayName)}, \"module\": ${json(e.module)}, ")
                append("\"package\": ${json(e.packageName)}, \"class\": ${json(e.className)}, ")
                append("\"tags\": [${e.tags.joinToString(", ") { json(it) }}], ")
                append("\"refs\": [${e.refs.joinToString(", ") { json(it) }}], ")
                append("\"seeAlso\": [${e.seeAlso.joinToString(", ") { json(it) }}]")
                append("}" + if (i < merged.size - 1) ",\n" else "\n")
            }
            append("  ]\n}\n")
        }
        val file = File(dir, "specs.json")
        if (file.exists() && file.readText() == content) return
        dir.mkdirs()
        file.writeText(content)
    }

    private fun readManifest(dir: File): List<ManifestEntry> {
        val file = File(dir, "specs.json")
        if (!file.exists()) return emptyList()
        val entryRegex = Regex("""\{[^{}]*"id":\s*"((?:[^"\\]|\\.)*)"[^{}]*\}""")
        val stringList = { json: String, key: String ->
            Regex("\"$key\":\\s*\\[([^]]*)]").find(json)?.groupValues?.get(1)
                ?.split(",")?.map { it.trim().trim('"').replace("\\\"", "\"") }.orEmpty()
        }
        return entryRegex.findAll(file.readText()).mapNotNull { m ->
            val json = m.value
            fun str(key: String) = Regex("\"$key\":\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").find(json)?.groupValues?.get(1)?.replace("\\\"", "\"") ?: ""
            ManifestEntry(
                id = str("id"), path = str("path"), displayName = str("name"), module = str("module"),
                packageName = str("package"), className = str("class"),
                tags = stringList(json, "tags"), refs = stringList(json, "refs"), seeAlso = stringList(json, "seeAlso"),
            )
        }.toList()
    }

    private fun json(value: String): String =
        "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""

    private data class ManifestEntry(
        val id: String,
        val path: String,
        val displayName: String,
        val module: String,
        val packageName: String,
        val className: String,
        val tags: List<String>,
        val refs: List<String>,
        val seeAlso: List<String>,
    )

    private fun writeAgentsEntry(dir: File) {
        val content = """
            # Specification Documentation

            This directory contains the living Markdown documentation generated from the arete specs.

            - One Markdown file per `@Spec` class, grouped in a one-level subfolder per module.
            - Each spec file starts with a `---`-delimited YAML front-matter block with the keys
              `id`, `module`, `package`, `class`, `tags`, `refs` and `seeAlso`.
            - `specs.json` is the machine-readable manifest listing every generated spec file with
              its metadata and path.
            - `index.md` links all spec files grouped by module, package and class.

            ## What this documentation is — and is not

            The living Markdown documentation is a summary of the acceptance tests that prove the
            expected behavior of the system under test. It may explain the core concepts and
            requirements of the system, but it does not go into implementation details. It can
            differ from the actual implementation when behavioral changes were not kept in sync, so
            treat it as an entry point and context provider — not as the single source of truth.

        """.trimIndent() + "\n"
        val file = File(dir, "AGENTS.md")
        if (file.exists() && file.readText() == content) return
        dir.mkdirs()
        file.writeText(content)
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
                        append("- [${e.displayName}](${e.fileName})\n")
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
        val manifest = File(dir, "specs.json")
        if (manifest.exists()) {
            return readManifest(dir).map {
                IndexEntry(it.module, it.packageName, it.className, it.displayName, it.path)
            }
        }
        val file = indexFile(dir)
        if (!file.exists()) return emptyList()
        val lineRegex = Regex("""^- \[(.+?)]\((.+?)\)(?: <!-- module=(.*?) package=(.*?) class=(.*?) -->)?$""")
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
        out.append(frontMatter(spec))
        out.append("# ${spec.displayName}${anchor(spec)}\n")
        renderToc(out, spec)
        desc(spec)?.let { out.append("\n$it\n") }
        renderTags(out, spec)
        renderSeeAlso(out, spec)
        renderRefs(out, spec)
        spec.narrative?.let { renderNarrative(out, it) }
        spec.steps.forEach { renderNode(out, it, 2) }
        return out.toString()
    }

    private fun renderNode(out: StringBuilder, step: SpecificationStep, depth: Int) {
        if (step.type.container) {
            val body = StringBuilder()
            desc(step)?.let { body.append("\n$it\n") }
            renderTags(body, step)
            renderSeeAlso(body, step)
            renderRefs(body, step)
            if (step.type == StepType.EXAMPLE_GRID_CONTAINER) {
                renderGrid(body, step)
            } else {
                visibleChildren(step).forEach { renderNode(body, it, depth + 1) }
            }
            if (body.isBlank()) return
            val level = minOf(depth, 6)
            out.append("\n${"#".repeat(level)} ${step.displayName}${anchor(step)}\n")
            out.append(body)
        } else if (step.type == StepType.EXAMPLE_INSTANCE || step.type == StepType.EXAMPLE_GRID_INSTANCE) {
            out.append("- ${step.displayName}\n")
        } else {
            val refs = if (step.hasRefLinks) " — Refs: ${refList(step)}" else ""
            out.append("- ${stepKeyword(step)}$refs\n")
        }
    }

    /** Explicit stable anchor for spec/feature/scenario headings, derived from the unique id. */
    private fun anchor(step: SpecificationStep): String =
        when (step.type) {
            StepType.SPEC, StepType.FEATURE, StepType.SCENARIO -> " <a id=\"${step.uniqueHash}\"></a>"
            else -> ""
        }

    private fun renderTags(out: StringBuilder, step: SpecificationStep) {
        val tags = step.testTags.tags.map { it.tagName }
        if (tags.isEmpty()) return
        out.append("\nTags: ${tags.joinToString(", ")}\n")
    }

    private fun renderSeeAlso(out: StringBuilder, step: SpecificationStep) {
        val refs = step.seeAlsoRefs?.refs ?: return
        if (refs.isEmpty()) return
        out.append("\nSee also: ${refs.joinToString(", ") { seeAlsoText(it) }}\n")
    }

    private fun seeAlsoText(target: ReferenceTarget): String {
        val specTarget = target.target
        val linkable = specTarget != null && specTarget.type == StepType.SPEC && !specTarget.cumulatedState().isFailure
        return if (linkable) {
            "[${specTarget.displayName.ifBlank { target.className.substringAfterLast('.') }}](./${fileName(specTarget)})"
        } else {
            "`${target.className.substringAfterLast('.')}`"
        }
    }

    /** GitHub-style slug of a heading text, used for table-of-contents anchor links. */
    private fun slug(text: String): String =
        text.lowercase()
            .replace(Regex("[^\\p{L}\\p{N}\\-_ ]"), "")
            .trim()
            .replace(Regex("\\s+"), "-")

    private fun hasContent(step: SpecificationStep): Boolean {
        if (step.type.container) {
            if (desc(step) != null || step.hasRefLinks || step.testTags.tags.isNotEmpty() || step.hasSeeAlsoRefs) return true
            if (step.type == StepType.EXAMPLE_GRID_CONTAINER) return step.gridColumns.isNotEmpty() || step.steps.any { !it.resultState.hidden }
            return visibleChildren(step).any { hasContent(it) }
        }
        return true
    }

    private fun sectionsOf(spec: SpecificationStep): List<SpecificationStep> =
        spec.flatFilter { !it.resultState.hidden }
            .filter { (it.type == StepType.FEATURE || it.type == StepType.SCENARIO) && hasContent(it) }

    private fun renderToc(out: StringBuilder, spec: SpecificationStep) {
        val sections = sectionsOf(spec)
        if (sections.size < 2) return
        out.append("\n## Contents\n")
        sections.forEach { out.append("- [${it.displayName}](#${slug(it.displayName)})\n") }
    }

    private fun frontMatter(spec: SpecificationStep): String {
        val tags = spec.allTestTags.map { it.tagName }
        val refs = spec.allRefLinks.map { it.label }.filter { it.isNotBlank() }
        val seeAlso = spec.flatFilter { !it.resultState.hidden }
            .filter { it.hasSeeAlsoRefs }
            .flatMap { it.seeAlsoRefs?.refs.orEmpty() }
            .filter { it.className.isNotBlank() }
            .distinctBy { it.className }
            .map { it.className }
        return buildString {
            append("---\n")
            append("id: ${spec.uniqueHash}\n")
            append("module: ${module.ifBlank { "default" }}\n")
            append("package: ${packageOf(spec)}\n")
            append("class: ${classNameOf(spec)}\n")
            append("tags: [${tags.joinToString(", ")}]\n")
            append("refs: [${refs.joinToString(", ")}]\n")
            append("seeAlso: [${seeAlso.joinToString(", ")}]\n")
            append("---\n")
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

    /** The bold step keyword plus text; the keyword is not repeated when the text already starts with it. */
    private fun stepKeyword(step: SpecificationStep): String {
        val label = step.type.label
        val text = step.displayName
        val body = if (text.take(label.length).equals(label, ignoreCase = true)) {
            text.substring(label.length).trimStart()
        } else {
            text
        }
        return "**$label** $body"
    }

    private fun renderNarrative(out: StringBuilder, narrative: NarrativeSection) {
        out.append("\n> ${narrative.header.cleanNarrativeLine()}\n")
        narrative.lines.flatMap { it.split('\n') }.forEach { out.append("> ${it.cleanNarrativeLine()}\n") }
        narrative.diagrams.forEach {
            out.append("\n```plantuml\n${it.diagramSrc}\n```\n")
        }
    }

    /** Strips nested blockquote markers and leading bullet dashes from a narrative line. */
    private fun String.cleanNarrativeLine(): String =
        trim().replace(Regex("^>+\\s*"), "").replace(Regex("^-\\s+"), "")

    private fun renderRefs(out: StringBuilder, step: SpecificationStep) {
        if (!step.hasRefLinks) return
        out.append("\nRefs: ${refList(step)}\n")
    }

    private fun refList(step: SpecificationStep): String =
        step.refLinks.sorted().joinToString(", ") { r ->
            if (r.hasUrl) "[${r.label}](${r.url})" else r.label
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
