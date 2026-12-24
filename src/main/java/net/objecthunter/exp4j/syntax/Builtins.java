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

import net.objecthunter.exp4j.decimal.DecimalConstants;
import net.objecthunter.exp4j.decimal.DecimalMath;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.function.DoubleUnaryOperator;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The operators, functions and constants every expression can use.
 */
final class Builtins {

    /** Exact remainders need one digit per power of ten between the operands. */
    private static final int MAX_REMAINDER_DIGITS = 10_000;

    static final OperatorDef MULTIPLICATION = OperatorDef.builder()
            .symbol("*").fixity(Fixity.INFIX_LEFT).precedence(OperatorDef.PRECEDENCE_MULTIPLICATION)
            .doubleBody(DoubleBody.binary((a, b) -> a * b))
            .decimalBody((mc, args) -> args[0].multiply(args[1], mc))
            .build();

    static final OperatorDef DIVISION = OperatorDef.builder()
            .symbol("/").fixity(Fixity.INFIX_LEFT).precedence(OperatorDef.PRECEDENCE_MULTIPLICATION)
            .doubleBody(DoubleBody.binary((a, b) -> a / nonZero(b, "Division by zero!")))
            .decimalBody((mc, args) -> args[0].divide(nonZero(args[1], "Division by zero!"), mc))
            .build();

    static final List<OperatorDef> OPERATORS = List.of(
            MULTIPLICATION,
            DIVISION,
            OperatorDef.builder()
                    .symbol("+").fixity(Fixity.INFIX_LEFT).precedence(OperatorDef.PRECEDENCE_ADDITION)
                    .doubleBody(DoubleBody.binary(Double::sum))
                    .decimalBody((mc, args) -> args[0].add(args[1], mc))
                    .build(),
            OperatorDef.builder()
                    .symbol("-").fixity(Fixity.INFIX_LEFT).precedence(OperatorDef.PRECEDENCE_ADDITION)
                    .doubleBody(DoubleBody.binary((a, b) -> a - b))
                    .decimalBody((mc, args) -> args[0].subtract(args[1], mc))
                    .build(),
            OperatorDef.builder()
                    .symbol("%").fixity(Fixity.INFIX_LEFT).precedence(OperatorDef.PRECEDENCE_MULTIPLICATION)
                    .doubleBody(DoubleBody.binary((a, b) -> a % nonZero(b, "Division by zero!")))
                    .decimalBody((mc, args) -> remainder(args[0], args[1]))
                    .build(),
            OperatorDef.builder()
                    .symbol("^").fixity(Fixity.INFIX_RIGHT).precedence(OperatorDef.PRECEDENCE_POWER)
                    .doubleBody(DoubleBody.binary(Math::pow))
                    .decimalBody((mc, args) -> DecimalMath.pow(args[0], args[1], mc))
                    .build(),
            OperatorDef.builder()
                    .symbol("-").fixity(Fixity.PREFIX).precedence(OperatorDef.PRECEDENCE_SIGN)
                    .doubleBody(DoubleBody.unary(a -> -a))
                    .decimalBody((mc, args) -> args[0].negate())
                    .build(),
            OperatorDef.builder()
                    .symbol("+").fixity(Fixity.PREFIX).precedence(OperatorDef.PRECEDENCE_SIGN)
                    .doubleBody(DoubleBody.unary(a -> a))
                    .decimalBody((mc, args) -> args[0])
                    .build());

