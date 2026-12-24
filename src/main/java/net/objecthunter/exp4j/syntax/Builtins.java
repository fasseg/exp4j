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
import net.objecthunter.exp4j.complex.DecimalComplex;
import net.objecthunter.exp4j.complex.DecimalComplexMath;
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
 * Complex mode continues {@code double} mode: for real arguments each of them gives the {@code double} result, and
 * the complex implementation only answers where that is NaN, as for {@code sqrt(-1)}. In the same way the complex
 * BigDecimal mode continues BigDecimal mode: it answers where that has no result.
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

    @FunctionalInterface
    private interface DecimalComplexFunction {
        DecimalComplex apply(DecimalComplex z, MathContext context);
    }

    @FunctionalInterface
    private interface DecimalComplexOperator {
        DecimalComplex apply(DecimalComplex a, DecimalComplex b, MathContext context);
    }

    /** The implementations of something that takes one number. */
    private record UnaryVersions(DoubleUnaryOperator real, DecimalFunction decimal, UnaryOperator<Complex> complex,
                                 DecimalComplexFunction decimalComplex) {
    }

    /** The implementations of something that takes two numbers. */
    private record BinaryVersions(DoubleBinaryOperator real, DecimalOperator decimal,
                                  BinaryOperator<Complex> complex, DecimalComplexOperator decimalComplex) {
    }

    private static final BinaryVersions POWER = new BinaryVersions(
            Math::pow, DecimalMath::pow, ComplexMath::pow, DecimalComplexMath::pow);

    private static final UnaryVersions SIN = new UnaryVersions(
            Math::sin, DecimalMath::sin, ComplexMath::sin, DecimalComplexMath::sin);
    private static final UnaryVersions COS = new UnaryVersions(
            Math::cos, DecimalMath::cos, ComplexMath::cos, DecimalComplexMath::cos);
    private static final UnaryVersions TAN = new UnaryVersions(
            Math::tan, DecimalMath::tan, ComplexMath::tan, DecimalComplexMath::tan);
    private static final UnaryVersions SINH = new UnaryVersions(
            Math::sinh, DecimalMath::sinh, ComplexMath::sinh, DecimalComplexMath::sinh);
    private static final UnaryVersions COSH = new UnaryVersions(
            Math::cosh, DecimalMath::cosh, ComplexMath::cosh, DecimalComplexMath::cosh);
    private static final UnaryVersions TANH = new UnaryVersions(
            Math::tanh, DecimalMath::tanh, ComplexMath::tanh, DecimalComplexMath::tanh);

    static final OperatorDef MULTIPLICATION = infix("*", Fixity.INFIX_LEFT, OperatorDef.PRECEDENCE_MULTIPLICATION,
            new BinaryVersions(
                    (a, b) -> a * b, (a, b, mc) -> a.multiply(b, mc), Complex::multiply, DecimalComplex::multiply));

    static final OperatorDef DIVISION = infix("/", Fixity.INFIX_LEFT, OperatorDef.PRECEDENCE_MULTIPLICATION,
            new BinaryVersions(
                    (a, b) -> a / nonZero(b, DIVISION_BY_ZERO),
                    (a, b, mc) -> a.divide(nonZero(b, DIVISION_BY_ZERO), mc),
                    (a, b) -> a.divide(nonZero(b, DIVISION_BY_ZERO)),
                    (a, b, mc) -> a.divide(nonZero(b, DIVISION_BY_ZERO), mc)));

    static final List<OperatorDef> OPERATORS = List.of(
            MULTIPLICATION,
            DIVISION,
            infix("+", Fixity.INFIX_LEFT, OperatorDef.PRECEDENCE_ADDITION,
                    new BinaryVersions(Double::sum, (a, b, mc) -> a.add(b, mc), Complex::add, DecimalComplex::add)),
            infix("-", Fixity.INFIX_LEFT, OperatorDef.PRECEDENCE_ADDITION,
                    new BinaryVersions(
                            (a, b) -> a - b, (a, b, mc) -> a.subtract(b, mc), Complex::subtract,
                            DecimalComplex::subtract)),
            // The remainder is for real numbers only
            OperatorDef.builder()
                    .symbol("%").fixity(Fixity.INFIX_LEFT).precedence(OperatorDef.PRECEDENCE_MULTIPLICATION)
                    .doubleBody(DoubleBody.binary((a, b) -> a % nonZero(b, DIVISION_BY_ZERO)))
                    .decimalBody((mc, args) -> remainder(args[0], args[1]))
                    .build(),
            infix("^", Fixity.INFIX_RIGHT, OperatorDef.PRECEDENCE_POWER, POWER),
            prefix("-", new UnaryVersions(a -> -a, (x, mc) -> x.negate(), Complex::negate, (z, mc) -> z.negate())),
            prefix("+", new UnaryVersions(a -> a, (x, mc) -> x, z -> z, (z, mc) -> z)));

    static final List<FunctionDef> FUNCTIONS = List.of(
            function("abs", new UnaryVersions(
                    Math::abs, (x, mc) -> x.abs(), z -> Complex.of(z.abs()),
                    // A real number is not rounded, as in BigDecimal mode
                    (z, mc) -> DecimalComplex.of(z.isReal() ? z.re().abs() : z.abs(mc)))),
            function("signum", new UnaryVersions(
                    Builtins::signum, (x, mc) -> BigDecimal.valueOf(x.signum()), ComplexMath::signum,
                    DecimalComplexMath::signum)),
            realOnly("ceil", Math::ceil, (x, mc) -> toInteger(x, RoundingMode.CEILING)),
            realOnly("floor", Math::floor, (x, mc) -> toInteger(x, RoundingMode.FLOOR)),
            function("sqrt", new UnaryVersions(
                    Math::sqrt, DecimalMath::sqrt, ComplexMath::sqrt, DecimalComplexMath::sqrt)),
            // Math.cbrt has a result for every real number, so cbrt(-8) is -2 in complex mode too
            function("cbrt", new UnaryVersions(
                    Math::cbrt, DecimalMath::cbrt, ComplexMath::cbrt,
                    // As in BigDecimal mode, the root of a negative number is the real one and not the principal one
                    (z, mc) -> z.isReal()
                            ? DecimalComplex.of(DecimalMath.cbrt(z.re(), mc))
                            : DecimalComplexMath.cbrt(z, mc))),
            function("exp", new UnaryVersions(
                    Math::exp, DecimalMath::exp, ComplexMath::exp, DecimalComplexMath::exp)),
            function("expm1", new UnaryVersions(
                    Math::expm1, DecimalMath::expm1, ComplexMath::expm1, DecimalComplexMath::expm1)),
            function("log", new UnaryVersions(
                    Math::log, DecimalMath::ln, ComplexMath::log, DecimalComplexMath::log)),
            function("log1p", new UnaryVersions(
                    Math::log1p, DecimalMath::log1p, ComplexMath::log1p, DecimalComplexMath::log1p)),
            function("log2", new UnaryVersions(
                    Builtins::log2, DecimalMath::log2, ComplexMath::log2, DecimalComplexMath::log2)),
            function("log10", new UnaryVersions(
                    Math::log10, DecimalMath::log10, ComplexMath::log10, DecimalComplexMath::log10)),
            function("logb", new BinaryVersions(
                    (base, x) -> Math.log(x) / Math.log(base),
                    DecimalMath::logb,
                    (base, x) -> ComplexMath.log(x).divide(ComplexMath.log(base)),
                    DecimalComplexMath::logb)),
            function("pow", POWER),
            function("sin", SIN),
            function("cos", COS),
            function("tan", TAN),
            reciprocal("csc", "cosecant", SIN),
            reciprocal("sec", "secant", COS),
            reciprocal("cot", "cotangent", TAN),
            function("asin", new UnaryVersions(
                    Math::asin, DecimalMath::asin, ComplexMath::asin, DecimalComplexMath::asin)),
            function("acos", new UnaryVersions(
                    Math::acos, DecimalMath::acos, ComplexMath::acos, DecimalComplexMath::acos)),
            function("atan", new UnaryVersions(
                    Math::atan, DecimalMath::atan, ComplexMath::atan, DecimalComplexMath::atan)),
            function("sinh", SINH),
            function("cosh", COSH),
            function("tanh", TANH),
            reciprocal("csch", "hyperbolic cosecant", SINH),
            reciprocal("sech", "hyperbolic secant", COSH),
            reciprocal("coth", "hyperbolic cotangent", TANH),
            function("toradian", new UnaryVersions(Math::toRadians, DecimalMath::toRadians,
                    z -> new Complex(Math.toRadians(z.re()), Math.toRadians(z.im())),
                    (z, mc) -> new DecimalComplex(
                            DecimalMath.toRadians(z.re(), mc), DecimalMath.toRadians(z.im(), mc)))),
            function("todegree", new UnaryVersions(Math::toDegrees, DecimalMath::toDegrees,
                    z -> new Complex(Math.toDegrees(z.re()), Math.toDegrees(z.im())),
                    (z, mc) -> new DecimalComplex(
                            DecimalMath.toDegrees(z.re(), mc), DecimalMath.toDegrees(z.im(), mc)))),
            function("re", new UnaryVersions(
                    x -> x, (x, mc) -> x, z -> Complex.of(z.re()), (z, mc) -> DecimalComplex.of(z.re()))),
            function("im", new UnaryVersions(
                    x -> Double.isNaN(x) ? x : 0d, (x, mc) -> BigDecimal.ZERO, z -> Complex.of(z.im()),
                    (z, mc) -> z.isReal() ? DecimalComplex.ZERO : DecimalComplex.of(z.im()))),
            function("arg", new UnaryVersions(
                    Builtins::arg,
                    (x, mc) -> x.signum() < 0 ? DecimalConstants.pi(mc) : BigDecimal.ZERO,
                    z -> Complex.of(z.arg()),
                    (z, mc) -> DecimalComplex.of(z.arg(mc)))),
            function("conj", new UnaryVersions(
                    x -> x, (x, mc) -> x, Complex::conjugate, (z, mc) -> z.isReal() ? z : z.conjugate())));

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
                .decimalComplexBody((mc, args) -> versions.decimalComplex().apply(args[0], args[1], mc))
                .build();
    }

    private static OperatorDef prefix(final String symbol, final UnaryVersions versions) {
        return OperatorDef.builder()
                .symbol(symbol).fixity(Fixity.PREFIX).precedence(OperatorDef.PRECEDENCE_SIGN)
                .doubleBody(DoubleBody.unary(versions.real()))
                .decimalBody((mc, args) -> versions.decimal().apply(args[0], mc))
                .complexBody(complexBody(versions))
                .decimalComplexBody((mc, args) -> versions.decimalComplex().apply(args[0], mc))
                .build();
    }

    private static FunctionDef function(final String name, final UnaryVersions versions) {
        return FunctionDef.builder()
                .name(name)
                .doubleBody(DoubleBody.unary(versions.real()))
                .decimalBody((mc, args) -> versions.decimal().apply(args[0], mc))
                .complexBody(complexBody(versions))
                .decimalComplexBody((mc, args) -> versions.decimalComplex().apply(args[0], mc))
                .build();
    }

    private static FunctionDef function(final String name, final BinaryVersions versions) {
        return FunctionDef.builder()
                .name(name).arity(2)
                .doubleBody(DoubleBody.binary(versions.real()))
                .decimalBody((mc, args) -> versions.decimal().apply(args[0], args[1], mc))
                .complexBody(complexBody(versions))
                .decimalComplexBody((mc, args) -> versions.decimalComplex().apply(args[0], args[1], mc))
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
                z -> nonZero(of.complex().apply(z), problem).reciprocal(),
                (z, mc) -> nonZero(of.decimalComplex().apply(z, mc), problem).reciprocal(mc)));
    }

    /** Gives the {@code double} result for a real argument, unless that is NaN. */
    private static ComplexBody complexBody(final UnaryVersions versions) {
        return args -> {
            final Complex z = args[0];
            if (!z.isReal()) {
                return versions.complex().apply(z);
            }
            final double result = versions.real().applyAsDouble(z.re());
            return Double.isNaN(result) ? realIfNaN(versions.complex().apply(z)) : Complex.of(result);
        };
    }

    /** Gives the {@code double} result for real arguments, unless that is NaN. */
    private static ComplexBody complexBody(final BinaryVersions versions) {
        return args -> {
            if (!args[0].isReal() || !args[1].isReal()) {
                return versions.complex().apply(args[0], args[1]);
            }
            final double result = versions.real().applyAsDouble(args[0].re(), args[1].re());
            return Double.isNaN(result)
                    ? realIfNaN(versions.complex().apply(args[0], args[1]))
                    : Complex.of(result);
        };
    }

    /** Where there is no complex result either, as for infinity times zero, the NaN stays a real number. */
    private static Complex realIfNaN(final Complex z) {
        return z.isNaN() ? Complex.of(Double.NaN) : z;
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

    private static DecimalComplex nonZero(final DecimalComplex value, final String problem) {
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
        final boolean powerOfTwo = exponent <= Double.MAX_EXPONENT && x == Math.scalb(1d, exponent);
        return powerOfTwo ? exponent : Math.log(x) / Math.log(2d);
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
