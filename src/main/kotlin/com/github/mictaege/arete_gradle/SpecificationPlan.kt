package com.github.mictaege.arete_gradle

import com.github.mictaege.arete.*
import org.junit.platform.engine.TestExecutionResult
import org.junit.platform.engine.TestExecutionResult.Status
import org.junit.platform.engine.reporting.ReportEntry
import org.junit.platform.launcher.TestIdentifier
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.nio.file.Path
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.SortedMap
import java.util.SortedSet

enum class StepType(val container: Boolean, val label: String) {
    SPEC(true, "Spec"),
    FEATURE(true, "Feature"),
    JOURNEY(true, "Journey"),
    STEP(false, "Step"),
    SCENARIO(true, "Scenario"),
    GIVEN(false, "Given"),
    WHEN(false, "When"),
    THEN(false, "Then"),
    DESCRIBE(true, "Description"),
    IT_SHOULD(false, "It should"),
    EXAMPLE_CONTAINER(true, "Example container"),
    EXAMPLE_INSTANCE(false, "Example instance"),
    EXAMPLE_GRID_CONTAINER(true, "Example grid container"),
    EXAMPLE_GRID_INSTANCE(false, "Example grid instance")
}

/** Maps a [TestIdentifier] to its [StepType], or null when it is not an arete node. */
internal fun stepTypeFor(testId: TestIdentifier): StepType? = when {
    testId.isAnnotated(Spec::class.java) -> StepType.SPEC
    testId.isAnnotated(Feature::class.java) -> StepType.FEATURE
    testId.isAnnotated(Journey::class.java) -> StepType.JOURNEY
    testId.isAnnotated(VariableJourney::class.java) -> StepType.JOURNEY
    testId.isAnnotated(Step::class.java) -> StepType.STEP
    testId.isAnnotated(Scenario::class.java) -> StepType.SCENARIO
    testId.isAnnotated(Given::class.java) -> StepType.GIVEN
    testId.isAnnotated(When::class.java) -> StepType.WHEN
    testId.isAnnotated(Then::class.java) -> StepType.THEN
    testId.isAnnotated(Describe::class.java) -> StepType.DESCRIBE
    testId.isAnnotated(ItShould::class.java) -> StepType.IT_SHOULD
    testId.isAnnotated(Examples::class.java) && testId.isContainer -> StepType.EXAMPLE_CONTAINER
    testId.isAnnotated(Examples::class.java) && !testId.isContainer -> StepType.EXAMPLE_INSTANCE
    testId.isAnnotated(ExampleGrid::class.java) && testId.isContainer -> StepType.EXAMPLE_GRID_CONTAINER
    testId.isAnnotated(ExampleGrid::class.java) && !testId.isContainer -> StepType.EXAMPLE_GRID_INSTANCE
    testId.isAnnotated(ExampleCsv::class.java) && testId.isContainer -> StepType.EXAMPLE_GRID_CONTAINER
    testId.isAnnotated(ExampleCsv::class.java) && !testId.isContainer -> StepType.EXAMPLE_GRID_INSTANCE
    else -> null
}

enum class ResultState(val sign: String) {
    FAILED("[x]"), ABORTED("[*]"), IGNORED("[/]"), HIDDEN("[#]"), SUCCESSFUL("[+]");

    val hidden: Boolean
        get() = this == ResultState.HIDDEN

    val isFailure: Boolean
        get() = this == FAILED || this == ABORTED
}

internal fun cumulate(states: Iterable<ResultState>, fallback: ResultState = ResultState.SUCCESSFUL): ResultState = when {
    states.any { it == ResultState.FAILED } -> ResultState.FAILED
    states.any { it == ResultState.ABORTED } -> ResultState.ABORTED
    states.any { it == ResultState.IGNORED } -> ResultState.IGNORED
    else -> fallback
}

abstract class SpecificationNode {
    val steps = mutableListOf<SpecificationStep>()

    abstract fun add(step: SpecificationStep): Boolean

    abstract fun addResult(testId: TestIdentifier, testResult: TestExecutionResult): Boolean

    fun isFirst(step: SpecificationStep): Boolean {
        return steps.firstOrNull() == step
    }

    fun findFirst(predicate: (SpecificationStep) -> Boolean): SpecificationStep? {
        var step: SpecificationStep? = null
        steps.forEach {
            if (step == null) {
                step = if (predicate.invoke(it)) {
                    it
                } else {
                    it.findFirst(predicate)
                }
            }
        }
        return step
    }

    fun flatFilter(predicate: (SpecificationStep) -> Boolean): List<SpecificationStep> {
        val flatSteps = mutableListOf<SpecificationStep>()
        steps.forEach {
            if (predicate.invoke(it)) {
                flatSteps.add(it)
            }
            flatSteps.addAll(it.flatFilter(predicate))
        }
        return flatSteps
    }


