package com.github.mictaege.arete_gradle

import com.github.mictaege.arete.ExampleGrid
import com.github.mictaege.arete.Feature
import com.github.mictaege.arete.Given
import com.github.mictaege.arete.Narrative
import com.github.mictaege.arete.Ref
import com.github.mictaege.arete.Scenario
import com.github.mictaege.arete.Spec
import com.github.mictaege.arete.Step
import com.github.mictaege.arete.Then
import com.github.mictaege.arete.When
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.junit.platform.engine.TestDescriptor
import org.junit.platform.engine.TestExecutionResult
import org.junit.platform.engine.TestSource
import org.junit.platform.engine.TestTag
import org.junit.platform.engine.UniqueId
import org.junit.platform.engine.support.descriptor.AbstractTestDescriptor
import org.junit.platform.engine.support.descriptor.ClassSource
import org.junit.platform.engine.support.descriptor.MethodSource
import org.junit.platform.launcher.TestIdentifier
import java.io.File
import java.util.Optional

class MarkdownWriterTest {

    @Spec(desc = "Payment specification")
    @Ref(value = "PROJ-42", url = "https://tracker.example.com/browse/{0}")
    @Narrative(header = "Narrative:", value = ["Payments are processed nightly."], plantUml = ["@startuml\nactor User\n@enduml"])
    private class PaymentSpec

    @Feature(desc = "Pay by card")
    private class PayByCard

    @Scenario
    private class HappyPath

    @ExampleGrid(columns = ["method", "result"])
    private fun paymentMethods() {}

    @Step(order = 1)
    private fun setupStep() {}

    @Step(variant = ["A"], order = 2)
    private fun stepVariantA() {}

    @Step(variant = ["B"], order = 2)
    private fun stepVariantB() {}

    @Step(order = 3)
    private fun commonStep() {}

    @Step(order = 2)
    private fun disabledStep() {}

    private fun methodSource(name: String) =
        MethodSource.from(MarkdownWriterTest::class.java.getDeclaredMethod(name))

    private object ScopeA { class SameNameSpec }
    private object ScopeB { class SameNameSpec }

    @TempDir
    lateinit var tempDir: File

    private fun id(segment: String) = UniqueId.forEngine("arete").append("test", segment)

    private class FakeDescriptor(
        uniqueId: UniqueId,
        displayName: String,
        private val type: TestDescriptor.Type,
        source: TestSource?
    ) : AbstractTestDescriptor(uniqueId, displayName, source) {
        override fun getType() = type
    }

    private fun testId(
        segment: String,
        displayName: String,
        parentSegment: String?,
        type: TestDescriptor.Type,
        source: TestSource? = null
    ): TestIdentifier {
        val descriptor = FakeDescriptor(id(segment), displayName, type, source)
        parentSegment?.let {
            descriptor.setParent(FakeDescriptor(id(it), "parent", TestDescriptor.Type.CONTAINER, null))
        }
        return TestIdentifier.from(descriptor)
    }

    private fun specPlan(): Pair<SpecificationPlan, SpecificationStep> {
        val plan = SpecificationPlan()
        val spec = SpecificationStep(
            plan,
            testId("spec-1", "Payment Spec", null, TestDescriptor.Type.CONTAINER, ClassSource.from(PaymentSpec::class.java)),
            StepType.SPEC
        )
        plan.add(spec)
        val feature = SpecificationStep(
            plan,
            testId("feat-1", "Pay by card", "spec-1", TestDescriptor.Type.CONTAINER, ClassSource.from(PayByCard::class.java)),
            StepType.FEATURE
        )
        plan.add(feature)
        val scenario = SpecificationStep(
            plan,
            testId("scen-1", "Happy path", "feat-1", TestDescriptor.Type.CONTAINER, ClassSource.from(HappyPath::class.java)),
            StepType.SCENARIO
        )
        plan.add(scenario)
        plan.add(SpecificationStep(plan, testId("g-1", "the customer pays by card", "scen-1", TestDescriptor.Type.TEST), StepType.GIVEN))
        plan.add(SpecificationStep(plan, testId("w-1", "the payment is submitted", "scen-1", TestDescriptor.Type.TEST), StepType.WHEN))
        plan.add(SpecificationStep(plan, testId("t-1", "the payment succeeds", "scen-1", TestDescriptor.Type.TEST), StepType.THEN))
        return plan to spec
    }

