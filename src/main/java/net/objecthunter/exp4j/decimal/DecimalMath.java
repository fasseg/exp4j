/*
 * Copyright 2014 Frank Asseg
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
package net.objecthunter.exp4j.decimal;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.Optional;
import java.util.function.IntFunction;

import static net.objecthunter.exp4j.decimal.Rounding.exact;
import static net.objecthunter.exp4j.decimal.Rounding.exponent;
import static net.objecthunter.exp4j.decimal.Rounding.nextTo;
import static net.objecthunter.exp4j.decimal.Rounding.ziv;

/**
 * Elementary functions on {@link BigDecimal}.
 *
 * <p>Results are within one unit in the last place of {@link MathContext#getPrecision()} and rounded with its rounding
 * mode. Arguments are used with all their digits. Exact results are returned as such, without trailing zeros.</p>
 *
 * <p>All methods throw an {@link IllegalArgumentException} for the precision 0 ({@link MathContext#UNLIMITED}), and an
 * {@link ArithmeticException} if the argument is outside the domain, if the result exceeds the exponent range of
 * {@code BigDecimal}, or if the rounding mode is {@link RoundingMode#UNNECESSARY} and the result is not exact.</p>
 */
public final class DecimalMath {
    /**
     * {@link #sin}, {@link #cos} and {@link #tan} reject arguments from 1E+10000 on. Their reduction needs as many
     * digits of pi as the argument has before the decimal point.
     */
    public static final int MAX_TRIGONOMETRIC_EXPONENT = 10_000;

    private static final BigDecimal MINUS_ONE = BigDecimal.ONE.negate();
    private static final BigDecimal STRAIGHT_ANGLE = BigDecimal.valueOf(180);

    private DecimalMath() {
    }

    // ---- exponential function and logarithms ----

    /**
     * Euler's number raised to a power.
     *
     * @param x  the exponent
     * @param mc precision and rounding mode
     * @return e^x
     */
    public static BigDecimal exp(final BigDecimal x, final MathContext mc) {
        requireFinitePrecision(mc);
        if (x.signum() == 0) {
            return BigDecimal.ONE;
        }
        if (exponent(x) < -mc.getPrecision() - 3) {
            return nextTo(BigDecimal.ONE, x.signum(), mc);
        }
        return ziv(mc, digits -> Approximation.exp(x, digits));
    }

    /**
     * e^x - 1, accurate for x near 0.
     *
     * @param x  the exponent
     * @param mc precision and rounding mode
     * @return e^x - 1
     */
    public static BigDecimal expm1(final BigDecimal x, final MathContext mc) {
        requireFinitePrecision(mc);
        if (x.signum() == 0) {
            return BigDecimal.ZERO;
        }
        if (isTiny(x, 1, mc)) {
            return nextTo(x, 1, mc);
        }
        if (x.signum() < 0 && isSaturated(x, mc)) {
            return nextTo(MINUS_ONE, 1, mc);
        }
        return ziv(mc, digits -> Approximation.expm1(x, digits));
    }

    /**
     * The natural logarithm.
     *
     * @param x  a positive number
     * @param mc precision and rounding mode
     * @return ln x
     * @throws ArithmeticException if x is 0 or negative
     */
    public static BigDecimal ln(final BigDecimal x, final MathContext mc) {
        requireFinitePrecision(mc);
        requirePositive(x, "Logarithm");
        if (isOne(x)) {
            return BigDecimal.ZERO;
        }
        return ziv(mc, digits -> Approximation.ln(x, digits));
    }

    /**
     * ln(1 + x), accurate for x near 0.
     *
     * @param x  a number greater than -1
     * @param mc precision and rounding mode
     * @return ln(1 + x)
     * @throws ArithmeticException if x is -1 or less
     */
    public static BigDecimal log1p(final BigDecimal x, final MathContext mc) {
        requireFinitePrecision(mc);
        if (x.compareTo(MINUS_ONE) <= 0) {
            throw new ArithmeticException("log1p is undefined for arguments of -1 or less: " + shorten(x));
        }
        if (x.signum() == 0) {
            return BigDecimal.ZERO;
        }
        if (isTiny(x, 1, mc)) {
            return nextTo(x, -1, mc);
        }
        return ziv(mc, digits -> Approximation.log1p(x, digits));
    }

    /**
     * The logarithm to base 2.
     *
     * @param x  a positive number
     * @param mc precision and rounding mode
     * @return log2 x
     * @throws ArithmeticException if x is 0 or negative
     */
    public static BigDecimal log2(final BigDecimal x, final MathContext mc) {
        return logarithm(Approximation.TWO, x, DecimalConstants::ln2To, mc);
    }

