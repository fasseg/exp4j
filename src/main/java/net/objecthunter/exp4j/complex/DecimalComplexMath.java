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
package net.objecthunter.exp4j.complex;

import net.objecthunter.exp4j.decimal.DecimalConstants;
import net.objecthunter.exp4j.decimal.DecimalMath;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;

/**
 * Elementary functions of complex numbers on {@link BigDecimal}, for any precision.
 * <p>
 * Functions with several values return the principal one, with the branch cuts of {@link ComplexMath}. They
 * continue {@link DecimalMath}: where that has a result for a real argument, the result here is the same number.
 * Where it has none, as for {@code sqrt(-4)}, the result is complex. The one exception is {@link #cbrt} of a
 * negative number, which is the principal root here and the real one there.
 * <p>
 * A result is rounded to the precision of the context and accurate to about one unit in the last place of its
 * larger part. A part that is much smaller than the other one can have fewer correct digits. The rounding mode is
 * applied to a value with eight more digits: a directed mode can miss the side of an exact part that is closer
 * than those to a number of the requested precision.
 * <p>
 * All methods throw an {@link IllegalArgumentException} for the precision 0 ({@link MathContext#UNLIMITED}), and an
 * {@link ArithmeticException} where there is no value, as for {@code log(0)}, where a part exceeds the exponent
 * range of {@code BigDecimal}, or if the rounding mode is {@link RoundingMode#UNNECESSARY} and the result is not
 * exact. Intermediate results multiply the parts with each other: an argument with a decimal exponent beyond about
 * a billion can therefore cause an {@code ArithmeticException} although the result would fit.
 */
public final class DecimalComplexMath {

    /** Digits beyond the requested precision for intermediate results. */
    private static final int SPARE_DIGITS = 8;

    /** A whole exponent with more digits is not multiplied out. */
    private static final int MAX_WHOLE_EXPONENT_DIGITS = 18;

    /** {@code exp} refuses an argument with more digits before the decimal point. */
    private static final int MAX_EXP_DIGITS = 10;

    private static final BigDecimal MINUS_ONE = BigDecimal.ONE.negate();
    private static final BigDecimal TWO = BigDecimal.valueOf(2);
    private static final BigDecimal THREE = BigDecimal.valueOf(3);
    private static final BigDecimal FOUR = BigDecimal.valueOf(4);
    private static final BigDecimal HALF = new BigDecimal("0.5");
    private static final BigDecimal QUARTER = new BigDecimal("0.25");

    @FunctionalInterface
    private interface RealLogarithm {
        BigDecimal apply(BigDecimal x, MathContext mc);
    }

    private DecimalComplexMath() {
    }

    // ---- size and direction ----

    /** The distance to zero. */
    public static BigDecimal abs(final DecimalComplex z, final MathContext mc) {
        final MathContext work = work(mc);
        if (z.isReal()) {
            return z.re().abs(mc);
        }
        if (z.re().signum() == 0) {
            return z.im().abs(mc);
        }
        return DecimalMath.sqrt(squaredAbs(z, work), mc);
    }

    /** The angle in radians: more than -pi, at most pi. It is pi for a negative real number and 0 for zero. */
    public static BigDecimal arg(final DecimalComplex z, final MathContext mc) {
        return atan2(z.im(), z.re(), mc);
    }

    /** The number on the unit circle in the same direction; zero for zero. */
    public static DecimalComplex signum(final DecimalComplex z, final MathContext mc) {
        final MathContext work = work(mc);
        if (z.isReal()) {
            return DecimalComplex.of(BigDecimal.valueOf(z.re().signum()));
        }
        final BigDecimal abs = abs(z, work);
        return new DecimalComplex(z.re().divide(abs, mc), z.im().divide(abs, mc));
    }

    // ---- roots ----

