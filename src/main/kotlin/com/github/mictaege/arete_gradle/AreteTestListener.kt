package com.github.mictaege.arete_gradle

import com.github.mictaege.arete.*
import org.junit.platform.engine.TestExecutionResult
import org.junit.platform.engine.reporting.FileEntry
import org.junit.platform.engine.reporting.ReportEntry
import org.junit.platform.launcher.TestExecutionListener
import org.junit.platform.launcher.TestIdentifier
import org.junit.platform.launcher.TestPlan
import java.nio.file.Path

class AreteTestListener: TestExecutionListener {

    private val specPlan = SpecificationPlan()
    private var outputRoot: Path? = null

    override fun testPlanExecutionStarted(testPlan: TestPlan) {
        outputRoot = testPlan.outputDirectoryCreator.rootDirectory
    }

    override fun executionStarted(testId: TestIdentifier) {
        stepTypeFor(testId)?.let { specPlan.add(SpecificationStep(specPlan, testId, it)) }
    }

    override fun executionSkipped(testId: TestIdentifier, reason: String) {
        executionStarted(testId)
    }

    override fun executionFinished(testId: TestIdentifier, testResult: TestExecutionResult) {
        specPlan.addResult(testId, testResult)
    }

    override fun testPlanExecutionFinished(testPlan: TestPlan) {
        specPlan.discoveredSpecClassNames =
            runCatching { SpecDiscovery.discover().specClassNames }.getOrDefault(emptySet())
        specPlan.finishPlan()
    }

    override fun reportingEntryPublished(testIdentifier: TestIdentifier, entry: ReportEntry) {
        specPlan.addReportEntry(testIdentifier, entry)
    }

    override fun fileEntryPublished(testIdentifier: TestIdentifier, fileEntry: FileEntry) {
        val path = fileEntry.path
        val fileName = path.fileName.toString()
        when {
            fileName.startsWith("${ScreenshotTaker.SCREENSHOT_NAME_PREFIX}.") ->
                outputRoot?.let { specPlan.addScreenshot(testIdentifier.uniqueId, path, it) }
            fileName.startsWith("${StepContext.ATTACHMENT_NAME_PREFIX}.") ->
                specPlan.addAttachment(
                    testIdentifier.uniqueId,
                    fileName.removePrefix("${StepContext.ATTACHMENT_NAME_PREFIX}."),
                    path
                )
            fileName.startsWith("${NarrativeContext.ATTACHMENT_NAME_PREFIX}.") ->
                specPlan.addNarrativeAttachment(
                    testIdentifier.uniqueId,
                    fileName.removePrefix("${NarrativeContext.ATTACHMENT_NAME_PREFIX}."),
                    path
                )
        }
    }

}