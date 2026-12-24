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

import static net.objecthunter.exp4j.decimal.Rounding.exponent;
import static net.objecthunter.exp4j.decimal.Rounding.halfEven;

/**
 * The numerical algorithms. Every method taking {@code digits} returns a value with a relative error below
 * 10^-digits. Domains are checked by the callers.
 */
final class Approximation {
    static final BigDecimal TWO = BigDecimal.valueOf(2);
    private static final BigDecimal THREE = BigDecimal.valueOf(3);
    private static final BigDecimal FOUR = BigDecimal.valueOf(4);
    /** A little below pi/4: no reduction is needed up to here. */
    private static final BigDecimal QUARTER_PI = new BigDecimal("0.785");
    private static final BigDecimal SQRT_TEN = new BigDecimal("3.17");

    /** Extra digits absorbing the rounding errors of the intermediate steps. */
    private static final int SPARE_DIGITS = 8;
    /** Correct decimals of a logarithm computed in double arithmetic. */
    private static final int DOUBLE_DIGITS = 14;
    /** The artanh series is used for ln if it needs fewer terms than this. */
    private static final int MAX_LOG_TERMS = 30;
    /** From 1E+10 on, the decimal exponent of e^x does not fit the int scale of BigDecimal. */
    private static final int MAX_EXP_EXPONENT = 10;

    private Approximation() {
    }

    // ---- exponential function ----

    // e^x = e^r * 10^k with r = x - k ln 10, so |r| <= ln(10)/2.
    static BigDecimal exp(final BigDecimal x, final int digits) {
        final MathContext work = halfEven(digits + SPARE_DIGITS);
        final int k = nearestPowerOfTen(x);
        BigDecimal r = x;
        if (k != 0) {
            // k has up to 10 digits, which ln 10 needs in addition.
            final BigDecimal ln10 = DecimalConstants.ln10To(digits + SPARE_DIGITS + 10);
            r = x.subtract(ln10.multiply(BigDecimal.valueOf(k)), work);
        }
        return expm1Reduced(r, digits + 1).add(BigDecimal.ONE, work).scaleByPowerOfTen(k);
    }

    // e^x - 1 directly from the series near 0, where the subtraction would cancel.
    static BigDecimal expm1(final BigDecimal x, final int digits) {
        if (nearestPowerOfTen(x) == 0) {
            return expm1Reduced(x, digits);
        }
        return exp(x, digits + 2).subtract(BigDecimal.ONE, halfEven(digits + SPARE_DIGITS));
    }

    // Halve r n times, sum the Taylor series, then undo each halving with e^2t - 1 = m (m + 2), m = e^t - 1.
    // Working with e^t - 1 instead of e^t keeps the digits that adding 1 to a small number would lose.
    private static BigDecimal expm1Reduced(final BigDecimal r, final int digits) {
        final MathContext work = halfEven(digits + SPARE_DIGITS);
        final int halvings = reductions(Math.sqrt(digits), 3.3, r);
        final BigDecimal t = r.divide(TWO.pow(halvings), work);
        BigDecimal term = t;
        BigDecimal m = t;
        for (long k = 2; matters(term, m, work); k++) {
            term = term.multiply(t, work).divide(BigDecimal.valueOf(k), work);
            m = m.add(term, work);
        }
        for (int i = 0; i < halvings; i++) {
            m = m.multiply(m.add(TWO, work), work);
        }
        return m;
    }

    private static int nearestPowerOfTen(final BigDecimal x) {
        requireExpRange(x);
        final double k = Math.rint(x.round(MathContext.DECIMAL64).doubleValue() / Math.log(10));
        if (Math.abs(k) > Integer.MAX_VALUE) {
            throw expRangeExceeded(x);
        }
        return (int) k;
    }

    /**
     * Rejects x if e^x is certain to exceed the exponent range of BigDecimal.
     */
    static void requireExpRange(final BigDecimal x) {
        if (exponent(x) >= MAX_EXP_EXPONENT) {
            throw expRangeExceeded(x);
        }
    }

    private static ArithmeticException expRangeExceeded(final BigDecimal x) {
        return new ArithmeticException((x.signum() > 0 ? "Overflow" : "Underflow")
                + ": the result exceeds the exponent range of BigDecimal");
    }

    // ---- logarithm ----