    /** The square root with a real part that is not negative; {@code sqrt(-4)} is {@code 2i}. */
    public static DecimalComplex sqrt(final DecimalComplex z, final MathContext mc) {
        final MathContext work = work(mc);
        final BigDecimal x = z.re();
        final BigDecimal y = z.im();
        if (z.isReal()) {
            return x.signum() >= 0
                    ? DecimalComplex.of(DecimalMath.sqrt(x, mc))
                    : new DecimalComplex(BigDecimal.ZERO, DecimalMath.sqrt(x.negate(), mc));
        }
        // The larger part is sqrt((|x| + |z|) / 2); the other one follows from 2 re im = y
        final BigDecimal larger = DecimalMath.sqrt(x.abs().add(abs(z, work), work).multiply(HALF), work);
        final BigDecimal smaller = y.abs().divide(larger.multiply(TWO), work);
        return x.signum() >= 0
                ? new DecimalComplex(larger.round(mc), signed(smaller, y.signum()).round(mc))
                : new DecimalComplex(smaller.round(mc), signed(larger, y.signum()).round(mc));
    }

    /** The cube root closest to the positive real axis. For a negative real number it is not the real root. */
    public static DecimalComplex cbrt(final DecimalComplex z, final MathContext mc) {
        final MathContext work = work(mc);
        if (z.isReal() && z.re().signum() >= 0) {
            return DecimalComplex.of(DecimalMath.cbrt(z.re(), mc));
        }
        if (z.isReal()) {
            // The real root of |z|, turned by a sixth of a circle
            final BigDecimal root = DecimalMath.cbrt(z.re().negate(), work);
            return new DecimalComplex(
                    root.divide(TWO, mc), root.multiply(DecimalMath.sqrt(THREE, work)).divide(TWO, mc));
        }
        final BigDecimal size = DecimalMath.cbrt(abs(z, work), work);
        final BigDecimal angle = arg(z, work).divide(THREE, work);
        return new DecimalComplex(
                size.multiply(DecimalMath.cos(angle, work), mc), size.multiply(DecimalMath.sin(angle, work), mc));
    }

    // ---- exponential function and logarithms ----

    public static DecimalComplex exp(final DecimalComplex z, final MathContext mc) {
        final MathContext work = work(mc);
        if (z.isReal()) {
            return DecimalComplex.of(DecimalMath.exp(z.re(), mc));
        }
        final BigDecimal size = DecimalMath.exp(z.re(), work);
        return new DecimalComplex(
                size.multiply(DecimalMath.cos(z.im(), work), mc), size.multiply(DecimalMath.sin(z.im(), work), mc));
    }

    /**
     * {@code exp(z) - 1}, accurate near zero. Far to the left it is -1, with an imaginary part of 0 where it is below
     * the exponent range.
     */
    public static DecimalComplex expm1(final DecimalComplex z, final MathContext mc) {
        final MathContext work = work(mc);
        if (z.isReal()) {
            return DecimalComplex.of(DecimalMath.expm1(z.re(), mc));
        }
        // e^x cos(y) - 1 = expm1(x) cos(y) + (cos(y) - 1), and cos(y) - 1 = -2 sin(y/2)^2
        final BigDecimal halfSine = DecimalMath.sin(z.im().multiply(HALF), work);
        final BigDecimal grown = DecimalMath.expm1(z.re(), work).multiply(DecimalMath.cos(z.im(), work));
        return new DecimalComplex(
                grown.subtract(TWO.multiply(halfSine).multiply(halfSine), mc),
                timesExp(DecimalMath.sin(z.im(), work), z.re(), work).round(mc));
    }

    /**
     * The natural logarithm. Its imaginary part is the angle of z: more than -pi, at most pi.
     *
     * @throws ArithmeticException if z is zero
     */
    public static DecimalComplex log(final DecimalComplex z, final MathContext mc) {
        final MathContext work = work(mc);
        if (z.isReal()) {
            // Zero is refused by the real logarithm
            return z.re().signum() >= 0
                    ? DecimalComplex.of(DecimalMath.ln(z.re(), mc))
                    : new DecimalComplex(DecimalMath.ln(z.re().negate(), mc), DecimalConstants.pi(mc));
        }
        return new DecimalComplex(lnAbs(z, work).round(mc), arg(z, mc));
    }

