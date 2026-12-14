package com.github.mictaege.arete_gradle

import com.github.mictaege.arete.ExampleSource
import com.github.mictaege.arete.Examples
import com.github.mictaege.arete.Spec
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

@Spec
class SpecDiscoverySampleSpecA {
    @org.junit.jupiter.api.Test
    fun dummy() {}
}

@Spec
class SpecDiscoverySampleSpecB {

    @Examples(pattern = "{0}", srcMethod = "exampleSource")
    fun examplesTemplate() {}

    fun exampleSource(source: ExampleSource) {
        source.example(source.given("alpha"), source.then("alpha-ok"))
        source.example(source.given("beta"), source.then("beta-ok"))
    }
}

@Spec
class CsvHostSpec {
    @com.github.mictaege.arete.ExampleCsv(
        columns = ["a", "b"], delimiter = '|',
        csvResourcePath = "com/github/mictaege/arete_gradle/testdata.csv"
    )
    fun csvExamples() {}
}

class SpecDiscoveryTest {

    @Test
    fun discoversAllSpecClassesWithoutExecutionFilter() {
        val result = SpecDiscovery.discover()
        assertTrue(
            SpecDiscoverySampleSpecA::class.java.name in result.specClassNames,
            "spec class A must be discovered even though no test filter selected it: ${result.specClassNames}"
        )
        assertTrue(
            SpecDiscoverySampleSpecB::class.java.name in result.specClassNames,
            "spec class B must be discovered even though no test filter selected it: ${result.specClassNames}"
        )
    }

    @Test
    fun enumeratesExampleRowsWithoutExecutingTestBodies() {
        val result = SpecDiscovery.discover()
        val rows = result.templateRows.entries.first { it.key.contains("SpecDiscoverySampleSpecB") }.value
        assertEquals(2, rows.size, "both example rows should be enumerated: $rows")
        assertTrue(rows.any { it.contains("alpha") } && rows.any { it.contains("beta") }, rows.toString())
    }

    @Test
    fun enumeratesCsvExampleRowsFromResource() {
        val result = SpecDiscovery.discover()
        val rows = result.templateRows.entries.first { it.key.contains("CsvHostSpec") }.value
        assertEquals(3, rows.size, "csv rows: $rows")
    }
}