    /**
     * The logarithm to base 10.
     *
     * @param x  a positive number
     * @param mc precision and rounding mode
     * @return log10 x
     * @throws ArithmeticException if x is 0 or negative
     */
    public static BigDecimal log10(final BigDecimal x, final MathContext mc) {
        requireFinitePrecision(mc);
        requirePositive(x, "Logarithm");
        final BigDecimal stripped = x.stripTrailingZeros();
        if (stripped.unscaledValue().equals(BigInteger.ONE)) {
            return exact(BigDecimal.valueOf(-(long) stripped.scale()), mc);
        }
        return ziv(mc, digits -> quotient(
                Approximation.ln(x, digits + 2), DecimalConstants.ln10To(digits + 2), digits));
    }

    /**
     * The logarithm to any base.
     *
     * @param base a positive number other than 1
     * @param x    a positive number
     * @param mc   precision and rounding mode
     * @return ln x / ln base
     * @throws ArithmeticException if x or the base is 0 or negative, or if the base is 1
     */
    public static BigDecimal logb(final BigDecimal base, final BigDecimal x, final MathContext mc) {
        requireFinitePrecision(mc);
        requirePositive(base, "Logarithm to a base");
        if (isOne(base)) {
            throw new ArithmeticException("Logarithm to base 1 is undefined");
        }
        return logarithm(base, x, digits -> Approximation.ln(base, digits), mc);
    }

    // Change of base. The logarithm of the base is a parameter, as it is a cached constant for base 2.
    private static BigDecimal logarithm(final BigDecimal base, final BigDecimal x,
                                        final IntFunction<BigDecimal> lnBase, final MathContext mc) {
        requireFinitePrecision(mc);
        requirePositive(x, "Logarithm");
        if (isOne(x)) {
            return BigDecimal.ZERO;
        }
        final Optional<BigDecimal> exact = Powers.exactLog(base, x);
        if (exact.isPresent()) {
            return exact(exact.get(), mc);
        }
        return ziv(mc, digits -> quotient(Approximation.ln(x, digits + 2), lnBase.apply(digits + 2), digits));
    }

    // ---- powers and roots ----

    /**
     * Raises a number to a power. x^0 is 1 for every x, including 0.
     *
     * @param x  the base; if negative, the exponent must be an integer
     * @param y  the exponent
     * @param mc precision and rounding mode
     * @return x^y
     * @throws ArithmeticException for 0 to a negative power and for a negative base with a fractional exponent
     */
    public static BigDecimal pow(final BigDecimal x, final BigDecimal y, final MathContext mc) {
        requireFinitePrecision(mc);
        if (y.signum() == 0) {
            return BigDecimal.ONE;
        }
        if (x.signum() == 0) {
            if (y.signum() < 0) {
                throw new ArithmeticException("Zero cannot be raised to a negative power: " + shorten(y));
            }
            return BigDecimal.ZERO;
        }
        if (x.signum() < 0) {
            return powOfNegative(x, y, mc);
        }
        return isOne(x) ? BigDecimal.ONE : Powers.pow(x, y, mc);
    }

    // (-x)^y = x^y for even y and -(x^y) for odd y.
    private static BigDecimal powOfNegative(final BigDecimal x, final BigDecimal y, final MathContext mc) {
        final BigDecimal stripped = y.stripTrailingZeros();
        if (stripped.scale() > 0) {
            throw new ArithmeticException("A negative base requires an integer exponent: "
                    + shorten(x) + " ^ " + shorten(y));
        }
        final boolean odd = stripped.scale() == 0 && stripped.unscaledValue().testBit(0);
        return odd ? pow(x.negate(), y, mirrored(mc)).negate() : pow(x.negate(), y, mc);
    }

    /**
     * The square root.
     *
     * @param x  a number of at least 0
     * @param mc precision and rounding mode
     * @return the square root of x
     * @throws ArithmeticException if x is negative
     */
    public static BigDecimal sqrt(final BigDecimal x, final MathContext mc) {
        requireFinitePrecision(mc);
        if (x.signum() < 0) {
            throw new ArithmeticException("Square root is undefined for negative numbers: " + shorten(x));
        }
        return x.signum() == 0 ? BigDecimal.ZERO : Powers.root(x, 2, mc);
    }

    /**
     * The cube root. Negative arguments are valid: cbrt(-8) is -2.
     *
     * @param x  any number
     * @param mc precision and rounding mode
     * @return the cube root of x
     */
    public static BigDecimal cbrt(final BigDecimal x, final MathContext mc) {
        requireFinitePrecision(mc);
        if (x.signum() == 0) {
            return BigDecimal.ZERO;
        }
        return x.signum() > 0 ? Powers.root(x, 3, mc) : Powers.root(x.negate(), 3, mirrored(mc)).negate();
    }