    /**
     * {@code log(1 + z)}, accurate near zero.
     *
     * @throws ArithmeticException if z is -1
     */
    public static DecimalComplex log1p(final DecimalComplex z, final MathContext mc) {
        final MathContext work = work(mc);
        final BigDecimal x = z.re();
        final BigDecimal y = z.im();
        if (z.isReal()) {
            final int side = x.compareTo(MINUS_ONE);
            if (side == 0) {
                throw new ArithmeticException("log1p is undefined for -1");
            }
            return side > 0
                    ? DecimalComplex.of(DecimalMath.log1p(x, mc))
                    : new DecimalComplex(
                            DecimalMath.ln(x.add(BigDecimal.ONE, work).negate(), mc), DecimalConstants.pi(mc));
        }
        if (x.abs().compareTo(HALF) >= 0 || y.abs().compareTo(HALF) >= 0) {
            // Not near zero: the sum is rounded as a whole, so that nothing is lost where 1 + z is small
            return log(new DecimalComplex(BigDecimal.ONE.add(x, work), y), mc);
        }
        // |1 + z|^2 - 1 = 2x + x^2 + y^2
        final BigDecimal distance = x.multiply(TWO).add(x.multiply(x), work).add(y.multiply(y), work);
        return new DecimalComplex(
                DecimalMath.log1p(distance, work).multiply(HALF, mc), atan2(y, BigDecimal.ONE.add(x, work), mc));
    }

    /** @throws ArithmeticException if z is zero */
    public static DecimalComplex log2(final DecimalComplex z, final MathContext mc) {
        return logarithm(z, DecimalMath::log2, DecimalConstants.ln2(work(mc)), mc);
    }

    /** @throws ArithmeticException if z is zero */
    public static DecimalComplex log10(final DecimalComplex z, final MathContext mc) {
        return logarithm(z, DecimalMath::log10, DecimalConstants.ln10(work(mc)), mc);
    }

    /** The logarithm to a base of which the real logarithm and the natural logarithm are given. */
    private static DecimalComplex logarithm(final DecimalComplex z, final RealLogarithm real, final BigDecimal lnBase,
                                            final MathContext mc) {
        final MathContext work = work(mc);
        if (z.isReal()) {
            return z.re().signum() >= 0
                    ? DecimalComplex.of(real.apply(z.re(), mc))
                    : new DecimalComplex(
                            real.apply(z.re().negate(), mc), DecimalConstants.pi(work).divide(lnBase, mc));
        }
        // Half the real logarithm of |z|^2 is exact for a power of the base; close to 1 it would lose digits
        final BigDecimal re = isCloseToUnitCircle(z)
                ? lnAbs(z, work).divide(lnBase, mc)
                : real.apply(squaredAbs(z, work), work).multiply(HALF, mc);
        return new DecimalComplex(re, arg(z, work).divide(lnBase, mc));
    }

    /**
     * The logarithm of x to a base: {@code log(x) / log(base)}.
     *
     * @throws ArithmeticException if x or the base is zero, or if the base is 1
     */
    public static DecimalComplex logb(final DecimalComplex base, final DecimalComplex x, final MathContext mc) {
        final MathContext work = work(mc);
        if (base.isReal() && x.isReal() && base.re().signum() > 0 && x.re().signum() > 0) {
            return DecimalComplex.of(DecimalMath.logb(base.re(), x.re(), mc));
        }
        final DecimalComplex divisor = log(base, work);
        if (divisor.isZero()) {
            throw new ArithmeticException("Logarithm to base 1 is undefined");
        }
        return log(x, work).divide(divisor, mc);
    }

    // ---- powers ----

