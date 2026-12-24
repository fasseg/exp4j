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
import org.junit.jupiter.params.provider.CsvFileSource;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Map;
import java.util.Random;
import java.util.function.UnaryOperator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The expected values do not come from the code under test. The two reference files were computed with the Python
 * standard library only: 1500 decimal digits ({@code decimal}) and exact rational arithmetic ({@code fractions}),
 * rounded once to a {@code double} and compared with {@code cmath}.
 */
class ComplexMathTest {

    /** About 4 ulp, relative to the complex number as a whole. The largest error measured is 3.7e-16. */
    private static final double TOLERANCE = ComplexTest.TOLERANCE;

    /** For an identity that goes through two or three functions. The largest error measured is 7.9e-16. */
    private static final double IDENTITY_TOLERANCE = 4e-15;

    private static final long SEED = 20261224L;

    private static final int SAMPLES = 2000;

    private static final Map<String, UnaryOperator<Complex>> FUNCTIONS = Map.ofEntries(
            Map.entry("signum", ComplexMath::signum),
            Map.entry("sqrt", ComplexMath::sqrt),
            Map.entry("cbrt", ComplexMath::cbrt),
            Map.entry("exp", ComplexMath::exp),
            Map.entry("expm1", ComplexMath::expm1),
            Map.entry("log", ComplexMath::log),
            Map.entry("log1p", ComplexMath::log1p),
            Map.entry("log2", ComplexMath::log2),
            Map.entry("log10", ComplexMath::log10),
            Map.entry("sin", ComplexMath::sin),
            Map.entry("cos", ComplexMath::cos),
            Map.entry("tan", ComplexMath::tan),
            Map.entry("asin", ComplexMath::asin),
            Map.entry("acos", ComplexMath::acos),
            Map.entry("atan", ComplexMath::atan),
            Map.entry("sinh", ComplexMath::sinh),
            Map.entry("cosh", ComplexMath::cosh),
            Map.entry("tanh", ComplexMath::tanh));

    private static final double ACOSH_2 = 1.3169578969248168;

    private static final double ATANH_HALF = 0.5493061443340549;

    private static final double SQRT_3 = 1.7320508075688772;

    /**
     * @param exact the parts that must be equal bit for bit: {@code re}, {@code im}, {@code both} or {@code -}
     */
    private static void assertReference(final Complex expected, final Complex actual, final String exact,
            final double tolerance, final String message) {
        ComplexTest.assertClose(expected, actual, tolerance, message);
        if (exact.equals("re") || exact.equals("both")) {
            assertEquals(expected.re(), actual.re(), message + ": real part");
        }
        if (exact.equals("im") || exact.equals("both")) {
            assertEquals(expected.im(), actual.im(), message + ": imaginary part");
        }
    }

    private static void assertClose(final String what, final Complex expected, final Complex actual) {
        ComplexTest.assertClose(expected, actual, TOLERANCE, what);
    }

    /** A size between the two bounds, as likely small as large, in any direction. */
    private static Complex randomOfSize(final Random random, final double smallest, final double largest) {
        final double size = smallest * Math.pow(largest / smallest, random.nextDouble());
        return Complex.ofPolar(size, (2d * random.nextDouble() - 1d) * Math.PI);
    }

    private static Complex randomInSquare(final Random random, final double bound) {
        return new Complex((2d * random.nextDouble() - 1d) * bound, (2d * random.nextDouble() - 1d) * bound);
    }

    @ParameterizedTest
    @CsvFileSource(resources = "/net/objecthunter/exp4j/complex/complex-math-reference.csv", delimiter = '|')
    void everyFunctionAgreesWithTheReference(final String function, final double re, final double im,
            final double expectedRe, final double expectedIm, final String exact) {
        final Complex z = new Complex(re, im);
        assertReference(new Complex(expectedRe, expectedIm), FUNCTIONS.get(function).apply(z), exact, TOLERANCE,
                function + "(" + z + ")");
    }