    // ---- trigonometric functions ----

    /**
     * The sine.
     *
     * @param x  an angle in radians, below 1E+{@value #MAX_TRIGONOMETRIC_EXPONENT} in magnitude
     * @param mc precision and rounding mode
     * @return sin x
     * @throws ArithmeticException if the angle is too large
     */
    public static BigDecimal sin(final BigDecimal x, final MathContext mc) {
        requireFinitePrecision(mc);
        requireAngleInRange(x);
        if (x.signum() == 0) {
            return BigDecimal.ZERO;
        }
        if (isTiny(x, 2, mc)) {
            return nextTo(x, -x.signum(), mc);
        }
        return ziv(mc, digits -> Approximation.sin(x, digits));
    }

    /**
     * The cosine.
     *
     * @param x  an angle in radians, below 1E+{@value #MAX_TRIGONOMETRIC_EXPONENT} in magnitude
     * @param mc precision and rounding mode
     * @return cos x
     * @throws ArithmeticException if the angle is too large
     */
    public static BigDecimal cos(final BigDecimal x, final MathContext mc) {
        requireFinitePrecision(mc);
        requireAngleInRange(x);
        if (x.signum() == 0) {
            return BigDecimal.ONE;
        }
        if (exponent(x) * 2 < -mc.getPrecision() - 3) {
            return nextTo(BigDecimal.ONE, -1, mc);
        }
        return ziv(mc, digits -> Approximation.cos(x, digits));
    }

    /**
     * The tangent.
     *
     * @param x  an angle in radians, below 1E+{@value #MAX_TRIGONOMETRIC_EXPONENT} in magnitude
     * @param mc precision and rounding mode
     * @return tan x
     * @throws ArithmeticException if the angle is too large
     */
    public static BigDecimal tan(final BigDecimal x, final MathContext mc) {
        requireFinitePrecision(mc);
        requireAngleInRange(x);
        if (x.signum() == 0) {
            return BigDecimal.ZERO;
        }
        if (isTiny(x, 2, mc)) {
            return nextTo(x, x.signum(), mc);
        }
        return ziv(mc, digits -> Approximation.tan(x, digits));
    }

    /**
     * The inverse sine.
     *
     * @param x  a number from -1 to 1
     * @param mc precision and rounding mode
     * @return asin x in radians, from -pi/2 to pi/2
     * @throws ArithmeticException if x is outside [-1, 1]
     */
    public static BigDecimal asin(final BigDecimal x, final MathContext mc) {
        requireFinitePrecision(mc);
        requireUnitInterval(x, "asin");
        if (x.signum() == 0) {
            return BigDecimal.ZERO;
        }
        if (isTiny(x, 2, mc)) {
            return nextTo(x, x.signum(), mc);
        }
        return ziv(mc, digits -> Approximation.asin(x, digits));
    }

    /**
     * The inverse cosine.
     *
     * @param x  a number from -1 to 1
     * @param mc precision and rounding mode
     * @return acos x in radians, from 0 to pi
     * @throws ArithmeticException if x is outside [-1, 1]
     */
    public static BigDecimal acos(final BigDecimal x, final MathContext mc) {
        requireFinitePrecision(mc);
        requireUnitInterval(x, "acos");
        return isOne(x) ? BigDecimal.ZERO : ziv(mc, digits -> Approximation.acos(x, digits));
    }

    /**
     * The inverse tangent.
     *
     * @param x  any number
     * @param mc precision and rounding mode
     * @return atan x in radians, between -pi/2 and pi/2
     */
    public static BigDecimal atan(final BigDecimal x, final MathContext mc) {
        requireFinitePrecision(mc);
        if (x.signum() == 0) {
            return BigDecimal.ZERO;
        }
        if (isTiny(x, 2, mc)) {
            return nextTo(x, -x.signum(), mc);
        }
        return ziv(mc, digits -> Approximation.atan(x, digits));
    }

    // ---- hyperbolic functions ----

    /**
     * The hyperbolic sine.
     *
     * @param x  any number
     * @param mc precision and rounding mode
     * @return sinh x
     */
    public static BigDecimal sinh(final BigDecimal x, final MathContext mc) {
        requireFinitePrecision(mc);
        if (x.signum() == 0) {
            return BigDecimal.ZERO;
        }
        if (isTiny(x, 2, mc)) {
            return nextTo(x, x.signum(), mc);
        }
        return ziv(mc, digits -> Approximation.sinh(x, digits));
    }

    /**
     * The hyperbolic cosine.
     *
     * @param x  any number
     * @param mc precision and rounding mode
     * @return cosh x
     */
    public static BigDecimal cosh(final BigDecimal x, final MathContext mc) {
        requireFinitePrecision(mc);
        if (x.signum() == 0) {
            return BigDecimal.ONE;
        }
        if (exponent(x) * 2 < -mc.getPrecision() - 3) {
            return nextTo(BigDecimal.ONE, 1, mc);
        }
        return ziv(mc, digits -> Approximation.cosh(x, digits));
    }