    @Test
    fun leadingAndRendersAsAndKeyword() {
        val (plan, spec) = specPlan()
        plan.add(SpecificationStep(plan, testId("g-2", "And some offers in the shopping cart", "scen-1", TestDescriptor.Type.TEST), StepType.GIVEN))
        plan.add(SpecificationStep(plan, testId("w-2", "And check it out", "scen-1", TestDescriptor.Type.TEST), StepType.WHEN))

        val markdown = MarkdownWriter().render(spec)

        assertTrue(markdown.contains("- **Given** the customer pays by card"), markdown)
        assertTrue(markdown.contains("- **And** some offers in the shopping cart"), markdown)
        assertTrue(markdown.contains("- **And** check it out"), markdown)
        assertFalse(markdown.contains("**Given** And"), markdown)
        assertFalse(markdown.contains("**When** And"), markdown)
    }

    @Test
    fun rendersStructureNarrativeAndRefs() {
        val (_, spec) = specPlan()

        val markdown = MarkdownWriter().render(spec)

        assertTrue(markdown.contains("# Payment specification"), markdown)
        assertTrue(markdown.contains("Payment specification"), markdown)
        assertTrue(markdown.contains("## Pay by card"), markdown)
        assertTrue(markdown.contains("Pay by card"), markdown)
        assertTrue(markdown.contains("### Happy path"), markdown)
        assertTrue(markdown.contains("- **Given** the customer pays by card"), markdown)
        assertTrue(markdown.contains("- **When** the payment is submitted"), markdown)
        assertTrue(markdown.contains("- **Then** the payment succeeds"), markdown)
        assertTrue(markdown.contains("> Payments are processed nightly."), markdown)
        assertTrue(markdown.contains("```plantuml\n@startuml\nactor User\n@enduml\n```"), markdown)
        assertTrue(markdown.contains("Refs: [PROJ-42](https://tracker.example.com/browse/PROJ-42)"), markdown)
    }

    @Test
    fun exampleInstancesRenderWithoutLabelPrefix() {
        val (plan, spec) = specPlan()
        val container = SpecificationStep(
            plan,
            testId("ex-1", "Example: payment methods", "scen-1", TestDescriptor.Type.CONTAINER),
            StepType.EXAMPLE_CONTAINER
        )
        plan.add(container)
        plan.add(SpecificationStep(plan, testId("exi-1", "card | ok", "ex-1", TestDescriptor.Type.TEST), StepType.EXAMPLE_INSTANCE))
        plan.add(SpecificationStep(plan, testId("exi-2", "wire | ko", "ex-1", TestDescriptor.Type.TEST), StepType.EXAMPLE_INSTANCE))

        val markdown = MarkdownWriter().render(spec)

        assertTrue(markdown.contains("#### Example: payment methods"), markdown)
        assertTrue(markdown.contains("- card | ok"), markdown)
        assertTrue(markdown.contains("- wire | ko"), markdown)
        assertFalse(markdown.contains("Example instance"), markdown)
    }

    @Test
    fun exampleGridRendersAsMarkdownTableWithHeader() {
        val (plan, spec) = specPlan()
        val container = SpecificationStep(
            plan,
            testId("exg-1", "Example: payment methods", "scen-1", TestDescriptor.Type.CONTAINER, MethodSource.from(MarkdownWriterTest::class.java.getDeclaredMethod("paymentMethods"))),
            StepType.EXAMPLE_GRID_CONTAINER
        )
        plan.add(container)
        plan.add(SpecificationStep(plan, testId("exgi-1", "card | ok", "exg-1", TestDescriptor.Type.TEST), StepType.EXAMPLE_GRID_INSTANCE))
        plan.add(SpecificationStep(plan, testId("exgi-2", "| wire | ko |", "exg-1", TestDescriptor.Type.TEST), StepType.EXAMPLE_GRID_INSTANCE))

        val markdown = MarkdownWriter().render(spec)

        assertTrue(markdown.contains("| method | result |"), markdown)
        assertTrue(markdown.contains("| --- | --- |"), markdown)
        assertTrue(markdown.contains("| card | ok |"), markdown)
        assertTrue(markdown.contains("| wire | ko |"), markdown)
        assertFalse(markdown.contains("- card | ok"), markdown)
    }

