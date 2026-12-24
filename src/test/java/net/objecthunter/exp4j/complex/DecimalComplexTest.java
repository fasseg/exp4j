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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The expected values do not come from the code under test: sums, products and quotients are the exact ones of
 * {@link BigDecimal}, rounded once; {@code abs} and {@code arg} are closed forms on {@link DecimalMath} with many
 * more digits.
 */
class DecimalComplexTest {

    private static final BigDecimal ZERO = BigDecimal.ZERO;
    private static final BigDecimal ONE = BigDecimal.ONE;
    private static final MathContext MC = MathContext.DECIMAL128;
    private static final long SEED = 20261224L;

    private static DecimalComplex complex(final String re, final String im) {
        return new DecimalComplex(new BigDecimal(re), new BigDecimal(im));
    }

    private static BigDecimal decimal(final String text) {
        return new BigDecimal(text);
    }

    /** Equal in value, whatever the scale. */
    private static void assertValue(final String expected, final BigDecimal actual) {
        assertEquals(0, decimal(expected).compareTo(actual), () -> "expected " + expected + " but was " + actual);
    }

    private static void assertValue(final String expectedRe, final String expectedIm, final DecimalComplex actual) {
        assertValue(expectedRe, actual.re());
        assertValue(expectedIm, actual.im());
    }

    /** A random number of either sign between 10^-maxExponent and 10^(maxExponent + 1). */
    private static BigDecimal random(final Random random, final int digits, final int maxExponent) {
        final StringBuilder text = new StringBuilder(random.nextBoolean() ? "-" : "").append(1 + random.nextInt(9));
        for (int i = 1; i < digits; i++) {
            text.append(random.nextInt(10));
        }
        final int exponent = random.nextInt(2 * maxExponent + 1) - maxExponent;
        return new BigDecimal(text.toString()).scaleByPowerOfTen(exponent - digits + 1);
    }

    /** Parts with 1 to 40 digits and sizes from 10^-12 to 10^13; every fifth number is real. */
    private static DecimalComplex random(final Random random) {
        final BigDecimal re = random(random, 1 + random.nextInt(40), 12);
        final BigDecimal im = random(random, 1 + random.nextInt(40), 12);
        return random.nextInt(5) == 0 ? DecimalComplex.of(re) : new DecimalComplex(re, im);
    }

    /** Within one unit in the last place that the exact value has in the precision of the context. */
    private static void assertWithinOneUlp(final BigDecimal exact, final BigDecimal actual, final MathContext mc,
            final String message) {
        assertTrue(actual.precision() <= mc.getPrecision(), () -> message + ": too many digits in " + actual);
        final BigDecimal ulp = exact.signum() == 0
                ? ZERO
                : ONE.scaleByPowerOfTen(exact.precision() - exact.scale() - mc.getPrecision());
        assertTrue(exact.subtract(actual).abs().compareTo(ulp) <= 0,
                () -> message + ": expected " + exact.round(mc) + " but was " + actual);
    }

    // ---- constants and factories ----

    @Test
    void theConstantsAreZeroOneAndTheImaginaryUnit() {
        assertEquals(new DecimalComplex(ZERO, ZERO), DecimalComplex.ZERO);
        assertEquals(new DecimalComplex(ONE, ZERO), DecimalComplex.ONE);
        assertEquals(new DecimalComplex(ZERO, ONE), DecimalComplex.I);
        assertEquals(complex("-1", "0"), DecimalComplex.I.multiply(DecimalComplex.I, MC));
    }

    @Test
    void aPartMustNotBeNull() {
        assertThrows(NullPointerException.class, () -> new DecimalComplex(null, ZERO));
        assertThrows(NullPointerException.class, () -> new DecimalComplex(ZERO, null));
        assertThrows(NullPointerException.class, () -> DecimalComplex.of((BigDecimal) null));
    }

