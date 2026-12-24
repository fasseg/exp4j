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
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.function.IntFunction;

/**
 * Turns approximations into rounded results.
 */
final class Rounding {
    /** Digits beyond the requested precision in the first attempt. */
    private static final int GUARD_DIGITS = 10;
    /** Attempts before a result is taken to be exact; each one doubles the digits. */
    private static final int MAX_ATTEMPTS = 4;

    private Rounding() {
    }

    /**
     * Ziv's method: evaluate with guard digits and accept the result only if the whole error interval rounds to the
     * same number, otherwise retry with twice the digits.
     *
     * @param mc            the requested precision and rounding mode
     * @param approximation returns the value with a relative error below 10^-digits; the value must be irrational or
     *                      at least not be a short decimal, exact cases are handled by the callers
     * @return the rounded value
     */
    static BigDecimal ziv(final MathContext mc, final IntFunction<BigDecimal> approximation) {
        if (mc.getRoundingMode() == RoundingMode.UNNECESSARY) {
            throw new ArithmeticException("Rounding necessary: the result has no finite decimal representation");
        }
        int digits = mc.getPrecision() + GUARD_DIGITS;
        BigDecimal value = approximation.apply(digits);
        for (int attempt = 1; attempt < MAX_ATTEMPTS; attempt++) {
            final BigDecimal error = value.ulp().scaleByPowerOfTen(value.precision() - digits);
            final BigDecimal low = value.subtract(error).round(mc);
            final BigDecimal high = value.add(error).round(mc);
            if (low.compareTo(high) == 0) {
                return low;
            }
            digits *= 2;
            value = approximation.apply(digits);
        }
        // Indistinguishable from a short decimal: drop the noise, then round as if it were exact.
        return value.round(new MathContext(digits / 2, RoundingMode.HALF_EVEN)).round(mc);
    }

    /**
     * Rounds a number that lies next to {@code value}, but too close to tell apart at this precision. Only the side
     * it lies on matters, and only for the directed rounding modes and ties.
     *
     * @param value the neighbour
     * @param side  1 if the number is above the neighbour, -1 if it is below
     * @param mc    the requested precision and rounding mode
     * @return the rounded number
     */
    static BigDecimal nextTo(final BigDecimal value, final int side, final MathContext mc) {
        final long scale = Math.max(value.scale(), mc.getPrecision() - exponent(value)) + 3;
        return value.add(BigDecimal.valueOf(side, Math.toIntExact(scale)), mc);
    }

    /**
     * Rounds an exactly known result and removes trailing zeros, so that it prints as {@code 3} or {@code 1000}.
     */
    static BigDecimal exact(final BigDecimal value, final MathContext mc) {
        final BigDecimal stripped = value.round(mc).stripTrailingZeros();
        final boolean shortInteger = stripped.scale() < 0 && exponent(stripped) < mc.getPrecision();
        return shortInteger ? stripped.setScale(0) : stripped;
    }

    /**
     * The exponent of the leading digit: 0 for 1 to 9.99, -1 for 0.1 to 0.999.
     */
    static long exponent(final BigDecimal x) {
        return (long) x.precision() - 1 - x.scale();
    }

    /**
     * The working context for intermediate results.
     */
    static MathContext halfEven(final int digits) {
        return new MathContext(digits, RoundingMode.HALF_EVEN);
    }
}
