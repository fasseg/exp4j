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
package net.objecthunter.exp4j.formula;

import net.objecthunter.exp4j.complex.Complex;
import net.objecthunter.exp4j.complex.DecimalComplex;
import net.objecthunter.exp4j.eval.DecimalComplexStackEvaluator;
import net.objecthunter.exp4j.eval.Strategy;
import net.objecthunter.exp4j.syntax.ConstantDef;
import net.objecthunter.exp4j.syntax.Fixity;
import net.objecthunter.exp4j.syntax.FunctionDef;
import net.objecthunter.exp4j.syntax.OperatorDef;
import net.objecthunter.exp4j.syntax.Parser;
import net.objecthunter.exp4j.syntax.PrattParser;
import net.objecthunter.exp4j.syntax.RecursiveDescentParser;
import net.objecthunter.exp4j.syntax.ShuntingYardParser;
import net.objecthunter.exp4j.syntax.Syntax;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DecimalComplexFormulaTest {

    private static final List<Parser> PARSERS =
            List.of(new PrattParser(), new ShuntingYardParser(), new RecursiveDescentParser());

    private static final MathContext FIFTY_DIGITS = new MathContext(50);

    private static DecimalComplex complex(final String source) {
        return Formula.parse(source).toDecimalComplex(FIFTY_DIGITS).evaluate();
    }

    private static DecimalComplex number(final String re, final String im) {
        return new DecimalComplex(new BigDecimal(re), new BigDecimal(im));
    }

    /** Equal as numbers: 2.0 is 2. */
    private static void assertSameNumber(final DecimalComplex expected, final DecimalComplex actual,
                                         final String message) {
        assertTrue(expected.re().compareTo(actual.re()) == 0 && expected.im().compareTo(actual.im()) == 0,
                () -> message + ": expected " + expected + " but was " + actual);
    }

    /** Equal up to a few units in the last of the fifty digits of the larger part. */
    private static void assertClose(final DecimalComplex expected, final DecimalComplex actual,
                                    final String message) {
        final BigDecimal size = expected.re().abs().max(expected.im().abs()).max(BigDecimal.ONE.movePointLeft(40));
        final BigDecimal tolerance = size.movePointLeft(48);
        final BigDecimal error = expected.re().subtract(actual.re()).abs()
                .max(expected.im().subtract(actual.im()).abs());
        assertTrue(error.compareTo(tolerance) <= 0, () -> message + ": expected " + expected + " but was " + actual);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            sqrt(-4)            | 0     | 2
            (-4)^0.5            | 0     | 2
            -4^0.5              | -2    | 0
            i^2                 | -1    | 0
            i^3                 | 0     | -1
            i^-3                | 0     | 1
            i i                 | -1    | 0
            2i^2                | -2    | 0
            (2i)^2              | -4    | 0
            (1 + i)^4           | -4    | 0
            (1 + i)^10          | 0     | 32
            (1 + i)^-2          | 0     | -0.5
            (1 + 2i)(3 - i)     | 5     | 5
            (1 + 2i)/(3 - 4i)   | -0.2  | 0.4
            (1 + i)/3*3         | 1     | 1
            1/i                 | 0     | -1
            -i                  | 0     | -1
            3 - -2i             | 3     | 2
            1e3i                | 0     | 1000
            sqrt(3 + 4i)        | 2     | 1
            sqrt(-3 - 4i)       | 1     | -2
            cbrt(-8)            | -2    | 0
            (-4)^1.5            | 0     | -8
            (-4)^2.5            | 0     | 32
            (-4)^-0.5           | 0     | -0.5
            (3 + 4i)^1.5        | 2     | 11
            expm1(-1E11 + i)    | -1    | 0
            i^1000000000        | 1     | 0
            i^999999999999999999 | 0    | -1
            tanh(1E11 + i)      | 1     | 0
            coth(-1E11 + i)     | -1    | 0
            tan(1 + 1E11i)      | 0     | 1
            abs(3 + 4i)         | 5     | 0
            re(3 + 4i)          | 3     | 0
            im(3 + 4i)          | 4     | 0
            conj(3 + 4i)        | 3     | -4
            signum(3 + 4i)      | 0.6   | 0.8
            signum(0)           | 0     | 0
            arg(0)              | 0     | 0
            exp(i - i)          | 1     | 0
            0^0                 | 1     | 0
            (2i)^0              | 1     | 0
            0^(1 + i)           | 0     | 0
            7 % 3               | 1     | 0
            floor(-2.5)         | -3    | 0
            ceil(2.5)           | 3     | 0
            """)
    void exactResults(final String source, final String re, final String im) {
        assertSameNumber(number(re, im), complex(source), source);
    }

    /** The expected parts are calculated in BigDecimal mode, which knows nothing of complex numbers. */
    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            e^(i pi)            | cos(pi)                  | sin(pi)
            exp(1 + i)          | e cos(1)                 | e sin(1)
            log(-1)             | 0                        | pi
            log(-2)             | log(2)                   | pi
            log(1 + i)          | log(2)/2                 | pi/4
            log1p(i)            | log(2)/2                 | pi/4
            log1p(-3)           | log(2)                   | pi
            log1p(0.25 + 0.25i) | log(1.625)/2             | atan(0.2)
            log1p(-0.5 + 0.5i)  | -log(2)/2                | pi/4
            log1p(-1 + 1E-25 + 1E-25i) | log(2E-50)/2      | pi/4
            expm1(i)            | cos(1) - 1               | sin(1)
            log2(-8)            | 3                        | pi/log(2)
            log2(2 + 2i)        | 1.5                      | pi/4/log(2)
            log10(-100)         | 2                        | pi/log(10)
            logb(2, -8)         | 3                        | pi/log(2)
            sqrt(-2)            | 0                        | sqrt(2)
            sqrt(i)             | sqrt(2)/2                | sqrt(2)/2
            cbrt(i)             | sqrt(3)/2                | 0.5
            (-8)^(1/3)          | 1                        | sqrt(3)
            i^i                 | exp(-pi/2)               | 0
            2^i                 | cos(log(2))              | sin(log(2))
            (1 + i)^i           | exp(-pi/4) cos(log(2)/2) | exp(-pi/4) sin(log(2)/2)
            pow(1 + i, 0.5)     | 2^0.25 cos(pi/8)         | 2^0.25 sin(pi/8)
            (1 + i)^2.5         | 2^1.25 cos(5 pi/8)       | 2^1.25 sin(5 pi/8)
            abs(1 + i)          | sqrt(2)                  | 0
            arg(i)              | pi/2                     | 0
            arg(-1 - i)         | -3 pi/4                  | 0
            arg(-2)             | pi                       | 0
            signum(1 - i)       | sqrt(2)/2                | -sqrt(2)/2
            sin(i)              | 0                        | sinh(1)
            cos(i)              | cosh(1)                  | 0
            tan(i)              | 0                        | tanh(1)
            sin(1 + i)          | sin(1) cosh(1)           | cos(1) sinh(1)
            cos(1 + i)          | cos(1) cosh(1)           | -sin(1) sinh(1)
            tan(1 + i)          | sin(2)/(cos(2) + cosh(2)) | sinh(2)/(cos(2) + cosh(2))
            csc(i)              | 0                        | -1/sinh(1)
            sec(i)              | 1/cosh(1)                | 0
            cot(i)              | 0                        | -1/tanh(1)
            sinh(1 + i)         | sinh(1) cos(1)           | cosh(1) sin(1)
            cosh(1 + i)         | cosh(1) cos(1)           | sinh(1) sin(1)
            tanh(1 + i)         | sinh(2)/(cosh(2) + cos(2)) | sin(2)/(cosh(2) + cos(2))
            tanh(i)             | 0                        | tan(1)
            csch(i)             | 0                        | -1/sin(1)
            sech(i)             | 1/cos(1)                 | 0
            coth(i)             | 0                        | -1/tan(1)
            asin(2)             | pi/2                     | -log(2 + sqrt(3))
            asin(-2)            | -pi/2                    | log(2 + sqrt(3))
            acos(2)             | 0                        | log(2 + sqrt(3))
            acos(-2)            | pi                       | -log(2 + sqrt(3))
            asin(i)             | 0                        | log(1 + sqrt(2))
            acos(i)             | pi/2                     | -log(1 + sqrt(2))
            atan(2i)            | pi/2                     | log(3)/2
            atan(-2i)           | -pi/2                    | -log(3)/2
            atan(0.5i)          | 0                        | log(3)/2
            atan(1 + i)         | (pi - atan(2))/2         | log(5)/4
            toradian(180 + 90i) | pi                       | pi/2
            todegree(pi i)      | 0                        | 180
            """)
    void resultsOfEveryParserAndStrategy(final String source, final String re, final String im) {
        final MathContext moreDigits = new MathContext(60);
        final DecimalComplex expected = new DecimalComplex(
                Formula.parse(re).toDecimal(moreDigits).evaluate(), Formula.parse(im).toDecimal(moreDigits).evaluate());
        for (final Parser parser : PARSERS) {
            final Formula formula = Formula.parse(source, Syntax.standard(), parser);
            for (final Strategy strategy : Strategy.values()) {
                assertClose(expected, formula.toDecimalComplex(FIFTY_DIGITS, strategy).evaluate(),
                        source + " " + parser.getClass().getSimpleName() + " " + strategy);
            }
        }
    }

    @Test
    void everyBuiltinHasAnImplementationUnlessItIsForRealNumbersOnly() {
        final Syntax syntax = Syntax.standard();
        for (final FunctionDef function : syntax.functions()) {
            assertEquals(!Set.of("ceil", "floor").contains(function.name()),
                    function.decimalComplexBody().isPresent(), function.name());
        }
        for (final String symbol : List.of("+", "-", "*", "/", "÷", "^")) {
            assertTrue(syntax.trailingOperator(symbol).orElseThrow().decimalComplexBody().isPresent(), symbol);
        }
        assertTrue(syntax.trailingOperator("%").orElseThrow().decimalComplexBody().isEmpty());
        assertTrue(syntax.prefixOperator("-").orElseThrow().decimalComplexBody().isPresent());
        assertTrue(syntax.prefixOperator("+").orElseThrow().decimalComplexBody().isPresent());
    }

    @Test
    void aRealExpressionGivesExactlyTheDecimalResult() {
        final Random random = new Random(11);
        final MathContext context = new MathContext(30);
        for (final String source : FormulaTest.ALL_FUNCTIONS) {
            final Formula formula = Formula.parse(source, "x", "y");
            for (int i = 0; i < 12; i++) {
                // Negative numbers too: there BigDecimal mode often has no result
                final BigDecimal x = BigDecimal.valueOf(0.05 + 0.9 * random.nextDouble()).multiply(sign(random));
                final BigDecimal y = BigDecimal.valueOf(0.05 + 3 * random.nextDouble()).multiply(sign(random));
                final DecimalComplex[] values = {DecimalComplex.of(x), DecimalComplex.of(y)};
                for (final Strategy strategy : Strategy.values()) {
                    final BigDecimal real;
                    try {
                        real = formula.toDecimal(context, strategy).evaluate(x, y);
                    } catch (final ArithmeticException e) {
                        continue;
                    }
                    final DecimalComplex complex = formula.toDecimalComplex(context, strategy).evaluate(values);
                    // The same BigDecimal, with the same scale
                    assertEquals(real, complex.re(), source + " for " + x + ", " + y);
                    assertTrue(complex.isReal(), source + " for " + x + ", " + y);
                }
            }
        }
    }

    private static BigDecimal sign(final Random random) {
        return random.nextInt(3) == 0 ? BigDecimal.ONE.negate() : BigDecimal.ONE;
    }

    @ParameterizedTest
    @ValueSource(strings = {"sqrt(-4)", "log(-1)", "log2(-8)", "log10(-1)", "log1p(-2)", "logb(-2, 8)", "asin(2)",
            "acos(-2)", "(-8)^(1/3)", "pow(-8, 0.5)"})
    void whereDecimalModeHasNoResultThereIsAComplexOne(final String source) {
        final Formula formula = Formula.parse(source);
        assertThrows(ArithmeticException.class, () -> formula.toDecimal(FIFTY_DIGITS).evaluate());
        assertFalse(formula.toDecimalComplex(FIFTY_DIGITS).evaluate().isReal(), source);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            1/0             | Division by zero!
            i/0             | Division by zero!
            2/(i - i)       | Division by zero!
            csc(0)          | Division by zero in cosecant!
            coth(i - i)     | Division by zero in hyperbolic cotangent!
            log(0)          | Logarithm is undefined for 0
            log(i - i)      | Logarithm is undefined for 0
            log2(0)         | Logarithm is undefined for 0
            log1p(-1)       | log1p is undefined for -1
            logb(1, i)      | Logarithm to base 1 is undefined
            logb(0, i)      | Logarithm is undefined for 0
            0^-1            | Zero cannot be raised to a negative power: -1
            0^i             | Zero cannot be raised to the power 1i
            0^(-1 + i)      | Zero cannot be raised to the power -1 + 1i
            atan(i)         | atan is undefined for i and -i
            atan(-i)        | atan is undefined for i and -i
            """)
    void whatHasNoValueFailsAsInDecimalMode(final String source, final String message) {
        for (final Strategy strategy : Strategy.values()) {
            final DecimalComplexFormula formula = Formula.parse(source).toDecimalComplex(FIFTY_DIGITS, strategy);
            assertEquals(message, assertThrows(ArithmeticException.class, formula::evaluate).getMessage());
        }
    }

    @Test
    void theResultHasAsManyDigitsAsTheContextAsksFor() {
        for (final int digits : new int[] {1, 5, 34, 100, 1000}) {
            final MathContext context = new MathContext(digits);
            final DecimalComplex root = Formula.parse("sqrt(-2)").toDecimalComplex(context).evaluate();
            assertEquals(Formula.parse("sqrt(2)").toDecimal(context).evaluate(), root.im());
            assertEquals(digits, root.im().precision());
            assertEquals(0, root.re().signum());
        }
        assertEquals(MathContext.DECIMAL128, Formula.parse("2i").toDecimalComplex().context());
        assertEquals(34, Formula.parse("sqrt(-2)").toDecimalComplex().evaluate().im().precision());
    }

    @Test
    void theResultIsRoundedOnceAtTheEnd() {
        final MathContext context = new MathContext(20);
        assertSameNumber(number("1", "1"), Formula.parse("(1 + i)/3*3").toDecimalComplex(context).evaluate(),
                "(1 + i)/3*3");
        assertEquals("0.33333333333333333333 + 0.66666666666666666667i",
                Formula.parse("(1 + 2i)/3").toDecimalComplex(context).evaluate().toString());
    }

    @Test
    void unlimitedPrecisionIsRefused() {
        final Formula formula = Formula.parse("1/3 + i");
        assertThrows(IllegalArgumentException.class, () -> formula.toDecimalComplex(MathContext.UNLIMITED));
    }

    @Test
    void variablesTakeComplexValues() {
        final DecimalComplexFormula formula = Formula.parse("z^2 + c", "z", "c").toDecimalComplex(FIFTY_DIGITS);
        assertEquals(number("-3", "3"), formula.evaluate(number("1", "2"), number("0", "-1")));
        assertEquals(number("-3", "3"), formula.evaluate(Map.of("c", number("0", "-1"), "z", number("1", "2"))));
        assertEquals("z^2 + c", formula.formula().source());
    }

    @Test
    void theValuesAreChecked() {
        final DecimalComplexFormula formula = Formula.parse("z + 1", "z", "unused").toDecimalComplex();
        final DecimalComplex i = DecimalComplex.I;
        assertEquals(number("1", "1"), formula.evaluate(Map.of("z", i)));
        assertEquals(number("1", "1"), formula.evaluate(i, null));
        assertThrows(IllegalArgumentException.class, () -> formula.evaluate(i));
        assertThrows(IllegalArgumentException.class, () -> formula.evaluate(Map.of("unused", i)));
        assertThrows(IllegalArgumentException.class, () -> formula.evaluate(Map.of("z", i, "w", i)));
        assertEquals("No value has been set for variable 'z'",
                assertThrows(IllegalArgumentException.class, () -> formula.evaluate(null, i)).getMessage());
    }

    @ParameterizedTest
    @EnumSource(Strategy.class)
    void theNameIIsReserved(final Strategy strategy) {
        final Formula variable = Formula.parse("x + 1", "x", "i");
        assertEquals("In complex mode 'i' is reserved for the imaginary unit: it can not be a variable",
                assertThrows(IllegalArgumentException.class,
                        () -> variable.toDecimalComplex(FIFTY_DIGITS, strategy)).getMessage());
        final Syntax constant = Syntax.builder().constant(ConstantDef.ofComplex("i", Complex.of(5))).build();
        assertThrows(IllegalArgumentException.class,
                () -> Formula.parse("i + 1", constant).toDecimalComplex(FIFTY_DIGITS, strategy));
        final Syntax function =
                Syntax.builder().without("i").function(FunctionDef.of("i", 1, args -> -args[0])).build();
        assertThrows(IllegalArgumentException.class,
                () -> Formula.parse("i(2)", function).toDecimalComplex(FIFTY_DIGITS, strategy));
    }

    @ParameterizedTest
    @ValueSource(strings = {"floor(2.5 + i)", "ceil(i)", "(3 + i) % 2", "3 % i"})
    void whatOnlyRealNumbersHaveFailsForOthers(final String source) {
        for (final Strategy strategy : Strategy.values()) {
            final DecimalComplexFormula formula = Formula.parse(source).toDecimalComplex(FIFTY_DIGITS, strategy);
            final ArithmeticException e = assertThrows(ArithmeticException.class, formula::evaluate);
            assertTrue(e.getMessage().contains("needs real numbers"), e.getMessage());
        }
    }

    @Test
    void aFunctionWithoutAnImplementationForComplexNumbersTakesRealOnes() {
        final Syntax syntax = Syntax.builder()
                .function(FunctionDef.of("twice", 1, args -> 2 * args[0],
                        (context, args) -> args[0].multiply(BigDecimal.TWO, context)))
                .operator(OperatorDef.builder().symbol(">").precedence(4)
                        .doubleBody(args -> args[0] > args[1] ? 1 : 0)
                        .decimalBody((context, args) ->
                                args[0].compareTo(args[1]) > 0 ? BigDecimal.ONE : BigDecimal.ZERO)
                        .build())
                .build();
        for (final Strategy strategy : Strategy.values()) {
            assertEquals(number("9", "0"),
                    Formula.parse("twice(4) + (3 > 2)", syntax).toDecimalComplex(FIFTY_DIGITS, strategy).evaluate());
            assertEquals(number("4", "0"),
                    Formula.parse("twice(sqrt(-4) * -i)", syntax).toDecimalComplex(FIFTY_DIGITS, strategy).evaluate());
            final DecimalComplexFormula formula =
                    Formula.parse("twice(1 + i)", syntax).toDecimalComplex(FIFTY_DIGITS, strategy);
            assertEquals("'twice' needs real numbers, but got 1 + 1i",
                    assertThrows(ArithmeticException.class, formula::evaluate).getMessage());
            assertThrows(ArithmeticException.class,
                    () -> Formula.parse("i > 2", syntax).toDecimalComplex(FIFTY_DIGITS, strategy).evaluate());
        }
    }

    @ParameterizedTest
    @EnumSource(Strategy.class)
    void aFunctionForDoubleOnlyIsRefused(final Strategy strategy) {
        final Syntax syntax = Syntax.builder()
                .function(FunctionDef.builder().name("twice")
                        .doubleBody(args -> 2 * args[0])
                        .complexBody(args -> args[0].multiply(2))
                        .build())
                .build();
        final Formula formula = Formula.parse("twice(4)", syntax);
        assertEquals(Complex.of(8), formula.toComplex(strategy).evaluate());
        assertEquals("'twice' has no BigDecimal implementation", assertThrows(UnsupportedOperationException.class,
                () -> formula.toDecimalComplex(FIFTY_DIGITS, strategy)).getMessage());
    }

    @Test
    void customDefinitionsCanHaveAnImplementationForComplexNumbers() {
        final Syntax syntax = Syntax.builder()
                .function(FunctionDef.builder().name("norm")
                        .doubleBody(args -> args[0] * args[0])
                        .decimalComplexBody((context, args) -> DecimalComplex.of(
                                args[0].multiply(args[0].conjugate(), context).re()))
                        .build())
                .function(FunctionDef.builder().name("total").arity(1, FunctionDef.UNLIMITED)
                        .doubleBody(args -> 0)
                        .decimalComplexBody((context, args) -> Stream.of(args)
                                .reduce(DecimalComplex.ZERO, (sum, next) -> sum.add(next, context)))
                        .build())
                .operator(OperatorDef.builder().symbol("'").fixity(Fixity.POSTFIX)
                        .precedence(OperatorDef.PRECEDENCE_POWER + 1)
                        .doubleBody(args -> args[0])
                        .decimalComplexBody((context, args) -> args[0].conjugate())
                        .build())
                .constant(ConstantDef.ofComplex("j", Complex.I))
                .constant(ConstantDef.ofComplex("half", new Complex(0.5, -0.5)))
                .variable("z")
                .build();
        for (final Parser parser : PARSERS) {
            for (final Strategy strategy : Strategy.values()) {
                final DecimalComplexFormula formula =
                        Formula.parse("norm(z) + total(z, z', 1, 2j) + j'", syntax, parser)
                                .toDecimalComplex(FIFTY_DIGITS, strategy);
                assertEquals(number("32", "1"), formula.evaluate(number("3", "4")));
            }
        }
        assertEquals(number("0.5", "-0.5"), Formula.parse("half", syntax).toDecimalComplex().evaluate(Map.of()));
    }

    @Test
    void theStepsCanBeTraced() {
        final Formula formula = Formula.parse("sqrt(z) i", "z");
        final List<String> steps = new ArrayList<>();
        final DecimalComplex result = new DecimalComplexStackEvaluator(formula.program(), MathContext.DECIMAL32)
                .trace(new DecimalComplex[] {number("-4", "0")},
                        (instruction, stack) -> steps.add(instruction + " " + stack));
        assertEquals(number("-2", "0"), result);
        assertEquals(List.of("load z [-4]", "apply sqrt/1 [2i]", "push i [2i, 1i]", "apply */2 [-2]"), steps);
    }

    @Test
    void aLongExpressionNeedsTheStack() {
        final String source = "i" + " + i".repeat(5000);
        assertEquals(number("0", "5001"),
                Formula.parse(source).toDecimalComplex(FIFTY_DIGITS, Strategy.STACK).evaluate());
        assertThrows(IllegalArgumentException.class,
                () -> Formula.parse(source).toDecimalComplex(FIFTY_DIGITS, Strategy.TREE));
    }

    @Test
    void farFromTheAxisATangentKeepsItsSmallPart() {
        // sinh and cosh are not needed there: beyond about 2E9 they would not fit a BigDecimal
        final MathContext context = new MathContext(30);
        final BigDecimal small = Formula.parse("sin(2)/(cosh(400) + cos(2))").toDecimal(context).evaluate();
        final BigDecimal tolerance = small.abs().movePointLeft(28);
        final DecimalComplex hyperbolic = Formula.parse("tanh(200 + i)").toDecimalComplex(context).evaluate();
        assertEquals(0, BigDecimal.ONE.compareTo(hyperbolic.re()));
        assertTrue(hyperbolic.im().subtract(small).abs().compareTo(tolerance) <= 0, hyperbolic::toString);
        final DecimalComplex circular = Formula.parse("tan(1 - 200i)").toDecimalComplex(context).evaluate();
        assertTrue(circular.re().subtract(small).abs().compareTo(tolerance) <= 0, circular::toString);
        assertEquals(0, BigDecimal.ONE.negate().compareTo(circular.im()));
    }

    @Test
    void aPartThatIsZeroHasNoScale() {
        // The difference is 0E-59, which is not equal to 0 as a BigDecimal
        assertEquals(DecimalComplex.ONE, complex("sqrt(2) i - sqrt(2) i + 1"));
        assertEquals(DecimalComplex.I, complex("sqrt(2) - sqrt(2) + i"));
    }

    @Test
    void aPowerThatIsNotWholeKeepsItsDigits() {
        // In double precision the digits before the point of exponent * log(base) are lost
        final Formula formula = Formula.parse("100000000001^(1 + i)");
        final DecimalComplex power = formula.toDecimalComplex(new MathContext(30)).evaluate();
        final DecimalComplex precise = formula.toDecimalComplex(new MathContext(60)).evaluate();
        assertEquals(precise.round(new MathContext(29)), power.round(new MathContext(29)));
    }
}
