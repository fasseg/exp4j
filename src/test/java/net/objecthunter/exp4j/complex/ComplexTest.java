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

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The expected values do not come from the code under test: sums, products and quotients are exact rational
 * arithmetic (Python {@code fractions}), {@code abs}, {@code arg} and {@code ofPolar} 1500 decimal digits (Python
 * {@code decimal}), each rounded once to a {@code double}.
 */
class ComplexTest {

    /** About 4 ulp, relative to the complex number as a whole. The largest error measured is 1.5e-16. */
    static final double TOLERANCE = 1e-15;

    /** {@code |actual - expected| / |expected|}; for an expected zero it is 0 or infinite. */
    static double relativeError(final Complex expected, final Complex actual) {
        if (expected.isNaN() || actual.isNaN()) {
            return Double.POSITIVE_INFINITY;
        }
        if (expected.isZero()) {
            return actual.isZero() ? 0d : Double.POSITIVE_INFINITY;
        }
        // Scaled to about 1: neither the difference nor the size overflows or becomes subnormal
        final int scale = -Math.getExponent(Math.max(Math.abs(expected.re()), Math.abs(expected.im())));
        final double difference = Math.hypot(Math.scalb(actual.re(), scale) - Math.scalb(expected.re(), scale),
                Math.scalb(actual.im(), scale) - Math.scalb(expected.im(), scale));
        return difference / Math.hypot(Math.scalb(expected.re(), scale), Math.scalb(expected.im(), scale));
    }

    static void assertClose(final Complex expected, final Complex actual, final double tolerance,
            final String message) {
        final double error = relativeError(expected, actual);
        assertTrue(error <= tolerance,
                () -> message + ": expected " + expected + " but was " + actual + ", relative error " + error);
    }

    private static void assertPositiveZero(final double value) {
        assertEquals(0L, Double.doubleToRawLongBits(value));
    }

    private static void assertNaNInBothParts(final Complex z) {
        assertTrue(Double.isNaN(z.re()) && Double.isNaN(z.im()), z.toString());
    }

    @Test
    void theConstantsAreZeroOneAndTheImaginaryUnit() {
        assertEquals(new Complex(0d, 0d), Complex.ZERO);
        assertEquals(new Complex(1d, 0d), Complex.ONE);
        assertEquals(new Complex(0d, 1d), Complex.I);
        assertEquals(Complex.of(-1d), Complex.I.multiply(Complex.I));
    }

    @Test
    void ofMakesARealNumber() {
        assertEquals(new Complex(2.5, 0d), Complex.of(2.5));
        assertEquals(2.5, Complex.of(2.5).re());
        assertPositiveZero(Complex.of(-2.5).im());
    }

