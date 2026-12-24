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
package net.objecthunter.exp4j;

import net.objecthunter.exp4j.function.Function;
import net.objecthunter.exp4j.function.Functions;
import net.objecthunter.exp4j.operator.Operator;
import net.objecthunter.exp4j.operator.Operators;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Defects of 0.4.9 that must not come back, and corners of the 0.4 API that must stay.
 */
@SuppressWarnings("deprecation") // The API of 0.4 is tested on purpose
class LegacyDefectsTest {

    private static ExpressionBuilder builder(final String source) {
        return new ExpressionBuilder(source).variables("x", "y");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            logb(2,8)       | 3
            log2(536870912) | 29
            log2(0.25)      | -2
            2e+x            | 7.436563656918090
            coth(1000)      | 1
            """)
    void calculates(final String source, final double expected) {
        assertEquals(expected, builder(source).build().setVariable("x", 2).evaluate(), 1e-14);
    }

    @Test
    void phiHasFullPrecision() {
        assertEquals((1 + Math.sqrt(5)) / 2, builder("φ").build().evaluate());
    }

    @Test
    void cschOfZeroIsADivisionByZero() {
        assertThrows(ArithmeticException.class, () -> builder("csch(0)").build().evaluate());
    }

    @ParameterizedTest
    @ValueSource(strings = {"(1+2]*3", ")", "1+2)", "(1,2)", "sin 2"})
    void buildRejects(final String source) {
        assertThrows(IllegalArgumentException.class, () -> builder(source).build());
    }

    @ParameterizedTest
    @ValueSource(strings = {"pow(log(2,3))", "()", "sin()", "1 + ", "pow(1,2,3)"})
    void validateReportsAndEvaluateRejects(final String source) {
        final Expression expression = builder(source).build();
        assertFalse(expression.validate().isValid());
        assertThrows(IllegalArgumentException.class, expression::evaluate);
    }

    @Test
    void postfixInputIsNotAnExpression() {
        assertThrows(IllegalArgumentException.class, () -> builder("x y +").implicitMultiplication(false).build());
    }

    @Test
    void clearVariablesKeepsConstants() {
        final Expression expression = builder("2pi + x").build().setVariable("x", 1).setVariable("pi", 3);
        assertEquals(7, expression.evaluate());
        expression.clearVariables();
        assertThrows(IllegalArgumentException.class, expression::evaluate);
        assertEquals(2 * Math.PI, expression.setVariable("x", 0).evaluate());
    }

    @Test
    void copiesHaveTheirOwnVariables() {
        final Expression original = builder("x").build().setVariable("x", 1);
        final Expression copy = new Expression(original).setVariable("x", 2);
        assertEquals(1, original.evaluate());
        assertEquals(2, copy.evaluate());
    }

    @Test
    void leftAssociativeUnaryOperatorsWorkOnBothSides() {
        final Operator negate = new Operator("~", 1, true, Operator.PRECEDENCE_POWER + 1) {
            @Override
            public double apply(final double... args) {
                return -args[0];
            }
        };
        assertEquals(-3, builder("3~").operator(negate).build().evaluate());
        assertEquals(-3, builder("~3").operator(negate).build().evaluate());
    }

    @Test
    void userFunctionsReplaceBuiltins() {
        final Function sin = new Function("sin") {
            @Override
            public double apply(final double... args) {
                return 42;
            }
        };
        assertEquals(42, builder("sin(1)").function(sin).build().evaluate());
    }

    @Test
    void undeclaredVariablesAreIgnored() {
        assertEquals(1, builder("x").build().setVariable("x", 1).setVariable("unknown", 2).evaluate());
    }

    @Test
    void veryDeepNestingStillWorks() {
        assertEquals(1, builder("(".repeat(50_000) + "1" + ")".repeat(50_000)).build().evaluate());
    }

    @Test
    void builtinLookups() {
        assertEquals(3, Functions.getBuiltinFunction("logb").apply(2, 8));
        assertNull(Functions.getBuiltinFunction("nope"));
        assertEquals(1, Operators.getBuiltinOperator('-', 1).getNumOperands());
        assertEquals(2, Operators.getBuiltinOperator('-', 2).getNumOperands());
        assertNotNull(Operators.getBuiltinOperator('÷', 2));
        assertNull(Operators.getBuiltinOperator('!', 1));
    }
}
