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

import net.objecthunter.exp4j.eval.DecimalStackEvaluator;
import net.objecthunter.exp4j.eval.DoubleStackEvaluator;
import net.objecthunter.exp4j.eval.Instruction;
import net.objecthunter.exp4j.eval.Program;
import net.objecthunter.exp4j.eval.Strategy;
import net.objecthunter.exp4j.syntax.DoubleBody;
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
import java.math.RoundingMode;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.stream.DoubleStream;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FormulaTest {

    /** Uses every built-in function with arguments in its domain. */
    static final List<String> ALL_FUNCTIONS = List.of(
            "abs(-x)", "signum(-x)", "ceil(7x)", "floor(7x)", "sqrt(x)", "cbrt(x)", "exp(x)", "expm1(x)", "log(x)",
            "log1p(x)", "log2(x)", "log10(x)", "logb(3, x)", "pow(x, y)", "sin(x)", "cos(x)", "tan(x)", "csc(x)",
            "sec(x)", "cot(x)", "asin(x)", "acos(x)", "atan(x)", "sinh(x)", "cosh(x)", "tanh(x)", "csch(x)",
            "sech(x)", "coth(x)", "toradian(x)", "todegree(x)", "re(x)", "im(x)", "arg(x)", "conj(x)", "x+y", "x-y",
            "x*y", "x/y", "7x%y", "x^y", "-x", "+x",
            "pi*π*e*φ", "2 sin(x)^2 - 3/(y + 1) + -x^2 % 0.3");

    private static void assertDecimal(final String expected, final BigDecimal actual) {
        assertEquals(0, new BigDecimal(expected).compareTo(actual), () -> "expected " + expected + " but was " + actual);
    }

    private static BigDecimal decimal(final String source, final int digits) {
        return Formula.parse(source).toDecimal(new MathContext(digits)).evaluate();
    }

    @Test
    void documentationExample() {
        final Formula formula = Formula.parse("3 sin(y) - 2/(x - 2)", "x", "y");
        final double expected = 3 * Math.sin(3.14) - 2 / (2.3 - 2);
        assertEquals(expected, formula.toDouble().evaluate(Map.of("x", 2.3, "y", 3.14)));
        assertEquals(expected, formula.toDouble().evaluate(2.3, 3.14));
        final BigDecimal precise = formula.toDecimal(new MathContext(50))
                .evaluate(Map.of("x", new BigDecimal("2.3"), "y", new BigDecimal("3.14")));
        assertEquals(50, precise.precision());
        assertEquals(expected, precise.doubleValue(), 1e-14);
    }

    @Test
    void functionListIsComplete() {
        for (final FunctionDef function : Syntax.standard().functions()) {
            assertTrue(ALL_FUNCTIONS.stream().anyMatch(source -> source.startsWith(function.name() + "(")),
                    function.name());
            assertTrue(function.decimalBody().isPresent(), function.name());
        }
    }

    @Test
    void bothModesAndStrategiesAgree() {
        final Random random = new Random(3);
        for (final String source : ALL_FUNCTIONS) {
            final Formula formula = Formula.parse(source, "x", "y");
            for (int i = 0; i < 20; i++) {
                final double x = 0.05 + 0.9 * random.nextDouble();
                final double y = 0.05 + 3 * random.nextDouble();
                final double stack = formula.toDouble(Strategy.STACK).evaluate(x, y);
                assertEquals(stack, formula.toDouble(Strategy.TREE).evaluate(x, y), source);

                final BigDecimal[] values = {new BigDecimal(x), new BigDecimal(y)};
                final MathContext context = new MathContext(40);
                final BigDecimal precise = formula.toDecimal(context, Strategy.STACK).evaluate(values);
                assertEquals(precise, formula.toDecimal(context, Strategy.TREE).evaluate(values), source);
                assertEquals(precise.doubleValue(), stack, Math.max(1e-13, Math.abs(stack) * 1e-13), source);
            }
        }
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            0.1+0.2          | 0.3
            1/3*3            | 1
            2^100            | 1267650600228229401496703205376
            2^-2             | 0.25
            4^0.5            | 2
            sqrt(2)^2        | 2
            log2(536870912)  | 29
            logb(2, 8)       | 3
            log10(1000)      | 3
            cbrt(-27)        | -3
            -7 % 3           | -1
            floor(-0.5)      | -1
            ceil(-0.5)       | 0
            floor(2.7)       | 2
            ceil(1E-900000000) | 1
            floor(1E+900000000) | 1E+900000000
            0^0              | 1
            """)
    void exactDecimalResults(final String source, final String expected) {
        assertDecimal(expected, decimal(source, 34));
    }

    @Test
    void constantsHaveFullPrecision() {
        // Published digits, rounded to 50 places
        assertDecimal("3.1415926535897932384626433832795028841971693993751", decimal("pi", 50));
        assertDecimal("2.7182818284590452353602874713526624977572470937000", decimal("e", 50));
        assertDecimal("1.6180339887498948482045868343656381177203091798058", decimal("φ", 50));
        assertEquals((1 + Math.sqrt(5)) / 2, Formula.parse("φ").toDouble().evaluate());
    }

    @Test
    void theRequestedRoundingIsUsed() {
        final Formula formula = Formula.parse("2/3");
        assertDecimal("0.667", formula.toDecimal(new MathContext(3, RoundingMode.HALF_UP)).evaluate());
        assertDecimal("0.666", formula.toDecimal(new MathContext(3, RoundingMode.DOWN)).evaluate());
    }

    @Test
    void doubleModeKeepsNanAndInfinity() {
        assertTrue(Double.isNaN(Formula.parse("sqrt(-1)").toDouble().evaluate()));
        assertEquals(Double.NEGATIVE_INFINITY, Formula.parse("log(0)").toDouble().evaluate());
        assertEquals(1d, Formula.parse("coth(1000)").toDouble().evaluate());
    }

    @ParameterizedTest
    @ValueSource(strings = {"1/0", "1 % 0", "cot(0)", "csc(0)", "csch(0)"})
    void divisionByZeroFailsInBothModes(final String source) {
        final Formula formula = Formula.parse(source);
        assertThrows(ArithmeticException.class, () -> formula.toDouble().evaluate());
        assertThrows(ArithmeticException.class, () -> formula.toDecimal().evaluate());
    }

    @ParameterizedTest
    @ValueSource(strings = {"sqrt(-1)", "log(0)", "log(-1)", "asin(2)", "(-8)^0.5", "0^-1", "coth(0)", "1E99999999999",
            "sin(1E1000000)", "1E1000000 % 3", "10^10^10^10"})
    void decimalModeRejectsWhatItCanNotRepresent(final String source) {
        assertTimeoutPreemptively(Duration.ofSeconds(5), () ->
                assertThrows(ArithmeticException.class, () -> decimal(source, 34)));
    }

    @Test
    void unlimitedPrecisionIsRejected() {
        final Formula formula = Formula.parse("1/4");
        assertThrows(IllegalArgumentException.class, () -> formula.toDecimal(MathContext.UNLIMITED));
    }

    @Test
    void variablesAreChecked() {
        final DoubleFormula formula = Formula.parse("x + 1", "x", "unused").toDouble();
        assertEquals(3, formula.evaluate(Map.of("x", 2d)));
        assertEquals(3, formula.evaluate(2, 0));
        assertThrows(IllegalArgumentException.class, () -> formula.evaluate(Map.of()));
        assertThrows(IllegalArgumentException.class, () -> formula.evaluate(Map.of("x", 1d, "typo", 1d)));
        assertThrows(IllegalArgumentException.class, () -> formula.evaluate(1));
    }

    @ParameterizedTest
    @EnumSource(Strategy.class)
    void customFunctionsAndOperators(final Strategy strategy) {
        final Syntax syntax = Syntax.builder()
                .function(FunctionDef.of("half", 1, args -> args[0] / 2,
                        (mc, args) -> args[0].divide(BigDecimal.TWO, mc)))
                .function(FunctionDef.of("max3", 3, args -> Math.max(args[0], Math.max(args[1], args[2])),
                        (mc, args) -> args[0].max(args[1]).max(args[2])))
                .operator(OperatorDef.builder().symbol("!").fixity(Fixity.POSTFIX)
                        .precedence(OperatorDef.PRECEDENCE_POWER + 1)
                        .doubleBody(args -> factorial((int) args[0]).doubleValue())
                        .decimalBody((mc, args) -> factorial(args[0].intValueExact()))
                        .build())
                .build();
        final Formula formula = Formula.parse("half(5) + max3(1, 30!/29!, 2)", syntax);
        assertEquals(32.5, formula.toDouble(strategy).evaluate());
        assertDecimal("32.5", formula.toDecimal(MathContext.DECIMAL128, strategy).evaluate());
    }

    private static BigDecimal factorial(final int n) {
        return IntStream.rangeClosed(1, n).mapToObj(BigDecimal::valueOf).reduce(BigDecimal.ONE, BigDecimal::multiply);
    }

    /** One function with any number of arguments, one with a range, and two with a body for a single count. */
    private static final Syntax VARYING = Syntax.builder()
            .variable("x")
            .function(FunctionDef.builder().name("sum").arity(0, FunctionDef.UNLIMITED)
                    .doubleBody(args -> DoubleStream.of(args).sum())
                    .decimalBody((mc, args) -> Stream.of(args).reduce(BigDecimal.ZERO, BigDecimal::add))
                    .build())
            .function(FunctionDef.builder().name("percentage").arity(1, 2)
                    .doubleBody(args -> args.length == 1 ? args[0] / 100 : args[0] * args[1] / 100)
                    .decimalBody((mc, args) -> (args.length == 1 ? args[0] : args[0].multiply(args[1]))
                            .divide(BigDecimal.valueOf(100), mc))
                    .build())
            .function(FunctionDef.builder().name("first").arity(1, 3)
                    .doubleBody(DoubleBody.unary(a -> a))
                    .decimalBody((mc, args) -> args[0])
                    .build())
            .function(FunctionDef.builder().name("minus").arity(2, 3)
                    .doubleBody(DoubleBody.binary((a, b) -> a - b))
                    .decimalBody((mc, args) -> args[0].subtract(args[1]))
                    .build())
            .build();

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            sum()                                         | 0
            sum(x)                                        | 4
            sum(1, 2, 3, x, 5)                            | 15
            percentage(50)                                | 0.5
            percentage(50, 200)                           | 100
            sum(1, percentage(50, sum(100, 100)), sum())  | 101
            first(7) + first(7, 8) + first(7, 8, 9)       | 21
            minus(9, 2) * minus(9, 2, 100)                | 49
            2 sum(x, 1)^2 - sum() + -sum(1, 1, 1)         | 47
            sum(sum(sum(1), 2), sum(3, sum(4, 5, 6)), 7)  | 28
            """)
    void functionsTakeVaryingArgumentCounts(final String source, final String expected) {
        final List<Parser> parsers = List.of(new PrattParser(), new ShuntingYardParser(), new RecursiveDescentParser());
        for (final Parser parser : parsers) {
            final Formula formula = Formula.parse(source, VARYING, parser);
            for (final Strategy strategy : Strategy.values()) {
                final String combination = parser.getClass().getSimpleName() + " " + strategy;
                assertEquals(Double.parseDouble(expected), formula.toDouble(strategy).evaluate(4), combination);
                assertDecimal(expected,
                        formula.toDecimal(MathContext.DECIMAL128, strategy).evaluate(BigDecimal.valueOf(4)));
            }
        }
    }

    @Test
    void anInstructionKnowsItsArgumentCount() {
        final Formula formula = Formula.parse("sum(1, 2, x) + sum()", VARYING);
        assertEquals(List.of("push 1", "push 2", "load x", "apply sum/3", "apply sum/0", "apply +/2"),
                formula.program().instructions().stream().map(Instruction::toString).toList());
        assertEquals(3, formula.program().stackSize());
    }

    @Test
    void theStackIsCorrectAfterEveryCall() {
        final Program program = Formula.parse("sum(1, 2, x) - sum() - first(5, 6)", VARYING).program();
        final List<String> expected = List.of("[1.0]", "[1.0, 2.0]", "[1.0, 2.0, 4.0]", "[7.0]", "[7.0, 0.0]",
                "[7.0]", "[7.0, 5.0]", "[7.0, 5.0, 6.0]", "[7.0, 5.0]", "[2.0]");
        final List<String> doubles = new ArrayList<>();
        new DoubleStackEvaluator(program).trace(new double[]{4}, (instruction, stack) -> doubles.add(stack.toString()));
        assertEquals(expected, doubles);
        final List<String> decimals = new ArrayList<>();
        new DecimalStackEvaluator(program, MathContext.DECIMAL128).trace(new BigDecimal[]{new BigDecimal("4.0")},
                (instruction, stack) -> decimals.add(stack.stream().map(BigDecimal::doubleValue).toList().toString()));
        assertEquals(expected, decimals);
    }

    @Test
    void anInstructionRejectsACountItsTargetDoesNotTake() {
        final FunctionDef percentage = VARYING.function("percentage").orElseThrow();
        final OperatorDef plus = Syntax.standard().trailingOperator("+").orElseThrow();
        assertEquals(2, new Instruction.Apply(percentage, 2).argumentCount());
        assertThrows(IllegalArgumentException.class, () -> new Instruction.Apply(percentage, 3));
        assertThrows(IllegalArgumentException.class, () -> new Instruction.Apply(plus, 3));
        // Without a count only a fixed number of arguments is unambiguous
        assertEquals(new Instruction.Apply(plus, 2), new Instruction.Apply(plus));
        assertThrows(IllegalArgumentException.class, () -> new Instruction.Apply(percentage));
    }

    @Test
    void aCallCanHaveVeryManyArguments() {
        final String source = "sum(" + "x,".repeat(9_999) + "x)";
        for (final Parser parser : List.of(new PrattParser(), new ShuntingYardParser(), new RecursiveDescentParser())) {
            final Formula formula = Formula.parse(source, VARYING, parser);
            for (final Strategy strategy : Strategy.values()) {
                assertEquals(40_000, formula.toDouble(strategy).evaluate(4));
            }
            assertDecimal("40000", formula.toDecimal().evaluate(BigDecimal.valueOf(4)));
        }
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            2 × x + (x ≤ 3) × 10 | 3 | 16
            2 × x + (x ≤ 3) × 10 | 4 | 8
            x≤-1 × -2            | 2 | 1
            90° × x + x°         | 4 | 2.02222222222222
            """)
    void operatorsCanUseAnySymbol(final String source, final String x, final String expected) {
        final Syntax syntax = Syntax.builder()
                .variable("x")
                .operator(OperatorDef.builder().symbol("≤").precedence(OperatorDef.PRECEDENCE_ADDITION - 1)
                        .doubleBody(args -> args[0] <= args[1] ? 1 : 0)
                        .decimalBody((mc, args) -> args[0].compareTo(args[1]) <= 0 ? BigDecimal.ONE : BigDecimal.ZERO)
                        .build())
                .operator(OperatorDef.builder().symbol("×").precedence(OperatorDef.PRECEDENCE_MULTIPLICATION)
                        .doubleBody(args -> args[0] * args[1])
                        .decimalBody((mc, args) -> args[0].multiply(args[1], mc))
                        .build())
                .operator(OperatorDef.builder().symbol("°").fixity(Fixity.POSTFIX)
                        .precedence(OperatorDef.PRECEDENCE_POWER + 1)
                        .doubleBody(args -> args[0] / 180)
                        .decimalBody((mc, args) -> args[0].divide(BigDecimal.valueOf(180), mc))
                        .build())
                .build();
        for (final Parser parser : List.of(new PrattParser(), new ShuntingYardParser(), new RecursiveDescentParser())) {
            final Formula formula = Formula.parse(source, syntax, parser);
            for (final Strategy strategy : Strategy.values()) {
                assertEquals(Double.parseDouble(expected), formula.toDouble(strategy).evaluate(Double.parseDouble(x)),
                        1e-12, parser.getClass().getSimpleName() + " " + strategy);
                assertEquals(0, new BigDecimal(expected).compareTo(formula.toDecimal(new MathContext(20), strategy)
                        .evaluate(new BigDecimal(x)).round(new MathContext(15))));
            }
        }
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            sqrt(x) + 2x - 1      | 20
            2 sqrt(x)(x - 1)      | 48
            -x + x x              | 72
            ((x))                 | 9
            """)
    void aSyntaxWithOnlySomeBuiltinsCalculates(final String source, final String expected) {
        final Syntax syntax = Syntax.emptyBuilder()
                .variable("x").builtinOperators("+", "-").builtinFunctions("sqrt").build();
        for (final Parser parser : List.of(new PrattParser(), new ShuntingYardParser(), new RecursiveDescentParser())) {
            final Formula formula = Formula.parse(source, syntax, parser);
            for (final Strategy strategy : Strategy.values()) {
                assertEquals(Double.parseDouble(expected), formula.toDouble(strategy).evaluate(9),
                        parser.getClass().getSimpleName() + " " + strategy);
                assertDecimal(expected,
                        formula.toDecimal(MathContext.DECIMAL128, strategy).evaluate(BigDecimal.valueOf(9)));
            }
        }
        assertThrows(IllegalArgumentException.class, () -> Formula.parse("sin(x)", syntax));
        assertThrows(IllegalArgumentException.class, () -> Formula.parse("x * 2", syntax));
    }

    @Test
    void theLogarithmOfInfinityIsInfinite() {
        assertEquals(Double.POSITIVE_INFINITY, Formula.parse("log2(1e400)").toDouble().evaluate());
        assertEquals(1023d, Formula.parse("log2(8.98846567431158e307)").toDouble().evaluate());
    }

    @ParameterizedTest
    @EnumSource(Strategy.class)
    void decimalModeNeverFallsBackToDouble(final Strategy strategy) {
        final Syntax syntax = Syntax.builder().function(FunctionDef.of("half", 1, args -> args[0] / 2)).build();
        final Formula formula = Formula.parse("half(5)", syntax);
        assertEquals(2.5, formula.toDouble(strategy).evaluate());
        assertThrows(UnsupportedOperationException.class,
                () -> formula.toDecimal(MathContext.DECIMAL128, strategy));
    }

    @Test
    void longSumsNeedTheStackStrategy() {
        final Formula formula = Formula.parse("1" + "+1".repeat(20_000));
        assertEquals(20_001, formula.toDouble().evaluate());
        assertDecimal("20001", formula.toDecimal().evaluate());
        assertThrows(IllegalArgumentException.class, () -> formula.toDouble(Strategy.TREE));
        assertEquals(1000, Formula.parse("1" + "+1".repeat(999)).toDouble(Strategy.TREE).evaluate());
    }

    @ParameterizedTest
    @EnumSource(Strategy.class)
    void formulasCanBeSharedBetweenThreads(final Strategy strategy) {
        final Formula formula = Formula.parse("x^2 + sin(x) - pow(x, 3)", "x");
        final DoubleFormula shared = formula.toDouble(strategy);
        final DecimalFormula sharedDecimal = formula.toDecimal(MathContext.DECIMAL64, strategy);
        IntStream.range(0, 100_000).parallel().forEach(i ->
                assertEquals(Math.pow(i, 2) + Math.sin(i) - Math.pow(i, 3), shared.evaluate((double) i)));
        final List<BigDecimal> expected = IntStream.range(0, 500)
                .mapToObj(i -> formula.toDecimal(MathContext.DECIMAL64).evaluate(BigDecimal.valueOf(i))).toList();
        assertEquals(expected, IntStream.range(0, 500).parallel()
                .mapToObj(i -> sharedDecimal.evaluate(BigDecimal.valueOf(i))).toList());
    }
}