    @Test
    fun executionResultsDoNotChangeOutput() {
        val (plan1, spec1) = specPlan()
        val (_, spec2) = specPlan()
        spec1.testResult = TestExecutionResult.failed(RuntimeException("boom"))
        spec2.testResult = TestExecutionResult.successful()

        val failedRender = MarkdownWriter().render(spec1)
        val passedRender = MarkdownWriter().render(spec2)

        assertEquals(passedRender, failedRender)
        assertFalse(failedRender.contains("boom"))
        assertFalse(failedRender.contains("[x]"))
        assertFalse(failedRender.contains("[+]"))
    }

    @Test
    fun writeSpecWritesOneFilePerSpecOnlyWhenDirConfigured() {
        val (_, spec) = specPlan()
        val docsDir = File(tempDir, "docs/specs")
        MarkdownWriter(docsDir).writeSpec(spec)
        val file = File(docsDir, "PaymentSpec-${spec.uniqueHash.takeLast(8)}.md")
        assertTrue(file.exists(), "expected ${file.absolutePath} to exist")
        assertTrue(file.readText().contains("# Payment specification"))

        MarkdownWriter().writeSpec(spec)
        assertEquals(1, tempDir.walkTopDown().filter { it.extension == "md" }.count())
    }

    @Test
    fun writeSpecSkipsWhitespaceOnlyChanges() {
        val (plan, spec) = specPlan()
        run {
            val writer = MarkdownWriter(File(tempDir, "docs/specs"))
            writer.writeSpec(spec)
            val file = File(tempDir, "docs/specs/PaymentSpec-${spec.uniqueHash.takeLast(8)}.md")
            val firstContent = file.readText()

            file.writeText(firstContent.replace("# Payment specification", "#  Payment   specification"))
            writer.writeSpec(spec)
            assertTrue(file.readText().contains("#  Payment   specification"), "whitespace-only change must not be written")

            plan.add(SpecificationStep(plan, testId("t-2", "the payment is refunded", "scen-1", TestDescriptor.Type.TEST), StepType.THEN))
            writer.writeSpec(spec)
            assertTrue(file.readText().contains("- **Then** the payment is refunded"), "structural change must be written")
        }
    }

    @Test
    fun sameNamedSpecClassesGetUniqueFiles() {
        run {
            val plan = SpecificationPlan()
            val writer = MarkdownWriter(File(tempDir, "docs/specs"))
            writer.writeSpec(SpecificationStep(plan, testId("s1", "Same Name Spec", null, TestDescriptor.Type.CONTAINER, ClassSource.from(ScopeA.SameNameSpec::class.java)), StepType.SPEC))
            writer.writeSpec(SpecificationStep(plan, testId("s2", "Same Name Spec", null, TestDescriptor.Type.CONTAINER, ClassSource.from(ScopeB.SameNameSpec::class.java)), StepType.SPEC))

            val files = File(tempDir, "docs/specs").listFiles { f -> f.extension == "md" }!!.toList()
            assertEquals(2, files.size)
            assertTrue(files.all { it.name.startsWith("SameNameSpec-") && it.name.endsWith(".md") }, files.toString())
        }
    }

    @Test
    fun finishPlanWritesMergedIndexAcrossRuns() {
        run {
            val docsDir = File(tempDir, "docs/specs")
            val (plan1, spec1) = specPlan()
            MarkdownWriter(docsDir, ":java-specs").finishPlan(plan1)

            val plan2 = SpecificationPlan()
            plan2.add(SpecificationStep(plan2, testId("s9", "Kotlin Spec", null, TestDescriptor.Type.CONTAINER, ClassSource.from(ScopeA.SameNameSpec::class.java)), StepType.SPEC))
            MarkdownWriter(docsDir, ":kotlin-specs").finishPlan(plan2)

            val index = File(tempDir, "docs/specs/index.md").readText()
            assertTrue(index.contains("# Specifications"), index)
            assertTrue(index.contains("## :java-specs"), index)
            assertTrue(index.contains("## :kotlin-specs"), index)
            assertTrue(index.indexOf("## :java-specs") < index.indexOf("## :kotlin-specs"), index)
            assertTrue(index.contains("- [Payment Spec](java-specs/PaymentSpec-${spec1.uniqueHash.takeLast(8)}.md)"), index)
            assertTrue(index.contains("- [Kotlin Spec](kotlin-specs/SameNameSpec-"), index)
            assertTrue(index.contains("### ${MarkdownWriterTest::class.java.`package`.name}"), index)
        }
    }