    static final List<FunctionDef> FUNCTIONS = List.of(
            unary("abs", Math::abs, (x, mc) -> x.abs()),
            unary("signum", Builtins::signum, (x, mc) -> BigDecimal.valueOf(x.signum())),
            unary("ceil", Math::ceil, (x, mc) -> toInteger(x, RoundingMode.CEILING)),
            unary("floor", Math::floor, (x, mc) -> toInteger(x, RoundingMode.FLOOR)),
            unary("sqrt", Math::sqrt, DecimalMath::sqrt),
            unary("cbrt", Math::cbrt, DecimalMath::cbrt),
            unary("exp", Math::exp, DecimalMath::exp),
            unary("expm1", Math::expm1, DecimalMath::expm1),
            unary("log", Math::log, DecimalMath::ln),
            unary("log1p", Math::log1p, DecimalMath::log1p),
            unary("log2", Builtins::log2, DecimalMath::log2),
            unary("log10", Math::log10, DecimalMath::log10),
            FunctionDef.of("logb", 2,
                    DoubleBody.binary((base, x) -> Math.log(x) / Math.log(base)),
                    (mc, args) -> DecimalMath.logb(args[0], args[1], mc)),
            FunctionDef.of("pow", 2,
                    DoubleBody.binary(Math::pow),
                    (mc, args) -> DecimalMath.pow(args[0], args[1], mc)),
            unary("sin", Math::sin, DecimalMath::sin),
            unary("cos", Math::cos, DecimalMath::cos),
            unary("tan", Math::tan, DecimalMath::tan),
            reciprocal("csc", "cosecant", Math::sin, DecimalMath::sin),
            reciprocal("sec", "secant", Math::cos, DecimalMath::cos),
            reciprocal("cot", "cotangent", Math::tan, DecimalMath::tan),
            unary("asin", Math::asin, DecimalMath::asin),
            unary("acos", Math::acos, DecimalMath::acos),
            unary("atan", Math::atan, DecimalMath::atan),
            unary("sinh", Math::sinh, DecimalMath::sinh),
            unary("cosh", Math::cosh, DecimalMath::cosh),
            unary("tanh", Math::tanh, DecimalMath::tanh),
            reciprocal("csch", "hyperbolic cosecant", Math::sinh, DecimalMath::sinh),
            reciprocal("sech", "hyperbolic secant", Math::cosh, DecimalMath::cosh),
            reciprocal("coth", "hyperbolic cotangent", Math::tanh, DecimalMath::tanh),
            unary("toradian", Math::toRadians, DecimalMath::toRadians),
            unary("todegree", Math::toDegrees, DecimalMath::toDegrees));

    static final List<ConstantDef> CONSTANTS = List.of(
            new ConstantDef("pi", Math.PI, DecimalConstants::pi),
            new ConstantDef("π", Math.PI, DecimalConstants::pi),
            new ConstantDef("e", Math.E, DecimalConstants::e),
            new ConstantDef("φ", (1d + Math.sqrt(5d)) / 2d, DecimalConstants::phi));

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

    @FunctionalInterface
    private interface DecimalFunction {
        BigDecimal apply(BigDecimal x, MathContext context);
    }

    private static FunctionDef unary(final String name, final DoubleUnaryOperator doubleFunction,
                                     final DecimalFunction decimalFunction) {
        return FunctionDef.of(name, 1, DoubleBody.unary(doubleFunction),
                (mc, args) -> decimalFunction.apply(args[0], mc));
    }

    private static FunctionDef reciprocal(final String name, final String title, final DoubleUnaryOperator doubleFunction,
                                          final DecimalFunction decimalFunction) {
        final String problem = "Division by zero in " + title + "!";
        return unary(name,
                x -> 1d / nonZero(doubleFunction.applyAsDouble(x), problem),
                (x, mc) -> BigDecimal.ONE.divide(nonZero(decimalFunction.apply(x, mc), problem), mc));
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

    private static double signum(final double x) {
        return x > 0 ? 1 : x < 0 ? -1 : 0;
    }

    private static double log2(final double x) {
        // Powers of two are exact; the quotient below can be one rounding error off
        final int exponent = Math.getExponent(x);
        return x == Math.scalb(1d, exponent) ? exponent : Math.log(x) / Math.log(2d);
    }

    private static BigDecimal remainder(final BigDecimal dividend, final BigDecimal divisor) {
        nonZero(divisor, "Division by zero!");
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
