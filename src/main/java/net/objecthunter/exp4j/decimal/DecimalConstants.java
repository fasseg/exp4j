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
import java.util.function.IntFunction;

/**
 * Mathematical constants to any precision.
 *
 * <p>Each constant is kept at the highest precision computed so far. The class is thread-safe.</p>
 */
public final class DecimalConstants {
    /** Extra digits absorbing the truncation errors of the integer algorithms below. */
    private static final int SPARE_DIGITS = 10;

    /** Decimal digits gained per term of the Chudnovsky series. */
    private static final double CHUDNOVSKY_DIGITS_PER_TERM = 14.18;
    private static final BigInteger CHUDNOVSKY_A = BigInteger.valueOf(13591409);
    private static final BigInteger CHUDNOVSKY_B = BigInteger.valueOf(545140134);
    /** 640320^3 / 24. */
    private static final BigInteger CHUDNOVSKY_C = BigInteger.valueOf(10939058860032000L);

    private static final Constant PI = new Constant(DecimalConstants::computePi);
    private static final Constant E = new Constant(DecimalConstants::computeE);
    private static final Constant PHI = new Constant(DecimalConstants::computePhi);
    private static final Constant LN2 = new Constant(DecimalConstants::computeLn2);
    private static final Constant LN10 = new Constant(DecimalConstants::computeLn10);

    private DecimalConstants() {
    }

    /**
     * The ratio of a circle's circumference to its diameter, 3.14159...
     *
     * @param mc precision (greater than 0) and rounding mode
     * @return pi, rounded
     */
    public static BigDecimal pi(final MathContext mc) {
        return rounded(PI, mc);
    }

    /**
     * Euler's number, 2.71828...
     *
     * @param mc precision (greater than 0) and rounding mode
     * @return e, rounded
     */
    public static BigDecimal e(final MathContext mc) {
        return rounded(E, mc);
    }

    /**
     * The golden ratio, 1.61803...
     *
     * @param mc precision (greater than 0) and rounding mode
     * @return phi, rounded
     */
    public static BigDecimal phi(final MathContext mc) {
        return rounded(PHI, mc);
    }

    /**
     * The natural logarithm of 2, 0.69314...
     *
     * @param mc precision (greater than 0) and rounding mode
     * @return ln 2, rounded
     */
    public static BigDecimal ln2(final MathContext mc) {
        return rounded(LN2, mc);
    }

    /**
     * The natural logarithm of 10, 2.30258...
     *
     * @param mc precision (greater than 0) and rounding mode
     * @return ln 10, rounded
     */
    public static BigDecimal ln10(final MathContext mc) {
        return rounded(LN10, mc);
    }

    /** Pi with a relative error below 10^-digits. */
    static BigDecimal piTo(final int digits) {
        return PI.to(digits);
    }

    /** ln 2 with a relative error below 10^-digits. */
    static BigDecimal ln2To(final int digits) {
        return LN2.to(digits);
    }

    /** ln 10 with a relative error below 10^-digits. */
    static BigDecimal ln10To(final int digits) {
        return LN10.to(digits);
    }

    private static BigDecimal rounded(final Constant constant, final MathContext mc) {
        DecimalMath.requireFinitePrecision(mc);
        return Rounding.ziv(mc, constant::to);
    }

    // Chudnovsky: 1/pi = 12 * sum((-1)^k (6k)! (A + B k) / ((3k)! (k!)^3 640320^(3k + 3/2))).
    private static BigDecimal computePi(final int digits) {
        final int terms = (int) (digits / CHUDNOVSKY_DIGITS_PER_TERM) + 2;
        final Split sum = split(0, terms);
        final MathContext work = Rounding.halfEven(digits + SPARE_DIGITS);
        final BigDecimal root = Powers.root(BigDecimal.valueOf(10005), 2, work);
        return root.multiply(new BigDecimal(sum.q.multiply(BigInteger.valueOf(426880))), work)
                .divide(new BigDecimal(sum.t), work);
    }

    // Binary splitting: add the terms from..to-1 as one fraction t/q, so only the final division is rounded.
    private static Split split(final int from, final int to) {
        if (to - from == 1) {
            return chudnovskyTerm(from);
        }
        final int middle = (from + to) >>> 1;
        final Split left = split(from, middle);
        final Split right = split(middle, to);
        return new Split(
                left.p.multiply(right.p),
                left.q.multiply(right.q),
                left.t.multiply(right.q).add(left.p.multiply(right.t)));
    }

