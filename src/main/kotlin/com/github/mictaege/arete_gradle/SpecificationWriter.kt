package com.github.mictaege.arete_gradle

interface SpecificationWriter {

    fun writeSpec(step: SpecificationStep)
    fun finishPlan(plan: SpecificationPlan)

    companion object {
        val allWriter: List<SpecificationWriter> =
            buildWriters(System.getProperty(AretePlugin.MARKDOWN_DOCS_DIR_PROPERTY))

        fun buildWriters(markdownDocsDirProperty: String?): List<SpecificationWriter> = listOfNotNull(
            ConsoleWriter(),
            HtmlWriter(),
            if (markdownDocsDirProperty != null) MarkdownWriter() else null
        )
    }

}