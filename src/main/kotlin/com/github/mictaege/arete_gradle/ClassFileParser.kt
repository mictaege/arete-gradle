package com.github.mictaege.arete_gradle

import java.io.DataInputStream
import java.io.File

/**
 * Minimal `.class` file parser: extracts class name, superclass, interfaces, class annotations,
 * methods (with annotations) and inner-class entries WITHOUT loading or initializing the class.
 */
object ClassFileParser {

    data class Annotation(
        val type: String, // internal descriptor, e.g. "Lcom/github/mictaege/arete/Spec;"
        val values: Map<String, Any?> // element name -> value (String, Int, Long, enum const name, class descriptor, List)
    )

    data class MethodInfo(
        val name: String,
        val descriptor: String,
        val annotations: List<Annotation>
    )

    data class ClassInfo(
        val name: String, // binary name, e.g. com/foo/Outer$Inner
        val superName: String?,
        val interfaces: List<String>,
        val annotations: List<Annotation>,
        val methods: List<MethodInfo>,
        val innerClasses: List<String> // binary names of member classes (outer == this class)
    )

    private const val UNKNOWN = "<unknown>"

    fun parse(file: File): ClassInfo? = runCatching { parseOrThrow(file) }.getOrNull()

    fun parseOrThrow(file: File): ClassInfo = parse(DataInputStream(file.inputStream().buffered()))

    private fun parse(inp: DataInputStream): ClassInfo {
        check(inp.readInt() == 0xCAFEBABE.toInt()) { "not a class file" }
        inp.readUnsignedShort(); inp.readUnsignedShort() // minor, major
        val cp = arrayOfNulls<Any?>(inp.readUnsignedShort())
        var i = 1
        while (i < cp.size) {
            when (val tag = inp.readUnsignedByte()) {
                1 -> cp[i] = inp.readUTF()
                3 -> cp[i] = inp.readInt()
                4 -> cp[i] = java.lang.Float.intBitsToFloat(inp.readInt())
                5 -> { cp[i] = inp.readLong(); i++ }
                6 -> { cp[i] = java.lang.Double.longBitsToDouble(inp.readLong()); i++ }
                7, 8, 16, 19, 20 -> cp[i] = inp.readUnsignedShort()
                9, 10, 11, 12, 17, 18 -> { inp.readUnsignedShort(); inp.readUnsignedShort() }
                15 -> { inp.readUnsignedByte(); inp.readUnsignedShort() }
                else -> error("unknown cp tag $tag")
            }
            i++
        }
        inp.readUnsignedShort() // access flags
        fun cpClassName(idx: Int): String = cp[cp[idx] as Int] as String
        val thisName = cpClassName(inp.readUnsignedShort())
        val superIdx = inp.readUnsignedShort()
        val superName = if (superIdx == 0) null else cpClassName(superIdx)
        val interfaces = (0 until inp.readUnsignedShort()).map { cpClassName(inp.readUnsignedShort()) }
        // fields
        repeat(inp.readUnsignedShort()) {
            inp.readUnsignedShort(); inp.readUnsignedShort(); inp.readUnsignedShort()
            skipAttributes(inp, cp)
        }
        // methods
        val methods = (0 until inp.readUnsignedShort()).map {
            inp.readUnsignedShort()
            val name = cp[inp.readUnsignedShort()] as String
            val desc = cp[inp.readUnsignedShort()] as String
            val annotations = readAttributes(inp, cp).filterIsInstance<AnnotationsAttr>().flatMap { it.annotations }
            MethodInfo(name, desc, annotations)
        }
        // class attributes
        val classAnnotations = mutableListOf<Annotation>()
        val innerEntries = mutableListOf<Pair<String, String?>>()
        for (attr in readAttributes(inp, cp)) {
            when (attr) {
                is AnnotationsAttr -> classAnnotations.addAll(attr.annotations)
                is InnerClassesAttr -> innerEntries.addAll(attr.entries)
            }
        }
        val innerClasses = innerEntries.filter { it.second == thisName }.map { it.first }
        return ClassInfo(thisName, superName, interfaces, classAnnotations, methods, innerClasses)
    }

    private class AnnotationsAttr(val annotations: List<Annotation>)
    private class InnerClassesAttr(val entries: List<Pair<String, String?>>) // (inner, outer)

    private fun skipAttributes(inp: DataInputStream, cp: Array<Any?>) {
        repeat(inp.readUnsignedShort()) {
            inp.readUnsignedShort()
            val len = inp.readInt()
            inp.skipBytes(len)
        }
    }

    private fun readAttributes(inp: DataInputStream, cp: Array<Any?>): List<Any> {
        val result = mutableListOf<Any>()
        repeat(inp.readUnsignedShort()) {
            val name = cp[inp.readUnsignedShort()] as String
            val len = inp.readInt()
            when (name) {
                "RuntimeVisibleAnnotations", "RuntimeInvisibleAnnotations" ->
                    result.add(AnnotationsAttr(readAnnotations(inp, cp)))
                "InnerClasses" -> {
                    val entries = mutableListOf<Pair<String, String?>>()
                    repeat(inp.readUnsignedShort()) {
                        val innerIdx = inp.readUnsignedShort()
                        val outerIdx = inp.readUnsignedShort()
                        inp.readUnsignedShort() // inner name index
                        inp.readUnsignedShort() // access flags
                        if (innerIdx != 0) {
                            val inner = cp[cp[innerIdx] as Int] as String
                            val outer = if (outerIdx == 0) null else cp[cp[outerIdx] as Int] as String
                            entries.add(inner to outer)
                        }
                    }
                    result.add(InnerClassesAttr(entries))
                }
                else -> inp.skipBytes(len)
            }
        }
        return result
    }

    private fun readAnnotations(inp: DataInputStream, cp: Array<Any?>): List<Annotation> =
        (0 until inp.readUnsignedShort()).map { readAnnotation(inp, cp) }

    private fun readAnnotation(inp: DataInputStream, cp: Array<Any?>): Annotation {
        val type = cp[inp.readUnsignedShort()] as String
        val values = mutableMapOf<String, Any?>()
        repeat(inp.readUnsignedShort()) {
            val name = cp[inp.readUnsignedShort()] as String
            values[name] = readElementValue(inp, cp)
        }
        return Annotation(type, values)
    }

    private fun readElementValue(inp: DataInputStream, cp: Array<Any?>): Any? = when (val tag = inp.readUnsignedByte().toChar()) {
        'B', 'C', 'I', 'S', 'Z' -> (cp[inp.readUnsignedShort()] as Number).toInt()
        'J' -> (cp[inp.readUnsignedShort()] as Number).toLong()
        'F', 'D' -> (cp[inp.readUnsignedShort()] as Number).toDouble()
        's' -> cp[inp.readUnsignedShort()] as String
        'e' -> { inp.readUnsignedShort(); (cp[inp.readUnsignedShort()] as String) }
        'c' -> cp[inp.readUnsignedShort()] as String
        '@' -> readAnnotation(inp, cp)
        '[' -> (0 until inp.readUnsignedShort()).map { readElementValue(inp, cp) }
        else -> error("unknown element value tag $tag")
    }
}