    @Test
    fun failedOrAbortedSpecsAreNotWritten() {
        run {
            val (plan, spec) = specPlan()
            val writer = MarkdownWriter(File(tempDir, "docs/specs"))
            fun setResult(result: TestExecutionResult) {
                spec.testResult = result
                spec.flatFilter { true }.forEach { it.testResult = result }
            }
            setResult(TestExecutionResult.failed(RuntimeException("flaky")))
            writer.writeSpec(spec)
            assertEquals(0, File(tempDir, "docs/specs").listFiles()?.size ?: 0, "failed spec must not be written")

            setResult(TestExecutionResult.aborted(RuntimeException("aborted")))
            writer.writeSpec(spec)
            assertEquals(0, File(tempDir, "docs/specs").listFiles()?.size ?: 0, "aborted spec must not be written")

            setResult(TestExecutionResult.successful())
            writer.writeSpec(spec)
            assertEquals(1, File(tempDir, "docs/specs").listFiles { f -> f.extension == "md" }!!.size, "successful spec must be written")
        }
    }

    @Test
    fun markdownWriterIsNotPartOfTheTestRunWriters() {
        assertTrue(SpecificationWriter.allWriter.none { it is MarkdownWriter })
    }

    private fun variableJourneyPlan(): Pair<SpecificationPlan, SpecificationStep> {
        val plan = SpecificationPlan()
        val spec = SpecificationStep(
            plan,
            testId("spec-v", "Variant Spec", null, TestDescriptor.Type.CONTAINER, ClassSource.from(PaymentSpec::class.java)),
            StepType.SPEC
        )
        plan.add(spec)
        val journey = SpecificationStep(
            plan,
            testId("journey-1", "Order Flow", "spec-v", TestDescriptor.Type.CONTAINER),
            StepType.JOURNEY
        )
        plan.add(journey)
        plan.add(SpecificationStep(plan, testId("var-b", "Variant: B", "journey-1", TestDescriptor.Type.CONTAINER), StepType.JOURNEY))
        plan.add(SpecificationStep(plan, testId("var-a", "Variant: A", "journey-1", TestDescriptor.Type.CONTAINER), StepType.JOURNEY))
        fun leaf(segment: String, display: String, parent: String, method: String): SpecificationStep {
            val step = SpecificationStep(
                plan,
                testId(segment, display, parent, TestDescriptor.Type.TEST, methodSource(method)),
                StepType.STEP
            )
            plan.add(step)
            return step
        }
        leaf("va-1", "Given setup", "var-a", "setupStep").testResult = TestExecutionResult.successful()
        leaf("va-2", "When step A", "var-a", "stepVariantA").testResult = TestExecutionResult.successful()
        leaf("va-3", "When step B", "var-a", "stepVariantB")
        leaf("va-4", "Then common", "var-a", "commonStep").testResult = TestExecutionResult.successful()
        leaf("vb-1", "Given setup", "var-b", "setupStep").testResult = TestExecutionResult.successful()
        leaf("vb-2", "When step B", "var-b", "stepVariantB").testResult = TestExecutionResult.successful()
        leaf("vb-3", "When step A", "var-b", "stepVariantA")
        return plan to spec
    }

    @Test
    fun variantSectionsRenderOnlyTheirOwnSteps() {
        val (_, spec) = variableJourneyPlan()

        val markdown = MarkdownWriter().render(spec)

        val sectionA = markdown.substringAfter("### Variant: A").substringBefore("### Variant: B")
        val sectionB = markdown.substringAfter("### Variant: B")
        assertTrue(sectionA.contains("When step A"), sectionA)
        assertFalse(sectionA.contains("When step B"), sectionA)
        assertTrue(sectionB.contains("When step B"), sectionB)
        assertFalse(sectionB.contains("When step A"), sectionB)
        assertTrue(sectionA.contains("Given setup") && sectionA.contains("Then common"), sectionA)
    }

