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
import java.util.Optional;

import static net.objecthunter.exp4j.decimal.Rounding.exponent;
import static net.objecthunter.exp4j.decimal.Rounding.halfEven;

/**
 * Roots and powers, including the recognition of exact results.
 */
final class Powers {
    /** The largest exponent accepted by {@link BigDecimal#pow(int, MathContext)}. */
    private static final int MAX_JDK_EXPONENT = 999_999_999;
    /** Precision used to guess whether a logarithm is a short decimal. */
    private static final int GUESS_DIGITS = 40;

    private Powers() {
    }

    // ---- roots ----

    /**
     * The correctly rounded root of a positive number: the integer root of the digits, plus a trailing 1 if there is a
     * remainder. That digit is all that rounding needs to know about the rest.
     */
    static BigDecimal root(final BigDecimal x, final int degree, final MathContext mc) {
        final long missing = Math.max(0, degree * (mc.getPrecision() + 2L) - x.precision());
        final long shift = missing + Math.floorMod(-(x.scale() + missing), (long) degree);
        final BigInteger radicand = x.unscaledValue().multiply(BigInteger.TEN.pow(Math.toIntExact(shift)));
        final int scale = Math.toIntExact((x.scale() + shift) / degree);
        final BigInteger root = integerRoot(radicand, degree);
        if (root.pow(degree).equals(radicand)) {
            return Rounding.exact(new BigDecimal(root, scale), mc);
        }
        return new BigDecimal(root.multiply(BigInteger.TEN).add(BigInteger.ONE), scale + 1).round(mc);
    }

    // Newton's iteration for floor(n^(1/degree)). From above it falls strictly until it reaches the result.
    private static BigInteger integerRoot(final BigInteger n, final int degree) {
        if (degree == 1) {
            return n;
        }
        if (degree == 2) {
            return n.sqrt();
        }
        final BigInteger lessOne = BigInteger.valueOf(degree - 1L);
        BigInteger root = rootFromAbove(n, degree);
        while (true) {
            final BigInteger next = root.multiply(lessOne).add(n.divide(root.pow(degree - 1)))
                    .divide(BigInteger.valueOf(degree));
            if (next.compareTo(root) >= 0) {
                return root;
            }
            root = next;
        }
    }

    // A start value slightly above the root, from the logarithm of the leading 64 bits.
    private static BigInteger rootFromAbove(final BigInteger n, final int degree) {
        final int dropped = Math.max(0, n.bitLength() - 64);
        final double log2 = (Math.log(n.shiftRight(dropped).doubleValue()) / Math.log(2) + dropped) / degree;
        final int bits = (int) log2;
        final double leading = Math.pow(2, log2 - bits) * (1 + 1e-7);
        final BigInteger scaled = BigInteger.valueOf((long) (leading * (1L << 52)));
        return (bits >= 52 ? scaled.shiftLeft(bits - 52) : scaled.shiftRight(52 - bits)).add(BigInteger.ONE);
    }

    // ---- powers ----

    /**
     * x^y for positive x other than 1 and y other than 0.
     */
    static BigDecimal pow(final BigDecimal x, final BigDecimal y, final MathContext mc) {
        final Optional<Fraction> fraction = Fraction.of(y);
        final Optional<BigDecimal> exact = fraction.flatMap(f -> exactPow(x, f, mc));
        if (exact.isPresent()) {
            return exact.get();
        }
        // A rough logarithm of the result tells its magnitude.
        final BigDecimal estimate = y.multiply(Approximation.ln(x, 10), halfEven(10));
        Approximation.requireExpRange(estimate);
        if (exponent(estimate) < -mc.getPrecision() - 3) {
            return Rounding.nextTo(BigDecimal.ONE, estimate.signum(), mc);
        }
        final boolean repeatedSquaring = fraction.isPresent() && fraction.get().denominator == 1
                && Math.abs(fraction.get().numerator) <= MAX_JDK_EXPONENT;
        return Rounding.ziv(mc, digits -> repeatedSquaring
                ? x.round(halfEven(digits + 14)).pow((int) fraction.get().numerator, halfEven(digits + 3))
                : expOfProduct(x, y, digits));
    }

    // x^y = e^(y ln x). The product has up to 10 digits before the point, which ln x needs in addition.
    private static BigDecimal expOfProduct(final BigDecimal x, final BigDecimal y, final int digits) {
        final int extended = digits + 14;
        return Approximation.exp(y.multiply(Approximation.ln(x, extended), halfEven(extended)), digits + 1);
    }

    // x^(n/d) is a finite decimal or a quotient of two only if x is an exact d-th power. Empty if it is not, or if the
    // result has too many digits to be exact or a tie in mc.
    private static Optional<BigDecimal> exactPow(final BigDecimal x, final Fraction y, final MathContext mc) {
        return exactRoot(x, y.denominator).flatMap(root -> exactPow(root, y.numerator, mc));
    }

