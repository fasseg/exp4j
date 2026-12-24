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
package net.objecthunter.exp4j.syntax;

import net.objecthunter.exp4j.complex.Complex;
import net.objecthunter.exp4j.complex.ComplexMath;
import net.objecthunter.exp4j.decimal.DecimalConstants;
import net.objecthunter.exp4j.decimal.DecimalMath;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.function.BinaryOperator;
import java.util.function.DoubleBinaryOperator;
import java.util.function.DoubleUnaryOperator;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The operators, functions and constants every expression can use.
 * <p>
 * Complex mode continues {@code double} mode: real arguments give the {@code double} result, and the complex
 * implementation only answers where that is NaN, as for {@code sqrt(-1)}.
 */
final class Builtins {

    /** Exact remainders need one digit per power of ten between the operands. */
    private static final int MAX_REMAINDER_DIGITS = 10_000;

    private static final String DIVISION_BY_ZERO = "Division by zero!";

    @FunctionalInterface
    private interface DecimalFunction {
        BigDecimal apply(BigDecimal x, MathContext context);
    }

    @FunctionalInterface
    private interface DecimalOperator {
        BigDecimal apply(BigDecimal a, BigDecimal b, MathContext context);
    }

    /** The implementations of something that takes one number. */
    private record UnaryVersions(DoubleUnaryOperator real, DecimalFunction decimal, UnaryOperator<Complex> complex) {
    }

    /** The implementations of something that takes two numbers. */
    private record BinaryVersions(DoubleBinaryOperator real, DecimalOperator decimal,
                                  BinaryOperator<Complex> complex) {
    }

    private static final BinaryVersions POWER = new BinaryVersions(Math::pow, DecimalMath::pow, ComplexMath::pow);

    private static final UnaryVersions SIN = new UnaryVersions(Math::sin, DecimalMath::sin, ComplexMath::sin);
    private static final UnaryVersions COS = new UnaryVersions(Math::cos, DecimalMath::cos, ComplexMath::cos);
    private static final UnaryVersions TAN = new UnaryVersions(Math::tan, DecimalMath::tan, ComplexMath::tan);
    private static final UnaryVersions SINH = new UnaryVersions(Math::sinh, DecimalMath::sinh, ComplexMath::sinh);
    private static final UnaryVersions COSH = new UnaryVersions(Math::cosh, DecimalMath::cosh, ComplexMath::cosh);
    private static final UnaryVersions TANH = new UnaryVersions(Math::tanh, DecimalMath::tanh, ComplexMath::tanh);

    static final OperatorDef MULTIPLICATION = infix("*", Fixity.INFIX_LEFT, OperatorDef.PRECEDENCE_MULTIPLICATION,
            new BinaryVersions((a, b) -> a * b, (a, b, mc) -> a.multiply(b, mc), Complex::multiply));

    static final OperatorDef DIVISION = infix("/", Fixity.INFIX_LEFT, OperatorDef.PRECEDENCE_MULTIPLICATION,
            new BinaryVersions(
                    (a, b) -> a / nonZero(b, DIVISION_BY_ZERO),
                    (a, b, mc) -> a.divide(nonZero(b, DIVISION_BY_ZERO), mc),
                    (a, b) -> a.divide(nonZero(b, DIVISION_BY_ZERO))));