    @Test
    fun hiddenStepsAreExcludedInScenariosToo() {
        val (plan, spec) = specPlan()
        plan.add(SpecificationStep(plan, testId("d-1", "the disabled step", "scen-1", TestDescriptor.Type.TEST, methodSource("disabledStep")), StepType.STEP))

        val markdown = MarkdownWriter().render(spec)

        assertFalse(markdown.contains("the disabled step"), markdown)
        assertTrue(markdown.contains("the payment succeeds"), markdown)
    }

    @Test
    fun agentsMdIsWrittenOnceAndNeverOverwritten() {
        val (plan, _) = specPlan()
        val writer = MarkdownWriter(File(tempDir, "docs/specs"))
        writer.finishPlan(plan)

        val agentsFile = File(tempDir, "docs/specs/AGENTS.md")
        assertTrue(agentsFile.exists(), "AGENTS.md must be created on first run")
        assertTrue(agentsFile.readText().contains("specs.json"), agentsFile.readText())

        agentsFile.writeText("# Custom user content\n")
        writer.finishPlan(plan)
        assertEquals("# Custom user content\n", agentsFile.readText(), "existing AGENTS.md must not be overwritten")
    }

    @Test
    fun childrenAreSortedByStepOrderAndVariantsByName() {
        val (_, spec) = variableJourneyPlan()

        val markdown = MarkdownWriter().render(spec)

        assertTrue(
            markdown.indexOf("### Variant: A") < markdown.indexOf("### Variant: B"),
            "variant sections must be ordered by name:\n$markdown"
        )
        val sectionA = markdown.substringAfter("### Variant: A").substringBefore("### Variant: B")
        assertTrue(
            sectionA.indexOf("Given setup") < sectionA.indexOf("When step A") &&
                sectionA.indexOf("When step A") < sectionA.indexOf("Then common"),
            "steps must be ordered by step order:\n$sectionA"
        )
    }

    private fun frontMatter(pkg: String, cls: String) = """
        ---
        id: hash-$cls
        module: :sample
        package: $pkg
        class: $cls
        tags: []
        refs: []
        seeAlso: []
        ---
        # $cls
    """.trimIndent() + "\n"

    private fun manifestEntry(path: String, pkg: String, cls: String) =
        """{"id": "hash-$cls", "path": "$path", "name": "$cls", "module": ":sample", "package": "$pkg", "class": "$cls", "tags": [], "refs": [], "seeAlso": []}"""

    @Test
    fun finishPlanDeletesOrphanedSpecFilesAndRebuildsManifestAndIndex() {
        val writer = MarkdownWriter(tempDir, ":sample")
        run {
            val moduleDir = File(tempDir, "sample").apply { mkdirs() }
            File(moduleDir, "AliveSpec-aaa.md").writeText(frontMatter("com.example", "AliveSpec"))
            File(moduleDir, "GoneSpec-bbb.md").writeText(frontMatter("com.example", "GoneSpec"))
            File(tempDir, "specs.json").writeText(
                "{\n  \"specs\": [\n    " + manifestEntry("sample/AliveSpec-aaa.md", "com.example", "AliveSpec") +
                    ",\n    " + manifestEntry("sample/GoneSpec-bbb.md", "com.example", "GoneSpec") + "\n  ]\n}\n"
            )

            val (plan, _) = specPlan()
            plan.discoveredSpecClassNames = setOf("com.example.AliveSpec", PaymentSpec::class.java.name)
            writer.finishPlan(plan)

            assertTrue(File(moduleDir, "AliveSpec-aaa.md").isFile)
            assertFalse(File(moduleDir, "GoneSpec-bbb.md").exists())
            val manifest = File(tempDir, "specs.json").readText()
            assertTrue(manifest.contains("AliveSpec"), manifest)
            assertFalse(manifest.contains("GoneSpec"), manifest)
            val index = File(tempDir, "index.md").readText()
            assertFalse(index.contains("GoneSpec"), index)
        }
    }

    @Test
    fun finishPlanWithoutDiscoveredClassesDeletesNothing() {
        val moduleDir = File(tempDir, "sample").apply { mkdirs() }
        File(moduleDir, "SomeSpec-ccc.md").writeText(frontMatter("com.example", "SomeSpec"))

        val (plan, _) = specPlan()
        MarkdownWriter(tempDir, ":sample").finishPlan(plan)

        assertTrue(File(moduleDir, "SomeSpec-ccc.md").isFile)
    }
}