    /**
     * {@code exp(exponent * log(base))}, with these exceptions: real numbers give the result of
     * {@link DecimalMath#pow} where that has one, a whole exponent of up to 18 digits is multiplied out as in
     * {@link #pow(DecimalComplex, int, MathContext)}, and half of an odd exponent is that power of the square
     * root. Every number to the power 0 is 1.
     *
     * @throws ArithmeticException for zero to a power of which the real part is not positive
     */
    public static DecimalComplex pow(final DecimalComplex base, final DecimalComplex exponent, final MathContext mc) {
        final MathContext work = work(mc);
        if (exponent.isReal()) {
            final BigDecimal power = exponent.re();
            final boolean whole = isWhole(power);
            if (base.isReal() && (base.re().signum() >= 0 || whole)) {
                return DecimalComplex.of(DecimalMath.pow(base.re(), power, mc));
            }
            if (whole && digitsBeforePoint(power) <= MAX_WHOLE_EXPONENT_DIGITS) {
                return wholePower(base, power.longValueExact(), mc);
            }
            if (power.compareTo(HALF) == 0) {
                return sqrt(base, mc);
            }
            final BigDecimal doubled = power.multiply(TWO);
            if (isWhole(doubled) && digitsBeforePoint(doubled) <= MAX_WHOLE_EXPONENT_DIGITS) {
                // z^(n + 1/2) is sqrt(z)^(2n + 1), which keeps (-4)^1.5 on the imaginary axis
                final long count = doubled.longValueExact();
                final MathContext wider = new MathContext(
                        work.getPrecision() + String.valueOf(Math.abs(count)).length(), RoundingMode.HALF_EVEN);
                return wholePower(sqrt(base, wider), count, mc);
            }
        }
        if (base.isZero()) {
            if (exponent.re().signum() > 0) {
                return DecimalComplex.ZERO;
            }
            throw new ArithmeticException(
                    "Zero cannot be raised to the power " + exponent.round(MathContext.DECIMAL32));
        }
        DecimalComplex product = exponent.multiply(log(base, work), work);
        // The digits before the point say nothing about the direction of the result
        final long lost = Math.max(digitsBeforePoint(product.re()), digitsBeforePoint(product.im()));
        // Not where exp refuses the product anyway
        final boolean inRange = digitsBeforePoint(product.re()) <= MAX_EXP_DIGITS
                && lost <= DecimalMath.MAX_TRIGONOMETRIC_EXPONENT;
        if (lost > 0 && inRange) {
            final MathContext wider =
                    new MathContext(Math.toIntExact(work.getPrecision() + lost), RoundingMode.HALF_EVEN);
            product = exponent.multiply(log(base, wider), wider);
        }
        return exp(product, mc);
    }

    /**
     * Multiplied out: the power is exact as long as it has no more digits than the precision, so that {@code i^2}
     * is -1. A negative exponent gives the reciprocal of the power.
     *
     * @throws ArithmeticException for zero to a negative power
     */
    public static DecimalComplex pow(final DecimalComplex base, final int exponent, final MathContext mc) {
        work(mc);
        if (base.isReal()) {
            return DecimalComplex.of(DecimalMath.pow(base.re(), BigDecimal.valueOf(exponent), mc));
        }
        return wholePower(base, exponent, mc);
    }

    /** By repeated squaring, which takes one or two products per binary digit of the exponent. */
    private static DecimalComplex wholePower(final DecimalComplex base, final long exponent, final MathContext mc) {
        if (exponent == 0) {
            return DecimalComplex.ONE;
        }
        long count = Math.abs(exponent);
        // Every squaring doubles the error, so that it grows with the exponent
        final MathContext wider = new MathContext(
                work(mc).getPrecision() + String.valueOf(count).length(), RoundingMode.HALF_EVEN);
        DecimalComplex square = base;
        DecimalComplex power = null;
        while (count > 0) {
            if ((count & 1) == 1) {
                power = power == null ? square : power.multiply(square, wider);
            }
            count >>= 1;
            if (count > 0) {
                square = square.multiply(square, wider);
            }
        }
        return exponent < 0 ? power.reciprocal(mc) : power.round(mc);
    }

    private static boolean isWhole(final BigDecimal x) {
        return x.signum() == 0 || x.scale() <= 0 || x.stripTrailingZeros().scale() <= 0;
    }

    /** The number of digits before the decimal point; 0 or less for a number below 1. */
    private static long digitsBeforePoint(final BigDecimal x) {
        return x.signum() == 0 ? 0 : (long) x.precision() - x.scale();
    }

    // ---- trigonometric functions ----

    public static DecimalComplex sin(final DecimalComplex z, final MathContext mc) {
        final MathContext work = work(mc);
        if (z.isReal()) {
            return DecimalComplex.of(DecimalMath.sin(z.re(), mc));
        }
        return new DecimalComplex(
                DecimalMath.sin(z.re(), work).multiply(DecimalMath.cosh(z.im(), work), mc),
                DecimalMath.cos(z.re(), work).multiply(DecimalMath.sinh(z.im(), work), mc));
    }

