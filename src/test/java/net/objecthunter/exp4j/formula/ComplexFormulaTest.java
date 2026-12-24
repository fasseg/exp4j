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
import net.objecthunter.exp4j.eval.ComplexStackEvaluator;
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
import java.util.stream.DoubleStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ComplexFormulaTest {

    private static final List<Parser> PARSERS =
            List.of(new PrattParser(), new ShuntingYardParser(), new RecursiveDescentParser());

    private static Complex complex(final String source) {
        return Formula.parse(source).toComplex().evaluate();
    }

    private static void assertClose(final Complex expected, final Complex actual, final String message) {
        final double tolerance = 1e-14 * Math.max(1d, expected.abs());
        assertTrue(expected.subtract(actual).abs() <= tolerance,
                () -> message + ": expected " + expected + " but was " + actual);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            sqrt(-4)            | 0     | 2
            (-4)^0.5            | 0     | 2
            -4^0.5              | -2    | 0
            i^2                 | -1    | 0
            i^3                 | 0     | -1
            i i                 | -1    | 0
            2i^2                | -2    | 0
            (2i)^2              | -4    | 0
            (1 + i)^4           | -4    | 0
            (1 + 2i)(3 - i)     | 5     | 5
            1/i                 | 0     | -1
            -i                  | 0     | -1
            3 - -2i             | 3     | 2
            1e3i                | 0     | 1000
            cbrt(-8)            | -2    | 0
            abs(3 + 4i)         | 5     | 0
            re(3 + 4i)          | 3     | 0
            im(3 + 4i)          | 4     | 0
            conj(3 + 4i)        | 3     | -4
            signum(3 + 4i)      | 0.6   | 0.8
            signum(0)           | 0     | 0
            arg(-2)             | 3.141592653589793 | 0
            arg(0)              | 0     | 0
            log2(-8)            | 3     | 4.532360141827194
            log10(-100)         | 2     | 1.3643763538418412
            0^0                 | 1     | 0
            7 % 3               | 1     | 0
            floor(-2.5)         | -3    | 0
            ceil(2.5)           | 3     | 0
            """)
    void exactResults(final String source, final double re, final double im) {
        assertEquals(new Complex(re, im), complex(source), source);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            e^(i pi)            | -1                   | 0
            exp(i pi/2)         | 0                    | 1
            log(-1)             | 0                    | 3.141592653589793
            (-8)^(1/3)          | 1                    | 1.7320508075688772
            sqrt(i)             | 0.7071067811865476   | 0.7071067811865476
            arg(i)              | 1.5707963267948966   | 0
            arg(-1 - i)         | -2.356194490192345   | 0
            (2 + 3i)/(4 - 5i)   | -0.17073170731707318 | 0.5365853658536586
            sin(i)              | 0                    | 1.1752011936438014
            cos(i)              | 1.5430806348152437   | 0
            csc(i)              | 0                    | -0.8509181282393216
            tan(1 + i)          | 0.2717525853195118   | 1.0839233273386946
            tanh(1 + i)         | 1.0839233273386946   | 0.2717525853195118
            exp(1 + i)          | 1.4686939399158851   | 2.2873552871788423
            i^i                 | 0.20787957635076193  | 0
            2^i                 | 0.7692389013639721   | 0.6389612763136348
            asin(2)             | 1.5707963267948966   | -1.3169578969248166
            asin(-2)            | -1.5707963267948966  | 1.3169578969248166
            acos(2)             | 0                    | 1.3169578969248166
            acos(-2)            | 3.141592653589793    | -1.3169578969248166
            atan(2i)            | 1.5707963267948966   | 0.5493061443340549
            atan(-2i)           | -1.5707963267948966  | -0.5493061443340549
            logb(2, -8)         | 3                    | 4.532360141827194
            toradian(180 + 90i) | 3.141592653589793    | 1.5707963267948966
            todegree(pi i)      | 0                    | 180
            sinh(i pi/2)        | 0                    | 1
            cosh(i pi)          | -1                   | 0
            sec(i)              | 0.6480542736638855   | 0
            cot(i)              | 0                    | -1.3130352854993312
            csch(i)             | 0                    | -1.1883951057781212
            sech(i)             | 1.8508157176809255   | 0
            coth(i)             | 0                    | -0.6420926159343306
            expm1(1e-10i)       | -5e-21               | 1e-10
            log1p(1e-10i)       | 5e-21                | 1e-10
            pow(1 + i, 0.5)     | 1.09868411346781     | 0.45508986056222733
            """)
    void resultsOfEveryParserAndStrategy(final String source, final double re, final double im) {
        final Complex expected = new Complex(re, im);
        for (final Parser parser : PARSERS) {
            final Formula formula = Formula.parse(source, Syntax.standard(), parser);
            for (final Strategy strategy : Strategy.values()) {
                assertClose(expected, formula.toComplex(strategy).evaluate(),
                        source + " " + parser.getClass().getSimpleName() + " " + strategy);
            }
        }
    }

    @Test
    void aRealExpressionGivesExactlyTheDoubleResult() {
        final Random random = new Random(11);
        for (final String source : FormulaTest.ALL_FUNCTIONS) {
            final Formula formula = Formula.parse(source, "x", "y");
            for (int i = 0; i < 20; i++) {
                final double x = 0.05 + 0.9 * random.nextDouble();
                final double y = 0.05 + 3 * random.nextDouble();
                final Complex expected = Complex.of(formula.toDouble().evaluate(x, y));
                final Complex[] values = {Complex.of(x), Complex.of(y)};
                assertEquals(expected, formula.toComplex(Strategy.STACK).evaluate(values), source);
                assertEquals(expected, formula.toComplex(Strategy.TREE).evaluate(values), source);
            }
        }
    }

    @Test
    void whereDoubleModeGivesNaNThereIsAComplexResult() {
        final Random random = new Random(12);
        int continued = 0;
        for (final String source : FormulaTest.ALL_FUNCTIONS) {
            final Formula formula = Formula.parse(source, "x", "y");
            for (int i = 0; i < 40; i++) {
                final double x = 6 * random.nextDouble() - 3;
                final double y = 6 * random.nextDouble() - 3;
                final double real = formula.toDouble().evaluate(x, y);
                final Complex result = formula.toComplex().evaluate(Complex.of(x), Complex.of(y));
                if (Double.isNaN(real)) {
                    assertFalse(result.isNaN(), source + " for " + x + ", " + y);
                    assertFalse(result.isReal(), source + " for " + x + ", " + y);
                    continued++;
                } else {
                    assertEquals(Complex.of(real), result, source + " for " + x + ", " + y);
                }
            }
        }
        assertTrue(continued > 100, "only " + continued + " cases outside the real domain");
    }

    /** The values where rounding, overflow and the domains of the functions show. */
    private static final double[] SPECIAL = {0, 1, -1, 0.5, -2.5, 1e-300, 1e200, -1e200, 1e308,
        Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, Double.NaN};

    @Test
    void everyBuiltinContinuesDoubleModeForSpecialValues() {
        for (final String source : FormulaTest.ALL_FUNCTIONS) {
            final Formula formula = Formula.parse(source, "x", "y");
            for (final double x : SPECIAL) {
                for (final double y : SPECIAL) {
                    final String where = source + " for " + x + ", " + y;
                    final ComplexFormula complex = formula.toComplex();
                    final double real;
                    try {
                        real = formula.toDouble().evaluate(x, y);
                    } catch (final ArithmeticException e) {
                        assertEquals(e.getMessage(), assertThrows(ArithmeticException.class,
                                () -> complex.evaluate(Complex.of(x), Complex.of(y)), where).getMessage());
                        continue;
                    }
                    if (!Double.isNaN(real)) {
                        assertEquals(Complex.of(real), complex.evaluate(Complex.of(x), Complex.of(y)), where);
                    }
                }
            }
        }
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            csch(1000 + i)              | 0         | 0
            sech(1000 + i)              | 0         | 0
            csc(1000i)                  | 0         | 0
            sin(1000i)                  | 0         | Infinity
            cos(1000i)                  | Infinity  | 0
            (1e200i)^2                  | -Infinity | 0
            i^1026                      | -1        | 0
            i^-3                        | 0         | 1
            signum(1.5e308 + 1.5e308i)  | 0.7071067811865476 | 0.7071067811865476
            log(1.5e308 + 1.5e308i)     | 709.9482473405542  | 0.7853981633974483
            log2(1.5e308 + 1.5e308i)    | 1024.2388157260289  | 1.1330900354567985
            i * (1e200 + 1)^2           | 0         | Infinity
            """)
    void largeNumbersDoNotBecomeNaN(final String source, final double re, final double im) {
        final Complex result = complex(source);
        if (Double.isInfinite(re) || Double.isInfinite(im)) {
            assertEquals(new Complex(re, im), result, source);
        } else {
            assertClose(new Complex(re, im), result, source);
        }
    }

    @Test
    void aNaNWithoutAComplexResultStaysReal() {
        assertEquals(Complex.of(Double.NaN), complex("log(0) * 0"));
        assertEquals(Complex.of(Double.NaN), complex("floor(log(0) * 0)"));
        assertEquals(Complex.of(Double.NaN), complex("(log(0) * 0) % 2"));
    }

    @Test
    void theImaginaryPartOfNoRealResultIsUnknownInDoubleMode() {
        assertTrue(Double.isNaN(Formula.parse("im(sqrt(-4))").toDouble().evaluate()));
        assertEquals(Complex.of(2), complex("im(sqrt(-4))"));
        assertEquals(0d, Formula.parse("im(4)").toDouble().evaluate());
    }

    @Test
    void aMissingValueIsReported() {
        final ComplexFormula formula = Formula.parse("z + 1", "z", "unused").toComplex();
        final IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> formula.evaluate(null, Complex.ONE));
        assertEquals("No value has been set for variable 'z'", e.getMessage());
        assertEquals(new Complex(1, 1), formula.evaluate(Complex.I, null));
    }

    @Test
    void variablesTakeComplexValues() {
        final ComplexFormula step = Formula.parse("z^2 + c", "z", "c").toComplex();
        assertEquals(new Complex(-2.5, 3), step.evaluate(new Complex(1, 2), new Complex(0.5, -1)));
        assertEquals(Complex.ZERO, step.evaluate(Map.of("z", Complex.I, "c", Complex.ONE)));
        assertEquals("z^2 + c", step.formula().source());
    }

    @Test
    void theValuesAreChecked() {
        final ComplexFormula formula = Formula.parse("z + 1", "z", "unused").toComplex();
        assertEquals(new Complex(1, 1), formula.evaluate(Map.of("z", Complex.I)));
        assertThrows(IllegalArgumentException.class, () -> formula.evaluate(Complex.I));
        assertThrows(IllegalArgumentException.class, () -> formula.evaluate(Map.of("unused", Complex.I)));
        assertThrows(IllegalArgumentException.class, () -> formula.evaluate(Map.of("z", Complex.I, "w", Complex.I)));
    }

    @ParameterizedTest
    @EnumSource(Strategy.class)
    void aVariableNamedIIsOnlyForTheOtherModes(final Strategy strategy) {
        final Formula formula = Formula.parse("2i + 1", "i");
        assertEquals(7d, formula.toDouble(strategy).evaluate(3));
        assertEquals(0, formula.toDecimal(MathContext.DECIMAL64, strategy).evaluate(BigDecimal.valueOf(3))
                .compareTo(BigDecimal.valueOf(7)));
        final IllegalArgumentException e =
                assertThrows(IllegalArgumentException.class, () -> formula.toComplex(strategy));
        assertEquals("In complex mode 'i' is reserved for the imaginary unit: it can not be a variable",
                e.getMessage());
    }

    @Test
    void theNameIIsReservedEvenIfTheExpressionDoesNotUseIt() {
        final Formula formula = Formula.parse("x + 1", "x", "i");
        assertEquals(3d, formula.toDouble().evaluate(2, 0));
        assertThrows(IllegalArgumentException.class, formula::toComplex);
    }

    @Test
    void nothingElseCanBeNamedIInComplexMode() {
        final Syntax constant = Syntax.builder().constant(ConstantDef.ofComplex("i", Complex.of(5))).build();
        assertEquals(6d, Formula.parse("i + 1", constant).toDouble().evaluate());
        assertEquals("In complex mode 'i' is reserved for the imaginary unit: it can not be another constant",
                assertThrows(IllegalArgumentException.class,
                        () -> Formula.parse("i + 1", constant).toComplex()).getMessage());

        final FunctionDef negate = FunctionDef.of("i", 1, args -> -args[0]);
        final Syntax function = Syntax.builder().without("i").function(negate).build();
        assertEquals(-2d, Formula.parse("i(2)", function).toDouble().evaluate());
        assertEquals("In complex mode 'i' is reserved for the imaginary unit: it can not be a function",
                assertThrows(IllegalArgumentException.class,
                        () -> Formula.parse("i(2)", function).toComplex()).getMessage());
    }

    @Test
    void theImaginaryUnitCanBeAddedOrLeftOut() {
        final Syntax added = Syntax.emptyBuilder().builtinOperators("*").builtinConstants("i").build();
        assertEquals(Complex.of(-1), Formula.parse("i * i", added).toComplex().evaluate());
        final Syntax same = Syntax.builder().constant(ConstantDef.ofComplex("i", Complex.I)).build();
        assertEquals(new Complex(0, 2), Formula.parse("2i", same).toComplex().evaluate());
        final Syntax without = Syntax.builder().without("i").variable("x").build();
        assertEquals(Complex.of(3), Formula.parse("x + 1", without).toComplex().evaluate(Complex.of(2)));
    }

    @ParameterizedTest
    @EnumSource(Strategy.class)
    void theOtherModesRefuseTheImaginaryUnit(final Strategy strategy) {
        final Formula formula = Formula.parse("2i + 1");
        final IllegalArgumentException e =
                assertThrows(IllegalArgumentException.class, () -> formula.toDouble(strategy));
        assertEquals("The constant 'i' is not a real number: it needs complex mode", e.getMessage());
        assertEquals(e.getMessage(), assertThrows(IllegalArgumentException.class,
                () -> formula.toDecimal(MathContext.DECIMAL64, strategy)).getMessage());
        assertEquals(new Complex(1, 2), formula.toComplex(strategy).evaluate());
    }

    @ParameterizedTest
    @ValueSource(strings = {"floor(2.5 + i)", "ceil(i)", "(3 + i) % 2", "3 % i"})
    void whatOnlyRealNumbersHaveFailsForOthers(final String source) {
        for (final Strategy strategy : Strategy.values()) {
            final ComplexFormula formula = Formula.parse(source).toComplex(strategy);
            final ArithmeticException e = assertThrows(ArithmeticException.class, formula::evaluate);
            assertTrue(e.getMessage().contains("needs real numbers"), e.getMessage());
        }
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            1/(i - i)    | Division by zero!
            i/0          | Division by zero!
            1/0          | Division by zero!
            csc(0)       | Division by zero in cosecant!
            coth(i - i)  | Division by zero in hyperbolic cotangent!
            """)
    void divisionByZeroFailsAsInDoubleMode(final String source, final String message) {
        assertEquals(message, assertThrows(ArithmeticException.class, () -> complex(source)).getMessage());
    }

    @Test
    void aFunctionWithoutAComplexBodyTakesRealNumbers() {
        final Syntax syntax = Syntax.builder()
                .function(FunctionDef.of("twice", 1, args -> 2 * args[0]))
                .operator(OperatorDef.builder().symbol(">").precedence(4)
                        .doubleBody(args -> args[0] > args[1] ? 1 : 0).build())
                .build();
        for (final Strategy strategy : Strategy.values()) {
            assertEquals(Complex.of(9), Formula.parse("twice(4) + (3 > 2)", syntax).toComplex(strategy).evaluate());
            assertEquals(Complex.of(4), Formula.parse("twice(sqrt(-4) * -i)", syntax).toComplex(strategy).evaluate());
            final ArithmeticException e = assertThrows(ArithmeticException.class,
                    () -> Formula.parse("twice(1 + i)", syntax).toComplex(strategy).evaluate());
            assertEquals("'twice' needs real numbers, but got 1.0 + 1.0i", e.getMessage());
            assertThrows(ArithmeticException.class,
                    () -> Formula.parse("i > 2", syntax).toComplex(strategy).evaluate());
        }
    }

    @Test
    void customDefinitionsCanHaveAComplexBody() {
        final Syntax syntax = Syntax.builder()
                .function(FunctionDef.builder().name("norm")
                        .doubleBody(args -> args[0] * args[0])
                        .complexBody(args -> Complex.of(args[0].re() * args[0].re() + args[0].im() * args[0].im()))
                        .build())
                .function(FunctionDef.builder().name("total").arity(1, FunctionDef.UNLIMITED)
                        .doubleBody(args -> DoubleStream.of(args).sum())
                        .complexBody(args -> Stream.of(args).reduce(Complex.ZERO, Complex::add))
                        .build())
                .operator(OperatorDef.builder().symbol("'").fixity(Fixity.POSTFIX)
                        .precedence(OperatorDef.PRECEDENCE_POWER + 1)
                        .doubleBody(args -> args[0])
                        .complexBody(args -> args[0].conjugate())
                        .build())
                .constant(ConstantDef.ofComplex("j", Complex.I))
                .variable("z")
                .build();
        for (final Parser parser : PARSERS) {
            for (final Strategy strategy : Strategy.values()) {
                final ComplexFormula formula =
                        Formula.parse("norm(z) + total(z, z', 1, 2j) + j'", syntax, parser).toComplex(strategy);
                assertEquals(new Complex(32, 1), formula.evaluate(new Complex(3, 4)));
            }
        }
        assertEquals(9d, Formula.parse("norm(z)", syntax).toDouble().evaluate(3));
        assertThrows(IllegalArgumentException.class, () -> Formula.parse("2j", syntax).toDouble());
    }

    @Test
    void theStepsCanBeTraced() {
        final Formula formula = Formula.parse("sqrt(z) i", "z");
        final List<String> steps = new ArrayList<>();
        final Complex result = new ComplexStackEvaluator(formula.program()).trace(new Complex[] {Complex.of(-4)},
                (instruction, stack) -> steps.add(instruction + " " + stack));
        assertEquals(Complex.of(-2), result);
        assertEquals(List.of("load z [-4.0]", "apply sqrt/1 [2.0i]", "push i [2.0i, 1.0i]", "apply */2 [-2.0]"),
                steps);
    }

    @Test
    void aLongExpressionNeedsTheStack() {
        final String source = "i" + " + i".repeat(5000);
        assertEquals(new Complex(0, 5001), Formula.parse(source).toComplex(Strategy.STACK).evaluate());
        assertThrows(IllegalArgumentException.class, () -> Formula.parse(source).toComplex(Strategy.TREE));
    }

    @Test
    void theNewFunctionsWorkInTheRealModesToo() {
        final Formula formula = Formula.parse("re(x) + im(x) + arg(x) + conj(x)", "x");
        assertEquals(-4 + Math.PI, formula.toDouble().evaluate(-2));
        assertEquals(4d, formula.toDouble().evaluate(2));
        assertEquals("-0.8584073464", formula.toDecimal(new MathContext(10))
                .evaluate(BigDecimal.valueOf(-2)).toPlainString());
    }
}
