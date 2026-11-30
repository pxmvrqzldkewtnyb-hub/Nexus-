package com.nexus.desktop.codestudio

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation

enum class CodeLanguage(
    val displayName: String,
    val extensions: List<String>,
    val supportsLocalSandboxEval: Boolean = false,
    val supportsLocalCompile: Boolean = false,
    val executionNote: String
) {
    PYTHON("Python", listOf("py"), false, false, "Syntax + editing built-in. Local CPython not bundled; configure Remote Runner URL in Settings for execution."),
    JAVASCRIPT("JavaScript", listOf("js", "mjs"), false, false, "Syntax + editing built-in. Node/V8 runtime not bundled; optional Remote Runner supported."),
    TYPESCRIPT("TypeScript", listOf("ts", "tsx"), false, false, "Syntax + editing built-in. tsc compiler requires external/remote runner."),
    HTML("HTML", listOf("html", "htm"), true, false, "Syntax + editing + local DOM outline/tag validation built-in."),
    CSS("CSS", listOf("css", "scss"), false, false, "Syntax + editing built-in."),
    JAVA("Java", listOf("java"), false, false, "Syntax + editing built-in. javac/JVM requires external/remote runner."),
    KOTLIN("Kotlin", listOf("kt", "kts"), false, false, "Syntax + editing built-in. kotlinc compiler requires external/remote runner."),
    C("C", listOf("c", "h"), false, false, "Syntax + editing built-in. gcc/clang compiler requires external/remote runner."),
    CPP("C++", listOf("cpp", "hpp", "cc"), false, false, "Syntax + editing built-in. g++/clang++ compiler requires external/remote runner."),
    CSHARP("C#", listOf("cs"), false, false, "Syntax + editing built-in. dotnet SDK requires external/remote runner."),
    RUST("Rust", listOf("rs"), false, false, "Syntax + editing built-in. rustc/cargo requires external/remote runner."),
    GO("Go", listOf("go"), false, false, "Syntax + editing built-in. go toolchain requires external/remote runner."),
    PHP("PHP", listOf("php"), false, false, "Syntax + editing built-in. PHP runtime requires external/remote runner."),
    RUBY("Ruby", listOf("rb"), false, false, "Syntax + editing built-in. Ruby runtime requires external/remote runner."),
    SWIFT("Swift", listOf("swift"), false, false, "Syntax + editing built-in. swiftc requires external/remote runner."),
    DART("Dart", listOf("dart"), false, false, "Syntax + editing built-in. dart VM requires external/remote runner."),
    LUA("Lua", listOf("lua"), false, false, "Syntax + editing built-in. Lua VM requires external/remote runner."),
    SQL("SQL", listOf("sql"), false, false, "Syntax + editing built-in. Database engine requires external/remote runner."),
    JSON("JSON", listOf("json"), true, false, "Syntax + editing + local JSON parser & formatter built-in."),
    XML("XML", listOf("xml", "svg"), true, false, "Syntax + editing + local XML tag balance validation built-in."),
    YAML("YAML", listOf("yaml", "yml"), false, false, "Syntax + editing built-in."),
    BASH("Bash", listOf("sh", "bash"), true, false, "Syntax + editing + NEXUS safe shell subset execution built-in."),
    POWERSHELL("PowerShell", listOf("ps1"), false, false, "Syntax + editing built-in. pwsh requires external/remote runner."),
    ASSEMBLY("Assembly", listOf("asm", "s"), false, false, "Syntax + editing built-in. Assembler (nasm/as) requires external/remote runner."),
    MARKDOWN("Markdown", listOf("md"), true, false, "Syntax + editing + heading/outline preview built-in."),
    PLAIN_TEXT("Plain Text", listOf("txt", "log"), false, false, "Plain text editing mode.");

    companion object {
        fun fromFileName(name: String): CodeLanguage {
            val ext = name.substringAfterLast('.', "").lowercase()
            return entries.find { ext in it.extensions } ?: PLAIN_TEXT
        }
    }
}

data class EditorThemePalette(
    val name: String,
    val background: Color,
    val gutterBg: Color,
    val text: Color,
    val keyword: Color,
    val string: Color,
    val comment: Color,
    val number: Color,
    val type: Color
)

val EditorThemes = listOf(
    EditorThemePalette(
        name = "Nexus Dark",
        background = Color(0xFF070D1A),
        gutterBg = Color(0xFF0B1325),
        text = Color(0xFFE2E8F0),
        keyword = Color(0xFF60A5FA),
        string = Color(0xFF34D399),
        comment = Color(0xFF64748B),
        number = Color(0xFFFBBF24),
        type = Color(0xFF38BDF8)
    ),
    EditorThemePalette(
        name = "Monokai",
        background = Color(0xFF1E1F1C),
        gutterBg = Color(0xFF272822),
        text = Color(0xFFF8F8F2),
        keyword = Color(0xFFF92672),
        string = Color(0xFFE6DB74),
        comment = Color(0xFF75715E),
        number = Color(0xFFAE81FF),
        type = Color(0xFF66D9EF)
    ),
    EditorThemePalette(
        name = "One Dark",
        background = Color(0xFF1E222A),
        gutterBg = Color(0xFF282C34),
        text = Color(0xFFABB2BF),
        keyword = Color(0xFFC678DD),
        string = Color(0xFF98C379),
        comment = Color(0xFF5C6370),
        number = Color(0xFFD19A66),
        type = Color(0xFF61AFEF)
    ),
    EditorThemePalette(
        name = "GitHub Dark",
        background = Color(0xFF0D1117),
        gutterBg = Color(0xFF161B22),
        text = Color(0xFFC9D1D9),
        keyword = Color(0xFFFF7B72),
        string = Color(0xFFA5D6FF),
        comment = Color(0xFF8B949E),
        number = Color(0xFF79C0FF),
        type = Color(0xFFD2A8FF)
    )
)