    static BigDecimal ln(final BigDecimal x, final int digits) {
        final long exponent = exponent(x);
        if (exponent == 0 || exponent == -1) {
            // Near 1 the distance to 1 decides the result, so take it exactly.
            final BigDecimal distance = x.subtract(BigDecimal.ONE);
            if (exponent(distance) < -1) {
                return log1p(distance, digits);
            }
        }
        return lnReduced(x, digits);
    }

    // ln(1 + z): the artanh series if z is small enough, otherwise the general method with extra digits, as the
    // result has about as many leading zeros as z.
    static BigDecimal log1p(final BigDecimal z, final int digits) {
        final long zeros = -exponent(z);
        if (zeros > 1 && zeros >= digits / (2 * MAX_LOG_TERMS)) {
            // ln(1 + z) = 2 artanh(z / (2 + z)).
            final MathContext work = halfEven(digits + SPARE_DIGITS);
            return inverseTangentSeries(z.divide(z.add(TWO, work), work), false, work).multiply(TWO, work);
        }
        final int extended = digits + (int) Math.max(0, zeros);
        return lnReduced(z.add(BigDecimal.ONE, halfEven(extended + SPARE_DIGITS)), extended);
    }

    // ln x = ln m + e ln 10 with m between 0.317 and 3.17, so the two parts cannot cancel. Absolute error 10^-digits
    // if x is near 1.
    private static BigDecimal lnReduced(final BigDecimal x, final int digits) {
        final MathContext work = halfEven(digits + SPARE_DIGITS);
        long e = exponent(x);
        BigDecimal m = new BigDecimal(x.unscaledValue(), x.precision() - 1);
        if (m.compareTo(SQRT_TEN) > 0) {
            m = m.movePointLeft(1);
            e++;
        }
        final BigDecimal lnM = lnByHalley(m.round(work), digits + 2);
        if (e == 0) {
            return lnM;
        }
        return DecimalConstants.ln10To(digits + SPARE_DIGITS).multiply(BigDecimal.valueOf(e)).add(lnM, work);
    }

    // Solve e^y = m by Halley's iteration y += 2 (m - e^y) / (m + e^y). It triples the correct digits, so start with a
    // double and let the precision grow along. Absolute error 10^-digits.
    private static BigDecimal lnByHalley(final BigDecimal m, final int digits) {
        BigDecimal y = new BigDecimal(Math.log(m.doubleValue())).round(MathContext.DECIMAL64);
        int correct = DOUBLE_DIGITS;
        while (correct < digits) {
            correct = Math.min(3 * correct, digits);
            final MathContext work = halfEven(correct + SPARE_DIGITS);
            final BigDecimal power = y.signum() == 0 ? BigDecimal.ONE : exp(y, correct + 2);
            final BigDecimal step = m.subtract(power, work).multiply(TWO).divide(m.add(power, work), work);
            y = y.add(step, work);
        }
        return y;
    }

    // ---- sine, cosine, tangent ----

    static BigDecimal sin(final BigDecimal x, final int digits) {
        return sinOf(reduceAngle(x, digits + 2), digits);
    }

    // cos x = sin(x + pi/2): one quadrant further.
    static BigDecimal cos(final BigDecimal x, final int digits) {
        return sinOf(reduceAngle(x, digits + 2).nextQuadrant(), digits);
    }

    private static BigDecimal sinOf(final Angle angle, final int digits) {
        final BigDecimal value = angle.isOdd()
                ? cosReduced(angle.rest, digits + 1)
                : sinReduced(angle.rest, digits + 1);
        return angle.isInLowerHalf() ? value.negate() : value;
    }

    // tan x = tan r in even quadrants and -1 / tan r in odd ones.
    static BigDecimal tan(final BigDecimal x, final int digits) {
        final MathContext work = halfEven(digits + SPARE_DIGITS);
        final Angle angle = reduceAngle(x, digits + 2);
        final BigDecimal sin = sinReduced(angle.rest, digits + 1);
        final BigDecimal cos = cosReduced(angle.rest, digits + 1);
        return angle.isOdd() ? cos.negate().divide(sin, work) : sin.divide(cos, work);
    }