    static final List<OperatorDef> OPERATORS = List.of(
            MULTIPLICATION,
            DIVISION,
            infix("+", Fixity.INFIX_LEFT, OperatorDef.PRECEDENCE_ADDITION,
                    new BinaryVersions(Double::sum, (a, b, mc) -> a.add(b, mc), Complex::add)),
            infix("-", Fixity.INFIX_LEFT, OperatorDef.PRECEDENCE_ADDITION,
                    new BinaryVersions((a, b) -> a - b, (a, b, mc) -> a.subtract(b, mc), Complex::subtract)),
            // The remainder is for real numbers only
            OperatorDef.builder()
                    .symbol("%").fixity(Fixity.INFIX_LEFT).precedence(OperatorDef.PRECEDENCE_MULTIPLICATION)
                    .doubleBody(DoubleBody.binary((a, b) -> a % nonZero(b, DIVISION_BY_ZERO)))
                    .decimalBody((mc, args) -> remainder(args[0], args[1]))
                    .build(),
            infix("^", Fixity.INFIX_RIGHT, OperatorDef.PRECEDENCE_POWER, POWER),
            prefix("-", new UnaryVersions(a -> -a, (x, mc) -> x.negate(), Complex::negate)),
            prefix("+", new UnaryVersions(a -> a, (x, mc) -> x, z -> z)));

    static final List<FunctionDef> FUNCTIONS = List.of(
            function("abs", new UnaryVersions(Math::abs, (x, mc) -> x.abs(), z -> Complex.of(z.abs()))),
            function("signum", new UnaryVersions(
                    Builtins::signum, (x, mc) -> BigDecimal.valueOf(x.signum()), ComplexMath::signum)),
            realOnly("ceil", Math::ceil, (x, mc) -> toInteger(x, RoundingMode.CEILING)),
            realOnly("floor", Math::floor, (x, mc) -> toInteger(x, RoundingMode.FLOOR)),
            function("sqrt", new UnaryVersions(Math::sqrt, DecimalMath::sqrt, ComplexMath::sqrt)),
            // Math.cbrt has a result for every real number, so cbrt(-8) is -2 in complex mode too
            function("cbrt", new UnaryVersions(Math::cbrt, DecimalMath::cbrt, ComplexMath::cbrt)),
            function("exp", new UnaryVersions(Math::exp, DecimalMath::exp, ComplexMath::exp)),
            function("expm1", new UnaryVersions(Math::expm1, DecimalMath::expm1, ComplexMath::expm1)),
            function("log", new UnaryVersions(Math::log, DecimalMath::ln, ComplexMath::log)),
            function("log1p", new UnaryVersions(Math::log1p, DecimalMath::log1p, ComplexMath::log1p)),
            function("log2", new UnaryVersions(Builtins::log2, DecimalMath::log2, ComplexMath::log2)),
            function("log10", new UnaryVersions(Math::log10, DecimalMath::log10, ComplexMath::log10)),
            function("logb", new BinaryVersions(
                    (base, x) -> Math.log(x) / Math.log(base),
                    DecimalMath::logb,
                    (base, x) -> ComplexMath.log(x).divide(ComplexMath.log(base)))),
            function("pow", POWER),
            function("sin", SIN),
            function("cos", COS),
            function("tan", TAN),
            reciprocal("csc", "cosecant", SIN),
            reciprocal("sec", "secant", COS),
            reciprocal("cot", "cotangent", TAN),
            function("asin", new UnaryVersions(Math::asin, DecimalMath::asin, ComplexMath::asin)),
            function("acos", new UnaryVersions(Math::acos, DecimalMath::acos, ComplexMath::acos)),
            function("atan", new UnaryVersions(Math::atan, DecimalMath::atan, ComplexMath::atan)),
            function("sinh", SINH),
            function("cosh", COSH),
            function("tanh", TANH),
            reciprocal("csch", "hyperbolic cosecant", SINH),
            reciprocal("sech", "hyperbolic secant", COSH),
            reciprocal("coth", "hyperbolic cotangent", TANH),
            function("toradian", new UnaryVersions(Math::toRadians, DecimalMath::toRadians,
                    z -> new Complex(Math.toRadians(z.re()), Math.toRadians(z.im())))),
            function("todegree", new UnaryVersions(Math::toDegrees, DecimalMath::toDegrees,
                    z -> new Complex(Math.toDegrees(z.re()), Math.toDegrees(z.im())))),
            function("re", new UnaryVersions(x -> x, (x, mc) -> x, z -> Complex.of(z.re()))),
            function("im", new UnaryVersions(x -> 0d, (x, mc) -> BigDecimal.ZERO, z -> Complex.of(z.im()))),
            function("arg", new UnaryVersions(
                    Builtins::arg,
                    (x, mc) -> x.signum() < 0 ? DecimalConstants.pi(mc) : BigDecimal.ZERO,
                    z -> Complex.of(z.arg()))),
            function("conj", new UnaryVersions(x -> x, (x, mc) -> x, Complex::conjugate)));