    public static DecimalComplex cos(final DecimalComplex z, final MathContext mc) {
        final MathContext work = work(mc);
        if (z.isReal()) {
            return DecimalComplex.of(DecimalMath.cos(z.re(), mc));
        }
        return new DecimalComplex(
                DecimalMath.cos(z.re(), work).multiply(DecimalMath.cosh(z.im(), work), mc),
                DecimalMath.sin(z.re(), work).negate().multiply(DecimalMath.sinh(z.im(), work), mc));
    }

    /** Far from the real axis it is i or -i, with a real part of 0 where that is below the exponent range. */
    public static DecimalComplex tan(final DecimalComplex z, final MathContext mc) {
        final MathContext work = work(mc);
        if (z.isReal()) {
            return DecimalComplex.of(DecimalMath.tan(z.re(), mc));
        }
        // tan(z) = -i tanh(iz)
        final DecimalComplex rotated = tanh(z.im().negate(), z.re(), work);
        return new DecimalComplex(rotated.im().round(mc), rotated.re().negate().round(mc));
    }

    /**
     * On the real axis beyond 1 the imaginary part is negative, beyond -1 positive.
     */
    public static DecimalComplex asin(final DecimalComplex z, final MathContext mc) {
        final MathContext work = work(mc);
        if (z.isReal() && z.re().abs().compareTo(BigDecimal.ONE) <= 0) {
            return DecimalComplex.of(DecimalMath.asin(z.re(), mc));
        }
        // Kahan's formulas use the two roots instead of sqrt(1 - z^2), which loses digits near 1
        final DecimalComplex below = rootOfOneMinus(z, work);
        final DecimalComplex above = rootOfOnePlus(z, work);
        final BigDecimal across = below.re().multiply(above.re()).subtract(below.im().multiply(above.im()), work);
        final BigDecimal along = below.re().multiply(above.im()).subtract(below.im().multiply(above.re()), work);
        return new DecimalComplex(atan2(z.re(), across, mc), asinh(along, mc));
    }

    private static DecimalComplex rootOfOneMinus(final DecimalComplex z, final MathContext work) {
        return sqrt(new DecimalComplex(BigDecimal.ONE.subtract(z.re(), work), z.im().negate()), work);
    }

    private static DecimalComplex rootOfOnePlus(final DecimalComplex z, final MathContext work) {
        return sqrt(new DecimalComplex(BigDecimal.ONE.add(z.re(), work), z.im()), work);
    }

    /** {@code pi/2 - asin(z)} */
    public static DecimalComplex acos(final DecimalComplex z, final MathContext mc) {
        final MathContext work = work(mc);
        if (z.isReal() && z.re().abs().compareTo(BigDecimal.ONE) <= 0) {
            return DecimalComplex.of(DecimalMath.acos(z.re(), mc));
        }
        final DecimalComplex below = rootOfOneMinus(z, work);
        final DecimalComplex above = rootOfOnePlus(z, work);
        final BigDecimal along = above.re().multiply(below.im()).subtract(above.im().multiply(below.re()), work);
        return new DecimalComplex(atan2(below.re(), above.re(), work).multiply(TWO, mc), asinh(along, mc));
    }

    /**
     * On the imaginary axis beyond i the real part is pi/2, beyond -i it is -pi/2.
     *
     * @throws ArithmeticException if z is i or -i
     */
    public static DecimalComplex atan(final DecimalComplex z, final MathContext mc) {
        final MathContext work = work(mc);
        if (z.isReal()) {
            return DecimalComplex.of(DecimalMath.atan(z.re(), mc));
        }
        // atan(z) = i/2 (log(1 - iz) - log(1 + iz)), calculated where both parts of z are positive
        final BigDecimal x = z.re().abs();
        final BigDecimal y = z.im().abs();
        if (x.signum() == 0 && y.compareTo(BigDecimal.ONE) == 0) {
            throw new ArithmeticException("atan is undefined for i and -i");
        }
        // 1 - |z|^2: a part that is close to 1 cancels, so its share is taken exactly
        final BigDecimal larger = x.max(y);
        final BigDecimal smaller = x.min(y);
        final BigDecimal inside =
                oneMinus(larger.multiply(larger), larger, work).subtract(smaller.multiply(smaller), work);
        final BigDecimal re = atan2(x.multiply(TWO), inside, work).multiply(HALF);
        // The distance to i, squared
        final BigDecimal fromUnit = oneMinus(y, y, work);
        final BigDecimal distance = x.multiply(x).add(fromUnit.multiply(fromUnit), work);
        final BigDecimal im = DecimalMath.log1p(y.multiply(FOUR).divide(distance, work), work).multiply(QUARTER);
        // On the imaginary axis the real part follows the imaginary one
        return new DecimalComplex(
                signed(re, x.signum() == 0 ? z.im().signum() : z.re().signum()).round(mc),
                signed(im, z.im().signum()).round(mc));
    }