    private static Optional<BigDecimal> exactPow(final BigDecimal x, final long n, final MathContext mc) {
        if (x.unscaledValue().equals(BigInteger.ONE)) {
            return Optional.of(Rounding.exact(powerOfTen(BigInteger.valueOf(-x.scale()), n), mc));
        }
        // 2^n has 0.3 n digits, so results beyond this limit have more than 2 * precision digits.
        final long limit = 8 + (8L * mc.getPrecision() + 1000) / x.precision();
        if (n < -limit || n > limit) {
            return Optional.empty();
        }
        final BigDecimal power = x.pow((int) Math.abs(n));
        return Optional.of(Rounding.exact(n > 0 ? power : BigDecimal.ONE.divide(power, mc), mc));
    }

    private static BigDecimal powerOfTen(final BigInteger exponent, final long n) {
        final BigInteger product = exponent.multiply(BigInteger.valueOf(n));
        if (product.bitLength() > 31) {
            throw new ArithmeticException((product.signum() > 0 ? "Overflow" : "Underflow")
                    + ": the result exceeds the exponent range of BigDecimal");
        }
        return BigDecimal.ONE.scaleByPowerOfTen(product.intValue());
    }

    // The root of positive x without trailing zeros, if it is a finite decimal.
    private static Optional<BigDecimal> exactRoot(final BigDecimal x, final int degree) {
        final BigDecimal stripped = x.stripTrailingZeros();
        if (stripped.scale() % degree != 0) {
            return Optional.empty();
        }
        final BigInteger digits = stripped.unscaledValue();
        // 2^degree has more than degree bits, so with fewer the integer root is 1.
        final BigInteger root = digits.bitLength() <= degree ? BigInteger.ONE : integerRoot(digits, degree);
        return root.pow(degree).equals(digits)
                ? Optional.of(new BigDecimal(root, stripped.scale() / degree))
                : Optional.empty();
    }

    // ---- logarithms ----

    /**
     * The logarithm of x to a base if it is a finite decimal, such as log4(8) = 1.5. The base and x are positive and
     * not 1. A rough logarithm serves as a guess, which is then verified in exact arithmetic.
     */
    static Optional<BigDecimal> exactLog(final BigDecimal base, final BigDecimal x) {
        final BigDecimal guess = Approximation.ln(x, GUESS_DIGITS)
                .divide(Approximation.ln(base, GUESS_DIGITS), halfEven(GUESS_DIGITS - 5)).stripTrailingZeros();
        if (guess.precision() > GUESS_DIGITS - 10) {
            return Optional.empty();
        }
        return Fraction.of(guess).filter(y -> isPower(base, y, x)).map(y -> guess);
    }

    private static boolean isPower(final BigDecimal base, final Fraction y, final BigDecimal x) {
        final Optional<BigDecimal> root = exactRoot(base, y.denominator);
        final long n = Math.abs(y.numerator);
        if (root.isEmpty() || n > MAX_JDK_EXPONENT) {
            return false;
        }
        // Equality requires a similar number of bits (a factor of 2.33 for 5^-n against 2^n), so avoid useless work.
        final long bits = x.stripTrailingZeros().unscaledValue().bitLength();
        if (n * (root.get().unscaledValue().bitLength() - 1L) > 3 * bits + 3) {
            return false;
        }
        final BigDecimal power = root.get().pow((int) n);
        return (y.numerator > 0 ? x : x.multiply(power)).compareTo(y.numerator > 0 ? power : BigDecimal.ONE) == 0;
    }

    /** A finite decimal as a fraction in lowest terms. */
    private record Fraction(long numerator, int denominator) {
        /**
         * Empty if a term is too large to matter: a d-th root is exact only if the radicand has more than d bits or its
         * exponent is a multiple of d, and both are int.
         */
        static Optional<Fraction> of(final BigDecimal y) {
            final BigDecimal stripped = y.stripTrailingZeros();
            if (stripped.scale() > 31 || exponent(stripped) > 18) {
                return Optional.empty();
            }
            final BigInteger power = BigInteger.TEN.pow(Math.max(0, stripped.scale()));
            final BigInteger scaled = stripped.multiply(new BigDecimal(power)).toBigIntegerExact();
            final BigInteger divisor = scaled.gcd(power);
            final BigInteger numerator = scaled.divide(divisor);
            final BigInteger denominator = power.divide(divisor);
            if (numerator.bitLength() > 62 || denominator.bitLength() > 31) {
                return Optional.empty();
            }
            return Optional.of(new Fraction(numerator.longValue(), denominator.intValue()));
        }
    }
}
