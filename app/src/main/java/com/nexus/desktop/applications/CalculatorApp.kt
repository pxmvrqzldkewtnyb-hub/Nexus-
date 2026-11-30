package com.nexus.desktop.applications

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFamily
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

@Composable
fun CalculatorApp() {
    var expression by remember { mutableStateOf("") }
    var resultText by remember { mutableStateOf("0") }
    var scientific by remember { mutableStateOf(true) }
    val history = remember { mutableStateListOf<Pair<String, String>>() }

    fun evaluateNow(saveToHistory: Boolean) {
        if (expression.isBlank()) {
            resultText = "0"
            return
        }
        val eval = runCatching { MathExpressionEvaluator.evaluate(expression) }
        resultText = eval.fold(
            onSuccess = { v ->
                val formatted = if (v % 1.0 == 0.0 && kotlin.math.abs(v) < 1e12) {
                    v.toLong().toString()
                } else {
                    String.format("%.8f", v).trimEnd('0').trimEnd('.')
                }
                if (saveToHistory) history.add(0, expression to formatted)
                formatted
            },
            onFailure = { "Error" }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // History strip + mode toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LazyRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(history) { (expr, ans) ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.clickable {
                            expression = expr
                            resultText = ans
                        }
                    ) {
                        Text(
                            "$expr = $ans",
                            fontSize = 10.sp,
                            fontFamily = JetBrainsMonoFamily,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
            FilterChip(
                selected = scientific,
                onClick = { scientific = !scientific },
                label = { Text("Sci", fontSize = 11.sp) }
            )
        }

        // Display
        Surface(
            color = Color.Black.copy(alpha = 0.35f),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalAlignment = Alignment.End
            ) {
                Text(
                    text = expression.ifEmpty { "0" },
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 15.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.End
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = resultText,
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (scientific) {
            val sciRows = listOf(
                listOf("sin(", "cos(", "tan(", "sqrt(", "^"),
                listOf("ln(", "log(", "(", ")", "pi")
            )
            sciRows.forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    row.forEach { token ->
                        CalcKey(
                            label = token.removeSuffix("("),
                            isAccent = false,
                            modifier = Modifier.weight(1f)
                        ) {
                            expression += token
                            evaluateNow(false)
                        }
                    }
                }
            }
        }

        val mainRows = listOf(
            listOf("C", "⌫", "%", "/"),
            listOf("7", "8", "9", "*"),
            listOf("4", "5", "6", "-"),
            listOf("1", "2", "3", "+"),
            listOf("e", "0", ".", "=")
        )
        mainRows.forEach { row ->
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                row.forEach { key ->
                    val isOp = key in listOf("/", "*", "-", "+", "%")
                    val isEquals = key == "="
                    CalcKey(
                        label = key,
                        isAccent = isEquals,
                        isSecondary = isOp || key == "C" || key == "⌫",
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                    ) {
                        when (key) {
                            "C" -> {
                                expression = ""
                                resultText = "0"
                            }
                            "⌫" -> {
                                if (expression.isNotEmpty()) expression = expression.dropLast(1)
                                evaluateNow(false)
                            }
                            "=" -> evaluateNow(true)
                            else -> {
                                expression += key
                                evaluateNow(false)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalcKey(
    label: String,
    isAccent: Boolean,
    isSecondary: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val bg = when {
        isAccent -> MaterialTheme.colorScheme.primary
        isSecondary -> MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f)
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontFamily = JetBrainsMonoFamily,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (isAccent) Color.White else MaterialTheme.colorScheme.onSurface
        )
    }
}

object MathExpressionEvaluator {
    fun evaluate(input: String): Double {
        val cleaned = input.replace(" ", "")
            .replace("π", "pi")
        var pos = -1
        var ch = 0

        fun nextChar() {
            pos++
            ch = if (pos < cleaned.length) cleaned[pos].code else -1
        }

        fun eat(charToEat: Int): Boolean {
            while (ch == ' '.code) nextChar()
            if (ch == charToEat) {
                nextChar()
                return true
            }
            return false
        }

        lateinit var exprRef: () -> Double

        fun parseFactor(): Double {
            if (eat('+'.code)) return parseFactor()
            if (eat('-'.code)) return -parseFactor()
            var x: Double
            val startPos = pos
            if (eat('('.code)) {
                x = exprRef()
                if (!eat(')'.code)) throw IllegalArgumentException("Missing ')'")
            } else if ((ch in '0'.code..'9'.code) || ch == '.'.code) {
                while ((ch in '0'.code..'9'.code) || ch == '.'.code) nextChar()
                x = cleaned.substring(startPos, pos).toDouble()
            } else if (ch in 'a'.code..'z'.code) {
                while (ch in 'a'.code..'z'.code) nextChar()
                val name = cleaned.substring(startPos, pos)
                when (name) {
                    "pi" -> x = Math.PI
                    "e" -> x = Math.E
                    else -> {
                        val arg = if (eat('('.code)) {
                            val v = exprRef()
                            if (!eat(')'.code)) throw IllegalArgumentException("Missing ')'")
                            v
                        } else parseFactor()
                        x = when (name) {
                            "sqrt" -> sqrt(arg)
                            "sin" -> sin(Math.toRadians(arg))
                            "cos" -> cos(Math.toRadians(arg))
                            "tan" -> tan(Math.toRadians(arg))
                            "ln" -> ln(arg)
                            "log" -> log10(arg)
                            else -> throw IllegalArgumentException("Unknown function: $name")
                        }
                    }
                }
            } else {
                throw IllegalArgumentException("Unexpected character")
            }
            if (eat('^'.code)) x = x.pow(parseFactor())
            if (eat('%'.code)) x /= 100.0
            return x
        }

        fun parseTerm(): Double {
            var x = parseFactor()
            while (true) {
                x = when {
                    eat('*'.code) -> x * parseFactor()
                    eat('/'.code) -> x / parseFactor()
                    else -> return x
                }
            }
        }

        fun parseExpression(): Double {
            var x = parseTerm()
            while (true) {
                x = when {
                    eat('+'.code) -> x + parseTerm()
                    eat('-'.code) -> x - parseTerm()
                    else -> return x
                }
            }
        }

        exprRef = { parseExpression() }
        nextChar()
        val x = parseExpression()
        if (pos < cleaned.length) throw IllegalArgumentException("Unexpected trailing input")
        return x
    }
}