    /**
     * {@code 1 - value}, exactly if that has few digits.
     *
     * @param size a positive number of which value is a power
     */
    private static BigDecimal oneMinus(final BigDecimal value, final BigDecimal size, final MathContext work) {
        final long exponent = exponent(size);
        return exponent == 0 || exponent == -1
                ? BigDecimal.ONE.subtract(value)
                : BigDecimal.ONE.subtract(value, work);
    }

    // ---- hyperbolic functions ----

    public static DecimalComplex sinh(final DecimalComplex z, final MathContext mc) {
        final MathContext work = work(mc);
        if (z.isReal()) {
            return DecimalComplex.of(DecimalMath.sinh(z.re(), mc));
        }
        return new DecimalComplex(
                DecimalMath.sinh(z.re(), work).multiply(DecimalMath.cos(z.im(), work), mc),
                DecimalMath.cosh(z.re(), work).multiply(DecimalMath.sin(z.im(), work), mc));
    }

    public static DecimalComplex cosh(final DecimalComplex z, final MathContext mc) {
        final MathContext work = work(mc);
        if (z.isReal()) {
            return DecimalComplex.of(DecimalMath.cosh(z.re(), mc));
        }
        return new DecimalComplex(
                DecimalMath.cosh(z.re(), work).multiply(DecimalMath.cos(z.im(), work), mc),
                DecimalMath.sinh(z.re(), work).multiply(DecimalMath.sin(z.im(), work), mc));
    }

    /** Far from the imaginary axis it is 1 or -1, with an imaginary part of 0 where it is below the exponent range. */
    public static DecimalComplex tanh(final DecimalComplex z, final MathContext mc) {
        final MathContext work = work(mc);
        if (z.isReal()) {
            return DecimalComplex.of(DecimalMath.tanh(z.re(), mc));
        }
        return tanh(z.re(), z.im(), work).round(mc);
    }

    /** {@code tanh(x + yi)}, not yet rounded to the requested precision. */
    private static DecimalComplex tanh(final BigDecimal x, final BigDecimal y, final MathContext work) {
        if (y.signum() == 0) {
            return DecimalComplex.of(DecimalMath.tanh(x, work));
        }
        final BigDecimal sine = DecimalMath.sin(y, work);
        final BigDecimal cosine = DecimalMath.cos(y, work);
        if (x.abs().compareTo(BigDecimal.valueOf(2L * work.getPrecision())) > 0) {
            // sinh and cosh would leave the exponent range long before the result does. Here e^(-2|x|) is below
            // the last digit, and tanh(z) = ±(1 - 2 cos(2y) e^(-2|x|)) + 4 sin(y) cos(y) e^(-2|x|) i
            // Only the side of 1 matters for the rounding: that of cos(2y)
            final int side = cosine.abs().compareTo(sine.abs());
            final BigDecimal re = BigDecimal.ONE.subtract(BigDecimal.valueOf(side, work.getPrecision() + 1));
            return new DecimalComplex(signed(re, x.signum()),
                    timesExp(FOUR.multiply(sine).multiply(cosine), x.abs().multiply(TWO).negate(), work));
        }
        // (sinh(x) cosh(x) + i sin(y) cos(y)) / (sinh(x)^2 + cos(y)^2)
        final BigDecimal sinh = DecimalMath.sinh(x, work);
        final BigDecimal divisor = sinh.multiply(sinh).add(cosine.multiply(cosine), work);
        return new DecimalComplex(
                sinh.multiply(DecimalMath.cosh(x, work)).divide(divisor, work),
                sine.multiply(cosine).divide(divisor, work));
    }

