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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;
import java.util.stream.DoubleStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Functions of the 0.4 API that take a varying number of arguments.
 */
class FunctionArgumentCountTest {

    private static final Function SUM = new Function("sum", 1, Function.UNLIMITED) {
        @Override
        public double apply(final double... args) {
            return DoubleStream.of(args).sum();
        }
    };

    private static final Function AVG = new Function("avg", 1, Function.UNLIMITED) {
        @Override
        public double apply(final double... args) {
            return DoubleStream.of(args).average().orElseThrow();
        }
    };

    private static final Function PERCENTAGE = new Function("percentage", 1, 2) {
        @Override
        public double apply(final double... args) {
            return args.length == 1 ? args[0] / 100 : args[0] * args[1] / 100;
        }
    };

    private static Expression build(final String source) {
        final Expression expression = new ExpressionBuilder(source)
                .functions(SUM, AVG, PERCENTAGE)
                .variables("a", "b", "c", "d", "e", "f")
                .build();
        final List<String> names = List.of("a", "b", "c", "d", "e", "f");
        names.forEach(name -> expression.setVariable(name, names.indexOf(name) + 1));
        return expression;
    }

    // The expressions of the GitHub issues 44, 95 and 77
    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            sum(a, b, c, d, e, f)   | 21
            sum(a, b, c)            | 6
            sum(1, avg(1, 2, 3))    | 3
            sum(1, avg(1, 2, 3, 4)) | 3.5
            percentage(50)          | 0.5
            percentage(50, 200)     | 100
            2sum(a)^2 - -avg(b, f)  | 6
            """)
    void oneDefinitionTakesVaryingArgumentCounts(final String source, final double expected) {
        final Expression expression = build(source);
        assertTrue(expression.validate().isValid());
        assertEquals(expected, expression.evaluate());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            sum()                  | Function 'sum' takes at least 1 argument(s) but got 0 at position 0
            1 + percentage()       | Function 'percentage' takes 1 to 2 argument(s) but got 0 at position 4
            percentage(1, 2, 3)    | Function 'percentage' takes 1 to 2 argument(s) but got 3 at position 0
            pow(2)                 | Function 'pow' takes 2 argument(s) but got 1 at position 0
            """)
    void otherArgumentCountsAreInvalid(final String source, final String message) {
        final Expression expression = build(source);
        assertEquals(List.of(message), expression.validate().getErrors());
        assertEquals(message, assertThrows(IllegalArgumentException.class, expression::evaluate).getMessage());
    }

    @Test
    @SuppressWarnings("deprecation")
    void aRangeIsReadWithTheNewGetters() {
        assertEquals(1, PERCENTAGE.getMinArguments());
        assertEquals(2, PERCENTAGE.getMaxArguments());
        assertEquals(1, PERCENTAGE.getNumArguments());
        assertEquals(Function.UNLIMITED, SUM.getMaxArguments());
    }

    @Test
    @SuppressWarnings("deprecation")
    void aFixedCountIsARangeOfOneNumber() {
        final Function pow = Functions.getBuiltinFunction("pow");
        assertEquals(2, pow.getNumArguments());
        assertEquals(2, pow.getMinArguments());
        assertEquals(2, pow.getMaxArguments());
    }

    @Test
    void anOverriddenNumberOfArgumentsStillCounts() {
        final Function three = new Function("three", 1) {
            @Override
            @SuppressWarnings("deprecation")
            public int getNumArguments() {
                return 3;
            }

            @Override
            public double apply(final double... args) {
                return args.length;
            }
        };
        assertEquals(3, three.getMinArguments());
        assertEquals(3, three.getMaxArguments());
        assertEquals(3, new ExpressionBuilder("three(1, 2, 3)").function(three).build().evaluate());
    }

    @Test
    void anOverriddenSmallestNumberMovesAFixedCount() {
        final Function two = new Function("two", 1) {
            @Override
            public int getMinArguments() {
                return 2;
            }

            @Override
            public double apply(final double... args) {
                return args.length;
            }
        };
        assertEquals(2, two.getMaxArguments());
        assertEquals(2, new ExpressionBuilder("two(1, 2)").function(two).build().evaluate());
    }

    @Test
    void invalidRangesAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> function("f", -1, 2));
        assertThrows(IllegalArgumentException.class, () -> function("f", 3, 2));
        assertThrows(IllegalArgumentException.class, () -> function("2f", 1, 2));
    }

    private static Function function(final String name, final int minArguments, final int maxArguments) {
        return new Function(name, minArguments, maxArguments) {
            @Override
            public double apply(final double... args) {
                return 0;
            }
        };
    }
}