    @ParameterizedTest
    @CsvFileSource(resources = "/net/objecthunter/exp4j/complex/complex-pow-reference.csv", delimiter = '|')
    void powAgreesWithTheReference(final double baseRe, final double baseIm, final double exponentRe,
            final double exponentIm, final double expectedRe, final double expectedIm, final String exact,
            final double tolerance) {
        final Complex base = new Complex(baseRe, baseIm);
        final Complex exponent = new Complex(exponentRe, exponentIm);
        final Complex expected = new Complex(expectedRe, expectedIm);
        final String message = "(" + base + ") to the power of (" + exponent + ")";
        assertReference(expected, ComplexMath.pow(base, exponent), exact, tolerance, message);
        if (exponent.isReal() && exponentRe == (int) exponentRe) {
            assertReference(expected, ComplexMath.pow(base, (int) exponentRe), exact, tolerance, message + " as int");
        }
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            0.0 | 1.0 | 2147483647 | 0.0 | -1.0 | both
            0.0 | 1.0 | -2147483648 | 1.0 | 0.0 | both
            0.0 | -1.0 | 1000001 | 0.0 | -1.0 | both
            1.0 | 1.0 | 104 | 4503599627370496.0 | 0.0 | both
            1.00001 | 1e-05 | 100000 | 1.4687168131545412 | 2.287340600085488 | -
            0.99999 | -2e-05 | -250000 | 3.456167347564608 | -11.681478310694459 | -
            -1.0 | 0.0 | 2147483647 | -1.0 | 0.0 | both
            1.0000000009313226 | 9.313225746154785e-10 | 1073741824 | 1.4686939420461507 | 2.2873552858110147 | -
            1.5 | -0.5 | 1025 | -8.772009279387375e+203 | -6.407061626878957e+202 | -
            0.0 | 0.0 | 2147483647 | 0.0 | 0.0 | both
            0.0 | 0.0 | 0 | 1.0 | 0.0 | both
            1e-05 | 1e-05 | 0 | 1.0 | 0.0 | both
            """)
    void powWithAnIntAgreesWithTheReference(final double re, final double im, final int exponent,
            final double expectedRe, final double expectedIm, final String exact) {
        final Complex base = new Complex(re, im);
        assertReference(new Complex(expectedRe, expectedIm), ComplexMath.pow(base, exponent), exact, TOLERANCE,
                "(" + base + ") to the power of " + exponent);
    }

    @Test
    void theNegativeRealAxisHasTheAnglePi() {
        assertEquals(new Complex(0d, 2d), ComplexMath.sqrt(Complex.of(-4d)));
        assertEquals(new Complex(0d, Math.PI), ComplexMath.log(Complex.of(-1d)));
        assertEquals(new Complex(0d, Math.PI), ComplexMath.log1p(Complex.of(-2d)));
        assertClose("log2(-1)", new Complex(0d, 4.532360141827194), ComplexMath.log2(Complex.of(-1d)));
        assertClose("log10(-1)", new Complex(0d, 1.3643763538418414), ComplexMath.log10(Complex.of(-1d)));
        assertClose("(-2)^0.5", new Complex(0d, 1.4142135623730951),
                ComplexMath.pow(Complex.of(-2d), Complex.of(0.5)));
    }

    @Test
    void cbrtIsThePrincipalRootAndNotTheRealOne() {
        assertClose("cbrt(-8)", new Complex(1d, SQRT_3), ComplexMath.cbrt(Complex.of(-8d)));
        assertClose("cbrt(8)", Complex.of(2d), ComplexMath.cbrt(Complex.of(8d)));
        assertEquals(0d, ComplexMath.cbrt(Complex.of(8d)).im());
    }

    @Test
    void asinAndAcosBeyondOneTakeTheLimitFromBelowAndBeyondMinusOneFromAbove() {
        assertClose("asin(2)", new Complex(Math.PI / 2d, -ACOSH_2), ComplexMath.asin(Complex.of(2d)));
        assertClose("acos(2)", new Complex(0d, ACOSH_2), ComplexMath.acos(Complex.of(2d)));
        assertEquals(0d, ComplexMath.acos(Complex.of(2d)).re());
        assertClose("asin(-2)", new Complex(-Math.PI / 2d, ACOSH_2), ComplexMath.asin(Complex.of(-2d)));
        assertClose("acos(-2)", new Complex(Math.PI, -ACOSH_2), ComplexMath.acos(Complex.of(-2d)));
    }

    @Test
    void atanBeyondITakesTheLimitFromTheRightAndBeyondMinusIFromTheLeft() {
        assertClose("atan(2i)", new Complex(Math.PI / 2d, ATANH_HALF), ComplexMath.atan(new Complex(0d, 2d)));
        assertClose("atan(-2i)", new Complex(-Math.PI / 2d, -ATANH_HALF), ComplexMath.atan(new Complex(0d, -2d)));
    }

    @Test
    void aNumberOnTheOtherSideOfACutHasTheOtherValue() {
        assertEquals(-2d, ComplexMath.sqrt(new Complex(-4d, -1e-300)).im());
        assertClose("log", new Complex(0d, -Math.PI), ComplexMath.log(new Complex(-1d, -1e-300)));
        assertClose("cbrt", new Complex(1d, -SQRT_3), ComplexMath.cbrt(new Complex(-8d, -1e-300)));
        assertClose("asin", new Complex(Math.PI / 2d, ACOSH_2), ComplexMath.asin(new Complex(2d, 1e-300)));
        assertClose("acos", new Complex(0d, -ACOSH_2), ComplexMath.acos(new Complex(2d, 1e-300)));
        assertClose("asin", new Complex(-Math.PI / 2d, -ACOSH_2), ComplexMath.asin(new Complex(-2d, -1e-300)));
        assertClose("acos", new Complex(Math.PI, ACOSH_2), ComplexMath.acos(new Complex(-2d, -1e-300)));
        assertClose("atan", new Complex(-Math.PI / 2d, ATANH_HALF), ComplexMath.atan(new Complex(-1e-300, 2d)));
        assertClose("atan", new Complex(Math.PI / 2d, -ATANH_HALF), ComplexMath.atan(new Complex(1e-300, -2d)));
    }

    @Test
    void aWholePowerIsMultipliedOutExactly() {
        assertEquals(new Complex(-1d, 0d), ComplexMath.pow(Complex.I, Complex.of(2d)));
        assertEquals(new Complex(-1d, 0d), ComplexMath.pow(Complex.I, 2));
        assertEquals(Complex.of(-4d), ComplexMath.pow(new Complex(1d, 1d), Complex.of(4d)));
        assertEquals(Complex.of(-4d), ComplexMath.pow(new Complex(1d, 1d), 4));
        assertEquals(new Complex(0d, -1d), ComplexMath.pow(Complex.I, Complex.of(-1d)));
        assertEquals(Complex.of(-0.125), ComplexMath.pow(Complex.of(-2d), Complex.of(-3d)));
        // Far beyond what plain multiplication keeps exact
        assertEquals(Complex.of(-1d), ComplexMath.pow(Complex.I, Complex.of(1026d)));
        assertEquals(new Complex(0d, 1d), ComplexMath.pow(Complex.I, 2_000_000_001));
        assertEquals(Complex.of(0x1p-500), ComplexMath.pow(new Complex(1d, -1d), -1000));
    }

    @Test
    void realNumbersGiveTheResultOfMathPow() {
        assertEquals(Complex.of(0.01), ComplexMath.pow(Complex.of(10d), -2));
        assertEquals(Complex.of(0.01), ComplexMath.pow(Complex.of(10d), Complex.of(-2d)));
        assertEquals(Complex.of(Math.pow(0.3, 3d)), ComplexMath.pow(Complex.of(0.3), 3));
        assertEquals(Complex.of(Math.pow(1.001, 100_000d)), ComplexMath.pow(Complex.of(1.001), 100_000));
        assertEquals(Complex.of(Math.pow(2.5, 1.5)), ComplexMath.pow(Complex.of(2.5), Complex.of(1.5)));
        assertEquals(Complex.of(Double.POSITIVE_INFINITY),
                ComplexMath.pow(Complex.of(2d), Complex.of(Double.POSITIVE_INFINITY)));
        assertEquals(Complex.of(Double.POSITIVE_INFINITY), ComplexMath.pow(Complex.ZERO, -1));
    }

    @Test
    void aPowerThatIsTooLargeIsInfiniteAndNotNaN() {
        final Complex large = new Complex(1e200, 1e200);
        assertEquals(new Complex(0d, Double.POSITIVE_INFINITY), ComplexMath.pow(large, 2));
        assertEquals(new Complex(0d, Double.POSITIVE_INFINITY), ComplexMath.pow(large, Complex.of(2d)));
        assertEquals(Complex.of(Double.NEGATIVE_INFINITY), ComplexMath.pow(new Complex(0d, 1e200), 2));
        for (final Complex power : new Complex[] {ComplexMath.pow(large, 3), ComplexMath.pow(large, Complex.of(3d)),
            ComplexMath.pow(new Complex(1e-200, 1e-200), -3)}) {
            assertTrue(power.isInfinite() && !power.isNaN(), power.toString());
        }
        assertEquals(Complex.ZERO, ComplexMath.pow(large, -3));
    }

    @Test
    void aNegativePowerFitsWhereThePositiveOneDoesNot() {
        // 1 / (2e308 i)
        assertClose("(1e154 + 1e154i)^-2", new Complex(0d, -5e-309), ComplexMath.pow(new Complex(1e154, 1e154), -2));
    }

    @Test
    void aProductIsFiniteWhereOneFactorOverflows() {
        // e^711 overflows, but not times 1e-10
        final double infinity = Double.POSITIVE_INFINITY;
        final double expected = 3.0363136888649967e+298;
        final double delta = expected * TOLERANCE;
        final Complex sine = ComplexMath.sin(new Complex(1e-10, 711d));
        assertEquals(expected, sine.re(), delta);
        assertEquals(infinity, sine.im());
        final Complex cosine = ComplexMath.cos(new Complex(1e-10, 711d));
        assertEquals(infinity, cosine.re());
        assertEquals(-expected, cosine.im(), delta);
        final Complex hyperbolicSine = ComplexMath.sinh(new Complex(711d, 1e-10));
        assertEquals(infinity, hyperbolicSine.re());
        assertEquals(expected, hyperbolicSine.im(), delta);
        final Complex hyperbolicCosine = ComplexMath.cosh(new Complex(-711d, 1e-10));
        assertEquals(infinity, hyperbolicCosine.re());
        assertEquals(-expected, hyperbolicCosine.im(), delta);
        final Complex exponential = ComplexMath.exp(new Complex(710d, 1e-10));
        assertEquals(infinity, exponential.re());
        assertEquals(2.233994766161711e+298, exponential.im(), 2.233994766161711e+298 * TOLERANCE);
        assertEquals(Complex.of(Double.POSITIVE_INFINITY), ComplexMath.exp(Complex.of(710d)));
        assertEquals(Complex.of(Double.POSITIVE_INFINITY), ComplexMath.expm1(Complex.of(710d)));
    }

    @Test
    void infiniteNumbersHaveADirectionAndARoot() {
        final double infinity = Double.POSITIVE_INFINITY;
        assertEquals(Complex.ONE, ComplexMath.signum(new Complex(infinity, 5d)));
        assertEquals(new Complex(0d, -1d), ComplexMath.signum(new Complex(5d, -infinity)));
        assertClose("signum(-inf + inf i)", new Complex(-Math.sqrt(0.5), Math.sqrt(0.5)),
                ComplexMath.signum(new Complex(-infinity, infinity)));
        assertEquals(new Complex(infinity, infinity), ComplexMath.sqrt(new Complex(1d, infinity)));
        assertEquals(new Complex(infinity, -infinity), ComplexMath.sqrt(new Complex(-infinity, -infinity)));
        assertEquals(new Complex(0d, infinity), ComplexMath.sqrt(Complex.of(-infinity)));
        assertEquals(new Complex(Math.PI / 2d, 0d), ComplexMath.atan(new Complex(infinity, infinity)));
        assertEquals(new Complex(-Math.PI / 2d, 0d), ComplexMath.atan(new Complex(0d, -infinity)));
    }

    @Test
    void aVeryLargeNumberKeepsItsSideOfTheBranchCut() {
        // The small part is lost when the number is scaled down, but not its sign
        assertEquals(new Complex(0d, 1e150), ComplexMath.sqrt(new Complex(-1e300, 1e-300)));
        assertEquals(new Complex(0d, -1e150), ComplexMath.sqrt(new Complex(-1e300, -1e-300)));
        assertTrue(ComplexMath.cbrt(new Complex(-1e300, -1e-300)).im() < 0d);
        assertTrue(ComplexMath.asin(new Complex(1e300, 1e-300)).im() > 0d);
        assertTrue(ComplexMath.asin(new Complex(1e300, -1e-300)).im() < 0d);
        assertTrue(ComplexMath.acos(new Complex(1e300, 5e-324)).im() < 0d);
        assertTrue(ComplexMath.acos(new Complex(1e300, -5e-324)).im() > 0d);
    }

    @Test
    void theExponentOneHalfIsTheSquareRoot() {
        final Complex[] bases = {Complex.of(-4d), new Complex(3d, 4d), new Complex(-1.5, -2.5), Complex.ZERO,
                new Complex(0d, 1e300), new Complex(1e-300, -1e-300)};
        for (final Complex base : bases) {
            assertEquals(ComplexMath.sqrt(base), ComplexMath.pow(base, Complex.of(0.5)), base.toString());
        }
    }

    @Test
    void zeroToAPowerWithAPositiveRealPartIsZero() {
        final Complex[] exponents = {Complex.ONE, Complex.of(0.5), Complex.of(1e-300), Complex.of(3d),
                new Complex(1d, 1d), new Complex(0.25, -100d), Complex.of(2000.5)};
        for (final Complex exponent : exponents) {
            assertEquals(Complex.ZERO, ComplexMath.pow(Complex.ZERO, exponent), exponent.toString());
        }
    }

    @Test
    void anyNumberToThePowerOfZeroIsOne() {
        final Complex[] bases = {Complex.ZERO, Complex.ONE, Complex.I, new Complex(-1.5, 2.5),
                new Complex(1e300, -1e300), Complex.of(1e-300)};
        for (final Complex base : bases) {
            assertEquals(Complex.ONE, ComplexMath.pow(base, Complex.ZERO), base.toString());
            assertEquals(Complex.ONE, ComplexMath.pow(base, 0), base.toString());
        }
    }

    @Test
    void noResultHasANegativeZero() {
        final double[] parts = {0d, -0.0, 1d, -1d, 0.5, -0.5, 2d, -2d, 1e-300, -1e-300, 1e300, -1e300};
        final long negativeZero = Double.doubleToRawLongBits(-0.0);
        for (final Map.Entry<String, UnaryOperator<Complex>> function : FUNCTIONS.entrySet()) {
            for (final double re : parts) {
                for (final double im : parts) {
                    final Complex z = new Complex(re, im);
                    final Complex result = function.getValue().apply(z);
                    final String message = function.getKey() + "(" + z + ")";
                    assertNotEquals(negativeZero, Double.doubleToRawLongBits(result.re()), message);
                    assertNotEquals(negativeZero, Double.doubleToRawLongBits(result.im()), message);
                }
            }
        }
    }

    @Test
    void theSquareOfTheSquareRootIsTheNumber() {
        final Random random = new Random(SEED);
        for (int i = 0; i < SAMPLES; i++) {
            final Complex z = randomOfSize(random, 1e-100, 1e100);
            final Complex root = ComplexMath.sqrt(z);
            ComplexTest.assertClose(z, root.multiply(root), IDENTITY_TOLERANCE, z.toString());
        }
    }

    @Test
    void expOfTheLogarithmIsTheNumber() {
        final Random random = new Random(SEED);
        for (int i = 0; i < SAMPLES; i++) {
            final Complex z = randomOfSize(random, 0.01, 100d);
            ComplexTest.assertClose(z, ComplexMath.exp(ComplexMath.log(z)), IDENTITY_TOLERANCE, z.toString());
        }
    }

    @Test
    void sineSquaredPlusCosineSquaredIsOne() {
        final Random random = new Random(SEED);
        for (int i = 0; i < SAMPLES; i++) {
            final Complex z = randomInSquare(random, 3d);
            final Complex sin = ComplexMath.sin(z);
            final Complex cos = ComplexMath.cos(z);
            final double error = sin.multiply(sin).add(cos.multiply(cos)).subtract(Complex.ONE).abs();
            // The two squares cancel: the error is that of their sizes
            final double size = sin.abs() * sin.abs() + cos.abs() * cos.abs();
            assertTrue(error <= IDENTITY_TOLERANCE * size, () -> z + ": " + error / size);
        }
    }

    @Test
    void asinPlusAcosIsHalfPi() {
        final Random random = new Random(SEED);
        for (int i = 0; i < SAMPLES; i++) {
            final Complex z = randomInSquare(random, 3d);
            final Complex asin = ComplexMath.asin(z);
            final Complex acos = ComplexMath.acos(z);
            final double error = asin.add(acos).subtract(Complex.of(Math.PI / 2d)).abs();
            final double size = asin.abs() + acos.abs();
            assertTrue(error <= IDENTITY_TOLERANCE * size, () -> z + ": " + error / size);
        }
    }

    @Test
    void tanIsSineOverCosine() {
        final Random random = new Random(SEED);
        for (int i = 0; i < SAMPLES; i++) {
            final Complex z = randomInSquare(random, 3d);
            ComplexTest.assertClose(ComplexMath.sin(z).divide(ComplexMath.cos(z)), ComplexMath.tan(z),
                    IDENTITY_TOLERANCE, z.toString());
        }
    }

    @Test
    void theThirdPowerIsTheNumberTimesItselfTwice() {
        final Random random = new Random(SEED);
        for (int i = 0; i < SAMPLES; i++) {
            final Complex z = randomOfSize(random, 1e-50, 1e50);
            final Complex cube = z.multiply(z).multiply(z);
            ComplexTest.assertClose(cube, ComplexMath.pow(z, 3), IDENTITY_TOLERANCE, z.toString());
            ComplexTest.assertClose(cube, ComplexMath.pow(z, Complex.of(3d)), IDENTITY_TOLERANCE, z.toString());
        }
    }

    @Test
    void theCubeOfTheCubeRootIsTheNumber() {
        final Random random = new Random(SEED);
        for (int i = 0; i < SAMPLES; i++) {
            final Complex z = randomOfSize(random, 1e-100, 1e100);
            final Complex root = ComplexMath.cbrt(z);
            ComplexTest.assertClose(z, root.multiply(root).multiply(root), IDENTITY_TOLERANCE, z.toString());
        }
    }

    @Test
    void nothingThrowsForNaNAndInfiniteNumbers() {
        final double[] parts = {Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, 0d, 1d, -1d,
                Double.MAX_VALUE, -Double.MAX_VALUE, Double.MIN_VALUE};
        final Complex[] others = {Complex.ZERO, Complex.ONE, Complex.I, new Complex(-2.5, 0.5), Complex.of(0.5),
                new Complex(Double.NaN, 1d), new Complex(1d, Double.POSITIVE_INFINITY),
                new Complex(Double.NEGATIVE_INFINITY, Double.NaN)};
        final int[] exponents = {0, 1, -1, 2, -3, 1025, Integer.MAX_VALUE, Integer.MIN_VALUE};
        for (final double re : parts) {
            for (final double im : parts) {
                final Complex z = new Complex(re, im);
                for (final Map.Entry<String, UnaryOperator<Complex>> function : FUNCTIONS.entrySet()) {
                    assertNotNull(function.getValue().apply(z), function.getKey());
                }
                for (final Complex other : others) {
                    assertNotNull(ComplexMath.pow(z, other));
                    assertNotNull(ComplexMath.pow(other, z));
                }
                for (final int exponent : exponents) {
                    assertNotNull(ComplexMath.pow(z, exponent));
                }
            }
        }
    }
}