    fun anyMatch(predicate: (SpecificationStep) -> Boolean): Boolean {
        return findFirst(predicate) != null
    }

    abstract fun cumulatedState(): ResultState
}

data class DynamicAttachment(val name: String, val path: Path)

class SpecificationPlan(
    private val writers: List<SpecificationWriter> = SpecificationWriter.allWriter
): SpecificationNode() {
    /**
     * Binary names of all spec classes discovered on the classpath (unfiltered discovery).
     * Set before [finishPlan]; writers use it as the liveness set for garbage collection.
     * Empty means "unknown" — no garbage collection is performed in that case.
     */
    var discoveredSpecClassNames: Set<String> = emptySet()

    /**
     * True for discovery-only runs (generateMarkdownDocs): steps have no execution result, but
     * they must still render — they are documented as structure, not as hidden.
     */
    var dryRun: Boolean = false
    private val screenshotFiles = mutableMapOf<String, Path>()
    private val attachmentFiles = mutableMapOf<String, MutableList<DynamicAttachment>>()
    private val narrativeAttachmentFiles = mutableMapOf<String, MutableList<DynamicAttachment>>()
    var screenshotOutputRoot: Path? = null
        private set

    fun addScreenshot(uniqueId: String, path: Path, outputRoot: Path) {
        screenshotFiles[uniqueId] = path
        screenshotOutputRoot = outputRoot
    }

    fun screenshot(uniqueId: String): File? = screenshotFiles[uniqueId]?.toFile()

    fun removeScreenshot(uniqueId: String) {
        screenshotFiles.remove(uniqueId)
    }

    fun addAttachment(uniqueId: String, name: String, path: Path) {
        attachmentFiles.getOrPut(uniqueId) { mutableListOf() }.add(DynamicAttachment(name, path))
    }

    fun attachments(uniqueId: String): List<DynamicAttachment> = attachmentFiles[uniqueId]?.toList() ?: emptyList()

    fun removeAttachments(uniqueId: String) {
        attachmentFiles.remove(uniqueId)
    }

    fun addNarrativeAttachment(uniqueId: String, name: String, path: Path) {
        narrativeAttachmentFiles.getOrPut(uniqueId) { mutableListOf() }.add(DynamicAttachment(name, path))
    }

    fun narrativeAttachments(uniqueId: String): List<DynamicAttachment> = narrativeAttachmentFiles[uniqueId]?.toList() ?: emptyList()

    fun removeNarrativeAttachments(uniqueId: String) {
        narrativeAttachmentFiles.remove(uniqueId)
    }

    override fun add(step: SpecificationStep): Boolean {
        var hit = false
        steps.forEach { hit = hit || it.add(step) }
        if (!hit) {
            steps.add(step)
        }
        return hit
    }

    override fun addResult(testId: TestIdentifier, testResult: TestExecutionResult): Boolean {
        var hit = false
        steps.forEach { hit = hit || it.addResult(testId, testResult) }
        writeIfSpec(testId)
        return hit
    }

    fun addReportEntry(testId: TestIdentifier, entry: ReportEntry): Boolean {
        var hit = false
        steps.forEach { hit = hit || it.addReportEntry(testId, entry) }
        return hit
    }

    fun findStepByType(testClass: Class<*>) = findFirst { s -> s.testClass == testClass }
    fun findSpecByChild(child: SpecificationStep) = findFirst { s ->
        s.type == StepType.SPEC && s.findFirst { c -> c == child } != null
    }

    fun finishPlan() {
        writers.forEach { it.finishPlan(this)}
    }

    /** Writes every spec node through the registered writers (used by discovery-only runs). */
    fun writeSpecs() {
        steps.filter { it.type == StepType.SPEC }.forEach { s -> writers.forEach { it.writeSpec(s) } }
    }

    fun specsOrderedByPrio(): List<SpecificationStep> {
        return steps.filter { it.cumulatedState() != ResultState.SUCCESSFUL }
            .sortedWith(Comparator<SpecificationStep> { s1, s2 ->
                s1.cumulatedState().compareTo(s2.cumulatedState())
            }.then { s1, s2 ->
                s1.displayName.compareTo(s2.displayName)
            })
    }

    fun specsOrderedByName(): List<SpecificationStep> {
        return steps.sortedWith { s1, s2 -> s1.displayName.compareTo(s2.displayName) }
    }

    fun specsOrderedByHierarchy(): List<SpecificationStep> {
        return steps.sortedWith { s1, s2 -> s1.testClassName.compareTo(s2.testClassName) }
    }

    fun specsOrderedByTags(): List<SpecificationStep> {
        return steps.sortedWith { s1, s2 -> s1.allTestTags.toList().compareListOfTags(s2.allTestTags.toList()) }
    }

    fun specsOrderedByRefs(): List<SpecificationStep> {
        return steps.sortedWith { s1, s2 -> s1.allRefLinks.toList().compareListOfRefLinks(s2.allRefLinks.toList()) }
    }

    fun specSummaries(): PlanSummaries {
        return PlanSummaries(steps)
    }

    fun journeySummaries(): PlanSummaries {
        return PlanSummaries(flatFilter {
            it.type == StepType.JOURNEY &&
            it.steps.none { child -> child.type == StepType.JOURNEY }
        })
    }

    fun scenarioSummaries(): PlanSummaries {
        return PlanSummaries(flatFilter { it.type == StepType.SCENARIO })
    }

    fun descSummaries(): PlanSummaries {
        return PlanSummaries(flatFilter { it.type == StepType.DESCRIBE })
    }

    fun allTestTags(): SortedMap<StereoTypes, SortedSet<TestTag>> {
        return flatFilter { true }
            .filter { it.resultState != ResultState.HIDDEN }
            .flatMap { it.testTags.tags }
            .groupBy { it.stereoType }
            .mapValues { it.value.toSortedSet() }
            .toSortedMap()
    }

    fun allRefLinks(): List<RefLink> {
        return flatFilter { true }
            .filter { it.resultState != ResultState.HIDDEN }
            .flatMap { it.refLinks }
            .distinct()
            .sorted()
    }

    fun allRefLinkGroups(): List<RefGroup> {
        return groupRefLinks(allRefLinks())
    }

    private fun writeIfSpec(testId: TestIdentifier) {
        if (testId.isAnnotated(Spec::class.java)) {
            findFirst { it.uniqueId == testId.uniqueId }
                ?.apply { writers.forEach { it.writeSpec(this) } }
        }
    }

    override fun cumulatedState(): ResultState {
        return cumulate(flatFilter { true }.map { it.resultState })
    }

}