    @Test
    void aNegativeZeroBecomesAPositiveZero() {
        assertEquals(Complex.ZERO, new Complex(-0.0, -0.0));
        assertEquals(Complex.ZERO.hashCode(), new Complex(-0.0, -0.0).hashCode());
        assertPositiveZero(new Complex(-0.0, 1d).re());
        assertPositiveZero(new Complex(1d, -0.0).im());
        assertPositiveZero(Complex.of(3d).negate().im());
        assertPositiveZero(Complex.I.negate().re());
        assertPositiveZero(Complex.of(3d).conjugate().im());
        assertPositiveZero(Complex.ZERO.multiply(-1d).re());
        assertPositiveZero(Complex.ZERO.multiply(-1d).im());
        assertPositiveZero(Complex.of(-2d).multiply(Complex.ZERO).re());
        assertPositiveZero(Complex.ZERO.divide(Complex.of(-1d)).re());
        assertPositiveZero(Complex.of(-1d).add(Complex.of(1d)).re());
        assertPositiveZero(Complex.ofPolar(0d, 3d).re());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            1.5        | 2.5       | -0.75     | 0.25         | 0.75                | 2.75
            0.1        | 0.2       | 0.3       | -0.4         | 0.4                 | -0.2
            3.0        | 4.0       | 3.0       | -4.0         | 6.0                 | 0.0
            -7.25      | 3.5       | 1e-08     | -100000000.0 | -7.24999999         | -99999996.5
            5.0        | 0.0       | 0.0       | 2.0          | 5.0                 | 2.0
            2.5        | -1.25     | -2.5      | 1.25         | 0.0                 | 0.0
            1e+16      | 1.0       | 1.0       | 1e-16        | 1e+16               | 1.0
            1.1        | 2.3       | 4.7       | -0.9         | 5.800000000000001   | 1.4
            -3.3       | -6.1      | 0.7       | 0.2          | -2.5999999999999996 | -5.8999999999999995
            123456.789 | -0.000123 | -9.87e-05 | 54321.0      | 123456.78890130001  | 54320.999877
            1e+300     | 1e+300    | 2e+300    | 1e+300       | 3e+300              | 2e+300
            1e+300     | -1e-300   | 1e-300    | 1e+300       | 1e+300              | 1e+300
            1.0        | 1.0       | 1e-300    | 1e-300       | 1.0                 | 1.0
            1e-300     | 2e-300    | 3e-300    | -4e-300      | 4e-300              | -2e-300
            """)
    void addIsExact(final double re, final double im, final double otherRe, final double otherIm,
            final double expectedRe, final double expectedIm) {
        assertEquals(new Complex(expectedRe, expectedIm), new Complex(re, im).add(new Complex(otherRe, otherIm)));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            1.5        | 2.5       | -0.75     | 0.25         | 2.25                     | 2.25
            0.1        | 0.2       | 0.3       | -0.4         | -0.19999999999999998     | 0.6000000000000001
            3.0        | 4.0       | 3.0       | -4.0         | 0.0                      | 8.0
            -7.25      | 3.5       | 1e-08     | -100000000.0 | -7.25000001              | 100000003.5
            5.0        | 0.0       | 0.0       | 2.0          | 5.0                      | -2.0
            2.5        | -1.25     | -2.5      | 1.25         | 5.0                      | -2.5
            1e+16      | 1.0       | 1.0       | 1e-16        | 1e+16                    | 0.9999999999999999
            1.1        | 2.3       | 4.7       | -0.9         | -3.6                     | 3.1999999999999997
            -3.3       | -6.1      | 0.7       | 0.2          | -4.0                     | -6.3
            123456.789 | -0.000123 | -9.87e-05 | 54321.0      | 123456.7890987           | -54321.000123
            1e+300     | 1e+300    | 2e+300    | 1e+300       | -1e+300                  | 0.0
            1e+300     | -1e-300   | 1e-300    | 1e+300       | 1e+300                   | -1e+300
            1.0        | 1.0       | 1e-300    | 1e-300       | 1.0                      | 1.0
            1e-300     | 2e-300    | 3e-300    | -4e-300      | -2.0000000000000004e-300 | 6e-300
            """)
    void subtractIsExact(final double re, final double im, final double otherRe, final double otherIm,
            final double expectedRe, final double expectedIm) {
        assertEquals(new Complex(expectedRe, expectedIm),
                new Complex(re, im).subtract(new Complex(otherRe, otherIm)));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            1.5        | 2.5       | -0.75     | 0.25         | -1.75                | -1.5
            0.1        | 0.2       | 0.3       | -0.4         | 0.11000000000000001  | 0.019999999999999997
            3.0        | 4.0       | 3.0       | -4.0         | 25.0                 | 0.0
            -7.25      | 3.5       | 1e-08     | -100000000.0 | 349999999.99999994   | 725000000.0
            5.0        | 0.0       | 0.0       | 2.0          | 0.0                  | 10.0
            0.0        | 5.0       | 2.0       | 0.0          | 0.0                  | 10.0
            1.0        | 2.0       | 3.0       | 0.0          | 3.0                  | 6.0
            1.0        | 2.0       | 0.0       | 4.0          | -8.0                 | 4.0
            1.0        | 1.0       | 1.0       | 1.0          | 0.0                  | 2.0
            0.0        | 0.0       | 1.0       | 1.0          | 0.0                  | 0.0
            0.0        | 0.0       | 0.0       | -3.0         | 0.0                  | 0.0
            2.5        | -1.25     | -2.5      | 1.25         | -4.6875              | 6.25
            1e+16      | 1.0       | 1.0       | 1e-16        | 1e+16                | 2.0
            0.1        | 0.1       | 0.1       | -0.1         | 0.020000000000000004 | 0.0
            1.1        | 2.3       | 4.7       | -0.9         | 7.24                 | 9.82
            -3.3       | -6.1      | 0.7       | 0.2          | -1.0899999999999996  | -4.93
            123456.789 | -0.000123 | -9.87e-05 | 54321.0      | -5.5037020743        | 6706296235.269
            1.0        | 1.0       | 1e+300    | 1e+300       | 0.0                  | 2e+300
            1.0        | 0.0       | 1e+308    | 1e+308       | 1e+308               | 1e+308
            1e-300     | 1e-300    | 1e+300    | 1e+300       | 0.0                  | 2.0
            1.0        | 1.0       | 1e-300    | 1e-300       | 0.0                  | 2e-300
            1.0        | 0.0       | 0.0       | 1e-300       | 0.0                  | 1e-300
            1e-200     | 1e-200    | 1e-100    | 1e-100       | 0.0                  | 2e-300
            1e-300     | 1e-300    | 2e-300    | 1e-300       | 0.0                  | 0.0
            """)
    void multiplyAgreesWithExactArithmetic(final double re, final double im, final double otherRe,
            final double otherIm, final double expectedRe, final double expectedIm) {
        final Complex z = new Complex(re, im);
        final Complex other = new Complex(otherRe, otherIm);
        final Complex expected = new Complex(expectedRe, expectedIm);
        assertClose(expected, z.multiply(other), TOLERANCE, z + " times " + other);
        assertClose(expected, other.multiply(z), TOLERANCE, other + " times " + z);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            1.5    | -2.5    | 3.0    | 4.5    | -7.5
            0.1    | 0.2     | 0.3    | 0.03   | 0.06
            1e+300 | -1e+300 | 1e-300 | 1.0    | -1.0
            3.0    | 4.0     | -1.0   | -3.0   | -4.0
            3.0    | 4.0     | 0.0    | 0.0    | 0.0
            0.0    | 2.0     | -0.5   | 0.0    | -1.0
            7.0    | 0.0     | -2.0   | -14.0  | 0.0
            1e+200 | 3e+200  | 1e+100 | 1e+300 | 3e+300
            """)
    void multiplyingByARealNumberIsExact(final double re, final double im, final double factor,
            final double expectedRe, final double expectedIm) {
        assertEquals(new Complex(expectedRe, expectedIm), new Complex(re, im).multiply(factor));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            1.5        | 2.5       | -0.75     | 0.25         | -0.8                   | -3.6
            0.1        | 0.2       | 0.3       | -0.4         | -0.2                   | 0.4
            3.0        | 4.0       | 3.0       | -4.0         | -0.28                  | 0.96
            -7.25      | 3.5       | 1e-08     | -100000000.0 | -3.500000000000001e-08 | -7.25e-08
            5.0        | 0.0       | 0.0       | 2.0          | 0.0                    | -2.5
            0.0        | 5.0       | 2.0       | 0.0          | 0.0                    | 2.5
            1.0        | 2.0       | 3.0       | 0.0          | 0.3333333333333333     | 0.6666666666666666
            1.0        | 2.0       | 0.0       | 4.0          | 0.5                    | -0.25
            1.0        | 1.0       | 1.0       | 1.0          | 1.0                    | 0.0
            0.0        | 0.0       | 1.0       | 1.0          | 0.0                    | 0.0
            0.0        | 0.0       | 0.0       | -3.0         | 0.0                    | 0.0
            2.5        | -1.25     | -2.5      | 1.25         | -1.0                   | 0.0
            1e+16      | 1.0       | 1.0       | 1e-16        | 1e+16                  | 2.0902213275965396e-17
            0.1        | 0.1       | 0.1       | -0.1         | 0.0                    | 1.0
            1.1        | 2.3       | 4.7       | -0.9         | 0.13537117903930132    | 0.5152838427947598
            -3.3       | -6.1      | 0.7       | 0.2          | -6.660377358490567     | -6.811320754716981
            123456.789 | -0.000123 | -9.87e-05 | 54321.0      | -6.393809554233049e-09 | -2.272726735516651
            """)
    void divideAgreesWithExactArithmetic(final double re, final double im, final double otherRe,
            final double otherIm, final double expectedRe, final double expectedIm) {
        final Complex z = new Complex(re, im);
        final Complex other = new Complex(otherRe, otherIm);
        assertClose(new Complex(expectedRe, expectedIm), z.divide(other), TOLERANCE, z + " by " + other);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            1e+300   | 1e+300  | 2e+300 | 1e+300   | 0.6                    | 0.2
            1e+300   | -1e+300 | 1e+300 | 1e+300   | 0.0                    | -1.0
            1e+300   | -1e-300 | 1e-300 | 1e+300   | 0.0                    | -1.0
            1e+200   | 1e-200  | 1e-200 | 1e+200   | 0.0                    | -1.0
            1.0      | 1.0     | 1e+300 | 1e+300   | 1e-300                 | 0.0
            1e-300   | 1e-300  | 2e-300 | 1e-300   | 0.6                    | 0.2
            1.0      | 1.0     | 1e-300 | 1e-300   | 9.999999999999999e+299 | 0.0
            1e-300   | 1e-300  | 1e+300 | 1e+300   | 0.0                    | 0.0
            1.0      | 0.0     | 0.0    | 1e-300   | 0.0                    | -9.999999999999999e+299
            1e-300   | 2e-300  | 3e-300 | -4e-300  | -0.19999999999999998   | 0.4
            1e-160   | 1e-160  | 1e-160 | -2e-160  | -0.2                   | 0.6
            1e-200   | 1e-200  | 1e-100 | 1e-100   | 1e-100                 | 0.0
            1e-300   | 0.0     | 1e-300 | 1e-10    | 0.0                    | -9.999999999999999e-291
            0.0      | 1e-300  | 1e-290 | 1e-300   | 1e-20                  | 9.999999999999999e-11
            1e-310   | 1e-310  | 1e-310 | 1e-310   | 1.0                    | 0.0
            1e-320   | 1e-320  | 1e-320 | -1e-320  | 0.0                    | 1.0
            1e+308   | 1e+308  | 1e+308 | -1e+308  | 0.0                    | 1.0
            1e+308   | 0.0     | 1e+308 | 1e+308   | 0.5                    | -0.5
            1e+308   | 1e+308  | 1.0    | 1.0      | 1e+308                 | 0.0
            1e+308   | 1e+308  | 2.0    | 2.0      | 5e+307                 | 0.0
            1.5e+308 | 0.0     | 1e+308 | 1.5e+308 | 0.46153846153846156    | -0.6923076923076923
            """)
    void divideNeitherOverflowsNorUnderflowsOnTheWay(final double re, final double im, final double otherRe,
            final double otherIm, final double expectedRe, final double expectedIm) {
        final Complex z = new Complex(re, im);
        final Complex other = new Complex(otherRe, otherIm);
        assertClose(new Complex(expectedRe, expectedIm), z.divide(other), TOLERANCE, z + " by " + other);
    }