    /**
     * The hyperbolic tangent.
     *
     * @param x  any number
     * @param mc precision and rounding mode
     * @return tanh x
     */
    public static BigDecimal tanh(final BigDecimal x, final MathContext mc) {
        requireFinitePrecision(mc);
        if (x.signum() == 0) {
            return BigDecimal.ZERO;
        }
        if (isTiny(x, 2, mc)) {
            return nextTo(x, -x.signum(), mc);
        }
        if (isSaturated(x, mc)) {
            return nextTo(BigDecimal.valueOf(x.signum()), -x.signum(), mc);
        }
        return ziv(mc, digits -> Approximation.tanh(x, digits));
    }

    // ---- angles ----

    /**
     * Converts degrees to radians.
     *
     * @param x  an angle in degrees
     * @param mc precision and rounding mode
     * @return x * pi / 180
     */
    public static BigDecimal toRadians(final BigDecimal x, final MathContext mc) {
        requireFinitePrecision(mc);
        if (x.signum() == 0) {
            return BigDecimal.ZERO;
        }
        return ziv(mc, digits -> quotient(
                x.multiply(DecimalConstants.piTo(digits + 2)), STRAIGHT_ANGLE, digits));
    }

    /**
     * Converts radians to degrees.
     *
     * @param x  an angle in radians
     * @param mc precision and rounding mode
     * @return x * 180 / pi
     */
    public static BigDecimal toDegrees(final BigDecimal x, final MathContext mc) {
        requireFinitePrecision(mc);
        if (x.signum() == 0) {
            return BigDecimal.ZERO;
        }
        return ziv(mc, digits -> quotient(
                x.multiply(STRAIGHT_ANGLE), DecimalConstants.piTo(digits + 2), digits));
    }

    // ---- helpers ----

    /**
     * Rejects {@link MathContext#UNLIMITED}: nearly all results have infinitely many digits.
     */
    static void requireFinitePrecision(final MathContext mc) {
        if (mc.getPrecision() == 0) {
            throw new IllegalArgumentException("A precision greater than 0 is required");
        }
    }

    private static void requirePositive(final BigDecimal x, final String function) {
        if (x.signum() <= 0) {
            throw new ArithmeticException(function + " is undefined for "
                    + (x.signum() == 0 ? "0" : "negative numbers: " + shorten(x)));
        }
    }

    private static void requireUnitInterval(final BigDecimal x, final String function) {
        if (x.abs().compareTo(BigDecimal.ONE) > 0) {
            throw new ArithmeticException(function + " is undefined outside [-1, 1]: " + shorten(x));
        }
    }

    private static void requireAngleInRange(final BigDecimal x) {
        if (x.signum() != 0 && exponent(x) >= MAX_TRIGONOMETRIC_EXPONENT) {
            throw new ArithmeticException("Angle too large, the limit is 1E+" + MAX_TRIGONOMETRIC_EXPONENT + ": "
                    + shorten(x));
        }
    }

    private static boolean isOne(final BigDecimal x) {
        return x.compareTo(BigDecimal.ONE) == 0;
    }

    /**
     * Whether f(x) = x (1 + c x^order + ...) with c below 1 differs from x only beyond the last digit of both x and mc.
     */
    private static boolean isTiny(final BigDecimal x, final int order, final MathContext mc) {
        return exponent(x) * order < -(long) Math.max(mc.getPrecision(), x.precision()) - 3;
    }

    /**
     * Whether e^-|x| is negligible next to 1.
     */
    private static boolean isSaturated(final BigDecimal x, final MathContext mc) {
        return x.abs().compareTo(BigDecimal.valueOf(3L * (mc.getPrecision() + 5))) > 0;
    }

    /**
     * The mode that gives the same result after a change of sign.
     */
    private static MathContext mirrored(final MathContext mc) {
        return switch (mc.getRoundingMode()) {
            case FLOOR -> new MathContext(mc.getPrecision(), RoundingMode.CEILING);
            case CEILING -> new MathContext(mc.getPrecision(), RoundingMode.FLOOR);
            default -> mc;
        };
    }

    private static BigDecimal quotient(final BigDecimal dividend, final BigDecimal divisor, final int digits) {
        return dividend.divide(divisor, Rounding.halfEven(digits + 2));
    }

    /**
     * Keeps numbers with thousands of digits out of error messages.
     */
    private static String shorten(final BigDecimal x) {
        return x.round(MathContext.DECIMAL32).toString();
    }
}
