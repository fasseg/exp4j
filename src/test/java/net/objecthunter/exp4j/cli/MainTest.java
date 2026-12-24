/*
 * Copyright 2026 Frank Asseg
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *    http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package net.objecthunter.exp4j.cli;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MainTest {

    private final ByteArrayOutputStream out = new ByteArrayOutputStream();
    private final ByteArrayOutputStream err = new ByteArrayOutputStream();

    private int run(final String... args) {
        return Main.run(new PrintStream(out, true, StandardCharsets.UTF_8),
                new PrintStream(err, true, StandardCharsets.UTF_8), args);
    }

    private static String text(final ByteArrayOutputStream stream) {
        return stream.toString(StandardCharsets.UTF_8).replace(System.lineSeparator(), "\n");
    }

    @Test
    void evaluatesInDoublePrecision() {
        assertEquals(Main.OK, run("2*x + y", "x=1.5", "y=-1"));
        assertEquals("2.0\n", text(out));
        assertEquals("", text(err));
    }

    @Test
    void evaluatesWithTheRequestedPrecision() {
        assertEquals(Main.OK, run("--precision", "30", "1/x", "x=3"));
        assertEquals("0.333333333333333333333333333333\n", text(out));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            sqrt(-4)            | 2.0i
            (1 + 2i)(3 - i)     | 5.0 + 5.0i
            i^2                 | -1.0
            2 - 3i              | 2.0 - 3.0i
            1/3                 | 0.3333333333333333
            """)
    void evaluatesWithComplexNumbers(final String expression, final String expected) {
        assertEquals(Main.OK, run("--complex", expression));
        assertEquals(expected + "\n", text(out));
        assertEquals("", text(err));
    }

    @Test
    void complexValuesAreWrittenLikeExpressions() {
        assertEquals(Main.OK, run("--complex", "--evaluator", "tree", "z^2 + c", "z=1+2i", "c=-i"));
        assertEquals("-3.0 + 3.0i\n", text(out));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            NaN       | NaN
            Infinity  | Infinity
            -Infinity | -Infinity
            sqrt(-9)  | 3.0i
            """)
    void complexValuesCanBeWhatDoubleModeReads(final String value, final String expected) {
        assertEquals(Main.OK, run("--complex", "z", "z=" + value));
        assertEquals(expected + "\n", text(out));
    }

    @Test
    void helpWinsOverTheOtherOptions() {
        assertEquals(Main.OK, run("--complex", "--help", "--precision", "5"));
        assertTrue(text(out).startsWith("Usage:"));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            sqrt(-2)            | 1.41421356237309504880168872421i
            (1 + 2i)(3 - i)     | 5 + 5i
            i^2                 | -1
            2 - 3i              | 2 - 3i
            -1.50i              | -1.5i
            1/3                 | 0.333333333333333333333333333333
            log(-1)             | 3.14159265358979323846264338328i
            """)
    void evaluatesWithComplexNumbersOfTheRequestedPrecision(final String expression, final String expected) {
        assertEquals(Main.OK, run("--complex", "--precision", "30", expression));
        assertEquals(expected + "\n", text(out));
        assertEquals("", text(err));
    }

    @Test
    void preciseComplexValuesKeepAllTheirDigits() {
        final String value = "1.2345678901234567890123456789+2i";
        assertEquals(Main.OK, run("--precision", "40", "--complex", "--evaluator", "tree", "z - 1", "z=" + value));
        assertEquals("0.2345678901234567890123456789 + 2i\n", text(out));
    }

    @Test
    void preciseComplexValuesAreExpressionsOrNumbers() {
        assertEquals(Main.OK, run("--complex", "--precision", "12", "x + y", "x=sqrt(2)i", "y=+1E+2"));
        assertEquals("100 + 1.41421356237i\n", text(out));
    }

    @Test
    void explainsPreciseComplexSteps() {
        assertEquals(Main.OK, run("--complex", "--precision", "20", "--explain", "sqrt(x) i", "x=-4"));
        assertTrue(text(out).contains("""
                Stack after each step:
                  load x           -4
                  apply sqrt/1     2i
                  push i           2i  1i
                  apply */2        -2

                -2
                """), text(out));
    }

    @Test
    void thePreciseComplexModeReportsItsErrors() {
        assertEquals(Main.EXPRESSION_ERROR, run("--complex", "--precision", "20", "floor(1.5 + i)"));
        assertEquals("Error: 'floor' needs real numbers, but got 1.5 + 1i\n", text(err));
        err.reset();
        assertEquals(Main.EXPRESSION_ERROR, run("--complex", "--precision", "20", "2i + 1", "i=3"));
        assertEquals("Error: In complex mode 'i' is reserved for the imaginary unit: it can not be a variable\n",
                text(err));
        err.reset();
        assertEquals(Main.EXPRESSION_ERROR, run("--complex", "--precision", "20", "log(z - z)", "z=i"));
        assertEquals("Error: Logarithm is undefined for 0\n", text(err));
        assertEquals("", text(out));
    }

    @Test
    void explainsComplexSteps() {
        assertEquals(Main.OK, run("--complex", "--explain", "sqrt(x) i", "x=-4"));
        assertTrue(text(out).contains("""
                Stack after each step:
                  load x           -4.0
                  apply sqrt/1     2.0i
                  push i           2.0i  1.0i
                  apply */2        -2.0

                -2.0
                """), text(out));
    }

    @Test
    void theImaginaryUnitNeedsTheComplexOption() {
        assertEquals(Main.EXPRESSION_ERROR, run("2i + 1"));
        assertEquals("Error: The constant 'i' is not a real number: it needs complex mode\n", text(err));
        assertEquals("", text(out));
    }

    @Test
    void aVariableNamedIIsRefusedInComplexMode() {
        assertEquals(Main.OK, run("2i + 1", "i=3"));
        assertEquals("7.0\n", text(out));
        assertEquals(Main.EXPRESSION_ERROR, run("--complex", "--explain", "2i + 1", "i=3"));
        assertEquals("Error: In complex mode 'i' is reserved for the imaginary unit: it can not be a variable\n",
                text(err));
        assertEquals("7.0\n", text(out));
    }

    @Test
    void aComplexValueWithoutAResultIsReportedWithTheReason() {
        assertEquals(Main.USAGE_ERROR, run("--complex", "--precision", "20", "z + 1", "z=1/0"));
        assertTrue(text(err).startsWith("Error: The value of z has no result: '1/0' (Division by zero!)\n"));
        err.reset();
        assertEquals(Main.USAGE_ERROR, run("--complex", "z + 1", "z=floor(i)"));
        assertTrue(text(err).startsWith(
                "Error: The value of z has no result: 'floor(i)' ('floor' needs real numbers, but got 1.0i)\n"));
        assertEquals("", text(out));
    }

    @Test
    void theReservedNameIsReportedBeforeTheSteps() {
        assertEquals(Main.EXPRESSION_ERROR, run("--complex", "--precision", "20", "--explain", "1/(i - 3)", "i=3"));
        assertEquals("Error: In complex mode 'i' is reserved for the imaginary unit: it can not be a variable\n",
                text(err));
        err.reset();
        assertEquals(Main.EXPRESSION_ERROR, run("--complex", "--explain", "1/(i - 3)", "i=3"));
        assertEquals("Error: In complex mode 'i' is reserved for the imaginary unit: it can not be a variable\n",
                text(err));
    }

    @Test
    void aRealOnlyOperationReportsTheComplexNumber() {
        assertEquals(Main.EXPRESSION_ERROR, run("--complex", "floor(1.5 + i)"));
        assertEquals("Error: 'floor' needs real numbers, but got 1.5 + 1.0i\n", text(err));
    }

    @ParameterizedTest
    @ValueSource(strings = {"pratt", "shunting-yard", "recursive-descent"})
    void everyParserAndEvaluatorCanBeSelected(final String parser) {
        assertEquals(Main.OK, run("--parser", parser, "--evaluator", "tree", "1+2*3"));
        assertEquals(Main.OK, run("--parser", parser, "--evaluator", "stack", "1+2*3"));
        assertEquals("7.0\n7.0\n", text(out));
    }

    @Test
    void explains() {
        assertEquals(Main.OK, run("--explain", "--precision", "10", "2x - 1", "x=0.1"));
        assertEquals("""
                Tokens:  2 [*] x - 1    ([*] was not written)
                Postfix: 2 x * 1 -
                Tree:
                  -
                  +- *
                  |  +- 2
                  |  \\- x
                  \\- 1
                Stack after each step:
                  push 2           2
                  load x           2  0.1
                  apply */2        0.2
                  push 1           0.2  1
                  apply -/2        -0.8

                -0.8
                """, text(out));
    }

    @Test
    void marksSyntaxErrors() {
        assertEquals(Main.EXPRESSION_ERROR, run("1 + * 2"));
        assertEquals("1 + * 2\n    ^\nError: Missing operand before '*' at position 4\n", text(err));
        assertEquals("", text(out));
    }

    @Test
    void reportsArithmeticErrors() {
        assertEquals(Main.EXPRESSION_ERROR, run("--explain", "1/0"));
        assertEquals("Error: Division by zero!\n", text(err));
        assertEquals("", text(out));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "--nope 1", "--precision 0 1", "--precision x 1", "--precision", "--parser x 1",
            "--evaluator x 1", "x x=abc", "1 foo", "1 =3", "1 sin=3", "1 2x=3", "--complex z z=abc",
            "--complex z z=1+", "--complex z z=", "--complex --precision 5 z z=abc", "--complex --precision 5 z z=NaN",
            "--complex --precision 5 z z=1+",
            "--complex --precision 5 z z=1/0",
            "--complex z z=floor(i)"})
    void reportsUsageErrors(final String commandLine) {
        final String[] args = commandLine.isEmpty() ? new String[0] : commandLine.split(" ");
        assertEquals(Main.USAGE_ERROR, run(args));
        assertTrue(text(err).contains("Usage:"));
    }

    @Test
    void showsHelp() {
        assertEquals(Main.OK, run("--help"));
        assertTrue(text(out).startsWith("Usage:"));
        assertTrue(text(out).contains("--complex"));
    }

    @Test
    void doubleDashEndsTheOptions() {
        assertEquals(Main.OK, run("--", "--3"));
        assertEquals("3.0\n", text(out));
    }

    @ParameterizedTest
    @CsvSource({"1.500, 1.5", "1E+2, 100", "1E+6, 1000000", "1E+7, 1E+7", "0.00001, 0.00001", "1E-20, 1E-20", "0E+5, 0",
            "123456789012345678901234567890, 123456789012345678901234567890"})
    void formatsDecimals(final String value, final String expected) {
        assertEquals(expected, Explanation.format(new BigDecimal(value)));
    }
}