    @Test
    void theLargestNumberCanBeDividedAndMeasured() {
        final double largest = Double.MAX_VALUE;
        assertEquals(new Complex(0d, -1d), Complex.of(largest).divide(new Complex(0d, largest)));
        assertEquals(new Complex(largest / 2d, largest / 2d), new Complex(largest, largest).divide(Complex.of(2d)));
        assertEquals(Complex.ONE, new Complex(largest, largest).divide(new Complex(largest, largest)));
        assertEquals(largest, Complex.of(largest).abs());
        assertEquals(largest, new Complex(0d, -largest).abs());
        assertEquals(-Math.PI / 2d, new Complex(0d, -largest).arg());
    }

    @Test
    void aZeroPartTimesInfinityIsZero() {
        final double infinity = Double.POSITIVE_INFINITY;
        assertEquals(Complex.of(infinity), Complex.of(2d).multiply(infinity));
        assertEquals(Complex.of(infinity), Complex.of(2d).multiply(Complex.of(infinity)));
        assertEquals(new Complex(0d, -infinity), new Complex(0d, -3d).multiply(infinity));
        assertNaNInBothParts(Complex.ZERO.multiply(infinity));
        assertTrue(Complex.ZERO.multiply(Double.NaN).isNaN());
        assertTrue(Complex.of(2d).multiply(new Complex(Double.NaN, 1d)).isNaN());
    }