    static final List<ConstantDef> CONSTANTS = List.of(
            new ConstantDef("pi", Math.PI, DecimalConstants::pi),
            new ConstantDef("π", Math.PI, DecimalConstants::pi),
            new ConstantDef("e", Math.E, DecimalConstants::e),
            new ConstantDef("φ", (1d + Math.sqrt(5d)) / 2d, DecimalConstants::phi),
            ConstantDef.ofComplex("i", Complex.I));

    static final Map<String, OperatorDef> PREFIX_OPERATORS = OPERATORS.stream()
            .filter(operator -> operator.fixity() == Fixity.PREFIX)
            .collect(Collectors.toUnmodifiableMap(OperatorDef::symbol, operator -> operator));

    /** Infix operators, with the obelus as a second symbol for division. */
    static final Map<String, OperatorDef> TRAILING_OPERATORS = Stream.concat(
                    OPERATORS.stream()
                            .filter(operator -> operator.fixity() != Fixity.PREFIX)
                            .map(operator -> Map.entry(operator.symbol(), operator)),
                    Stream.of(Map.entry("÷", DIVISION)))
            .collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, Map.Entry::getValue));

    static final Map<String, FunctionDef> FUNCTIONS_BY_NAME = FUNCTIONS.stream()
            .collect(Collectors.toUnmodifiableMap(FunctionDef::name, function -> function));

    static final Map<String, ConstantDef> CONSTANTS_BY_NAME = CONSTANTS.stream()
            .collect(Collectors.toUnmodifiableMap(ConstantDef::name, constant -> constant));

    static final int LONGEST_SYMBOL = 1;

    static final int LONGEST_NAME = FUNCTIONS.stream().mapToInt(function -> function.name().length()).max().orElseThrow();

    private Builtins() {
    }

    private static OperatorDef infix(final String symbol, final Fixity fixity, final int precedence,
                                     final BinaryVersions versions) {
        return OperatorDef.builder()
                .symbol(symbol).fixity(fixity).precedence(precedence)
                .doubleBody(DoubleBody.binary(versions.real()))
                .decimalBody((mc, args) -> versions.decimal().apply(args[0], args[1], mc))
                .complexBody(complexBody(versions))
                .build();
    }

    private static OperatorDef prefix(final String symbol, final UnaryVersions versions) {
        return OperatorDef.builder()
                .symbol(symbol).fixity(Fixity.PREFIX).precedence(OperatorDef.PRECEDENCE_SIGN)
                .doubleBody(DoubleBody.unary(versions.real()))
                .decimalBody((mc, args) -> versions.decimal().apply(args[0], mc))
                .complexBody(complexBody(versions))
                .build();
    }

    private static FunctionDef function(final String name, final UnaryVersions versions) {
        return FunctionDef.builder()
                .name(name)
                .doubleBody(DoubleBody.unary(versions.real()))
                .decimalBody((mc, args) -> versions.decimal().apply(args[0], mc))
                .complexBody(complexBody(versions))
                .build();
    }

    private static FunctionDef function(final String name, final BinaryVersions versions) {
        return FunctionDef.builder()
                .name(name).arity(2)
                .doubleBody(DoubleBody.binary(versions.real()))
                .decimalBody((mc, args) -> versions.decimal().apply(args[0], args[1], mc))
                .complexBody(complexBody(versions))
                .build();
    }

    /** A function that has no meaning for complex numbers. */
    private static FunctionDef realOnly(final String name, final DoubleUnaryOperator doubleFunction,
                                        final DecimalFunction decimalFunction) {
        return FunctionDef.of(name, 1, DoubleBody.unary(doubleFunction),
                (mc, args) -> decimalFunction.apply(args[0], mc));
    }

    private static FunctionDef reciprocal(final String name, final String title, final UnaryVersions of) {
        final String problem = "Division by zero in " + title + "!";
        return function(name, new UnaryVersions(
                x -> 1d / nonZero(of.real().applyAsDouble(x), problem),
                (x, mc) -> BigDecimal.ONE.divide(nonZero(of.decimal().apply(x, mc), problem), mc),
                z -> nonZero(of.complex().apply(z), problem).reciprocal()));
    }

    /** Gives the {@code double} result for a real argument, unless that is NaN. */
    private static ComplexBody complexBody(final UnaryVersions versions) {
        return args -> {
            final Complex z = args[0];
            if (z.isReal()) {
                final double result = versions.real().applyAsDouble(z.re());
                if (!Double.isNaN(result)) {
                    return Complex.of(result);
                }
            }
            return versions.complex().apply(z);
        };
    }

    /** Gives the {@code double} result for real arguments, unless that is NaN. */
    private static ComplexBody complexBody(final BinaryVersions versions) {
        return args -> {
            if (args[0].isReal() && args[1].isReal()) {
                final double result = versions.real().applyAsDouble(args[0].re(), args[1].re());
                if (!Double.isNaN(result)) {
                    return Complex.of(result);
                }
            }
            return versions.complex().apply(args[0], args[1]);
        };
    }

    private static double nonZero(final double value, final String problem) {
        if (value == 0d) {
            throw new ArithmeticException(problem);
        }
        return value;
    }

    private static BigDecimal nonZero(final BigDecimal value, final String problem) {
        if (value.signum() == 0) {
            throw new ArithmeticException(problem);
        }
        return value;
    }

    private static Complex nonZero(final Complex value, final String problem) {
        if (value.isZero()) {
            throw new ArithmeticException(problem);
        }
        return value;
    }

    private static double signum(final double x) {
        return x > 0 ? 1 : x < 0 ? -1 : 0;
    }

    /** The angle of a real number: pi if it is negative. */
    private static double arg(final double x) {
        return x < 0d ? Math.PI : x >= 0d ? 0d : Double.NaN;
    }

    private static double log2(final double x) {
        // Powers of two are exact; the quotient below can be one rounding error off
        final int exponent = Math.getExponent(x);
        return x == Math.scalb(1d, exponent) ? exponent : Math.log(x) / Math.log(2d);
    }

    private static BigDecimal remainder(final BigDecimal dividend, final BigDecimal divisor) {
        nonZero(divisor, DIVISION_BY_ZERO);
        if (dividend.signum() != 0 && magnitude(dividend) - magnitude(divisor) > MAX_REMAINDER_DIGITS) {
            throw new ArithmeticException("The operands of % differ by more than " + MAX_REMAINDER_DIGITS + " digits");
        }
        return dividend.remainder(divisor);
    }

    private static BigDecimal toInteger(final BigDecimal x, final RoundingMode mode) {
        if (x.scale() <= 0) {
            return x;
        }
        if (magnitude(x) <= 0) {
            // |x| < 1: avoids expanding numbers like 1E-1000000000
            final boolean awayFromZero = x.signum() == (mode == RoundingMode.CEILING ? 1 : -1);
            return awayFromZero ? BigDecimal.valueOf(x.signum()) : BigDecimal.ZERO;
        }
        return x.setScale(0, mode);
    }

    /** The number of digits before the decimal point; negative for small fractions. */
    private static long magnitude(final BigDecimal x) {
        return (long) x.precision() - x.scale();
    }
}