    @Test
    void ofMakesARealNumberWithTheDigitsItIsGiven() {
        final DecimalComplex z = DecimalComplex.of(decimal("2.50"));
        assertEquals(decimal("2.50"), z.re());
        assertEquals(ZERO, z.im());
        assertTrue(z.isReal());
    }

    @Test
    void aPartThatIsZeroHasNoScale() {
        final DecimalComplex z = new DecimalComplex(decimal("0E-20"), decimal("0.00"));
        assertEquals(DecimalComplex.ZERO, z);
        assertEquals(DecimalComplex.ZERO.hashCode(), z.hashCode());
        assertEquals(ZERO, z.re());
        assertEquals(ZERO, z.im());
        assertEquals(ZERO, DecimalComplex.of(decimal("0E+30")).re());
        assertEquals(ZERO, complex("1.50", "-0.0").im());
        assertEquals(complex("1.50", "0"), complex("1.50", "0E-7"));
        // Only a zero: other numbers keep their scale
        assertEquals(2, complex("1.50", "0E-7").re().scale());
        assertEquals(3, complex("0", "2.000").im().scale());
        assertEquals(ZERO, complex("2.5", "-1").subtract(complex("2.50", "-1.000"), MC).re());
        assertEquals(ZERO, complex("2.5", "-1").subtract(complex("2.50", "-1.000"), MC).im());
        assertEquals(ZERO, complex("0.00", "3").negate().re());
        assertEquals(ZERO, complex("3", "0.00").conjugate().im());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            1.5                     | -2.5                | 1.5                     | -2.5
            0.1                     | 0.2                 | 0.1                     | 0.2
            3.0                     | -4.0                | 3                       | -4
            0.0                     | -0.0                | 0                       | 0
            -0.0                    | 1.0                 | 0                       | 1
            1e+22                   | -1e+16              | 10000000000000000000000 | -10000000000000000
            1e-07                   | 2.5e-320            | 1.0E-7                  | 2.5E-320
            4.9e-324                | 1.7976931348623157e+308 | 4.9E-324            | 1.7976931348623157E+308
            123456789.125           | 0.30000000000000004 | 123456789.125           | 0.30000000000000004
            """)
    void ofAComplexHasTheDigitsOfDoubleToString(final double re, final double im, final String expectedRe,
            final String expectedIm) {
        final DecimalComplex z = DecimalComplex.of(new Complex(re, im));
        assertValue(expectedRe, expectedIm, z);
        // A whole number has no digits after the point, and all of them before it
        if (re == Math.rint(re)) {
            assertEquals(0, z.re().scale(), z.toString());
        }
        if (im == Math.rint(im)) {
            assertEquals(0, z.im().scale(), z.toString());
        }
        // + 0.0 turns a negative zero into the positive one
        assertEquals(re + 0.0, z.re().doubleValue());
        assertEquals(im + 0.0, z.im().doubleValue());
    }

    @Test
    void ofAComplexGivesAWholeNumberAllItsDigits() {
        final DecimalComplex z = DecimalComplex.of(new Complex(1e300, -3d));
        assertEquals(new BigDecimal(BigInteger.TEN.pow(300)), z.re());
        assertEquals(301, z.re().precision());
        assertEquals(complex("3", "-4"), DecimalComplex.of(new Complex(3d, -4d)));
        assertEquals("3 - 4i", DecimalComplex.of(new Complex(3d, -4d)).toString());
    }

    @ParameterizedTest
    @CsvSource({"NaN, 0", "0, NaN", "Infinity, 1", "1, -Infinity", "NaN, Infinity"})
    void ofAComplexThrowsForInfiniteAndNaNParts(final double re, final double im) {
        assertThrows(ArithmeticException.class, () -> DecimalComplex.of(new Complex(re, im)));
    }

    @Test
    void toComplexIsTheNearestDouble() {
        assertEquals(new Complex(0.1, -2.5), complex("0.1", "-2.5").toComplex());
        assertEquals(new Complex(1d / 3d, Math.PI), new DecimalComplex(
                ONE.divide(BigDecimal.valueOf(3), MC), DecimalConstants.pi(new MathContext(50))).toComplex());
        assertEquals(new Complex(1e300, 4.9e-324), complex("1E+300", "4.9E-324").toComplex());
        assertEquals(new Complex(0.1, 0.1), complex("0.1000000000000000000000000000000000000001",
                "0.09999999999999999999999999999999999999999").toComplex());
    }

    @Test
    void toComplexOverflowsToInfinityAndUnderflowsToZero() {
        final Complex z = complex("1E+400", "-1E+400").toComplex();
        assertEquals(Double.POSITIVE_INFINITY, z.re());
        assertEquals(Double.NEGATIVE_INFINITY, z.im());
        assertEquals(new Complex(0d, 0d), complex("1E-400", "1E-400").toComplex());
    }

    @Test
    void aDoubleSurvivesTheWayThroughDecimalComplex() {
        final Random random = new Random(SEED);
        for (int i = 0; i < 2000; i++) {
            final Complex z = new Complex(Double.longBitsToDouble(random.nextLong()),
                    Double.longBitsToDouble(random.nextLong()));
            if (z.isNaN() || z.isInfinite()) {
                continue;
            }
            assertEquals(z, DecimalComplex.of(z).toComplex());
        }
    }

    // ---- predicates, equality, text ----

    @Test
    void isRealAndIsZeroIgnoreTheScaleOfAZero() {
        assertTrue(complex("2", "0.000").isReal());
        assertTrue(complex("2", "0E+10").isReal());
        assertFalse(complex("2", "1E-1000").isReal());
        assertTrue(complex("0.00", "0E-30").isZero());
        assertTrue(DecimalComplex.ZERO.isReal());
        assertFalse(complex("0", "1E-1000").isZero());
        assertFalse(complex("-1E-1000", "0").isZero());
        assertFalse(DecimalComplex.I.isReal());
    }

    @Test
    void equalityIsThatOfBigDecimalAndSeesTheScale() {
        assertEquals(complex("2.0", "-1"), complex("2.0", "-1"));
        assertEquals(complex("2.0", "-1").hashCode(), complex("2.0", "-1").hashCode());
        assertNotEquals(complex("2.0", "-1"), complex("2", "-1"));
        assertNotEquals(complex("2", "-1"), complex("2", "-1.0"));
        assertNotEquals(complex("2", "1"), complex("1", "2"));
        assertNotEquals(complex("2", "1"), complex("2", "-1"));
        assertEquals(0, complex("2.0", "-1").re().compareTo(complex("2", "-1").re()));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            3      | 0       | 3
            -3.50  | 0       | -3.50
            0      | 2       | 2i
            0      | -2.5    | -2.5i
            0      | 1       | 1i
            3      | 2       | 3 + 2i
            3      | -2      | 3 - 2i
            -3     | -2      | -3 - 2i
            -0.5   | 0.25    | -0.5 + 0.25i
            0      | 0       | 0
            0.00   | 0.0     | 0
            0.0    | 1.50    | 1.50i
            1E+30  | -1E-30  | 1E+30 - 1E-30i
            1.0    | 0E-10   | 1.0
            """)
    void toStringLeavesOutAPartThatIsZero(final String re, final String im, final String expected) {
        assertEquals(expected, complex(re, im).toString());
    }