    // x = n pi/2 + r with |r| <= pi/4. The leading digits of x cancel, and more if x is near a multiple of pi/2, so
    // extend pi until r itself has enough correct digits.
    private static Angle reduceAngle(final BigDecimal x, final int digits) {
        if (x.abs().compareTo(QUARTER_PI) <= 0) {
            return new Angle(BigInteger.ZERO, x);
        }
        final int magnitude = (int) exponent(x) + 1;
        int piDigits = magnitude + digits + SPARE_DIGITS;
        while (true) {
            final BigDecimal halfPi = DecimalConstants.piTo(piDigits).divide(TWO);
            final BigInteger n = x.divide(halfPi, 0, RoundingMode.HALF_EVEN).toBigInteger();
            final BigDecimal rest = x.subtract(halfPi.multiply(new BigDecimal(n)));
            final long correct = rest.signum() == 0 ? 0 : exponent(rest) - (magnitude - piDigits);
            if (correct > digits) {
                return new Angle(n, rest.round(halfEven(digits + SPARE_DIGITS)));
            }
            piDigits += rest.signum() == 0 ? piDigits : (int) (digits - correct) + SPARE_DIGITS;
        }
    }

    // Divide r by 3^n, sum the Taylor series, then undo each division with sin 3a = 3 sin a - 4 sin^3 a.
    private static BigDecimal sinReduced(final BigDecimal r, final int digits) {
        final MathContext work = halfEven(digits + SPARE_DIGITS);
        final int divisions = reductions(Math.sqrt(digits) / 3, 2.1, r);
        final BigDecimal a = r.divide(THREE.pow(divisions), work);
        BigDecimal term = a;
        BigDecimal sin = a;
        if (squareMatters(a, work)) {
            final BigDecimal minusSquare = a.multiply(a, work).negate();
            for (long k = 2; matters(term, sin, work); k += 2) {
                term = term.multiply(minusSquare, work).divide(BigDecimal.valueOf(k * (k + 1)), work);
                sin = sin.add(term, work);
            }
        }
        for (int i = 0; i < divisions; i++) {
            sin = sin.multiply(THREE.subtract(FOUR.multiply(sin).multiply(sin, work), work), work);
        }
        return sin;
    }

    // cos r = 1 - 2 sin^2(r/2). At least 0.7 here, so nothing cancels.
    private static BigDecimal cosReduced(final BigDecimal r, final int digits) {
        if (r.signum() == 0 || exponent(r) * 2 < -digits - SPARE_DIGITS) {
            return BigDecimal.ONE;
        }
        final MathContext work = halfEven(digits + SPARE_DIGITS);
        final BigDecimal sin = sinReduced(r.divide(TWO), digits);
        return BigDecimal.ONE.subtract(TWO.multiply(sin).multiply(sin), work);
    }

    // ---- inverse trigonometric functions ----

    // Large arguments: atan x = pi/2 - atan(1/x). Then halve with atan x = 2 atan(x / (1 + sqrt(1 + x^2))).
    static BigDecimal atan(final BigDecimal x, final int digits) {
        final MathContext work = halfEven(digits + SPARE_DIGITS);
        if (x.signum() < 0) {
            return atan(x.negate(), digits).negate();
        }
        if (x.compareTo(BigDecimal.ONE) > 0) {
            final BigDecimal halfPi = DecimalConstants.piTo(digits + SPARE_DIGITS).divide(TWO);
            return halfPi.subtract(atan(BigDecimal.ONE.divide(x, work), digits + 1), work);
        }
        final int halvings = reductions(Math.sqrt(digits) / 2, 3.3, x);
        BigDecimal t = x.round(work);
        for (int i = 0; i < halvings; i++) {
            final BigDecimal root = Powers.root(t.multiply(t, work).add(BigDecimal.ONE, work), 2, work);
            t = t.divide(root.add(BigDecimal.ONE, work), work);
        }
        return inverseTangentSeries(t, true, work).multiply(TWO.pow(halvings), work);
    }

    // asin x = atan(x / sqrt((1 - x)(1 + x))). The factors keep the digits that 1 - x^2 loses near 1.
    static BigDecimal asin(final BigDecimal x, final int digits) {
        final MathContext work = halfEven(digits + SPARE_DIGITS);
        final BigDecimal square = BigDecimal.ONE.subtract(x, work).multiply(BigDecimal.ONE.add(x, work), work);
        if (square.signum() == 0) {
            return DecimalConstants.piTo(digits + 1).divide(TWO).multiply(BigDecimal.valueOf(x.signum()));
        }
        return atan(x.divide(Powers.root(square, 2, work), work), digits + 1);
    }

