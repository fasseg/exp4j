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

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DecimalConstantsTest {
    private static final String PI =
            "3.14159265358979323846264338327950288419716939937510582097494459230781640628620899";
    private static final String E =
            "2.71828182845904523536028747135266249775724709369995957496696762772407663035354759";
    private static final String PHI =
            "1.61803398874989484820458683436563811772030917980576286213544862270526046281890244";
    private static final String LN2 =
            "0.693147180559945309417232121458176568075500134360255254120680009493393621969694715";
    private static final String LN10 =
            "2.30258509299404568401799145468436420760110148862877297603332790096757260967735248";

    @Test
    void matchesPublishedDigits() {
        assertDigits(PI, DecimalConstants::pi);
        assertDigits(E, DecimalConstants::e);
        assertDigits(PHI, DecimalConstants::phi);
        assertDigits(LN2, DecimalConstants::ln2);
        assertDigits(LN10, DecimalConstants::ln10);
    }

    // The literals are truncated or rounded in the last digit, so compare two digits less.
    private static void assertDigits(final String published, final Function<MathContext, BigDecimal> constant) {
        final BigDecimal expected = new BigDecimal(published);
        for (int digits = 1; digits <= expected.precision() - 2; digits++) {
            for (final RoundingMode mode : List.of(RoundingMode.DOWN, RoundingMode.HALF_EVEN, RoundingMode.UP)) {
                final MathContext mc = new MathContext(digits, mode);
                assertEquals(expected.round(mc), constant.apply(mc), mc::toString);
            }
        }
    }

    @ParameterizedTest
    @ValueSource(ints = {10, 34, 100, 1000, 5000})
    void piMatchesMachinsFormula(final int digits) {
        final MathContext mc = new MathContext(digits);
        assertEquals(machinPi(digits + 10).round(mc), DecimalConstants.pi(mc));
    }

    // pi = 16 atan(1/5) - 4 atan(1/239).
    private static BigDecimal machinPi(final int digits) {
        final BigInteger pi = atanOfInverse(5, digits).multiply(BigInteger.valueOf(16))
                .subtract(atanOfInverse(239, digits).multiply(BigInteger.valueOf(4)));
        return new BigDecimal(pi, digits);
    }

    private static BigInteger atanOfInverse(final int n, final int digits) {
        final BigInteger minusSquare = BigInteger.valueOf(-(long) n * n);
        BigInteger power = BigInteger.TEN.pow(digits).divide(BigInteger.valueOf(n));
        BigInteger sum = power;
        for (long k = 3; power.signum() != 0; k += 2) {
            power = power.divide(minusSquare);
            sum = sum.add(power.divide(BigInteger.valueOf(k)));
        }
        return sum;
    }

    @ParameterizedTest
    @ValueSource(ints = {10, 34, 100, 1000})
    void moreDigitsAgree(final int digits) {
        final List<Function<MathContext, BigDecimal>> constants = List.of(DecimalConstants::pi, DecimalConstants::e,
                DecimalConstants::phi, DecimalConstants::ln2, DecimalConstants::ln10);
        final MathContext mc = new MathContext(digits);
        for (final Function<MathContext, BigDecimal> constant : constants) {
            assertEquals(constant.apply(new MathContext(digits + 30)).round(mc), constant.apply(mc));
        }
    }

    @Test
    void phiSolvesItsEquation() {
        final MathContext mc = new MathContext(1000);
        final BigDecimal phi = DecimalConstants.phi(new MathContext(1010));
        assertEquals(phi.add(BigDecimal.ONE).round(mc), phi.multiply(phi).round(mc));
    }

    @ParameterizedTest
    @EnumSource(value = RoundingMode.class, names = "UNNECESSARY", mode = EnumSource.Mode.EXCLUDE)
    void obeysTheRoundingMode(final RoundingMode mode) {
        final MathContext mc = new MathContext(7, mode);
        assertEquals(new BigDecimal(PI).round(mc), DecimalConstants.pi(mc));
        assertEquals(new BigDecimal(LN2).round(mc), DecimalConstants.ln2(mc));
    }

    @Test
    void rejectsUnlimitedAndUnnecessary() {
        assertThrows(IllegalArgumentException.class, () -> DecimalConstants.pi(MathContext.UNLIMITED));
        assertThrows(IllegalArgumentException.class, () -> DecimalConstants.e(MathContext.UNLIMITED));
        assertThrows(IllegalArgumentException.class, () -> DecimalConstants.phi(MathContext.UNLIMITED));
        assertThrows(IllegalArgumentException.class, () -> DecimalConstants.ln2(MathContext.UNLIMITED));
        assertThrows(IllegalArgumentException.class, () -> DecimalConstants.ln10(MathContext.UNLIMITED));
        assertThrows(ArithmeticException.class,
                () -> DecimalConstants.pi(new MathContext(10, RoundingMode.UNNECESSARY)));
    }

    @Test
    void isThreadSafe() throws Exception {
        final BigDecimal expected = machinPi(3100);
        final ExecutorService executor = Executors.newFixedThreadPool(8);
        try {
            final List<Future<BigDecimal>> results = new ArrayList<>();
            for (int i = 0; i < 400; i++) {
                final MathContext mc = new MathContext(1 + i * 37 % 3000);
                results.add(executor.submit(() -> DecimalConstants.pi(mc)));
            }
            for (int i = 0; i < results.size(); i++) {
                assertEquals(expected.round(new MathContext(1 + i * 37 % 3000)), results.get(i).get());
            }
        } finally {
            executor.shutdownNow();
        }
    }
}