    @Test
    void dividingByZeroGivesNaNAndDoesNotThrow() {
        assertNaNInBothParts(Complex.ONE.divide(Complex.ZERO));
        assertNaNInBothParts(Complex.ZERO.divide(Complex.ZERO));
        assertNaNInBothParts(new Complex(-2d, 3d).divide(Complex.ZERO));
        assertNaNInBothParts(Complex.ZERO.reciprocal());
    }

    @Test
    void realAndImaginaryNumbersStayOnTheirAxis() {
        assertEquals(Complex.of(6d), Complex.of(2d).multiply(Complex.of(3d)));
        assertEquals(Complex.of(-6d), new Complex(0d, 2d).multiply(new Complex(0d, 3d)));
        assertEquals(new Complex(0d, -6d), Complex.of(-2d).multiply(new Complex(0d, 3d)));
        assertEquals(Complex.of(2d), Complex.of(6d).divide(Complex.of(3d)));
        assertEquals(Complex.of(2d), new Complex(0d, 6d).divide(new Complex(0d, 3d)));
        assertEquals(new Complex(0d, -2d), Complex.of(6d).divide(new Complex(0d, 3d)));
        assertEquals(new Complex(0d, 2d), new Complex(0d, 6d).divide(Complex.of(3d)));
        assertEquals(new Complex(0d, -0.25), new Complex(0d, 4d).reciprocal());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            3.0       | 4.0          | 0.12                    | -0.16
            -3.0      | 4.0          | -0.12                   | -0.16
            3.0       | -4.0         | 0.12                    | 0.16
            1.0       | 0.0          | 1.0                     | 0.0
            -1.0      | 0.0          | -1.0                    | 0.0
            0.0       | 1.0          | 0.0                     | -1.0
            0.0       | -1.0         | 0.0                     | 1.0
            1.0       | 1.0          | 0.5                     | -0.5
            -2.0      | -2.0         | -0.25                   | 0.25
            0.5       | -0.25        | 1.6                     | 0.8
            1.5       | 2.5          | 0.17647058823529413     | -0.29411764705882354
            0.1       | 0.2          | 2.0                     | -4.0
            0.0       | -4.0         | 0.0                     | 0.25
            -0.6      | 0.8          | -0.6                    | -0.8
            -1.0      | 1e-300       | -1.0                    | -1e-300
            1e+300    | 1e+300       | 5e-301                  | -5e-301
            -1e+300   | 1e+300       | -5e-301                 | -5e-301
            1e-300    | 1e-300       | 4.9999999999999995e+299 | -4.9999999999999995e+299
            1e-160    | 1e-160       | 5e+159                  | -5e+159
            1e+200    | 1e-200       | 1e-200                  | 0.0
            1e-200    | 1e+200       | 0.0                     | -1e-200
            -1e-08    | -100000000.0 | -1.0000000000000001e-24 | 1e-08
            12345.678 | -0.001       | 8.100000664200001e-05   | 6.56100107600409e-12
            """)
    void reciprocalAgreesWithExactArithmetic(final double re, final double im, final double expectedRe,
            final double expectedIm) {
        final Complex z = new Complex(re, im);
        assertClose(new Complex(expectedRe, expectedIm), z.reciprocal(), TOLERANCE, "1 by " + z);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            3.0       | 4.0          | 5.0                     | 0.9272952180016122
            -3.0      | 4.0          | 5.0                     | 2.214297435588181
            -3.0      | -4.0         | 5.0                     | -2.214297435588181
            3.0       | -4.0         | 5.0                     | -0.9272952180016122
            1.0       | 0.0          | 1.0                     | 0.0
            -1.0      | 0.0          | 1.0                     | 3.141592653589793
            0.0       | 1.0          | 1.0                     | 1.5707963267948966
            0.0       | -1.0         | 1.0                     | -1.5707963267948966
            0.0       | 0.0          | 0.0                     | 0.0
            1.0       | 1.0          | 1.4142135623730951      | 0.7853981633974483
            -2.0      | -2.0         | 2.8284271247461903      | -2.356194490192345
            0.5       | -0.25        | 0.5590169943749475      | -0.4636476090008061
            1.5       | 2.5          | 2.9154759474226504      | 1.0303768265243125
            0.1       | 0.2          | 0.223606797749979       | 1.1071487177940904
            -0.6      | 0.8          | 1.0                     | 2.214297435588181
            2.0       | 0.0          | 2.0                     | 0.0
            0.0       | -4.0         | 4.0                     | -1.5707963267948966
            -1.0      | 1e-300       | 1.0                     | 3.141592653589793
            -1.0      | -1e-300      | 1.0                     | -3.141592653589793
            1e+300    | 1e+300       | 1.4142135623730952e+300 | 0.7853981633974483
            -1e+300   | 1e+300       | 1.4142135623730952e+300 | 2.356194490192345
            1e-300    | 1e-300       | 1.414213562373095e-300  | 0.7853981633974483
            1e-300    | -1e-300      | 1.414213562373095e-300  | -0.7853981633974483
            1e+308    | 1e+308       | 1.4142135623730951e+308 | 0.7853981633974483
            1e-160    | 1e-160       | 1.414213562373095e-160  | 0.7853981633974483
            1e+200    | 1e-200       | 1e+200                  | 0.0
            1e-200    | 1e+200       | 1e+200                  | 1.5707963267948966
            -1e-08    | -100000000.0 | 100000000.0             | -1.5707963267948968
            12345.678 | -0.001       | 12345.67800000004       | -8.100000664200037e-08
            """)
    void absAndArgAreTheSizeAndTheAngle(final double re, final double im, final double abs, final double arg) {
        final Complex z = new Complex(re, im);
        // Math.hypot is good to 1 ulp, Math.atan2 to 2
        assertEquals(abs, z.abs(), Math.ulp(abs), z.toString());
        assertEquals(arg, z.arg(), 2d * Math.ulp(arg), z.toString());
    }

