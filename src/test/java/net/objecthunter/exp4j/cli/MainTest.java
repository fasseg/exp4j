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
            "--evaluator x 1", "x x=abc", "1 foo", "1 =3", "1 sin=3", "1 2x=3"})
    void reportsUsageErrors(final String commandLine) {
        final String[] args = commandLine.isEmpty() ? new String[0] : commandLine.split(" ");
        assertEquals(Main.USAGE_ERROR, run(args));
        assertTrue(text(err).contains("Usage:"));
    }

    @Test
    void showsHelp() {
        assertEquals(Main.OK, run("--help"));
        assertTrue(text(out).startsWith("Usage:"));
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
