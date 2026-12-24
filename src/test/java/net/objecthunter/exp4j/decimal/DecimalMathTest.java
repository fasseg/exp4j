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
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.DoubleUnaryOperator;
import java.util.function.Predicate;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DecimalMathTest {
    private static final BigDecimal ONE = BigDecimal.ONE;
    private static final BigDecimal TWO = BigDecimal.valueOf(2);
    private static final MathContext MC = MathContext.DECIMAL128;
    private static final Duration LIMIT = Duration.ofSeconds(5);
    private static final long SEED = 20140101L;

    private interface DecimalFunction {
        BigDecimal apply(BigDecimal x, MathContext mc);
    }

    /** All functions of one argument, with the domain to test and the double counterpart. */
    enum Unary {
        EXP(DecimalMath::exp, x -> below(x, 5), StrictMath::exp),
        EXPM1(DecimalMath::expm1, x -> below(x, 5), StrictMath::expm1),
        LN(DecimalMath::ln, x -> x.signum() > 0, StrictMath::log),
        LOG1P(DecimalMath::log1p, x -> x.compareTo(ONE.negate()) > 0, StrictMath::log1p),
        LOG2(DecimalMath::log2, x -> x.signum() > 0, x -> StrictMath.log(x) / StrictMath.log(2)),
        LOG10(DecimalMath::log10, x -> x.signum() > 0, StrictMath::log10),
        SIN(DecimalMath::sin, x -> true, StrictMath::sin),
        COS(DecimalMath::cos, x -> true, StrictMath::cos),
        TAN(DecimalMath::tan, x -> true, StrictMath::tan),
        ASIN(DecimalMath::asin, x -> x.abs().compareTo(ONE) <= 0, StrictMath::asin),
        ACOS(DecimalMath::acos, x -> x.abs().compareTo(ONE) <= 0, StrictMath::acos),
        ATAN(DecimalMath::atan, x -> true, StrictMath::atan),
        SINH(DecimalMath::sinh, x -> below(x, 5), StrictMath::sinh),
        COSH(DecimalMath::cosh, x -> below(x, 5), StrictMath::cosh),
        TANH(DecimalMath::tanh, x -> true, StrictMath::tanh),
        SQRT(DecimalMath::sqrt, x -> x.signum() >= 0, StrictMath::sqrt),
        CBRT(DecimalMath::cbrt, x -> true, StrictMath::cbrt),
        TO_RADIANS(DecimalMath::toRadians, x -> true, x -> x * StrictMath.PI / 180),
        TO_DEGREES(DecimalMath::toDegrees, x -> true, x -> x * 180 / StrictMath.PI);

        private final DecimalFunction function;
        private final Predicate<BigDecimal> domain;
        private final DoubleUnaryOperator reference;

        Unary(final DecimalFunction function, final Predicate<BigDecimal> domain,
              final DoubleUnaryOperator reference) {
            this.function = function;
            this.domain = domain;
            this.reference = reference;
        }

        private static boolean below(final BigDecimal x, final int exponent) {
            return x.abs().compareTo(ONE.scaleByPowerOfTen(exponent)) < 0;
        }
    }

    // ---- accuracy ----

    @ParameterizedTest
    @EnumSource(Unary.class)
    void isWithinOneUlp(final Unary unary) {
        for (final int digits : new int[]{1, 10, 34, 100, 1000}) {
            for (final BigDecimal x : inputs(digits)) {
                if (unary.domain.test(x)) {
                    assertWithinOneUlp(unary.function, x, digits, unary.name());
                }
            }
        }
    }

    @Test
    void powIsWithinOneUlp() {
        final Random random = new Random(SEED);
        for (final int digits : new int[]{10, 34, 100, 1000}) {
            for (int i = 0; i < (digits > 100 ? 5 : 100); i++) {
                final BigDecimal x = random(random, digits, 3).abs();
                final BigDecimal y = random(random, 1 + random.nextInt(digits), 2);
                assertWithinOneUlp((base, mc) -> DecimalMath.pow(base, y, mc), x, digits, "^" + y);
                final BigDecimal n = BigDecimal.valueOf(random.nextInt(2_000_000) - 1_000_000);
                assertWithinOneUlp((base, mc) -> DecimalMath.pow(base, n, mc), x, digits, "^" + n);
            }
            final BigDecimal nearOne = ONE.add(ONE.movePointLeft(digits));
            final BigDecimal large = new BigDecimal("1.2345678901").scaleByPowerOfTen(digits);
            assertWithinOneUlp((base, mc) -> DecimalMath.pow(base, large, mc), nearOne, digits, "^" + large);
        }
    }

    @Test
    void logbIsWithinOneUlp() {
        final Random random = new Random(SEED);
        for (final int digits : new int[]{10, 34, 100, 1000}) {
            for (int i = 0; i < (digits > 100 ? 5 : 100); i++) {
                final BigDecimal base = random(random, 1 + random.nextInt(digits), 3).abs();
                if (base.compareTo(ONE) == 0) {
                    continue;
                }
                assertWithinOneUlp((x, mc) -> DecimalMath.logb(base, x, mc), random(random, digits, 5).abs(), digits,
                        "base " + base);
            }
            final BigDecimal nearOne = ONE.subtract(ONE.movePointLeft(digits));
            assertWithinOneUlp((x, mc) -> DecimalMath.logb(nearOne, x, mc), TWO, digits, "base " + nearOne);
        }
    }

    private static void assertWithinOneUlp(final DecimalFunction function, final BigDecimal x, final int digits,
                                           final String name) {
        final BigDecimal error = errorInUlps(function, x, digits);
        assertTrue(error.compareTo(ONE) <= 0, () -> name + " of " + x + " to " + digits + " digits: " + error + " ulp");
    }

    static BigDecimal errorInUlps(final DecimalFunction function, final BigDecimal x, final int digits) {
        final BigDecimal actual = function.apply(x, new MathContext(digits));
        final BigDecimal reference = function.apply(x, new MathContext(digits + 30));
        assertTrue(actual.precision() <= digits, "too many digits");
        final BigDecimal ulp = ONE.scaleByPowerOfTen(reference.precision() - reference.scale() - digits);
        return reference.signum() == 0 ? actual.abs()
                : actual.subtract(reference).abs().divide(ulp, MathContext.DECIMAL32);
    }

    /** Random numbers of all sizes, and the places where digits cancel. */
    private static List<BigDecimal> inputs(final int digits) {
        final List<BigDecimal> inputs = new ArrayList<>(List.of(BigDecimal.ZERO, ONE, TWO, BigDecimal.TEN,
                new BigDecimal("0.5"), new BigDecimal("0.1"), new BigDecimal("0.785"), new BigDecimal("0.786"),
                new BigDecimal("3.17"), new BigDecimal("1E-1000"), new BigDecimal("1E+22"), new BigDecimal("7E+300")));
        for (final int distance : new int[]{1, 2, 3, digits / 2, digits, 2 * digits}) {
            final BigDecimal small = ONE.movePointLeft(distance);
            inputs.addAll(List.of(small, ONE.subtract(small), ONE.add(small), ONE.add(small.multiply(TWO))));
        }
        // Rounded multiples of pi/2: sin, cos or tan is nearly 0 there.
        final BigDecimal pi = DecimalConstants.pi(new MathContext(3 * digits + 10));
        for (final String multiple : List.of("0.5", "1", "1.5", "2", "1000000.5", "1E+30")) {
            final BigDecimal exact = pi.multiply(new BigDecimal(multiple));
            inputs.add(exact.round(new MathContext(digits)));
            inputs.add(exact.round(new MathContext(2 * digits)));
        }
        final Random random = new Random(SEED + digits);
        for (int i = 0; i < (digits > 100 ? 5 : 100); i++) {
            // More digits than requested: arguments must not be rounded.
            inputs.add(random(random, 1 + random.nextInt(2 * digits), 5));
        }
        for (final BigDecimal x : List.copyOf(inputs)) {
            inputs.add(x.negate());
        }
        return inputs;
    }

    /** A random number of either sign between 10^-(maxExponent + 1) and 10^(maxExponent + 1). */
    private static BigDecimal random(final Random random, final int digits, final int maxExponent) {
        final StringBuilder text = new StringBuilder(random.nextBoolean() ? "-" : "").append(1 + random.nextInt(9));
        for (int i = 1; i < digits; i++) {
            text.append(random.nextInt(10));
        }
        final int exponent = random.nextInt(2 * maxExponent + 1) - maxExponent;
        return new BigDecimal(text.toString()).scaleByPowerOfTen(exponent - digits + 1);
    }

    @ParameterizedTest
    @EnumSource(Unary.class)
    void agreesWithStrictMath(final Unary unary) {
        final Random random = new Random(SEED);
        for (int i = 0; i < 500; i++) {
            final double x = (random.nextDouble() * 2 - 1) * StrictMath.pow(10, random.nextInt(5) - 2);
            final BigDecimal exact = new BigDecimal(x);
            final double expected = unary.reference.applyAsDouble(x);
            if (!unary.domain.test(exact) || Double.isInfinite(expected) || Math.abs(expected) < Double.MIN_NORMAL) {
                continue;
            }
            // log2 divides two rounded logarithms, so allow a little more than one ulp.
            assertEquals(expected, unary.function.apply(exact, MC).doubleValue(), 4 * Math.ulp(expected),
                    () -> unary + " of " + x);
        }
    }

    @Test
    void agreesWithPlainTaylorSeries() {
        final MathContext mc = new MathContext(100);
        for (final String text : List.of("1", "-1", "0.1", "7.25", "-20", "33.333")) {
            final BigDecimal x = new BigDecimal(text);
            assertEquals(taylor(x, 0, 1, 1), DecimalMath.exp(x, mc), text);
            assertEquals(taylor(x, 1, 2, -1), DecimalMath.sin(x, mc), text);
            assertEquals(taylor(x, 0, 2, -1), DecimalMath.cos(x, mc), text);
            assertEquals(taylor(x, 1, 2, 1), DecimalMath.sinh(x, mc), text);
            assertEquals(taylor(x, 0, 2, 1), DecimalMath.cosh(x, mc), text);
        }
    }

    // The sum of sign^i x^k / k! for k = first, first + step, ... with 200 decimals and no argument reduction.
    private static BigDecimal taylor(final BigDecimal x, final int first, final int step, final int sign) {
        BigDecimal term = ONE;
        BigDecimal sum = BigDecimal.ZERO;
        int factor = 1;
        for (int k = 0; k < 600; k++) {
            if (k >= first && (k - first) % step == 0) {
                sum = sum.add(term.multiply(BigDecimal.valueOf(factor)));
                factor *= sign;
            }
            term = term.multiply(x).divide(BigDecimal.valueOf(k + 1L), 200, RoundingMode.HALF_EVEN);
        }
        return sum.round(new MathContext(100));
    }

    @Test
    void matchesPublishedDigits() {
        final MathContext mc = new MathContext(60, RoundingMode.DOWN);
        assertEquals("0.841470984807896506652502321630298999622563060798371065672751",
                DecimalMath.sin(ONE, mc).toString());
        assertEquals("1.09861228866810969139524523692252570464749055782274945173469",
                DecimalMath.ln(BigDecimal.valueOf(3), mc).toString());
        assertEquals("1.41421356237309504880168872420969807856967187537694807317667",
                DecimalMath.sqrt(TWO, mc).toString());
    }

    // ---- identities ----

    @ParameterizedTest
    @CsvSource({"10, 200", "34, 200", "100, 50", "1000, 3"})
    void satisfiesIdentities(final int digits, final int count) {
        final MathContext mc = new MathContext(digits + 15);
        final Random random = new Random(SEED);
        for (int i = 0; i < count; i++) {
            final BigDecimal x = random(random, digits, 1);
            final BigDecimal positive = x.abs();
            final BigDecimal sin = DecimalMath.sin(x, mc);
            final BigDecimal cos = DecimalMath.cos(x, mc);
            assertClose(ONE, sin.multiply(sin).add(cos.multiply(cos)), digits);
            assertClose(DecimalMath.tan(x, mc), sin.divide(cos, mc), digits);
            assertClose(positive, DecimalMath.exp(DecimalMath.ln(positive, mc), mc), digits);
            assertClose(x, DecimalMath.log1p(DecimalMath.expm1(x.movePointLeft(1), mc), mc).movePointRight(1), digits);
            assertClose(x, DecimalMath.tan(DecimalMath.atan(x, mc), mc), digits);
            final BigDecimal cosh = DecimalMath.cosh(x, mc);
            final BigDecimal sinh = DecimalMath.sinh(x, mc);
            assertClose(DecimalMath.exp(x.abs(), mc), cosh.add(sinh.abs()), digits);
            assertClose(DecimalMath.tanh(x, mc), sinh.divide(cosh, mc), digits);
            final BigDecimal unit = x.movePointLeft(2);
            assertClose(unit, DecimalMath.sin(DecimalMath.asin(unit, mc), mc), digits);
            assertClose(DecimalConstants.pi(mc).divide(TWO, mc),
                    DecimalMath.asin(unit, mc).add(DecimalMath.acos(unit, mc)), digits);
            assertClose(x, DecimalMath.cbrt(x, mc).pow(3), digits);
            assertClose(positive, DecimalMath.sqrt(positive, mc).pow(2), digits);
            assertClose(x, DecimalMath.toDegrees(DecimalMath.toRadians(x, mc), mc), digits);
        }
    }

    private static void assertClose(final BigDecimal expected, final BigDecimal actual, final int digits) {
        final BigDecimal error = expected.subtract(actual).abs();
        assertTrue(error.compareTo(expected.abs().movePointLeft(digits)) <= 0, () -> expected + " but was " + actual);
    }

    // ---- exact results ----

    @Test
    void returnsExactResults() {
        final BigDecimal zero = BigDecimal.ZERO;
        assertEquals("1", DecimalMath.exp(zero, MC).toString());
        assertEquals("0", DecimalMath.expm1(zero, MC).toString());
        assertEquals("0", DecimalMath.ln(new BigDecimal("1.00"), MC).toString());
        assertEquals("0", DecimalMath.log1p(zero, MC).toString());
        for (final DecimalFunction f : List.<DecimalFunction>of(DecimalMath::sin, DecimalMath::tan, DecimalMath::asin,
                DecimalMath::atan, DecimalMath::sinh, DecimalMath::tanh, DecimalMath::sqrt, DecimalMath::cbrt,
                DecimalMath::toRadians, DecimalMath::toDegrees)) {
            assertEquals("0", f.apply(new BigDecimal("0.00"), MC).toString());
        }
        assertEquals("1", DecimalMath.cos(zero, MC).toString());
        assertEquals("1", DecimalMath.cosh(zero, MC).toString());
        assertEquals("0", DecimalMath.acos(ONE, MC).toString());
        assertEquals(DecimalConstants.pi(MC), DecimalMath.acos(ONE.negate(), MC));
        assertEquals(DecimalConstants.pi(MC), DecimalMath.toRadians(BigDecimal.valueOf(180), MC));
    }

    @ParameterizedTest
    @CsvSource({"1000, 3", "0.001, -3", "1E+1000000, 1000000", "1, 0", "10.00, 1", "1E+2147483647, 2147483647"})
    void log10OfPowersOfTen(final BigDecimal x, final String expected) {
        assertEquals(expected, DecimalMath.log10(x, MC).toString());
    }

    @ParameterizedTest
    @CsvSource({"2, 8, 3", "2, 0.125, -3", "2, 1024, 10", "4, 8, 1.5", "4, 0.125, -1.5", "0.5, 8, -3", "10, 1000, 3",
            "100, 1E+1000001, 500000.5", "32, 2, 0.2", "1.5, 3.375, 3", "7, 1, 0", "2.50, 6.25, 2", "1024, 2, 0.1"})
    void logbOfPowers(final BigDecimal base, final BigDecimal x, final String expected) {
        assertEquals(expected, DecimalMath.logb(base, x, MC).toString());
        if (base.compareTo(TWO) == 0) {
            assertEquals(expected, DecimalMath.log2(x, MC).toString());
        }
    }

    @Test
    void almostExactLogarithmsAreNotSnapped() {
        final BigDecimal x = new BigDecimal("8." + "0".repeat(59) + "1");
        assertEquals("3", DecimalMath.log2(x, MC).stripTrailingZeros().toString());
        assertEquals("3." + "0".repeat(32) + "1", DecimalMath.log2(x, new MathContext(34, RoundingMode.UP)).toString());
    }

    @ParameterizedTest
    @CsvSource({"27, 3", "-27, -3", "0.001, 0.1", "1E+3000, 1E+1000", "-8000, -20", "15.625, 2.5"})
    void cbrtOfCubes(final BigDecimal x, final String expected) {
        assertEquals(expected, DecimalMath.cbrt(x, MC).toString());
    }

    @ParameterizedTest
    @CsvSource({"4, 2", "0.25, 0.5", "100, 10", "1E+1000000, 1E+500000", "1E-1000000, 1E-500000", "2.25, 1.5"})
    void sqrtOfSquares(final BigDecimal x, final String expected) {
        assertEquals(expected, DecimalMath.sqrt(x, MC).toString());
    }

    @ParameterizedTest
    @CsvSource({"4, 0.5, 2", "4, -0.5, 0.5", "32, 0.2, 2", "0, 0, 1", "5, 0, 1", "0, 3, 0", "2, 10, 1024",
            "-2, 3, -8", "-2, 2, 4", "-2, -1, -0.5", "2, -2, 0.25", "1024, 0.1, 2", "1024, 0.30, 8",
            "0.0001, 0.25, 0.1", "6.25, 1.5, 15.625", "10, 1000000, 1E+1000000", "100, -0.5, 0.1", "1, 1E+1000000, 1",
            "-1, 1E+1000000, 1",
            "-1, 1000001, -1", "1.10, 2, 1.21", "8, 1.0, 8", "1E+1000000, 0.000001, 10",
            "10, 33, 1000000000000000000000000000000000",
            "10, 34, 1E+34"})
    void powReturnsExactResults(final BigDecimal x, final BigDecimal y, final String expected) {
        assertEquals(expected, DecimalMath.pow(x, y, MC).toString());
    }

    @Test
    void integerPowersMatchExactArithmetic() {
        final Random random = new Random(SEED);
        for (int i = 0; i < 300; i++) {
            final BigDecimal x = random(random, 1 + random.nextInt(40), 1);
            final int n = 1 + random.nextInt(400);
            final BigDecimal exact = x.pow(n);
            for (final RoundingMode mode : roundingModes()) {
                final MathContext mc = new MathContext(1 + random.nextInt(50), mode);
                assertEquals(0, exact.round(mc).compareTo(DecimalMath.pow(x, BigDecimal.valueOf(n), mc)));
                assertEquals(0, ONE.divide(exact, mc).compareTo(DecimalMath.pow(x, BigDecimal.valueOf(-n), mc)));
            }
        }
    }

    // ---- rounding modes ----

    private static List<RoundingMode> roundingModes() {
        final List<RoundingMode> modes = new ArrayList<>(List.of(RoundingMode.values()));
        modes.remove(RoundingMode.UNNECESSARY);
        return modes;
    }

    @ParameterizedTest
    @EnumSource(Unary.class)
    void obeysAllRoundingModes(final Unary unary) {
        for (final String text : List.of("0.7", "-0.7", "0.123456789", "5.5", "-5.5", "1E-9", "-1E-9", "1E-17")) {
            final BigDecimal x = new BigDecimal(text);
            if (!unary.domain.test(x)) {
                continue;
            }
            final BigDecimal reference = unary.function.apply(x, new MathContext(120));
            for (final RoundingMode mode : roundingModes()) {
                for (final int digits : new int[]{1, 8, 17, 34}) {
                    final MathContext mc = new MathContext(digits, mode);
                    assertEquals(0, reference.round(mc).compareTo(unary.function.apply(x, mc)),
                            () -> unary + " of " + text + " " + mc);
                }
            }
        }
    }

    // The result differs from a short decimal only thousands of digits later, but must still fall on the right side.
    @Test
    void directedRoundingSeesTheSideOfTinyDifferences() {
        final BigDecimal tiny = new BigDecimal("1E-5000");
        final MathContext down = new MathContext(5, RoundingMode.FLOOR);
        final MathContext up = new MathContext(5, RoundingMode.CEILING);
        assertInterval("1", "1.0001", DecimalMath.exp(tiny, down), DecimalMath.exp(tiny, up));
        assertInterval("0.99999", "1", DecimalMath.exp(tiny.negate(), down), DecimalMath.exp(tiny.negate(), up));
        assertInterval("0.99999", "1", DecimalMath.cos(tiny, down), DecimalMath.cos(tiny, up));
        assertInterval("1", "1.0001", DecimalMath.cosh(tiny, down), DecimalMath.cosh(tiny, up));
        assertInterval("9.9999E-5001", "1E-5000", DecimalMath.sin(tiny, down), DecimalMath.sin(tiny, up));
        assertInterval("-1E-5000", "-9.9999E-5001",
                DecimalMath.sin(tiny.negate(), down), DecimalMath.sin(tiny.negate(), up));
        assertInterval("1E-5000", "1.0001E-5000", DecimalMath.tan(tiny, down), DecimalMath.tan(tiny, up));
        assertInterval("1E-5000", "1.0001E-5000", DecimalMath.asin(tiny, down), DecimalMath.asin(tiny, up));
        assertInterval("9.9999E-5001", "1E-5000", DecimalMath.atan(tiny, down), DecimalMath.atan(tiny, up));
        assertInterval("1E-5000", "1.0001E-5000", DecimalMath.sinh(tiny, down), DecimalMath.sinh(tiny, up));
        assertInterval("9.9999E-5001", "1E-5000", DecimalMath.tanh(tiny, down), DecimalMath.tanh(tiny, up));
        assertInterval("1E-5000", "1.0001E-5000", DecimalMath.expm1(tiny, down), DecimalMath.expm1(tiny, up));
        assertInterval("9.9999E-5001", "1E-5000", DecimalMath.log1p(tiny, down), DecimalMath.log1p(tiny, up));
        assertInterval("1", "1.0001", DecimalMath.pow(TWO, tiny, down), DecimalMath.pow(TWO, tiny, up));
        final BigDecimal large = new BigDecimal("1E+100");
        assertInterval("0.99999", "1", DecimalMath.tanh(large, down), DecimalMath.tanh(large, up));
        assertInterval("-1", "-0.99999",
                DecimalMath.expm1(large.negate(), down), DecimalMath.expm1(large.negate(), up));
    }

    private static void assertInterval(final String low, final String high, final BigDecimal down,
                                       final BigDecimal up) {
        assertEquals(0, new BigDecimal(low).compareTo(down), () -> low + " but was " + down);
        assertEquals(0, new BigDecimal(high).compareTo(up), () -> high + " but was " + up);
    }

    @Test
    void unnecessaryRoundingAcceptsOnlyExactResults() {
        final MathContext mc = new MathContext(10, RoundingMode.UNNECESSARY);
        assertEquals("2", DecimalMath.sqrt(BigDecimal.valueOf(4), mc).toString());
        assertEquals("3", DecimalMath.log2(BigDecimal.valueOf(8), mc).toString());
        assertEquals("0.5", DecimalMath.pow(BigDecimal.valueOf(4), new BigDecimal("-0.5"), mc).toString());
        assertThrows(ArithmeticException.class, () -> DecimalMath.sqrt(TWO, mc));
        assertThrows(ArithmeticException.class, () -> DecimalMath.cbrt(TWO, mc));
        assertThrows(ArithmeticException.class, () -> DecimalMath.exp(ONE, mc));
        assertThrows(ArithmeticException.class, () -> DecimalMath.exp(new BigDecimal("1E-100"), mc));
        assertThrows(ArithmeticException.class, () -> DecimalMath.pow(BigDecimal.valueOf(3), ONE.negate(), mc));
    }

    // ---- errors ----

    @Test
    void rejectsArgumentsOutsideTheDomain() {
        final BigDecimal minusOne = ONE.negate();
        final BigDecimal zero = BigDecimal.ZERO;
        final BigDecimal aboveOne = new BigDecimal("1.0000000001");
        final List<Executable> calls = List.of(
                () -> DecimalMath.ln(zero, MC), () -> DecimalMath.ln(minusOne, MC),
                () -> DecimalMath.log2(zero, MC), () -> DecimalMath.log2(minusOne, MC),
                () -> DecimalMath.log10(zero, MC), () -> DecimalMath.log10(minusOne, MC),
                () -> DecimalMath.log1p(minusOne, MC), () -> DecimalMath.log1p(TWO.negate(), MC),
                () -> DecimalMath.logb(zero, TWO, MC), () -> DecimalMath.logb(minusOne, TWO, MC),
                () -> DecimalMath.logb(ONE, TWO, MC), () -> DecimalMath.logb(TWO, zero, MC),
                () -> DecimalMath.logb(TWO, minusOne, MC), () -> DecimalMath.sqrt(minusOne, MC),
                () -> DecimalMath.asin(aboveOne, MC), () -> DecimalMath.asin(aboveOne.negate(), MC),
                () -> DecimalMath.acos(aboveOne, MC), () -> DecimalMath.acos(aboveOne.negate(), MC),
                () -> DecimalMath.pow(zero, minusOne, MC), () -> DecimalMath.pow(zero, new BigDecimal("-0.5"), MC),
                () -> DecimalMath.pow(minusOne, new BigDecimal("0.5"), MC));
        for (final Executable call : calls) {
            assertNotNull(assertThrows(ArithmeticException.class, call).getMessage());
        }
    }

    @ParameterizedTest
    @EnumSource(Unary.class)
    void rejectsUnlimitedPrecision(final Unary unary) {
        for (final BigDecimal x : List.of(BigDecimal.ZERO, ONE)) {
            assertThrows(IllegalArgumentException.class, () -> unary.function.apply(x, MathContext.UNLIMITED));
        }
        assertThrows(IllegalArgumentException.class, () -> DecimalMath.pow(ONE, ONE, MathContext.UNLIMITED));
        assertThrows(IllegalArgumentException.class, () -> DecimalMath.logb(TWO, ONE, MathContext.UNLIMITED));
    }

    // ---- hostile magnitudes ----

    private static final List<BigDecimal> HOSTILE = List.of(
            new BigDecimal("1E+1000000"), new BigDecimal("-1E+1000000"), new BigDecimal("1E-1000000"),
            new BigDecimal("-1E-1000000"), new BigDecimal("1E+100"), new BigDecimal("-1E+100"), new BigDecimal("1E+20"),
            new BigDecimal("3.7E+9"), new BigDecimal("-4.9E+9"), new BigDecimal("4.9E+9"), new BigDecimal("9.7E+9999"),
            new BigDecimal(BigInteger.ONE, Integer.MAX_VALUE), new BigDecimal(BigInteger.ONE, Integer.MIN_VALUE),
            new BigDecimal(BigInteger.valueOf(-7), Integer.MAX_VALUE), new BigDecimal("123456789.123456789"),
            new BigDecimal("1." + "0".repeat(5000) + "1"), new BigDecimal("0." + "9".repeat(5000)),
            new BigDecimal("0.000000001"), new BigDecimal("9223372036854775807"),
            new BigDecimal("-9223372036854775808"));

    // Any result is fine here, and so is an ArithmeticException, as long as it comes quickly.
    @ParameterizedTest
    @EnumSource(Unary.class)
    void hostileMagnitudesTerminate(final Unary unary) {
        for (final BigDecimal x : HOSTILE) {
            assertTerminates(() -> unary.function.apply(x, MC), () -> unary + " of " + x.round(new MathContext(9)));
        }
    }

    @Test
    void hostilePairsTerminate() {
        for (final BigDecimal x : HOSTILE) {
            for (final BigDecimal y : HOSTILE) {
                final Supplier<String> message =
                        () -> x.round(new MathContext(9)) + " and " + y.round(new MathContext(9));
                assertTerminates(() -> DecimalMath.pow(x, y, MC), () -> "pow of " + message.get());
                assertTerminates(() -> DecimalMath.logb(x, y, MC), () -> "logb of " + message.get());
            }
        }
    }

    private static void assertTerminates(final Executable call, final Supplier<String> message) {
        assertTimeoutPreemptively(LIMIT, () -> {
            try {
                call.execute();
            } catch (final ArithmeticException expected) {
                assertNotNull(expected.getMessage());
            }
        }, message);
    }

    @Test
    void hostileMagnitudesGiveCorrectResults() {
        final BigDecimal huge = new BigDecimal("1E+1000000");
        final BigDecimal tiny = new BigDecimal("1E-1000000");
        assertTimeoutPreemptively(LIMIT, () -> {
            assertThrows(ArithmeticException.class, () -> DecimalMath.sin(huge, MC));
            assertThrows(ArithmeticException.class, () -> DecimalMath.cos(huge, MC));
            assertThrows(ArithmeticException.class, () -> DecimalMath.tan(new BigDecimal("-1E+10000"), MC));
            assertThrows(ArithmeticException.class, () -> DecimalMath.exp(new BigDecimal("1E+100"), MC));
            assertThrows(ArithmeticException.class, () -> DecimalMath.exp(new BigDecimal("-1E+100"), MC));
            assertThrows(ArithmeticException.class, () -> DecimalMath.sinh(new BigDecimal("1E+100"), MC));
            assertThrows(ArithmeticException.class, () -> DecimalMath.cosh(new BigDecimal("1E+100"), MC));
            assertThrows(ArithmeticException.class,
                    () -> DecimalMath.pow(BigDecimal.TEN, new BigDecimal("1E+20"), MC));
            assertEquals(0, tiny.compareTo(DecimalMath.log1p(tiny, MC)));
            assertEquals(0, tiny.compareTo(DecimalMath.sinh(tiny, MC)));
            assertEquals(0, ONE.compareTo(DecimalMath.exp(tiny, MC)));
            assertEquals(0, ONE.compareTo(DecimalMath.tanh(new BigDecimal("1E+100"), MC)));
            final BigDecimal halfPi = DecimalConstants.pi(new MathContext(50)).divide(TWO);
            assertEquals(halfPi.round(MC), DecimalMath.atan(huge, MC));
            assertEquals(halfPi.round(MC), DecimalMath.acos(tiny, MC));
            final BigDecimal million = BigDecimal.valueOf(1_000_000);
            final BigDecimal ln10 = DecimalConstants.ln10(new MathContext(60));
            assertEquals(ln10.multiply(million).round(MC), DecimalMath.ln(huge, MC));
            assertEquals(ln10.multiply(million).negate().round(MC), DecimalMath.ln(tiny, MC));
        });
    }

    // sin(x + 2 pi n) = sin x for an n of 9999 digits.
    @Test
    void reducesLargeAnglesAccurately() {
        final BigDecimal turns = BigDecimal.ONE.scaleByPowerOfTen(9998).add(BigDecimal.valueOf(12345));
        final BigDecimal x = DecimalConstants.pi(new MathContext(10_100)).multiply(TWO).multiply(turns).add(ONE);
        assertEquals(DecimalMath.sin(ONE, MC), DecimalMath.sin(x, MC));
        assertEquals(DecimalMath.cos(ONE, MC), DecimalMath.cos(x, MC));
        assertEquals(DecimalMath.tan(ONE, MC), DecimalMath.tan(x, MC));
    }
}