data class PlanSummaries(
    val overallCount:Int,
    val failedCount:Int,
    val abortedCount:Int,
    val ignoredCount:Int,
    val successCount:Int,
) {
    constructor(steps: List<SpecificationStep>) : this(
        steps.size,
        steps.filter { it.cumulatedState() == ResultState.FAILED }.size,
        steps.filter { it.cumulatedState() == ResultState.ABORTED }.size,
        steps.filter { it.cumulatedState() == ResultState.IGNORED }.size,
        steps.filter { it.cumulatedState() == ResultState.SUCCESSFUL }.size
    )
}

class SpecificationStep(
    val plan: SpecificationPlan,
    val testId: TestIdentifier,
    val type: StepType,
    var testResult: TestExecutionResult? = null
): SpecificationNode(), TestIdentifierNormalizer {
    val parentId: String = testId.parentId.orElse("")
    val uniqueId: String = testId.uniqueId
    val uniqueHash: String = normalize(testId)
    val displayName: String = testId.displayName
    val testClass: Class<*>? = testId.testClass()
    val testClassName: String = testId.testClass()?.canonicalName ?: ""
    val timeStamp: ZonedDateTime = ZonedDateTime.now()
    val timeStampLong: String = timeStamp.format(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.MEDIUM))
    val timeOnly: String = timeStamp.format(DateTimeFormatter.ofPattern("HH:mm:ss.SSS"))
    val isTestTemplate: Boolean = testId.isTestTemplate
    val hasNarrative: Boolean = !isTestTemplate && testId.isAnnotated(Narrative::class.java)
    val narrative: NarrativeSection? = testId.getAnnotation(Narrative::class.java)?.let { NarrativeSection(it) }
    val hasSeeAlsoRefs: Boolean = !isTestTemplate && (testId.isAnnotated(SeeAlsoDeclaration::class.java) || testId.isAnnotated(SeeAlso::class.java))
    val seeAlsoRefs: ReferenceTargets?
        get() {
            return if (testId.isAnnotated(SeeAlsoDeclaration::class.java)) {
                testId.getAnnotation(SeeAlsoDeclaration::class.java)?.let { ReferenceTargets(plan, it) }
            } else if (testId.isAnnotated(SeeAlso::class.java)) {
                testId.getAnnotation(SeeAlso::class.java)?.let { ReferenceTargets(plan, it) }
            } else {
                null
            }
        }
    val testTags: TestTags = TestTags(this)
    val allTestTags: SortedSet<TestTag>
        get() = (
                testTags.tags +
                        flatFilter { true }
                            .filter { it.resultState != ResultState.HIDDEN }
                            .flatMap { it.testTags.tags }
                ).toSortedSet()
    val refs: Refs = Refs(this)
    val refLinks: List<RefLink>
        get() = refs.links
    val hasRefLinks: Boolean
        get() = !isTestTemplate && refLinks.isNotEmpty()
    val allRefLinks: SortedSet<RefLink>
        get() = (
                refLinks +
                        flatFilter { true }
                            .filter { it.resultState != ResultState.HIDDEN }
                            .flatMap { it.refLinks }
                ).toSortedSet()
    val hiddenIfDisabled: Boolean
        get() = testId.isAnnotated(HiddenIfDisabled::class.java) || testId.isAnnotated(Step::class.java)
    val resultState: ResultState
        get() = when(testResult?.status) {
            Status.SUCCESSFUL -> ResultState.SUCCESSFUL
            Status.ABORTED -> ResultState.ABORTED
            Status.FAILED -> ResultState.FAILED
            null -> if (hiddenIfDisabled && !plan.dryRun) ResultState.HIDDEN else ResultState.IGNORED
        }
    val errorMsg: String
        get() = testResult?.throwable?.map { t -> t.localizedMessage }?.map { m -> m.trim() }?.orElse("") ?: ""
    val hasErrorMsg: Boolean
        get() = errorMsg.isNotEmpty()
    val stackTrace: String
        get() {
            return testResult?.throwable?.map { t ->
                val stringWriter = StringWriter()
                t.printStackTrace(PrintWriter(stringWriter))
                stringWriter.toString()
            }?.map { m -> m.trim() }?.orElse("") ?: ""
        }
    val screenshot: File?
        get() = plan.screenshot(uniqueId)
    val hasScreenshot: Boolean
        get() = screenshot != null
    val attachments: List<DynamicAttachment>
        get() = plan.attachments(uniqueId)
    val hasAttachments: Boolean
        get() = attachments.isNotEmpty()
    val narrativeAttachments: List<DynamicAttachment>
        get() = plan.narrativeAttachments(uniqueId)
    val hasNarrativeAttachments: Boolean
        get() = narrativeAttachments.isNotEmpty()
    val stdoutEntries = mutableListOf<String>()
    var history: List<HistoryEntry> = emptyList()
    val historyTimeStamp: String = historyTimeStamp(timeStamp)
    val hasHistory: Boolean
        get() = history.isNotEmpty()
    val showHistory: Boolean
        get() = !type.container && hasHistory && (
            cumulatedState() != ResultState.SUCCESSFUL || history.any { it.state != ResultState.SUCCESSFUL }
        )
    val stdout: String
        get() = stdoutEntries.joinToString("\n").trim()
    val hasStdout: Boolean
        get() = stdout.isNotEmpty()
    val stderrEntries = mutableListOf<String>()
    val stderr: String
        get() = stderrEntries.joinToString("\n").trim()
    val hasStderr: Boolean
        get() = stderr.isNotEmpty()

    override fun add(step: SpecificationStep): Boolean {
        return if (step.parentId == uniqueId) {
            steps.add(step)
        } else {
            var hit = false
            steps.forEach { hit = hit || it.add(step) }
            hit
        }
    }

    override fun addResult(testId: TestIdentifier, testResult: TestExecutionResult): Boolean {
        return if (this.testId.uniqueId == testId.uniqueId) {
            this.testResult = testResult
            true
        } else {
            var hit = false
            steps.forEach { hit = hit || it.addResult(testId, testResult) }
            hit
        }
    }

    fun addReportEntry(testId: TestIdentifier, entry: ReportEntry): Boolean {
        return if (this.testId.uniqueId == testId.uniqueId) {
            entry.keyValuePairs["stdout"]
                ?.takeIf { it.isNotBlank() }
                ?.let { stdoutEntries.add(it) }

            entry.keyValuePairs["stderr"]
                ?.takeIf { it.isNotBlank() }
                ?.let { stderrEntries.add(it) }

            true
        } else {
            var hit = false
            steps.forEach { hit = hit || it.addReportEntry(testId, entry) }
            hit
        }
    }

    override fun cumulatedState(): ResultState {
        return cumulate(flatFilter { true }.map { it.resultState }, resultState)
    }

    val gridColumns: Array<String>
        get() {
            if (testId.isAnnotated(ExampleGrid::class.java)) {
                return testId.getAnnotation(ExampleGrid::class.java)?.columns ?: arrayOf()
            } else if (testId.isAnnotated(ExampleCsv::class.java)) {
                return testId.getAnnotation(ExampleCsv::class.java)?.columns ?: arrayOf()
            }
            return arrayOf()

        }
    val gridHeader get() = "| ${gridColumns.joinToString(" | ")} |"
    val gridRowData: List<String>
        get() = displayName.split("|").map { it.trim() }.filter { it.isNotEmpty() }

}