    @Test
    void theAngleOfANegativeRealNumberIsPiAndOfZeroZero() {
        assertEquals(Math.PI, Complex.of(-1d).arg());
        assertEquals(Math.PI, Complex.of(-1e-300).arg());
        assertEquals(Math.PI, new Complex(-1d, -0.0).arg());
        assertEquals(-Math.PI, new Complex(-1d, -1e-300).arg(), 2d * Math.ulp(Math.PI));
        assertPositiveZero(Complex.ZERO.arg());
        assertPositiveZero(new Complex(-0.0, -0.0).arg());
        assertPositiveZero(Complex.ZERO.abs());
    }

    @Test
    void conjugateAndNegateChangeTheSigns() {
        final Complex z = new Complex(1.5, -2.5);
        assertEquals(new Complex(1.5, 2.5), z.conjugate());
        assertEquals(new Complex(-1.5, 2.5), z.negate());
        assertEquals(z, z.conjugate().conjugate());
        assertEquals(z, z.negate().negate());
        assertEquals(Complex.ZERO, Complex.ZERO.negate());
        assertEquals(Complex.ZERO, Complex.ZERO.conjugate());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            2.0                     | 0.0                 | 2.0                     | 0.0
            2.0                     | 1.5707963267948966  | 1.2246467991473532e-16  | 2.0
            2.0                     | 3.141592653589793   | -2.0                    | 2.4492935982947064e-16
            2.0                     | -1.5707963267948966 | 1.2246467991473532e-16  | -2.0
            1.0                     | 0.5                 | 0.8775825618903728      | 0.479425538604203
            5.0                     | 0.9272952180016122  | 3.0                     | 4.0
            3.0                     | -2.5                | -2.403430846640801      | -1.7954164323118695
            1.5                     | 100.0               | 1.293478308431526       | -0.7595484616646382
            1e+300                  | 1.0                 | 5.4030230586813974e+299 | 8.414709848078965e+299
            1e-300                  | -3.0                | -9.899924966004455e-301 | -1.4112000805986723e-301
            0.0                     | 1.0                 | 0.0                     | 0.0
            1.0                     | 0.7853981633974483  | 0.7071067811865476      | 0.7071067811865475
            1.0                     | 1e-300              | 1.0                     | 1e-300
            4.0                     | 1e+22               | 2.092859141580556       | -3.408803399068755
            1.7976931348623157e+308 | 0.5                 | 1.5776241467852064e+308 | 8.618599994264439e+307
            7.0                     | -3.141592653589793  | -7.0                    | -8.572527594031472e-16
            1.0                     | 2.356194490192345   | -0.7071067811865475     | 0.7071067811865476
            """)
    void ofPolarTurnsSizeAndAngleIntoParts(final double abs, final double arg, final double expectedRe,
            final double expectedIm) {
        assertClose(new Complex(expectedRe, expectedIm), Complex.ofPolar(abs, arg), TOLERANCE,
                abs + " at " + arg);
    }

    @Test
    void isRealIsZeroAndIsNaNLookAtTheParts() {
        assertTrue(Complex.of(3d).isReal());
        assertTrue(Complex.ZERO.isReal());
        assertFalse(Complex.I.isReal());
        assertFalse(new Complex(3d, 1e-300).isReal());

        assertTrue(Complex.ZERO.isZero());
        assertTrue(new Complex(-0.0, -0.0).isZero());
        assertFalse(Complex.ONE.isZero());
        assertFalse(Complex.I.isZero());
        assertFalse(new Complex(0d, Double.MIN_VALUE).isZero());

        assertTrue(new Complex(Double.NaN, 0d).isNaN());
        assertTrue(new Complex(0d, Double.NaN).isNaN());
        assertFalse(new Complex(Double.POSITIVE_INFINITY, 0d).isNaN());
        assertFalse(Complex.ONE.isNaN());
    }

    @Test
    void numbersWithTheSamePartsAreEqual() {
        final Complex z = new Complex(1.5, -2.5);
        assertEquals(z, new Complex(1.5, -2.5));
        assertEquals(z.hashCode(), new Complex(1.5, -2.5).hashCode());
        assertNotEquals(z, new Complex(1.5, 2.5));
        assertNotEquals(z, new Complex(-1.5, -2.5));
        assertNotEquals(z, new Complex(-2.5, 1.5));
        assertNotEquals(Complex.ONE, Complex.I);
        assertNotEquals(Complex.ONE, (Object) 1d);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            3      | 0      | 3.0
            0      | 2      | 2.0i
            3      | 2      | 3.0 + 2.0i
            3      | -2     | 3.0 - 2.0i
            0      | 0      | 0.0
            -3     | 0      | -3.0
            0      | -2     | -2.0i
            0      | 1      | 1.0i
            -3     | 2      | -3.0 + 2.0i
            -3     | -2     | -3.0 - 2.0i
            -0.0   | -0.0   | 0.0
            1.5    | 0.25   | 1.5 + 0.25i
            1e-300 | -1e300 | 1.0E-300 - 1.0E300i
            """)
    void toStringLeavesOutAPartThatIsZero(final double re, final double im, final String expected) {
        assertEquals(expected, new Complex(re, im).toString());
    }

    @Test
    void nothingThrowsForNaNAndInfiniteNumbers() {
        final double[] parts = {Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, 0d, 1d, -1d,
                Double.MAX_VALUE, -Double.MAX_VALUE, Double.MIN_VALUE};
        for (final double re : parts) {
            for (final double im : parts) {
                final Complex z = new Complex(re, im);
                for (final double otherRe : parts) {
                    for (final double otherIm : parts) {
                        final Complex other = new Complex(otherRe, otherIm);
                        z.add(other);
                        z.subtract(other);
                        z.multiply(other);
                        z.divide(other);
                        assertEquals(z.equals(other), other.equals(z));
                    }
                }
                z.multiply(re);
                z.reciprocal();
                z.abs();
                z.arg();
                z.conjugate();
                z.negate();
                z.hashCode();
                Complex.ofPolar(re, im);
                assertFalse(z.toString().isEmpty());
            }
        }
    }
}