    // ---- parts ----

    @Test
    void conjugateAndNegateChangeTheSignsExactly() {
        final DecimalComplex z = complex("1.50", "-2.5E-400");
        assertEquals(complex("1.50", "2.5E-400"), z.conjugate());
        assertEquals(complex("-1.50", "2.5E-400"), z.negate());
        assertEquals(z, z.conjugate().conjugate());
        assertEquals(z, z.negate().negate());
        assertEquals(DecimalComplex.ZERO, DecimalComplex.ZERO.negate());
        assertTrue(complex("3", "0").conjugate().isReal());
    }

    @Test
    void roundRoundsBothPartsAsTheContextSays() {
        final DecimalComplex z = complex("1.23456789", "-0.00000987654321");
        assertEquals(complex("1.235", "-0.000009877"), z.round(new MathContext(4)));
        assertEquals(complex("1.234", "-0.000009876"), z.round(new MathContext(4, RoundingMode.DOWN)));
        assertEquals(complex("1.235", "-0.000009876"), z.round(new MathContext(4, RoundingMode.CEILING)));
        assertEquals(z, z.round(MathContext.UNLIMITED));
        assertEquals(z, z.round(new MathContext(50)));
    }

    // ---- abs and arg ----

    @Test
    void absOfANumberOnAnAxisIsThePartRounded() {
        final MathContext mc = new MathContext(5);
        assertEquals(decimal("3"), complex("-3", "0").abs(mc));
        assertEquals(decimal("2.50"), complex("0", "-2.50").abs(mc));
        assertEquals(decimal("1.2346"), complex("-1.23456789", "0").abs(mc));
        assertEquals(decimal("1.2346"), complex("0", "1.23456789").abs(mc));
        assertEquals(0, DecimalComplex.ZERO.abs(mc).signum());
    }

