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
 * Writes one Markdown file per [Spec]-annotated class as living documentation. Used only by the
 * `generateMarkdownDocs` task — Markdown is never written during test execution.
 *
 * The output contains structure only — names, descriptions, narratives, scenario steps and
 * reference links. Execution results, stdout/stderr, screenshots, attachments and history are
 * deliberately excluded, so a flaky test never changes the generated documentation.
 */
class MarkdownWriter(
    private val docsDir: File? = null,
    private val module: String = ""
) : SpecificationWriter {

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
        gcOrphanedSpecFiles(plan)
        val specs = plan.steps.filter { it.type == StepType.SPEC && !it.cumulatedState().isFailure }
        if (specs.isEmpty()) return
        val entries = specs.map {
            val file = fileName(it)
            IndexEntry(module, packageOf(it), classNameOf(it), it.displayName, if (moduleDirName.isBlank()) file else "$moduleDirName/$file")
        }
        writeIndex(dir, mergeEntries(dir, readIndex(dir), entries, plan))
        writeManifest(dir, specs, plan)
        writeAgentsEntry(dir)
    }

    /**
     * Deletes generated spec files in the current module's docs subfolder whose spec class was
     * not discovered on the classpath (renamed/deleted classes). Liveness comes from unfiltered
     * discovery, so `--tests`-filtered runs never delete other specs' files. Without a discovered
     * set, nothing is deleted.
     */
    private fun gcOrphanedSpecFiles(plan: SpecificationPlan) {
        val alive = plan.discoveredSpecClassNames
        if (alive.isEmpty()) return
        val dir = specDir() ?: return
        if (!dir.isDirectory) return
        dir.listFiles { f -> f.isFile && f.extension == "md" && f.name != "index.md" && f.name != "AGENTS.md" }
            ?.forEach { file ->
                val frontMatter = file.readText().takeIf { it.startsWith("---\n") }
                    ?.substringAfter("---\n")?.substringBefore("\n---") ?: return@forEach
                val pkg = Regex("^package:\\s*(.*)$", RegexOption.MULTILINE).find(frontMatter)?.groupValues?.get(1)?.trim().orEmpty()
                val cls = Regex("^class:\\s*(.*)$", RegexOption.MULTILINE).find(frontMatter)?.groupValues?.get(1)?.trim().orEmpty()
                if (cls.isBlank()) return@forEach
                val fqn = if (pkg.isBlank()) cls else "$pkg.$cls"
                val isAlive = alive.any {
                    it == fqn ||
                        (it.substringAfterLast('.') == cls && it.substringBeforeLast('.') == pkg) ||
                        (it.substringAfterLast('$') == cls && it.substringBeforeLast('$').substringAfterLast('.') == pkg)
                }
                if (!isAlive) file.delete()
            }
    }

    private fun SpecificationStep.fileNameOf(): String =
        if (moduleDirName.isBlank()) fileName(this) else "$moduleDirName/${fileName(this)}"

    private fun writeManifest(dir: File, specs: List<SpecificationStep>, plan: SpecificationPlan) {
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
        val previous = if (plan.discoveredSpecClassNames.isEmpty()) {
            readManifest(dir)
        } else {
            val alive = plan.discoveredSpecClassNames
            readManifest(dir).filter {
                File(dir, it.path).isFile && (it.module != module || alive.any { a -> a.substringAfterLast('.') == it.className })
            }
        }
        val merged = (previous + current).distinctBy { it.id }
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
        if (file.exists()) return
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

    private fun mergeEntries(
        dir: File,
        existing: List<IndexEntry>,
        current: List<IndexEntry>,
        plan: SpecificationPlan
    ): List<IndexEntry> {
        val keep = existing.filter { e ->
            val alive = plan.discoveredSpecClassNames
            current.none { it.fileName == e.fileName } &&
                (alive.isEmpty() || (File(dir, e.fileName).isFile && (e.module != module || alive.any { a -> a.substringAfterLast('.') == e.className })))
        }
        return keep + current
    }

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
        out.append("# ${heading(spec)}${anchor(spec)}\n")
        renderToc(out, spec)
        renderTags(out, spec)
        renderSeeAlso(out, spec)
        renderRefs(out, spec)
        spec.narrative?.let { renderNarrative(out, it) }
        visibleChildren(spec).forEach { renderNode(out, it, 2) }
        return out.toString()
    }

    private fun renderNode(out: StringBuilder, step: SpecificationStep, depth: Int) {
        if (step.type.container) {
            val body = StringBuilder()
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
            out.append("\n${"#".repeat(level)} ${heading(step)}${anchor(step)}\n")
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
            .sortedWith(compareBy<SpecificationStep> { orderKey(it) }.thenBy { it.displayName })

    private fun renderToc(out: StringBuilder, spec: SpecificationStep) {
        val sections = sectionsOf(spec)
        if (sections.size < 2) return
        out.append("\n## Contents\n")
        sections.forEach { out.append("- [${heading(it)}](#${it.uniqueHash})\n") }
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
                .thenBy { it.displayName })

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

    /**
     * The bold step keyword plus text. The keyword is not repeated when the text already starts
     * with it, and a leading "And" renders as its own keyword (`**And** ...`).
     */
    private fun stepKeyword(step: SpecificationStep): String {
        val label = step.type.label
        val text = step.displayName
        val andBody = if (text.length > 3 && text.take(3).equals("And", ignoreCase = true) && text[3].isWhitespace()) {
            text.substring(3).trimStart()
        } else {
            null
        }
        val body = andBody ?: if (text.take(label.length).equals(label, ignoreCase = true)) {
            text.substring(label.length).trimStart()
        } else {
            text
        }
        return "**${if (andBody != null) "And" else label}** $body"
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

    /** Heading text: an explicit annotation desc overrides the implicit display name. */
    private fun heading(step: SpecificationStep): String = desc(step) ?: step.displayName

    private fun desc(step: SpecificationStep): String? = when (step.type) {
        StepType.SPEC -> step.testId.getAnnotation(Spec::class.java)?.desc
        StepType.FEATURE -> step.testId.getAnnotation(Feature::class.java)?.desc
        StepType.JOURNEY -> step.testId.getAnnotation(Journey::class.java)?.desc
        StepType.SCENARIO -> step.testId.getAnnotation(Scenario::class.java)?.desc
        StepType.DESCRIBE -> step.testId.getAnnotation(Describe::class.java)?.desc
        else -> null
    }?.takeIf { it.isNotBlank() }

}