    /** {@code factor * e^x}; zero where a negative x takes it below the exponent range of BigDecimal. */
    private static BigDecimal timesExp(final BigDecimal factor, final BigDecimal x, final MathContext work) {
        try {
            return factor.multiply(DecimalMath.exp(x, work), work);
        } catch (final ArithmeticException outOfRange) {
            if (x.signum() < 0) {
                return BigDecimal.ZERO;
            }
            throw outOfRange;
        }
    }

    // ---- helpers ----

    /** The context for intermediate results. */
    private static MathContext work(final MathContext mc) {
        if (mc.getPrecision() == 0) {
            throw new IllegalArgumentException("A precision greater than 0 is required");
        }
        return new MathContext(Math.addExact(mc.getPrecision(), SPARE_DIGITS), RoundingMode.HALF_EVEN);
    }

    private static BigDecimal signed(final BigDecimal value, final int sign) {
        return sign < 0 ? value.negate() : value;
    }

    /** The exponent of the leading digit: 0 for 1 to 9.99, -1 for 0.1 to 0.999. */
    private static long exponent(final BigDecimal x) {
        return (long) x.precision() - 1 - x.scale();
    }

    private static BigDecimal squaredAbs(final DecimalComplex z, final MathContext mc) {
        return z.re().multiply(z.re()).add(z.im().multiply(z.im()), mc);
    }

    private static boolean isCloseToUnitCircle(final DecimalComplex z) {
        final long exponent = exponent(z.re().abs().max(z.im().abs()));
        return exponent == 0 || exponent == -1;
    }

    /** ln|z| of a number that is not zero, without the loss of digits that |z| close to 1 would cause. */
    private static BigDecimal lnAbs(final DecimalComplex z, final MathContext mc) {
        if (!isCloseToUnitCircle(z)) {
            return DecimalMath.ln(squaredAbs(z, mc), mc).multiply(HALF);
        }
        // |z|^2 - 1, exact in the part that cancels
        final BigDecimal larger = z.re().abs().max(z.im().abs());
        final BigDecimal smaller = z.re().abs().min(z.im().abs());
        final BigDecimal distance =
                larger.multiply(larger).subtract(BigDecimal.ONE).add(smaller.multiply(smaller), mc);
        return DecimalMath.log1p(distance, mc).multiply(HALF);
    }

    /** The angle of the point (x, y): more than -pi, at most pi, and 0 for the origin. */
    private static BigDecimal atan2(final BigDecimal y, final BigDecimal x, final MathContext mc) {
        final MathContext work = work(mc);
        if (y.signum() == 0) {
            return x.signum() < 0 ? DecimalConstants.pi(mc) : BigDecimal.ZERO;
        }
        final BigDecimal quarterTurn = signed(DecimalConstants.pi(work).multiply(HALF), y.signum());
        if (x.signum() == 0) {
            return quarterTurn.round(mc);
        }
        if (y.abs().compareTo(x.abs()) > 0) {
            return quarterTurn.subtract(DecimalMath.atan(x.divide(y, work), work), mc);
        }
        final BigDecimal angle = DecimalMath.atan(y.divide(x, work), work);
        return x.signum() > 0 ? angle.round(mc) : angle.add(signed(DecimalConstants.pi(work), y.signum()), mc);
    }

    /** The inverse hyperbolic sine of a real number. */
    private static BigDecimal asinh(final BigDecimal x, final MathContext mc) {
        if (x.signum() == 0) {
            return BigDecimal.ZERO;
        }
        final MathContext work = work(mc);
        final BigDecimal size = x.abs();
        final BigDecimal square = size.multiply(size);
        // asinh(x) = log1p(x + x^2 / (1 + sqrt(1 + x^2)))
        final BigDecimal root = DecimalMath.sqrt(square.add(BigDecimal.ONE, work), work);
        final BigDecimal inside = size.add(square.divide(root.add(BigDecimal.ONE, work), work), work);
        return signed(DecimalMath.log1p(inside, work), x.signum()).round(mc);
    }
}