    private static Split chudnovskyTerm(final int k) {
        if (k == 0) {
            return new Split(BigInteger.ONE, BigInteger.ONE, CHUDNOVSKY_A);
        }
        final BigInteger n = BigInteger.valueOf(k);
        final BigInteger p = BigInteger.valueOf(6L * k - 5)
                .multiply(BigInteger.valueOf(2L * k - 1))
                .multiply(BigInteger.valueOf(6L * k - 1));
        final BigInteger q = n.pow(3).multiply(CHUDNOVSKY_C);
        final BigInteger t = p.multiply(CHUDNOVSKY_B.multiply(n).add(CHUDNOVSKY_A));
        return new Split(p, q, k % 2 == 0 ? t : t.negate());
    }

    // e = 1/0! + 1/1! + 1/2! + ..., in integers scaled by a power of ten.
    private static BigDecimal computeE(final int digits) {
        final int scale = digits + SPARE_DIGITS;
        BigInteger term = BigInteger.TEN.pow(scale);
        BigInteger sum = term;
        for (long k = 1; term.signum() != 0; k++) {
            term = term.divide(BigInteger.valueOf(k));
            sum = sum.add(term);
        }
        return new BigDecimal(sum, scale);
    }

    // phi = (1 + sqrt 5) / 2.
    private static BigDecimal computePhi(final int digits) {
        final MathContext work = Rounding.halfEven(digits + SPARE_DIGITS);
        return Powers.root(BigDecimal.valueOf(5), 2, work).add(BigDecimal.ONE).divide(Approximation.TWO, work);
    }

    // The formulas for ln 2 and ln 10 follow from factoring 32/30, 50/48 and 162/160 into powers of 2, 3 and 5.
    private static BigDecimal computeLn2(final int digits) {
        return machinLogarithm(digits, 14, 10, 6);
    }

    private static BigDecimal computeLn10(final int digits) {
        return machinLogarithm(digits, 46, 34, 20);
    }

    // a artanh(1/31) + b artanh(1/49) + c artanh(1/161).
    private static BigDecimal machinLogarithm(final int digits, final int a, final int b, final int c) {
        final int scale = digits + SPARE_DIGITS;
        final BigInteger sum = artanhOfInverse(31, scale).multiply(BigInteger.valueOf(a))
                .add(artanhOfInverse(49, scale).multiply(BigInteger.valueOf(b)))
                .add(artanhOfInverse(161, scale).multiply(BigInteger.valueOf(c)));
        return new BigDecimal(sum, scale);
    }

    // artanh(1/n) = 1/n + 1/(3 n^3) + 1/(5 n^5) + ..., in integers scaled by 10^scale.
    private static BigInteger artanhOfInverse(final int n, final int scale) {
        final BigInteger square = BigInteger.valueOf((long) n * n);
        BigInteger power = BigInteger.TEN.pow(scale).divide(BigInteger.valueOf(n));
        BigInteger sum = power;
        for (long k = 3; power.signum() != 0; k += 2) {
            power = power.divide(square);
            sum = sum.add(power.divide(BigInteger.valueOf(k)));
        }
        return sum;
    }

    /** Partial sum t/q of the Chudnovsky series, and the product p that links it to the next one. */
    private record Split(BigInteger p, BigInteger q, BigInteger t) {
    }

    /** A constant that remembers its longest known expansion. */
    private static final class Constant {
        private final IntFunction<BigDecimal> algorithm;
        /** Longest expansion so far; its precision is the number of known digits. */
        private volatile BigDecimal longest = BigDecimal.ZERO;

        Constant(final IntFunction<BigDecimal> algorithm) {
            this.algorithm = algorithm;
        }

        BigDecimal to(final int digits) {
            final int needed = digits + 2;
            final BigDecimal known = longest.precision() >= needed ? longest : extend(needed);
            return known.round(Rounding.halfEven(needed));
        }

        // Compute a quarter more than asked for, so slowly growing requests do not recompute every time.
        private synchronized BigDecimal extend(final int needed) {
            if (longest.precision() < needed) {
                final int digits = needed + needed / 4 + SPARE_DIGITS;
                longest = algorithm.apply(digits).round(Rounding.halfEven(digits));
            }
            return longest;
        }
    }
}