    @Test
    void absIsTheSquareRootOfTheSumOfTheSquares() {
        assertValue("5", complex("3", "-4").abs(MC));
        assertValue("1", complex("-0.6", "0.8").abs(MC));
        assertValue("1.3E+500", complex("5E+499", "1.2E+500").abs(MC));
        assertValue("1.3E-500", complex("-5E-501", "-1.2E-500").abs(MC));
        for (final int digits : new int[] {1, 16, 34, 100, 500}) {
            final MathContext mc = new MathContext(digits);
            assertEquals(0, DecimalMath.sqrt(BigDecimal.valueOf(2), mc).compareTo(complex("1", "-1").abs(mc)));
            assertEquals(0,
                    DecimalMath.sqrt(decimal("1.25E+600"), mc).compareTo(complex("1E+300", "5E+299").abs(mc)));
        }
    }

    @Test
    void absKeepsASmallPartNextToALargeOne() {
        // sqrt(1 + 1E-60) = 1 + 5E-61 - 1.25E-121
        assertValue("5E-61", complex("1", "1E-30").abs(new MathContext(62)).subtract(ONE));
        assertValue("1E+300", complex("1E+300", "1E-300").abs(MC));
        assertValue("1E+300", complex("1E-300", "-1E+300").abs(MC));
    }

    @Test
    void absIsWithinOneUlp() {
        final Random random = new Random(SEED);
        for (final int digits : new int[] {1, 7, 34, 60}) {
            final MathContext mc = new MathContext(digits);
            for (int i = 0; i < 200; i++) {
                final DecimalComplex z = random(random);
                final BigDecimal squares = z.re().multiply(z.re()).add(z.im().multiply(z.im()));
                final BigDecimal exact = DecimalMath.sqrt(squares, new MathContext(digits + 30));
                assertWithinOneUlp(exact, z.abs(mc), mc, "abs(" + z + ")");
            }
        }
    }