    // acos x = 2 atan(sqrt((1 - x) / (1 + x))), accurate near 1, where pi/2 - asin x would cancel.
    static BigDecimal acos(final BigDecimal x, final int digits) {
        final MathContext work = halfEven(digits + SPARE_DIGITS);
        final BigDecimal denominator = BigDecimal.ONE.add(x, work);
        if (denominator.signum() == 0) {
            return DecimalConstants.piTo(digits);
        }
        final BigDecimal quotient = BigDecimal.ONE.subtract(x, work).divide(denominator, work);
        return atan(Powers.root(quotient, 2, work), digits + 1).multiply(TWO, work);
    }

    // t - t^3/3 + t^5/5 - ... = atan t if alternating, t + t^3/3 + t^5/5 + ... = artanh t if not.
    private static BigDecimal inverseTangentSeries(final BigDecimal t, final boolean alternating,
                                                   final MathContext work) {
        if (!squareMatters(t, work)) {
            return t;
        }
        final BigDecimal square = t.multiply(t, work);
        final BigDecimal factor = alternating ? square.negate() : square;
        BigDecimal power = t;
        BigDecimal sum = t;
        for (long k = 3; matters(power, sum, work); k += 2) {
            power = power.multiply(factor, work);
            sum = sum.add(power.divide(BigDecimal.valueOf(k), work), work);
        }
        return sum;
    }

    // ---- hyperbolic functions ----

    // With m = e^x - 1: sinh x = (m + m / (m + 1)) / 2, which does not cancel near 0.
    static BigDecimal sinh(final BigDecimal x, final int digits) {
        if (x.signum() < 0) {
            return sinh(x.negate(), digits).negate();
        }
        final MathContext work = halfEven(digits + SPARE_DIGITS);
        final BigDecimal m = expm1(x, digits + 1);
        return m.add(m.divide(m.add(BigDecimal.ONE, work), work), work).divide(TWO, work);
    }

    // cosh x = (e^x + 1 / e^x) / 2.
    static BigDecimal cosh(final BigDecimal x, final int digits) {
        final MathContext work = halfEven(digits + SPARE_DIGITS);
        final BigDecimal power = exp(x.abs(), digits + 1);
        return power.add(BigDecimal.ONE.divide(power, work), work).divide(TWO, work);
    }

    // With m = e^2x - 1: tanh x = m / (m + 2).
    static BigDecimal tanh(final BigDecimal x, final int digits) {
        if (x.signum() < 0) {
            return tanh(x.negate(), digits).negate();
        }
        final MathContext work = halfEven(digits + SPARE_DIGITS);
        final BigDecimal m = expm1(x.multiply(TWO), digits + 1);
        return m.divide(m.add(TWO, work), work);
    }

    // ---- helpers ----

    // How often to shrink the argument before summing a series. Shrinking costs about as much as a term, so balance
    // the two; arguments that are small already need less.
    private static int reductions(final double wanted, final double perDigit, final BigDecimal x) {
        return (int) Math.max(0, wanted + 1 + perDigit * Math.min(0, exponent(x) + 1));
    }

    private static boolean matters(final BigDecimal term, final BigDecimal sum, final MathContext work) {
        return term.signum() != 0 && exponent(term) >= exponent(sum) - work.getPrecision();
    }

    // False if t^2 vanishes next to 1. Checked before squaring, which could exceed the scale range.
    private static boolean squareMatters(final BigDecimal t, final MathContext work) {
        return exponent(t) * 2 >= -work.getPrecision() - 2;
    }

    /** An angle of {@code quadrant * pi/2 + rest}. */
    private record Angle(BigInteger quadrant, BigDecimal rest) {
        Angle nextQuadrant() {
            return new Angle(quadrant.add(BigInteger.ONE), rest);
        }

        /** Odd quadrants swap sine and cosine. */
        boolean isOdd() {
            return quadrant.testBit(0);
        }

        /** Quadrants 2 and 3 (mod 4) are below the x axis. */
        boolean isInLowerHalf() {
            return quadrant.testBit(1);
        }
    }
}