class SyntaxHighlightVisualTransformation(
    private val language: CodeLanguage,
    private val palette: EditorThemePalette
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        return TransformedText(highlight(text.text, language, palette), OffsetMapping.Identity)
    }
}

fun highlight(code: String, language: CodeLanguage, palette: EditorThemePalette): AnnotatedString {
    if (language == CodeLanguage.PLAIN_TEXT || code.length > 35_000) {
        return AnnotatedString(code)
    }
    val keywords = when (language) {
        CodeLanguage.PYTHON -> setOf("def", "class", "import", "from", "return", "if", "elif", "else", "for", "while", "in", "try", "except", "with", "as", "async", "await", "True", "False", "None", "lambda", "pass", "yield")
        CodeLanguage.KOTLIN, CodeLanguage.JAVA -> setOf("package", "import", "class", "interface", "object", "data", "fun", "val", "var", "if", "else", "when", "for", "while", "return", "public", "private", "override", "void", "static", "new", "true", "false", "null")
        CodeLanguage.JAVASCRIPT, CodeLanguage.TYPESCRIPT -> setOf("const", "let", "var", "function", "return", "if", "else", "for", "while", "import", "export", "from", "async", "await", "class", "interface", "type", "true", "false", "null", "undefined")
        CodeLanguage.RUST -> setOf("fn", "let", "mut", "struct", "enum", "impl", "pub", "use", "mod", "match", "if", "else", "for", "while", "loop", "return", "true", "false", "Some", "None")
        CodeLanguage.GO -> setOf("package", "import", "func", "var", "const", "type", "struct", "interface", "if", "else", "for", "range", "return", "go", "defer", "true", "false", "nil")
        CodeLanguage.C, CodeLanguage.CPP, CodeLanguage.CSHARP -> setOf("include", "using", "namespace", "class", "struct", "int", "void", "char", "float", "double", "bool", "if", "else", "for", "while", "return", "public", "private", "const", "true", "false", "nullptr")
        CodeLanguage.SQL -> setOf("SELECT", "FROM", "WHERE", "INSERT", "INTO", "VALUES", "UPDATE", "DELETE", "CREATE", "TABLE", "JOIN", "ON", "ORDER", "BY", "GROUP", "AS", "AND", "OR", "NOT", "NULL", "select", "from", "where", "insert", "update", "delete")
        CodeLanguage.BASH, CodeLanguage.POWERSHELL -> setOf("if", "then", "else", "fi", "for", "do", "done", "while", "echo", "export", "function", "local", "exit", "cd", "ls", "mkdir", "param")
        CodeLanguage.ASSEMBLY -> setOf("mov", "add", "sub", "jmp", "cmp", "call", "ret", "push", "pop", "eax", "ebx", "ecx", "edx", "rax", "rbx", "section", "global")
        else -> setOf("if", "else", "for", "while", "return", "function", "def", "class", "end", "true", "false", "null", "nil")
    }

    return buildAnnotatedString {
        append(code)
        // Comments (// or #)
        Regex("(//[^\\n]*|#[^\\n]*|/\\*[\\s\\S]*?\\*/|--[^\\n]*)").findAll(code).forEach { m ->
            addStyle(SpanStyle(color = palette.comment), m.range.first, m.range.last + 1)
        }
        // Strings
        Regex("(\"([^\"\\\\]|\\\\.)*\"|'([^'\\\\]|\\\\.)*')").findAll(code).forEach { m ->
            addStyle(SpanStyle(color = palette.string), m.range.first, m.range.last + 1)
        }
        // Numbers
        Regex("\\b\\d+(\\.\\d+)?\\b").findAll(code).forEach { m ->
            addStyle(SpanStyle(color = palette.number), m.range.first, m.range.last + 1)
        }
        // Keywords & HTML/XML tags
        Regex("\\b[A-Za-z_][A-Za-z0-9_]*\\b").findAll(code).forEach { m ->
            val word = m.value
            if (word in keywords) {
                addStyle(SpanStyle(color = palette.keyword, fontWeight = FontWeight.SemiBold), m.range.first, m.range.last + 1)
            } else if (word.firstOrNull()?.isUpperCase() == true) {
                addStyle(SpanStyle(color = palette.type), m.range.first, m.range.last + 1)
            }
        }
        if (language == CodeLanguage.HTML || language == CodeLanguage.XML) {
            Regex("</?[A-Za-z0-9_-]+>?").findAll(code).forEach { m ->
                addStyle(SpanStyle(color = palette.keyword), m.range.first, m.range.last + 1)
            }
        }
    }
}