    @Test
    void argIsZeroForZeroAndOnThePositiveRealAxisAndPiOnTheNegativeOne() {
        assertEquals(0, DecimalComplex.ZERO.arg(MC).signum());
        assertEquals(0, complex("2.5", "0").arg(MC).signum());
        assertEquals(0, complex("1E-500", "0.00").arg(MC).signum());
        assertEquals(DecimalConstants.pi(MC), complex("-2.5", "0").arg(MC));
        assertEquals(DecimalConstants.pi(MC), complex("-1E-500", "0").arg(MC));
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 5, 16, 34, 100, 300})
    void argOfTheAxesAndDiagonalsIsAMultipleOfAQuarterPi(final int digits) {
        final MathContext mc = new MathContext(digits);
        final BigDecimal quarter = DecimalConstants.pi(new MathContext(digits + 30)).multiply(decimal("0.25"));
        final String[][] directions = {{"1", "1", "1"}, {"0", "1", "2"}, {"-1", "1", "3"}, {"-1", "0", "4"},
                {"1", "-1", "-1"}, {"0", "-1", "-2"}, {"-1", "-1", "-3"}};
        for (final String[] direction : directions) {
            for (final String size : List.of("1", "2.5", "1E-500", "7E+500")) {
                final DecimalComplex z = new DecimalComplex(decimal(direction[0]).multiply(decimal(size)),
                        decimal(direction[1]).multiply(decimal(size)));
                assertWithinOneUlp(quarter.multiply(decimal(direction[2])), z.arg(mc), mc, "arg(" + z + ")");
            }
        }
    }

    @Test
    void argNextToTheNegativeRealAxisIsCloseToPiAboveAndToMinusPiBelow() {
        final MathContext mc = new MathContext(40);
        final BigDecimal pi = DecimalConstants.pi(new MathContext(80));
        // atan(y / x) is y / x here
        assertWithinOneUlp(pi.subtract(decimal("1E-30")), complex("-1", "1E-30").arg(mc), mc, "above");
        assertWithinOneUlp(pi.negate().add(decimal("1E-30")), complex("-1", "-1E-30").arg(mc), mc, "below");
        assertWithinOneUlp(pi, complex("-1", "1E-300").arg(mc), mc, "just above");
        assertWithinOneUlp(pi.negate(), complex("-1", "-1E-300").arg(mc), mc, "just below");
        assertTrue(complex("-1", "-1E-300").arg(mc).signum() < 0);
        assertWithinOneUlp(decimal("1E-300"), complex("1", "1E-300").arg(mc), mc, "small");
        assertWithinOneUlp(decimal("-1E-600"), complex("1E+300", "-1E-300").arg(mc), mc, "very small");
    }

    @Test
    void argIsWithinOneUlpOfTheArcTangent() {
        final Random random = new Random(SEED);
        for (final int digits : new int[] {1, 7, 34, 60}) {
            final MathContext mc = new MathContext(digits);
            final MathContext more = new MathContext(digits + 60);
            final BigDecimal pi = DecimalConstants.pi(more);
            for (int i = 0; i < 200; i++) {
                final DecimalComplex z = new DecimalComplex(random(random, 1 + random.nextInt(40), 12),
                        random(random, 1 + random.nextInt(40), 12));
                final BigDecimal angle = DecimalMath.atan(z.im().divide(z.re(), more), more);
                final BigDecimal turn = z.re().signum() > 0 ? ZERO : z.im().signum() > 0 ? pi : pi.negate();
                assertWithinOneUlp(angle.add(turn), z.arg(mc), mc, "arg(" + z + ")");
            }
        }
    }

    @Test
    void absAndArgRefuseThePrecisionZero() {
        assertThrows(IllegalArgumentException.class, () -> complex("3", "4").abs(MathContext.UNLIMITED));
        assertThrows(IllegalArgumentException.class, () -> complex("3", "0").abs(MathContext.UNLIMITED));
        assertThrows(IllegalArgumentException.class, () -> complex("3", "4").arg(MathContext.UNLIMITED));
        assertThrows(IllegalArgumentException.class, () -> complex("3", "0").arg(MathContext.UNLIMITED));
    }

    // ---- sums ----

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            1.5    | -2.5    | 3.25   | 4.5     | 4.75   | 2.0
            0.1    | 0.2     | 0.2    | 0.1     | 0.3    | 0.3
            1E+300 | 1E-300  | 1      | 1       | 1E+300 | 1
            5      | 0       | -5     | 0       | 0      | 0
            1      | 1       | 1E-40  | -1E-40  | 1      | 1
            """)
    void addRoundsEachPart(final String re, final String im, final String otherRe, final String otherIm,
            final String expectedRe, final String expectedIm) {
        final DecimalComplex z = complex(re, im);
        final DecimalComplex other = complex(otherRe, otherIm);
        assertValue(expectedRe, expectedIm, z.add(other, MC));
        assertEquals(z.add(other, MC), other.add(z, MC));
        assertEquals(z.add(other, MC), z.subtract(other.negate(), MC));
    }

    @Test
    void addKeepsWhatFitsInThePrecision() {
        // 34 digits
        final DecimalComplex sum = complex("1", "1").add(complex("1E-33", "-1E-33"), MC);
        assertEquals(ONE.add(decimal("1E-33")), sum.re());
        assertEquals(ONE.subtract(decimal("1E-33")), sum.im());
        assertValue("1", "1", complex("1", "1").add(complex("1E-34", "-1E-35"), MC));
    }

    @Test
    void addAndSubtractGiveEachPartRoundedOnce() {
        final Random random = new Random(SEED);
        for (final MathContext mc : List.of(new MathContext(1), new MathContext(7), MC,
                new MathContext(20, RoundingMode.FLOOR), new MathContext(20, RoundingMode.UP))) {
            for (int i = 0; i < 300; i++) {
                final DecimalComplex z = random(random);
                final DecimalComplex other = random(random);
                assertEquals(new DecimalComplex(z.re().add(other.re()).round(mc), z.im().add(other.im()).round(mc)),
                        z.add(other, mc), () -> z + " plus " + other);
                assertEquals(new DecimalComplex(z.re().subtract(other.re()).round(mc),
                        z.im().subtract(other.im()).round(mc)), z.subtract(other, mc), () -> z + " minus " + other);
            }
        }
    }

    @Test
    void addAndSubtractAreExactWithoutALimit() {
        final DecimalComplex z = complex("1E+300", "1E-300");
        final DecimalComplex other = complex("1", "-1");
        final DecimalComplex sum = z.add(other, MathContext.UNLIMITED);
        assertEquals(decimal("1E+300").add(ONE), sum.re());
        assertEquals(decimal("1E-300").subtract(ONE), sum.im());
        assertValue("1E+300", "1E-300", sum.subtract(other, MathContext.UNLIMITED));
    }

    @Test
    void subtractCancelsExactly() {
        final DecimalComplex z = complex("1.000000000000000000000000000000000000001", "-7.5");
        assertValue("1E-39", "0", z.subtract(complex("1", "-7.5"), MC));
        assertEquals(DecimalComplex.ZERO, z.subtract(z, MC));
    }

    // ---- products ----

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            1.5    | -2.5    | 3      | 4.5     | 15.75  | -0.75
            0.1    | 0.2     | 0.3    | 0.4     | -0.05  | 0.10
            0      | 1       | 0      | 1       | -1     | 0
            1      | 1       | 1      | -1      | 2      | 0
            3      | 4       | 3      | 4       | -7     | 24
            1E+300 | -1E+300 | 1E-300 | 1E-300  | 2      | 0
            1E+500 | 1E-500  | 1E+500 | 1E-500  | 1E+1000 | 2
            7      | 0       | -2     | 0       | -14    | 0
            7      | 0       | 0      | -2      | 0      | -14
            0      | 7       | 0      | -2      | 14     | 0
            0      | 0       | 5      | -3      | 0      | 0
            """)
    void multiplyIsTheExactProductRounded(final String re, final String im, final String otherRe,
            final String otherIm, final String expectedRe, final String expectedIm) {
        final DecimalComplex z = complex(re, im);
        final DecimalComplex other = complex(otherRe, otherIm);
        final DecimalComplex product = z.multiply(other, MC);
        assertValue(expectedRe, expectedIm, product);
        assertEquals(product, other.multiply(z, MC));
    }

    @Test
    void multiplyRoundsEachPartOnlyOnce() {
        final Random random = new Random(SEED);
        for (final MathContext mc : List.of(new MathContext(1), new MathContext(7), MC,
                new MathContext(20, RoundingMode.FLOOR), new MathContext(20, RoundingMode.UP))) {
            for (int i = 0; i < 300; i++) {
                final DecimalComplex z = random(random);
                final DecimalComplex other = random(random);
                final BigDecimal re = z.re().multiply(other.re()).subtract(z.im().multiply(other.im()));
                final BigDecimal im = z.re().multiply(other.im()).add(z.im().multiply(other.re()));
                final DecimalComplex product = z.multiply(other, mc);
                assertEquals(0, re.round(mc).compareTo(product.re()), () -> z + " times " + other);
                assertEquals(0, im.round(mc).compareTo(product.im()), () -> z + " times " + other);
                assertEquals(product, other.multiply(z, mc));
            }
        }
    }

    @Test
    void multiplyDoesNotLoseAPartThatCancels() {
        // (1 + 1E-20) (1 - 1E-20) - 1 = -1E-40: lost if the products were rounded before they are subtracted
        final DecimalComplex z = complex("1.00000000000000000001", "1");
        final DecimalComplex other = complex("0.99999999999999999999", "1");
        assertValue("-1E-40", "2", z.multiply(other, new MathContext(5)));
    }

    @Test
    void multiplyIsExactWithoutALimit() {
        final DecimalComplex z = complex("1.000000000000000000000000000001", "-3E-50");
        final DecimalComplex product = z.multiply(z, MathContext.UNLIMITED);
        assertEquals(0, z.re().pow(2).subtract(decimal("9E-100")).compareTo(product.re()));
        assertEquals(0, z.re().multiply(decimal("-6E-50")).compareTo(product.im()));
        assertTrue(product.re().precision() > 100, product.toString());
    }

    @Test
    void theProductOfRealNumbersIsReal() {
        assertEquals(complex("-3.75", "0"), complex("1.5", "0").multiply(complex("-2.5", "0.00"), MC));
        assertValue("4.5", "6", complex("1.5", "0").multiply(complex("3", "4"), MC));
    }

    // ---- quotients ----

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            1      | 0       | 0      | 1       | 0      | -1
            1      | 1       | 1      | -1      | 0      | 1
            15.75  | -0.75   | 3      | 4.5     | 1.5    | -2.5
            -7     | 24      | 3      | 4       | 3      | 4
            1      | 0       | 3      | 4       | 0.12   | -0.16
            3      | 4       | 0      | 2       | 2      | -1.5
            3      | 4       | -2     | 0       | -1.5   | -2
            7      | 0       | -2     | 0       | -3.5   | 0
            0      | 0       | 5      | -3      | 0      | 0
            1E+300 | 1E+300  | 2E+300 | 1E+300  | 0.6    | 0.2
            1E-300 | 1E-300  | 2E-300 | 1E-300  | 0.6    | 0.2
            1E+300 | -1E+300 | 1E+300 | 1E+300  | 0      | -1
            2E+900 | 0       | 1E-900 | 1E-900  | 1E+1800 | -1E+1800
            1      | 1       | 1E+300 | 1E+300  | 1E-300 | 0
            """)
    void divideIsTheExactQuotientWhereThatHasFewDigits(final String re, final String im, final String otherRe,
            final String otherIm, final String expectedRe, final String expectedIm) {
        assertValue(expectedRe, expectedIm, complex(re, im).divide(complex(otherRe, otherIm), MC));
    }

    /** Each part against the exact dividend times the conjugate, over the exact squared size of the divisor. */
    private static void assertQuotientWithinOneUlp(final DecimalComplex z, final DecimalComplex other,
            final MathContext mc) {
        final MathContext more = new MathContext(mc.getPrecision() + 100);
        final BigDecimal divisor = other.re().multiply(other.re()).add(other.im().multiply(other.im()));
        final BigDecimal re = z.re().multiply(other.re()).add(z.im().multiply(other.im()));
        final BigDecimal im = z.im().multiply(other.re()).subtract(z.re().multiply(other.im()));
        final DecimalComplex quotient = z.divide(other, mc);
        final String message = z + " by " + other;
        assertWithinOneUlp(re.divide(divisor, more), quotient.re(), mc, message);
        assertWithinOneUlp(im.divide(divisor, more), quotient.im(), mc, message);
    }

    @Test
    void divideIsWithinOneUlpOfTheExactQuotientInEachPart() {
        final Random random = new Random(SEED);
        for (final int digits : new int[] {1, 7, 34, 60}) {
            for (int i = 0; i < 300; i++) {
                assertQuotientWithinOneUlp(random(random), random(random), new MathContext(digits));
            }
        }
    }

    @Test
    void divideDoesNotLoseAPartThatCancels() {
        // The real part of the dividend times the conjugate is 2E-20, the imaginary part of the second one 2E-40
        final MathContext mc = new MathContext(5);
        assertQuotientWithinOneUlp(complex("1.00000000000000000001", "1"), complex("1", "-0.99999999999999999999"), mc);
        assertQuotientWithinOneUlp(complex("1.00000000000000000001", "1.00000000000000000001"),
                complex("0.99999999999999999999", "1"), mc);
        assertQuotientWithinOneUlp(complex("1E+300", "1E-300"), complex("1E-300", "1E+300"), mc);
    }

    @Test
    void aRealNumberDividedByARealNumberIsReal() {
        assertEquals(complex("0.3333333333333333333333333333333333", "0"),
                complex("1", "0").divide(complex("3", "0.0"), MC));
        assertEquals(complex("-0.5", "0"), complex("1", "0").divide(complex("-2", "0"), MathContext.UNLIMITED));
    }

    @Test
    void divideByZeroThrows() {
        for (final MathContext mc : List.of(MC, new MathContext(1), MathContext.UNLIMITED)) {
            for (final DecimalComplex z : List.of(DecimalComplex.ONE, DecimalComplex.I, DecimalComplex.ZERO,
                    complex("-2.5", "1E+300"))) {
                assertThrows(ArithmeticException.class, () -> z.divide(DecimalComplex.ZERO, mc));
                assertThrows(ArithmeticException.class, () -> z.divide(complex("0.00", "0E-20"), mc));
            }
            assertThrows(ArithmeticException.class, () -> DecimalComplex.ZERO.reciprocal(mc));
        }
    }

    @Test
    void divideWithoutALimitIsExactOrThrows() {
        final MathContext unlimited = MathContext.UNLIMITED;
        assertValue("3", "4", complex("-7", "24").divide(complex("3", "4"), unlimited));
        assertValue("0.12", "-0.16", DecimalComplex.ONE.divide(complex("3", "4"), unlimited));
        // 1 / (1 + 2i) is 0.2 - 0.4i, but 1 / (1 + 1.5i) is (1 - 1.5i) / 3.25, which has no end
        assertValue("0.2", "-0.4", DecimalComplex.ONE.divide(complex("1", "2"), unlimited));
        assertThrows(ArithmeticException.class, () -> DecimalComplex.ONE.divide(complex("1", "1.5"), unlimited));
        assertThrows(ArithmeticException.class, () -> DecimalComplex.ONE.divide(complex("3", "0"), unlimited));
        assertThrows(ArithmeticException.class, () -> DecimalComplex.I.divide(complex("3", "0"), unlimited));
    }

    @Test
    void reciprocalIsOneDividedByTheNumber() {
        assertEquals(complex("0", "-1"), DecimalComplex.I.reciprocal(MC));
        assertValue("0.5", "0.5", complex("1", "-1").reciprocal(MC));
        assertValue("0.25", "0", complex("4", "0").reciprocal(MC));
        final Random random = new Random(SEED);
        for (int i = 0; i < 200; i++) {
            final DecimalComplex z = random(random);
            assertEquals(DecimalComplex.ONE.divide(z, MC), z.reciprocal(MC));
            final DecimalComplex back = z.reciprocal(new MathContext(80)).multiply(z, MC);
            assertValue("1", back.re());
            assertTrue(back.im().abs().compareTo(decimal("1E-75")) < 0, z.toString());
        }
    }
}
