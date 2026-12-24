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
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.function.Predicate;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The expected values do not come from the code under test: they are the two reference files of
 * {@link ComplexMathTest}, closed forms on {@link DecimalMath}, and the textbook formulas of {@link Textbook} with
 * many more digits than the result. Only the identities and the comparison with a higher precision use the
 * functions themselves.
 */
class DecimalComplexMathTest {

    static final BigDecimal ZERO = BigDecimal.ZERO;
    static final BigDecimal ONE = BigDecimal.ONE;
    static final BigDecimal TWO = BigDecimal.valueOf(2);
    static final BigDecimal THREE = BigDecimal.valueOf(3);
    static final BigDecimal HALF = new BigDecimal("0.5");
    static final DecimalComplex I = DecimalComplex.I;
    static final DecimalComplex MINUS_ONE = DecimalComplex.of(ONE.negate());
    static final DecimalComplex MINUS_I = I.negate();

    static final long SEED = 20261224L;

    /** Exponential functions of a larger number have thousands of digits before the point, or none at all. */
    private static final BigDecimal LARGEST_EXPONENT = new BigDecimal("1E+4");

    /** Far more digits than a double has: the reference files are compared with the rounded exact value. */
    private static final MathContext DOUBLE_REFERENCE = new MathContext(40);

    /** One unit in the last place of a double is 2.2E-16 of it at most, and the reference is rounded once. */
    private static final BigDecimal DOUBLE_TOLERANCE = new BigDecimal("1.2E-16");
    private static final BigDecimal SMALLEST_DOUBLE = new BigDecimal(Double.MIN_VALUE);

    @FunctionalInterface
    interface ComplexFunction {
        DecimalComplex apply(DecimalComplex z, MathContext mc);
    }

    @FunctionalInterface
    interface RealFunction {
        BigDecimal apply(BigDecimal x, MathContext mc);
    }

    /** All functions of one argument, with the textbook formula, the real function and the domain of both. */
    enum Unary {
        SIGNUM(DecimalComplexMath::signum, Textbook::signum, (x, mc) -> BigDecimal.valueOf(x.signum()),
                x -> true, z -> true),
        SQRT(DecimalComplexMath::sqrt, Textbook::sqrt, DecimalMath::sqrt, x -> x.signum() >= 0, z -> true),
        CBRT(DecimalComplexMath::cbrt, Textbook::cbrt, DecimalMath::cbrt, x -> x.signum() >= 0, z -> true),
        EXP(DecimalComplexMath::exp, Textbook::exp, DecimalMath::exp, x -> true, Unary::hasSmallRealPart),
        EXPM1(DecimalComplexMath::expm1, Textbook::expm1, DecimalMath::expm1, x -> true, Unary::hasSmallRealPart),
        LOG(DecimalComplexMath::log, Textbook::log, DecimalMath::ln, x -> x.signum() > 0, z -> !z.isZero()),
        LOG1P(DecimalComplexMath::log1p, Textbook::log1p, DecimalMath::log1p, x -> x.compareTo(ONE.negate()) > 0,
                z -> !isSame(z, MINUS_ONE)),
        LOG2(DecimalComplexMath::log2, Textbook::log2, DecimalMath::log2, x -> x.signum() > 0, z -> !z.isZero()),
        LOG10(DecimalComplexMath::log10, Textbook::log10, DecimalMath::log10, x -> x.signum() > 0,
                z -> !z.isZero()),
        SIN(DecimalComplexMath::sin, Textbook::sin, DecimalMath::sin, x -> true, Unary::hasSmallImaginaryPart),
        COS(DecimalComplexMath::cos, Textbook::cos, DecimalMath::cos, x -> true, Unary::hasSmallImaginaryPart),
        TAN(DecimalComplexMath::tan, Textbook::tan, DecimalMath::tan, x -> true, Unary::hasSmallImaginaryPart),
        ASIN(DecimalComplexMath::asin, Textbook::asin, DecimalMath::asin, x -> x.abs().compareTo(ONE) <= 0,
                z -> true),
        ACOS(DecimalComplexMath::acos, Textbook::acos, DecimalMath::acos, x -> x.abs().compareTo(ONE) <= 0,
                z -> true),
        ATAN(DecimalComplexMath::atan, Textbook::atan, DecimalMath::atan, x -> true,
                z -> !isSame(z, I) && !isSame(z, MINUS_I)),
        SINH(DecimalComplexMath::sinh, Textbook::sinh, DecimalMath::sinh, x -> true, Unary::hasSmallRealPart),
        COSH(DecimalComplexMath::cosh, Textbook::cosh, DecimalMath::cosh, x -> true, Unary::hasSmallRealPart),
        TANH(DecimalComplexMath::tanh, Textbook::tanh, DecimalMath::tanh, x -> true, Unary::hasSmallRealPart);

        final ComplexFunction function;
        final ComplexFunction textbook;
        final RealFunction real;
        final Predicate<BigDecimal> realDomain;
        final Predicate<DecimalComplex> domain;

        Unary(final ComplexFunction function, final ComplexFunction textbook, final RealFunction real,
              final Predicate<BigDecimal> realDomain, final Predicate<DecimalComplex> domain) {
            this.function = function;
            this.textbook = textbook;
            this.real = real;
            this.realDomain = realDomain;
            this.domain = domain;
        }

        private static boolean hasSmallRealPart(final DecimalComplex z) {
            return z.re().abs().compareTo(LARGEST_EXPONENT) <= 0;
        }

        private static boolean hasSmallImaginaryPart(final DecimalComplex z) {
            return z.im().abs().compareTo(LARGEST_EXPONENT) <= 0;
        }
    }

    /**
     * The definitions, with exact sums and products and no care for cancellation: the caller asks for as many more
     * digits as can cancel. Branch cuts as documented for {@link ComplexMath}.
     */
    static final class Textbook {

        private Textbook() {
        }

        static DecimalComplex plus(final DecimalComplex a, final DecimalComplex b) {
            return new DecimalComplex(a.re().add(b.re()), a.im().add(b.im()));
        }

        static DecimalComplex minus(final DecimalComplex a, final DecimalComplex b) {
            return new DecimalComplex(a.re().subtract(b.re()), a.im().subtract(b.im()));
        }

        static DecimalComplex times(final DecimalComplex a, final DecimalComplex b) {
            return new DecimalComplex(
                    a.re().multiply(b.re()).subtract(a.im().multiply(b.im())),
                    a.re().multiply(b.im()).add(a.im().multiply(b.re())));
        }

        static DecimalComplex timesI(final DecimalComplex z) {
            return new DecimalComplex(z.im().negate(), z.re());
        }

        static DecimalComplex scaled(final DecimalComplex z, final BigDecimal factor) {
            return new DecimalComplex(z.re().multiply(factor), z.im().multiply(factor));
        }

        static DecimalComplex over(final DecimalComplex a, final DecimalComplex b, final MathContext mc) {
            final BigDecimal divisor = squaredAbs(b);
            final DecimalComplex dividend = times(a, b.conjugate());
            return new DecimalComplex(dividend.re().divide(divisor, mc), dividend.im().divide(divisor, mc));
        }

        static BigDecimal squaredAbs(final DecimalComplex z) {
            return z.re().multiply(z.re()).add(z.im().multiply(z.im()));
        }

        static BigDecimal abs(final DecimalComplex z, final MathContext mc) {
            return DecimalMath.sqrt(squaredAbs(z), mc);
        }

        /** More than -pi, at most pi. */
        static BigDecimal arg(final DecimalComplex z, final MathContext mc) {
            final BigDecimal x = z.re();
            final BigDecimal y = z.im();
            final BigDecimal pi = DecimalConstants.pi(mc);
            if (y.signum() == 0) {
                return x.signum() < 0 ? pi : ZERO;
            }
            if (x.signum() == 0) {
                return y.signum() > 0 ? pi.multiply(HALF) : pi.multiply(HALF).negate();
            }
            final BigDecimal angle = DecimalMath.atan(y.divide(x, mc), mc);
            if (x.signum() > 0) {
                return angle;
            }
            return y.signum() > 0 ? angle.add(pi) : angle.subtract(pi);
        }

        static DecimalComplex signum(final DecimalComplex z, final MathContext mc) {
            if (z.isZero()) {
                return DecimalComplex.ZERO;
            }
            final BigDecimal abs = abs(z, mc);
            return new DecimalComplex(z.re().divide(abs, mc), z.im().divide(abs, mc));
        }

        /** The root in the right half plane; on the negative real axis the one in the upper half plane. */
        static DecimalComplex sqrt(final DecimalComplex z, final MathContext mc) {
            final BigDecimal x = z.re();
            final BigDecimal y = z.im();
            if (y.signum() == 0) {
                return x.signum() >= 0
                        ? DecimalComplex.of(DecimalMath.sqrt(x, mc))
                        : new DecimalComplex(ZERO, DecimalMath.sqrt(x.negate(), mc));
            }
            final BigDecimal larger = DecimalMath.sqrt(abs(z, mc).add(x.abs()).multiply(HALF), mc);
            final BigDecimal smaller = y.abs().divide(larger.multiply(TWO), mc);
            final BigDecimal re = x.signum() >= 0 ? larger : smaller;
            final BigDecimal im = x.signum() >= 0 ? smaller : larger;
            return new DecimalComplex(re, y.signum() < 0 ? im.negate() : im);
        }

        /** {@code exp(log(z) / 3)}: not the real root of a negative number. */
        static DecimalComplex cbrt(final DecimalComplex z, final MathContext mc) {
            if (z.isZero()) {
                return DecimalComplex.ZERO;
            }
            final DecimalComplex log = log(z, mc);
            return exp(new DecimalComplex(log.re().divide(BigDecimal.valueOf(3), mc),
                    log.im().divide(BigDecimal.valueOf(3), mc)), mc);
        }

        static DecimalComplex exp(final DecimalComplex z, final MathContext mc) {
            final BigDecimal size = DecimalMath.exp(z.re(), mc);
            return new DecimalComplex(
                    size.multiply(DecimalMath.cos(z.im(), mc)), size.multiply(DecimalMath.sin(z.im(), mc)));
        }

        static DecimalComplex expm1(final DecimalComplex z, final MathContext mc) {
            return minus(exp(z, mc), DecimalComplex.ONE);
        }

        static DecimalComplex log(final DecimalComplex z, final MathContext mc) {
            return new DecimalComplex(DecimalMath.ln(squaredAbs(z), mc).multiply(HALF), arg(z, mc));
        }

        static DecimalComplex log1p(final DecimalComplex z, final MathContext mc) {
            return log(plus(DecimalComplex.ONE, z), mc);
        }

        static DecimalComplex log2(final DecimalComplex z, final MathContext mc) {
            final BigDecimal ln2 = DecimalConstants.ln2(mc);
            final DecimalComplex log = log(z, mc);
            return new DecimalComplex(log.re().divide(ln2, mc), log.im().divide(ln2, mc));
        }

        static DecimalComplex log10(final DecimalComplex z, final MathContext mc) {
            final BigDecimal ln10 = DecimalConstants.ln10(mc);
            final DecimalComplex log = log(z, mc);
            return new DecimalComplex(log.re().divide(ln10, mc), log.im().divide(ln10, mc));
        }

        /** {@code exp(exponent * log(base))} */
        static DecimalComplex pow(final DecimalComplex base, final DecimalComplex exponent, final MathContext mc) {
            return exp(times(exponent, log(base, mc)), mc);
        }

        /** {@code (e^iz - e^-iz) / 2i} */
        static DecimalComplex sin(final DecimalComplex z, final MathContext mc) {
            final DecimalComplex difference = minus(exp(timesI(z), mc), exp(timesI(z).negate(), mc));
            return scaled(timesI(difference).negate(), HALF);
        }

        /** {@code (e^iz + e^-iz) / 2} */
        static DecimalComplex cos(final DecimalComplex z, final MathContext mc) {
            return scaled(plus(exp(timesI(z), mc), exp(timesI(z).negate(), mc)), HALF);
        }

        static DecimalComplex tan(final DecimalComplex z, final MathContext mc) {
            return over(sin(z, mc), cos(z, mc), mc);
        }

        /** {@code -i log(iz + sqrt(1 - z^2))} */
        static DecimalComplex asin(final DecimalComplex z, final MathContext mc) {
            final DecimalComplex root = sqrt(minus(DecimalComplex.ONE, times(z, z)), mc);
            return timesI(log(plus(timesI(z), root), mc)).negate();
        }

        /** {@code pi/2 - asin(z)} */
        static DecimalComplex acos(final DecimalComplex z, final MathContext mc) {
            return minus(DecimalComplex.of(DecimalConstants.pi(mc).multiply(HALF)), asin(z, mc));
        }

        /** {@code i/2 (log(1 - iz) - log(1 + iz))} */
        static DecimalComplex atan(final DecimalComplex z, final MathContext mc) {
            final DecimalComplex difference = minus(
                    log(minus(DecimalComplex.ONE, timesI(z)), mc), log(plus(DecimalComplex.ONE, timesI(z)), mc));
            return scaled(timesI(difference), HALF);
        }

        /** {@code (e^z - e^-z) / 2} */
        static DecimalComplex sinh(final DecimalComplex z, final MathContext mc) {
            return scaled(minus(exp(z, mc), exp(z.negate(), mc)), HALF);
        }

        /** {@code (e^z + e^-z) / 2} */
        static DecimalComplex cosh(final DecimalComplex z, final MathContext mc) {
            return scaled(plus(exp(z, mc), exp(z.negate(), mc)), HALF);
        }

        static DecimalComplex tanh(final DecimalComplex z, final MathContext mc) {
            return over(sinh(z, mc), cosh(z, mc), mc);
        }
    }

    // ---- helpers ----

    static DecimalComplex complex(final String re, final String im) {
        return new DecimalComplex(new BigDecimal(re), new BigDecimal(im));
    }

    static boolean isSame(final DecimalComplex a, final DecimalComplex b) {
        return a.re().compareTo(b.re()) == 0 && a.im().compareTo(b.im()) == 0;
    }

    /** The exponent of the leading digit; 0 for zero. */
    static int exponent(final BigDecimal x) {
        return x.signum() == 0 ? 0 : x.precision() - x.scale() - 1;
    }

    /**
     * A context for {@link Textbook} that leaves the requested digits after everything that can cancel: the
     * digits of the arguments, and three times their distance from 1 in powers of ten.
     */
    static MathContext ample(final int digits, final DecimalComplex... arguments) {
        long extra = 40;
        for (final DecimalComplex z : arguments) {
            for (final BigDecimal part : List.of(z.re(), z.im())) {
                extra += 3L * Math.abs(exponent(part)) + part.precision();
            }
        }
        return new MathContext(Math.toIntExact(digits + extra), RoundingMode.HALF_EVEN);
    }

    /** The larger difference of the parts, in units of the last place of the larger expected part. */
    static BigDecimal errorInUlps(final DecimalComplex expected, final DecimalComplex actual, final int digits) {
        final BigDecimal larger = expected.re().abs().max(expected.im().abs());
        // Rounded: an exact difference of parts of very different sizes would have millions of digits
        final MathContext mc = MathContext.DECIMAL64;
        final BigDecimal difference =
                expected.re().subtract(actual.re(), mc).abs().max(expected.im().subtract(actual.im(), mc).abs());
        if (larger.signum() == 0) {
            return difference.signum() == 0 ? ZERO : BigDecimal.valueOf(Long.MAX_VALUE);
        }
        final BigDecimal ulp = ONE.scaleByPowerOfTen(exponent(larger) + 1 - digits);
        return difference.divide(ulp, MathContext.DECIMAL32);
    }

    /** The arguments of the accuracy tests: fewer of them where the digits make them slow. */
    static List<DecimalComplex> arguments(final int digits) {
        final boolean many = digits <= 34;
        final List<DecimalComplex> numbers = new ArrayList<>(manyDigits(digits, many ? 50 : 12));
        numbers.addAll(skewed(digits, many ? 50 : 12));
        numbers.addAll(nearSpecialPlaces(digits, many ? 6 : 1));
        if (many) {
            numbers.addAll(ordinary());
            numbers.addAll(nearBranchPoints());
            numbers.addAll(extreme(60));
        }
        return numbers;
    }

    // ---- assertions ----

    private static void assertWithinOneUlp(final DecimalComplex expected, final DecimalComplex actual,
            final int digits, final String function, final Object argument) {
        assertTrue(actual.re().precision() <= digits && actual.im().precision() <= digits,
                () -> function + "(" + argument + "): more than " + digits + " digits in " + actual);
        assertClose(expected, actual, digits, function, argument);
    }

    /** Within one unit in the last of {@code digits} places of the larger part, however many digits there are. */
    private static void assertClose(final DecimalComplex expected, final DecimalComplex actual, final int digits,
            final String function, final Object argument) {
        final BigDecimal error = errorInUlps(expected, actual, digits);
        assertTrue(error.compareTo(ONE) <= 0, () -> function + "(" + argument + ") to " + digits + " digits: expected "
                + expected.round(new MathContext(digits + 5)) + " but was " + actual + ", " + error + " ulp");
    }

    /** Smaller than {@code size} by {@code digits} powers of ten. */
    private static void assertSmall(final DecimalComplex value, final BigDecimal size, final int digits,
            final String message) {
        assertTrue(value.re().abs().max(value.im().abs()).compareTo(size.scaleByPowerOfTen(-digits)) <= 0,
                () -> message + ": " + value.round(MathContext.DECIMAL32) + " is not small next to "
                        + size.round(MathContext.DECIMAL32));
    }

    /** Equal in value, whatever the scale. */
    private static void assertValue(final String expectedRe, final String expectedIm, final DecimalComplex actual) {
        assertTrue(isSame(complex(expectedRe, expectedIm), actual),
                () -> "expected " + complex(expectedRe, expectedIm) + " but was " + actual);
    }

    /**
     * @param exact the parts that are exact: {@code re}, {@code im}, {@code both} or {@code -}
     */
    private static void assertDoubleReference(final double expectedRe, final double expectedIm, final String exact,
            final DecimalComplex actual, final String message) {
        final BigDecimal re = new BigDecimal(expectedRe);
        final BigDecimal im = new BigDecimal(expectedIm);
        // A subnormal double has fewer than 53 bits
        final BigDecimal allowed = re.abs().max(im.abs()).multiply(DOUBLE_TOLERANCE).add(SMALLEST_DOUBLE);
        final MathContext mc = MathContext.DECIMAL64;
        assertTrue(re.subtract(actual.re(), mc).abs().compareTo(allowed) <= 0
                        && im.subtract(actual.im(), mc).abs().compareTo(allowed) <= 0,
                () -> message + ": expected " + new Complex(expectedRe, expectedIm) + " but was " + actual);
        if (exact.equals("re") || exact.equals("both")) {
            assertEquals(0, re.round(DOUBLE_REFERENCE).compareTo(actual.re()), message + ": real part");
        }
        if (exact.equals("im") || exact.equals("both")) {
            assertEquals(0, im.round(DOUBLE_REFERENCE).compareTo(actual.im()), message + ": imaginary part");
        }
    }

    // ---- the reference files of ComplexMathTest ----

    @ParameterizedTest
    @CsvFileSource(resources = "/net/objecthunter/exp4j/complex/complex-math-reference.csv", delimiter = '|')
    void everyFunctionAgreesWithTheDoubleReference(final String function, final double re, final double im,
            final double expectedRe, final double expectedIm, final String exact) {
        final Unary unary = Unary.valueOf(function.toUpperCase(Locale.ROOT));
        final DecimalComplex z = new DecimalComplex(new BigDecimal(re), new BigDecimal(im));
        final String message = function + "(" + new Complex(re, im) + ")";
        // e^z has no BigDecimal here: the double is 0
        final boolean farLeft = z.re().compareTo(new BigDecimal("-1E+100")) < 0;
        if (farLeft && unary == Unary.EXP) {
            assertThrows(ArithmeticException.class, () -> unary.function.apply(z, DOUBLE_REFERENCE), message);
            return;
        }
        assertDoubleReference(expectedRe, expectedIm, exact, unary.function.apply(z, DOUBLE_REFERENCE), message);
    }

    @ParameterizedTest
    @CsvFileSource(resources = "/net/objecthunter/exp4j/complex/complex-pow-reference.csv", delimiter = '|')
    void powAgreesWithTheDoubleReference(final double baseRe, final double baseIm, final double exponentRe,
            final double exponentIm, final double expectedRe, final double expectedIm, final String exact,
            final double toleranceOfDoubles) {
        final DecimalComplex base = new DecimalComplex(new BigDecimal(baseRe), new BigDecimal(baseIm));
        final DecimalComplex exponent = new DecimalComplex(new BigDecimal(exponentRe), new BigDecimal(exponentIm));
        final String message = "(" + new Complex(baseRe, baseIm) + ") to the power of ("
                + new Complex(exponentRe, exponentIm) + ")";
        // The tolerance of the file is that of double arithmetic: with 40 digits no power loses any of the 16
        assertTrue(toleranceOfDoubles > 0d);
        assertDoubleReference(expectedRe, expectedIm, exact,
                DecimalComplexMath.pow(base, exponent, DOUBLE_REFERENCE), message);
        if (exponentIm == 0d && exponentRe == (int) exponentRe) {
            assertDoubleReference(expectedRe, expectedIm, exact,
                    DecimalComplexMath.pow(base, (int) exponentRe, DOUBLE_REFERENCE), message + " as int");
        }
    }

    // ---- real numbers ----

    private static List<MathContext> contexts() {
        final List<MathContext> contexts = new ArrayList<>();
        for (final int digits : new int[] {1, 7, 34, 100}) {
            contexts.add(new MathContext(digits));
        }
        for (final RoundingMode mode : RoundingMode.values()) {
            if (mode != RoundingMode.UNNECESSARY) {
                contexts.add(new MathContext(20, mode));
            }
        }
        return contexts;
    }

    private static List<BigDecimal> realArguments() {
        final List<BigDecimal> arguments = new ArrayList<>();
        for (final String text : List.of("0", "0.00", "1", "1.000", "0.5", "2", "10", "0.1", "0.3", "3.14159", "7.25",
                "100", "0.999999999999999999999999999999", "1.000000000000000000000000000001", "1E-30", "1E-500",
                "1E+5", "1E+30", "1E+10", "1E+10000", "123456789.123456789123456789123456789")) {
            arguments.add(new BigDecimal(text));
            arguments.add(new BigDecimal(text).negate());
        }
        return arguments;
    }

    /** The same number as the real function, in value and in scale, or an ArithmeticException as there. */
    private static void assertSameAsReal(final Supplier<BigDecimal> real, final Supplier<DecimalComplex> complex,
            final String message) {
        final BigDecimal expected;
        try {
            expected = real.get();
        } catch (final ArithmeticException outOfRange) {
            assertThrows(ArithmeticException.class, complex::get, message);
            return;
        }
        assertEquals(DecimalComplex.of(expected), complex.get(), message);
    }

    @ParameterizedTest
    @EnumSource(Unary.class)
    void aRealArgumentGivesTheResultOfDecimalMath(final Unary unary) {
        for (final MathContext mc : contexts()) {
            for (final BigDecimal x : realArguments()) {
                if (unary.realDomain.test(x)) {
                    assertSameAsReal(() -> unary.real.apply(x, mc),
                            () -> unary.function.apply(DecimalComplex.of(x), mc), unary + "(" + x + ") with " + mc);
                }
            }
        }
    }

    @Test
    void realNumbersGiveTheResultOfDecimalMathPow() {
        final List<String> bases = List.of("0", "0.5", "1", "2", "2.5", "10", "1.001", "1E+30", "1E-30", "-0.5",
                "-1", "-2", "-2.5", "-1E+30");
        final List<String> exponents = List.of("0", "1", "2", "3", "-1", "-2", "-3.0", "2.0", "1E+2", "100000",
                "1E+20", "-12345678901234567890", "0.5", "-0.5", "1.5", "0.333", "-7.25", "1E-30");
        for (final MathContext mc : contexts()) {
            for (final String baseText : bases) {
                for (final String exponentText : exponents) {
                    final BigDecimal base = new BigDecimal(baseText);
                    final BigDecimal exponent = new BigDecimal(exponentText);
                    final boolean whole = exponent.stripTrailingZeros().scale() <= 0;
                    if (base.signum() < 0 && !whole) {
                        continue;
                    }
                    final String message = baseText + " ^ " + exponentText + " with " + mc;
                    assertSameAsReal(() -> DecimalMath.pow(base, exponent, mc), () -> DecimalComplexMath.pow(
                            DecimalComplex.of(base), DecimalComplex.of(exponent), mc), message);
                    if (whole && exponent.abs().compareTo(BigDecimal.valueOf(Integer.MAX_VALUE)) <= 0) {
                        assertSameAsReal(() -> DecimalMath.pow(base, exponent, mc), () -> DecimalComplexMath.pow(
                                DecimalComplex.of(base), exponent.intValueExact(), mc), message + " as int");
                    }
                }
            }
        }
    }

    @Test
    void positiveNumbersGiveTheResultOfDecimalMathLogb() {
        for (final MathContext mc : contexts()) {
            for (final String baseText : List.of("2", "10", "0.5", "2.5", "1", "1.000000000000000000001", "1E+30")) {
                for (final String text : List.of("8", "0.001", "1", "7.25", "1E+30", "0.125", "1E-500")) {
                    final BigDecimal base = new BigDecimal(baseText);
                    final BigDecimal x = new BigDecimal(text);
                    assertSameAsReal(() -> DecimalMath.logb(base, x, mc), () -> DecimalComplexMath.logb(
                            DecimalComplex.of(base), DecimalComplex.of(x), mc), "logb(" + baseText + ", " + text + ")");
                }
            }
        }
    }

    // ---- accuracy ----

    @ParameterizedTest
    @EnumSource(Unary.class)
    void isWithinOneUlpOfTheTextbookFormula(final Unary unary) {
        // The same arguments and the same textbook value for 20 and for 34 digits
        for (final int[] precisions : new int[][] {{20, 34}, {100}}) {
            final int most = precisions[precisions.length - 1];
            for (final DecimalComplex z : arguments(most)) {
                if (unary.domain.test(z)) {
                    final DecimalComplex expected = unary.textbook.apply(z, ample(most, z));
                    for (final int digits : precisions) {
                        assertWithinOneUlp(expected, unary.function.apply(z, new MathContext(digits)), digits,
                                unary.name(), z);
                    }
                }
            }
        }
    }

    /** These formulas do not cancel: a few more digits are enough for every size of the argument. */
    @ParameterizedTest
    @EnumSource(value = Unary.class, names = {"SIGNUM", "SQRT", "CBRT", "LOG", "LOG1P", "LOG2", "LOG10", "ATAN"})
    void isWithinOneUlpForVeryLargeAndVerySmallNumbers(final Unary unary) {
        for (final int digits : new int[] {20, 50}) {
            final MathContext mc = new MathContext(digits);
            final MathContext more = new MathContext(digits + 60);
            for (final DecimalComplex z : extreme(500)) {
                assertWithinOneUlp(unary.textbook.apply(z, more), unary.function.apply(z, mc), digits, unary.name(), z);
            }
        }
    }

    @Test
    void aFunctionOfAVerySmallNumberIsTheStartOfItsSeries() {
        final List<Unary> linear = List.of(Unary.SIN, Unary.TAN, Unary.ASIN, Unary.ATAN, Unary.SINH, Unary.TANH,
                Unary.EXPM1, Unary.LOG1P);
        for (final int digits : new int[] {20, 50}) {
            final MathContext mc = new MathContext(digits);
            final BigDecimal halfPi = DecimalConstants.pi(new MathContext(digits + 30)).multiply(HALF);
            for (final DecimalComplex z : extreme(500)) {
                if (z.re().abs().max(z.im().abs()).compareTo(new BigDecimal("1E-400")) > 0) {
                    continue;
                }
                // The next term of every series is smaller by 1E-500
                for (final Unary unary : linear) {
                    assertWithinOneUlp(z, unary.function.apply(z, mc), digits, unary.name(), z);
                }
                final DecimalComplex one = DecimalComplex.ONE;
                assertWithinOneUlp(Textbook.plus(one, z), DecimalComplexMath.exp(z, mc), digits, "exp", z);
                assertWithinOneUlp(one, DecimalComplexMath.cos(z, mc), digits, "cos", z);
                assertWithinOneUlp(one, DecimalComplexMath.cosh(z, mc), digits, "cosh", z);
                assertWithinOneUlp(Textbook.minus(DecimalComplex.of(halfPi), z), DecimalComplexMath.acos(z, mc),
                        digits, "acos", z);
            }
        }
    }

    @Test
    void asinAndAcosOfAVeryLargeNumberAreThePrincipalValues() {
        final int digits = 30;
        final MathContext more = new MathContext(digits + 15);
        final BigDecimal pi = DecimalConstants.pi(more);
        for (final DecimalComplex z : extreme(500)) {
            if (z.re().abs().max(z.im().abs()).compareTo(new BigDecimal("1E+50")) < 0) {
                continue;
            }
            // In the upper half plane where z is; on the real axis as the limit from below beyond 1
            final int side = z.im().signum() != 0 ? z.im().signum() : -z.re().signum();
            final DecimalComplex asin = DecimalComplexMath.asin(z, more);
            assertClose(z, DecimalComplexMath.sin(asin, more), digits, "sin(asin)", z);
            assertTrue(asin.re().abs().compareTo(pi.multiply(HALF)) <= 0, () -> "asin(" + z + ") = " + asin);
            assertEquals(side, asin.im().signum(), () -> "asin(" + z + ") = " + asin);
            final DecimalComplex acos = DecimalComplexMath.acos(z, more);
            assertClose(z, DecimalComplexMath.cos(acos, more), digits, "cos(acos)", z);
            assertTrue(acos.re().signum() >= 0 && acos.re().compareTo(pi) <= 0, () -> "acos(" + z + ") = " + acos);
            assertEquals(-side, acos.im().signum(), () -> "acos(" + z + ") = " + acos);
        }
    }

    @ParameterizedTest
    @EnumSource(Unary.class)
    void hasTheSameDigitsWhenMoreThanTwiceAsManyAreAskedFor(final Unary unary) {
        for (final int[] precisions : new int[][] {{1, 5, 20, 34}, {100}}) {
            final int most = precisions[precisions.length - 1];
            final MathContext more = new MathContext(2 * most + 20);
            final List<DecimalComplex> numbers = arguments(most);
            numbers.addAll(extreme(500));
            for (final DecimalComplex z : numbers) {
                if (unary.domain.test(z)) {
                    final DecimalComplex expected = unary.function.apply(z, more);
                    for (final int digits : precisions) {
                        assertWithinOneUlp(expected, unary.function.apply(z, new MathContext(digits)), digits,
                                unary.name(), z);
                    }
                }
            }
        }
    }

    @ParameterizedTest
    @ValueSource(ints = {300, 500})
    void isWithinOneUlpWithHundredsOfDigits(final int digits) {
        final MathContext mc = new MathContext(digits);
        final List<DecimalComplex> numbers = List.of(complex("1.5", "-2.5"), complex("-0.3", "0.4"),
                complex("1.0000000001", "1E-10"), complex("-1E-10", "1.0000000001"), complex("-7.25", "1E-60"),
                complex("0.6", "0.8"), complex("-1.00000000000001", "-0.00000000000003"));
        for (final Unary unary : Unary.values()) {
            for (final DecimalComplex z : numbers) {
                assertWithinOneUlp(unary.textbook.apply(z, ample(digits, z)), unary.function.apply(z, mc), digits,
                        unary.name(), z);
            }
        }
    }

    @ParameterizedTest
    @EnumSource(Unary.class)
    void roundingToTheNearestIsWithinOneUlpInAllThreeModes(final Unary unary) {
        final int digits = 20;
        final List<DecimalComplex> numbers = new ArrayList<>(ordinary());
        numbers.addAll(manyDigits(digits, 30));
        numbers.addAll(nearSpecialPlaces(digits, 2));
        for (final DecimalComplex z : numbers) {
            if (unary.domain.test(z)) {
                final DecimalComplex expected = unary.textbook.apply(z, ample(digits, z));
                for (final RoundingMode mode : List.of(RoundingMode.HALF_UP, RoundingMode.HALF_DOWN,
                        RoundingMode.HALF_EVEN)) {
                    assertWithinOneUlp(expected, unary.function.apply(z, new MathContext(digits, mode)), digits,
                            unary + " " + mode, z);
                }
            }
        }
    }

    /**
     * Each part goes the way of the mode, unless it is all but a number with as many digits as the precision, or
     * much smaller than the other part: neither is promised.
     */
    @ParameterizedTest
    @EnumSource(Unary.class)
    void directedRoundingGoesTheRequestedWay(final Unary unary) {
        final int digits = 20;
        final Random random = new Random(SEED);
        // On the axes the parts change places and signs, and a sign turns the direction around
        final List<DecimalComplex> numbers = new ArrayList<>(List.of(complex("2.5", "0"), complex("-2.5", "0"),
                complex("0", "2.5"), complex("0", "-0.7"), complex("0.3", "0"), complex("-0.3", "0")));
        for (int i = 0; i < 60; i++) {
            // Parts between 1 and 10 of either sign: nothing is close to 0, 1 or a pole
            numbers.add(new DecimalComplex(random(random, 25, 0), random(random, 25, 0)));
        }
        for (final DecimalComplex z : numbers) {
            final DecimalComplex exact = unary.textbook.apply(z, ample(digits + 20, z));
            final BigDecimal larger = exact.re().abs().max(exact.im().abs());
            for (final RoundingMode mode : List.of(RoundingMode.FLOOR, RoundingMode.CEILING, RoundingMode.UP,
                    RoundingMode.DOWN)) {
                final MathContext mc = new MathContext(digits, mode);
                final DecimalComplex actual = unary.function.apply(z, mc);
                for (final boolean real : new boolean[] {true, false}) {
                    final BigDecimal expected = real ? exact.re() : exact.im();
                    final BigDecimal fence = expected.abs().scaleByPowerOfTen(-digits - 4);
                    if (expected.abs().compareTo(larger.scaleByPowerOfTen(-2)) >= 0
                            && expected.add(fence).round(mc).compareTo(expected.subtract(fence).round(mc)) == 0) {
                        assertEquals(0, expected.round(mc).compareTo(real ? actual.re() : actual.im()),
                                () -> unary + "(" + z + ") with " + mode + ": expected "
                                        + exact.round(new MathContext(digits + 5)) + " but was " + actual);
                    }
                }
            }
        }
    }

    // ---- closed forms ----

    private static BigDecimal ln(final String x, final MathContext mc) {
        return DecimalMath.ln(new BigDecimal(x), mc);
    }

    /** {@code ln(x + sqrt(x^2 + sign))}: the inverse hyperbolic cosine for -1, sine for +1. */
    private static BigDecimal inverseHyperbolic(final BigDecimal x, final int sign, final MathContext mc) {
        final BigDecimal square = x.multiply(x).add(BigDecimal.valueOf(sign));
        return DecimalMath.ln(x.add(DecimalMath.sqrt(square, mc)), mc);
    }

    @ParameterizedTest
    @ValueSource(ints = {50, 100, 500})
    void rootsAgreeWithClosedForms(final int digits) {
        final MathContext mc = new MathContext(digits);
        final MathContext more = new MathContext(digits + 30);
        final BigDecimal rootHalf = DecimalMath.sqrt(HALF, more);
        final BigDecimal root2 = DecimalMath.sqrt(TWO, more);
        final BigDecimal root3 = DecimalMath.sqrt(THREE, more);
        assertWithinOneUlp(new DecimalComplex(rootHalf, rootHalf), DecimalComplexMath.sqrt(I, mc), digits, "sqrt", I);
        assertWithinOneUlp(new DecimalComplex(rootHalf, rootHalf.negate()), DecimalComplexMath.sqrt(MINUS_I, mc),
                digits, "sqrt", MINUS_I);
        assertWithinOneUlp(new DecimalComplex(ZERO, root2), DecimalComplexMath.sqrt(complex("-2", "0"), mc), digits,
                "sqrt", -2);
        assertWithinOneUlp(complex("2", "1"), DecimalComplexMath.sqrt(complex("3", "4"), mc), digits, "sqrt",
                "3 + 4i");
        assertWithinOneUlp(complex("1", "-2"), DecimalComplexMath.sqrt(complex("-3", "-4"), mc), digits, "sqrt",
                "-3 - 4i");
        assertValue("0", "2", DecimalComplexMath.sqrt(complex("-4", "0"), mc));
        // The principal cube root has a third of the angle
        assertWithinOneUlp(new DecimalComplex(root3.multiply(HALF), HALF), DecimalComplexMath.cbrt(I, mc), digits,
                "cbrt", I);
        assertWithinOneUlp(new DecimalComplex(ONE, root3), DecimalComplexMath.cbrt(complex("-8", "0"), mc), digits,
                "cbrt", -8);
        assertWithinOneUlp(new DecimalComplex(root3, ONE.negate()), DecimalComplexMath.cbrt(complex("0", "-8"), mc),
                digits, "cbrt", "-8i");
        assertWithinOneUlp(complex("1", "1"), DecimalComplexMath.cbrt(complex("-2", "2"), mc), digits, "cbrt",
                "-2 + 2i");
        assertWithinOneUlp(complex("0.6", "-0.8"), DecimalComplexMath.signum(complex("3", "-4"), mc), digits, "signum",
                "3 - 4i");
        assertValue("0", "-1", DecimalComplexMath.signum(complex("0", "-5"), mc));
    }

    @ParameterizedTest
    @ValueSource(ints = {50, 100, 500})
    void exponentialFunctionAndLogarithmsAgreeWithClosedForms(final int digits) {
        final MathContext mc = new MathContext(digits);
        final MathContext more = new MathContext(digits + 30);
        final BigDecimal pi = DecimalConstants.pi(more);
        final BigDecimal halfPi = pi.multiply(HALF);
        final BigDecimal quarterPi = pi.multiply(new BigDecimal("0.25"));
        final BigDecimal ln2 = DecimalConstants.ln2(more);
        final BigDecimal ln10 = DecimalConstants.ln10(more);
        final BigDecimal halfLn2 = ln2.multiply(HALF);
        final BigDecimal e = DecimalConstants.e(more);
        assertWithinOneUlp(new DecimalComplex(e.multiply(DecimalMath.cos(ONE, more)), e.multiply(DecimalMath.sin(ONE,
                more))), DecimalComplexMath.exp(complex("1", "1"), mc), digits, "exp", "1 + i");
        // cos(y) - 1 = -2 sin(y/2)^2
        final BigDecimal halfSine = DecimalMath.sin(new BigDecimal("5E-21"), more);
        assertWithinOneUlp(new DecimalComplex(halfSine.multiply(halfSine).multiply(TWO).negate(),
                        DecimalMath.sin(new BigDecimal("1E-20"), more)),
                DecimalComplexMath.expm1(complex("0", "1E-20"), mc), digits, "expm1", "1E-20i");
        assertWithinOneUlp(new DecimalComplex(halfLn2, quarterPi), DecimalComplexMath.log(complex("1", "1"), mc),
                digits, "log", "1 + i");
        assertWithinOneUlp(new DecimalComplex(halfLn2, quarterPi.multiply(THREE).negate()),
                DecimalComplexMath.log(complex("-1", "-1"), mc), digits, "log", "-1 - i");
        assertWithinOneUlp(new DecimalComplex(ln("2.5", more), pi), DecimalComplexMath.log(complex("-2.5", "0"), mc),
                digits, "log", -2.5);
        assertWithinOneUlp(new DecimalComplex(ZERO, halfPi), DecimalComplexMath.log(I, mc), digits, "log", I);
        assertWithinOneUlp(new DecimalComplex(ZERO, halfPi.negate()), DecimalComplexMath.log(MINUS_I, mc), digits,
                "log", MINUS_I);
        assertWithinOneUlp(new DecimalComplex(ZERO, pi), DecimalComplexMath.log(MINUS_ONE, mc), digits, "log", -1);
        assertWithinOneUlp(new DecimalComplex(halfLn2, quarterPi), DecimalComplexMath.log1p(I, mc), digits, "log1p",
                I);
        assertWithinOneUlp(new DecimalComplex(ln2, pi), DecimalComplexMath.log1p(complex("-3", "0"), mc), digits,
                "log1p", -3);
        assertWithinOneUlp(new DecimalComplex(ZERO, pi), DecimalComplexMath.log1p(complex("-2", "0"), mc), digits,
                "log1p", -2);
        assertWithinOneUlp(new DecimalComplex(ZERO, halfPi), DecimalComplexMath.log1p(complex("-1", "1"), mc), digits,
                "log1p", "-1 + i");
        assertWithinOneUlp(new DecimalComplex(HALF, quarterPi.divide(ln2, more)),
                DecimalComplexMath.log2(complex("1", "1"), mc), digits, "log2", "1 + i");
        assertWithinOneUlp(new DecimalComplex(THREE, pi.divide(ln2, more)),
                DecimalComplexMath.log2(complex("-8", "0"), mc), digits, "log2", -8);
        assertWithinOneUlp(new DecimalComplex(THREE, halfPi.divide(ln2, more)),
                DecimalComplexMath.log2(complex("0", "8"), mc), digits, "log2", "8i");
        assertWithinOneUlp(new DecimalComplex(TWO, pi.divide(ln10, more)),
                DecimalComplexMath.log10(complex("-100", "0"), mc), digits, "log10", -100);
        assertWithinOneUlp(new DecimalComplex(TWO.negate(), halfPi.divide(ln10, more).negate()),
                DecimalComplexMath.log10(complex("0", "-0.01"), mc), digits, "log10", "-0.01i");
        assertWithinOneUlp(new DecimalComplex(DecimalMath.log10(BigDecimal.valueOf(5), more),
                        DecimalMath.atan(new BigDecimal("0.75"), more).divide(ln10, more)),
                DecimalComplexMath.log10(complex("4", "3"), mc), digits, "log10", "4 + 3i");
        assertWithinOneUlp(new DecimalComplex(THREE, pi.divide(ln2, more)),
                DecimalComplexMath.logb(complex("2", "0"), complex("-8", "0"), mc), digits, "logb", "2, -8");
        // (1 + i)^2 = 2i and i^2 = -1
        assertWithinOneUlp(complex("2", "0"), DecimalComplexMath.logb(complex("1", "1"), complex("0", "2"), mc),
                digits, "logb", "1 + i, 2i");
        assertWithinOneUlp(complex("2", "0"), DecimalComplexMath.logb(I, MINUS_ONE, mc), digits, "logb", "i, -1");
    }

    @ParameterizedTest
    @ValueSource(ints = {50, 100, 500})
    void log1pNextToMinusOneIsTheLogarithmOfTheDistance(final int digits) {
        final MathContext mc = new MathContext(digits);
        final MathContext more = new MathContext(digits + 30);
        final BigDecimal pi = DecimalConstants.pi(more);
        final BigDecimal halfPi = pi.multiply(HALF);
        final BigDecimal quarterPi = pi.multiply(new BigDecimal("0.25"));
        // ln(1E-30) = -30 ln(10)
        final BigDecimal small = DecimalConstants.ln10(more).multiply(BigDecimal.valueOf(-30));
        assertWithinOneUlp(new DecimalComplex(small, halfPi), DecimalComplexMath.log1p(complex("-1", "1E-30"), mc),
                digits, "log1p", "-1 + 1E-30i");
        assertWithinOneUlp(new DecimalComplex(small, halfPi.negate()),
                DecimalComplexMath.log1p(complex("-1", "-1E-30"), mc), digits, "log1p", "-1 - 1E-30i");
        final BigDecimal left = ONE.add(new BigDecimal("1E-30")).negate();
        assertWithinOneUlp(new DecimalComplex(small, pi), DecimalComplexMath.log1p(DecimalComplex.of(left), mc),
                digits, "log1p", "-1 - 1E-30");
        assertWithinOneUlp(new DecimalComplex(small.add(DecimalConstants.ln2(more).multiply(HALF)),
                        quarterPi.multiply(THREE).negate()),
                DecimalComplexMath.log1p(new DecimalComplex(left, new BigDecimal("-1E-30")), mc), digits, "log1p",
                "-1 - 1E-30 - 1E-30i");
        // Numbers with many digits, of which the square has more than the precision
        final DecimalComplex z = complex("-0.99999912345678901234567", "1.2345678901234567E-7");
        final DecimalComplex sum = Textbook.plus(DecimalComplex.ONE, z);
        assertWithinOneUlp(Textbook.log(sum, more), DecimalComplexMath.log1p(z, mc), digits, "log1p", z);
        assertThrows(ArithmeticException.class, () -> DecimalComplexMath.log1p(MINUS_ONE, mc));
    }

    @ParameterizedTest
    @ValueSource(ints = {50, 100, 500})
    void powersAgreeWithClosedForms(final int digits) {
        final MathContext mc = new MathContext(digits);
        final MathContext more = new MathContext(digits + 30);
        final BigDecimal pi = DecimalConstants.pi(more);
        final BigDecimal ln2 = DecimalConstants.ln2(more);
        final BigDecimal rootHalf = DecimalMath.sqrt(HALF, more);
        final BigDecimal root3 = DecimalMath.sqrt(THREE, more);
        final DecimalComplex half = DecimalComplex.of(HALF);
        final DecimalComplex third = DecimalComplex.of(ONE.divide(THREE, more));
        // i^i = e^(-pi/2)
        assertWithinOneUlp(DecimalComplex.of(DecimalMath.exp(pi.multiply(HALF).negate(), more)),
                DecimalComplexMath.pow(I, I, mc), digits, "pow", "i, i");
        // 2^i = e^(i ln 2)
        assertWithinOneUlp(new DecimalComplex(DecimalMath.cos(ln2, more), DecimalMath.sin(ln2, more)),
                DecimalComplexMath.pow(complex("2", "0"), I, mc), digits, "pow", "2, i");
        // (1 + i)^i = e^(-pi/4) e^(i ln(2)/2)
        final BigDecimal size = DecimalMath.exp(pi.multiply(new BigDecimal("-0.25")), more);
        assertWithinOneUlp(new DecimalComplex(size.multiply(DecimalMath.cos(ln2.multiply(HALF), more)),
                        size.multiply(DecimalMath.sin(ln2.multiply(HALF), more))),
                DecimalComplexMath.pow(complex("1", "1"), I, mc), digits, "pow", "1 + i, i");
        assertWithinOneUlp(new DecimalComplex(rootHalf, rootHalf), DecimalComplexMath.pow(I, half, mc), digits, "pow",
                "i, 0.5");
        assertWithinOneUlp(new DecimalComplex(rootHalf, rootHalf.negate()),
                DecimalComplexMath.pow(I, half.negate(), mc), digits, "pow", "i, -0.5");
        assertValue("0", "1", DecimalComplexMath.pow(MINUS_ONE, half, mc));
        assertValue("0", "2", DecimalComplexMath.pow(complex("-4", "0"), half, mc));
        assertWithinOneUlp(complex("0", "-8"), DecimalComplexMath.pow(complex("-4", "0"), complex("1.5", "0"), mc),
                digits, "pow", "-4, 1.5");
        // The real function has no cube root by a power: here it is the principal one
        assertWithinOneUlp(new DecimalComplex(ONE, root3), DecimalComplexMath.pow(complex("-8", "0"), third, mc),
                digits, "pow", "-8, 1/3");
        assertWithinOneUlp(new DecimalComplex(HALF, root3.multiply(HALF).negate()),
                DecimalComplexMath.pow(complex("-1", "-1E-600"), third, mc), digits, "pow", "-1 - 1E-600i, 1/3");
    }

    @ParameterizedTest
    @ValueSource(ints = {50, 100, 500})
    void trigonometricFunctionsOfAnImaginaryNumberAreHyperbolicFunctions(final int digits) {
        final MathContext mc = new MathContext(digits);
        final MathContext more = new MathContext(digits + 30);
        for (final String text : List.of("2.5", "-0.001", "1000", "-37.25")) {
            final BigDecimal y = new BigDecimal(text);
            final DecimalComplex z = new DecimalComplex(ZERO, y);
            assertWithinOneUlp(new DecimalComplex(ZERO, DecimalMath.sinh(y, more)), DecimalComplexMath.sin(z, mc),
                    digits, "sin", z);
            assertWithinOneUlp(DecimalComplex.of(DecimalMath.cosh(y, more)), DecimalComplexMath.cos(z, mc), digits,
                    "cos", z);
            assertWithinOneUlp(new DecimalComplex(ZERO, DecimalMath.tanh(y, more)), DecimalComplexMath.tan(z, mc),
                    digits, "tan", z);
            assertWithinOneUlp(new DecimalComplex(ZERO, DecimalMath.sin(y, more)), DecimalComplexMath.sinh(z, mc),
                    digits, "sinh", z);
            assertWithinOneUlp(DecimalComplex.of(DecimalMath.cos(y, more)), DecimalComplexMath.cosh(z, mc), digits,
                    "cosh", z);
            assertWithinOneUlp(new DecimalComplex(ZERO, DecimalMath.tan(y, more)), DecimalComplexMath.tanh(z, mc),
                    digits, "tanh", z);
            assertWithinOneUlp(new DecimalComplex(ZERO, inverseHyperbolic(y.abs(), 1, more).multiply(
                    BigDecimal.valueOf(y.signum()))), DecimalComplexMath.asin(z, mc), digits, "asin", z);
        }
    }

    @ParameterizedTest
    @ValueSource(ints = {50, 100, 500})
    void asinAndAcosBeyondOneTakeTheLimitFromBelowAndBeyondMinusOneFromAbove(final int digits) {
        final MathContext mc = new MathContext(digits);
        final MathContext more = new MathContext(digits + 30);
        final BigDecimal pi = DecimalConstants.pi(more);
        final BigDecimal halfPi = pi.multiply(HALF);
        for (final String text : List.of("2", "1.000001", "1.5", "1E+10", "1.000000000000000000000000000001")) {
            final BigDecimal x = new BigDecimal(text);
            final BigDecimal size = inverseHyperbolic(x, -1, more);
            final DecimalComplex z = DecimalComplex.of(x);
            assertWithinOneUlp(new DecimalComplex(halfPi, size.negate()), DecimalComplexMath.asin(z, mc), digits,
                    "asin", z);
            assertWithinOneUlp(new DecimalComplex(ZERO, size), DecimalComplexMath.acos(z, mc), digits, "acos", z);
            assertWithinOneUlp(new DecimalComplex(halfPi.negate(), size), DecimalComplexMath.asin(z.negate(), mc),
                    digits, "asin", z.negate());
            assertWithinOneUlp(new DecimalComplex(pi, size.negate()), DecimalComplexMath.acos(z.negate(), mc), digits,
                    "acos", z.negate());
        }
        final DecimalComplex z = complex("0", "2.5");
        assertWithinOneUlp(new DecimalComplex(halfPi, inverseHyperbolic(z.im(), 1, more).negate()),
                DecimalComplexMath.acos(z, mc), digits, "acos", z);
    }

    @ParameterizedTest
    @ValueSource(ints = {50, 100, 500})
    void atanBeyondITakesTheLimitFromTheRightAndBeyondMinusIFromTheLeft(final int digits) {
        final MathContext mc = new MathContext(digits);
        final MathContext more = new MathContext(digits + 30);
        final BigDecimal halfPi = DecimalConstants.pi(more).multiply(HALF);
        // atan(iy) = i/2 ln((1 + y) / (1 - y)) between -i and i, and pi/2 + i/2 ln((y + 1) / (y - 1)) beyond i
        for (final String text : List.of("0.5", "0.999", "1E-10", "2", "1.000001", "1E+10")) {
            final BigDecimal y = new BigDecimal(text);
            final BigDecimal ratio = ONE.add(y).divide(ONE.subtract(y).abs(), more);
            final BigDecimal im = DecimalMath.ln(ratio, more).multiply(HALF);
            final BigDecimal re = y.compareTo(ONE) > 0 ? halfPi : ZERO;
            final DecimalComplex z = new DecimalComplex(ZERO, y);
            assertWithinOneUlp(new DecimalComplex(re, im), DecimalComplexMath.atan(z, mc), digits, "atan", z);
            assertWithinOneUlp(new DecimalComplex(re.negate(), im.negate()), DecimalComplexMath.atan(z.negate(), mc),
                    digits, "atan", z.negate());
        }
    }

    // ---- branch cuts ----

    @Test
    void aNumberOnTheOtherSideOfACutHasTheOtherValue() {
        final int digits = 30;
        final MathContext mc = new MathContext(digits);
        final MathContext more = new MathContext(digits + 30);
        final BigDecimal pi = DecimalConstants.pi(more);
        final BigDecimal halfPi = pi.multiply(HALF);
        final BigDecimal root3 = DecimalMath.sqrt(THREE, more);
        final BigDecimal acosh2 = inverseHyperbolic(TWO, -1, more);
        final BigDecimal atanhHalf = ln("3", more).multiply(HALF);
        final DecimalComplex third = DecimalComplex.of(ONE.divide(THREE, more));
        final Map<String, DecimalComplex> actual = new LinkedHashMap<>();
        final Map<String, DecimalComplex> expected = new LinkedHashMap<>();
        actual.put("sqrt", DecimalComplexMath.sqrt(complex("-4", "-1E-300"), mc));
        expected.put("sqrt", complex("0", "-2"));
        actual.put("cbrt", DecimalComplexMath.cbrt(complex("-8", "-1E-300"), mc));
        expected.put("cbrt", new DecimalComplex(ONE, root3.negate()));
        actual.put("log", DecimalComplexMath.log(complex("-1", "-1E-300"), mc));
        expected.put("log", new DecimalComplex(ZERO, pi.negate()));
        actual.put("log1p", DecimalComplexMath.log1p(complex("-2", "-1E-300"), mc));
        expected.put("log1p", new DecimalComplex(ZERO, pi.negate()));
        actual.put("log2", DecimalComplexMath.log2(complex("-8", "-1E-300"), mc));
        expected.put("log2", new DecimalComplex(THREE, pi.divide(DecimalConstants.ln2(more), more).negate()));
        actual.put("log10", DecimalComplexMath.log10(complex("-100", "-1E-300"), mc));
        expected.put("log10", new DecimalComplex(TWO, pi.divide(DecimalConstants.ln10(more), more).negate()));
        actual.put("pow 0.5", DecimalComplexMath.pow(complex("-4", "-1E-300"), DecimalComplex.of(HALF), mc));
        expected.put("pow 0.5", complex("0", "-2"));
        actual.put("pow 1/3", DecimalComplexMath.pow(complex("-8", "-1E-300"), third, mc));
        expected.put("pow 1/3", new DecimalComplex(ONE, root3.negate()));
        actual.put("asin above 2", DecimalComplexMath.asin(complex("2", "1E-300"), mc));
        expected.put("asin above 2", new DecimalComplex(halfPi, acosh2));
        actual.put("acos above 2", DecimalComplexMath.acos(complex("2", "1E-300"), mc));
        expected.put("acos above 2", new DecimalComplex(ZERO, acosh2.negate()));
        actual.put("asin below -2", DecimalComplexMath.asin(complex("-2", "-1E-300"), mc));
        expected.put("asin below -2", new DecimalComplex(halfPi.negate(), acosh2.negate()));
        actual.put("acos below -2", DecimalComplexMath.acos(complex("-2", "-1E-300"), mc));
        expected.put("acos below -2", new DecimalComplex(pi, acosh2));
        actual.put("atan left of 2i", DecimalComplexMath.atan(complex("-1E-300", "2"), mc));
        expected.put("atan left of 2i", new DecimalComplex(halfPi.negate(), atanhHalf));
        actual.put("atan right of -2i", DecimalComplexMath.atan(complex("1E-300", "-2"), mc));
        expected.put("atan right of -2i", new DecimalComplex(halfPi, atanhHalf.negate()));
        for (final Map.Entry<String, DecimalComplex> entry : expected.entrySet()) {
            assertWithinOneUlp(entry.getValue(), actual.get(entry.getKey()), digits, entry.getKey(), "");
        }
    }

    @Test
    void aNumberOnACutHasTheValueOfTheSideItBelongsTo() {
        final MathContext mc = new MathContext(30);
        final MathContext more = new MathContext(40);
        final Map<String, List<DecimalComplex>> pairs = new LinkedHashMap<>();
        pairs.put("sqrt", List.of(DecimalComplexMath.sqrt(complex("-4", "0"), more),
                DecimalComplexMath.sqrt(complex("-4", "1E-300"), mc)));
        pairs.put("cbrt", List.of(DecimalComplexMath.cbrt(complex("-8", "0"), more),
                DecimalComplexMath.cbrt(complex("-8", "1E-300"), mc)));
        pairs.put("log", List.of(DecimalComplexMath.log(complex("-2.5", "0"), more),
                DecimalComplexMath.log(complex("-2.5", "1E-300"), mc)));
        pairs.put("log1p", List.of(DecimalComplexMath.log1p(complex("-3.5", "0"), more),
                DecimalComplexMath.log1p(complex("-3.5", "1E-300"), mc)));
        pairs.put("log2", List.of(DecimalComplexMath.log2(complex("-2.5", "0"), more),
                DecimalComplexMath.log2(complex("-2.5", "1E-300"), mc)));
        pairs.put("log10", List.of(DecimalComplexMath.log10(complex("-2.5", "0"), more),
                DecimalComplexMath.log10(complex("-2.5", "1E-300"), mc)));
        pairs.put("asin", List.of(DecimalComplexMath.asin(complex("2", "0"), more),
                DecimalComplexMath.asin(complex("2", "-1E-300"), mc)));
        pairs.put("asin of a negative number", List.of(DecimalComplexMath.asin(complex("-2", "0"), more),
                DecimalComplexMath.asin(complex("-2", "1E-300"), mc)));
        pairs.put("acos", List.of(DecimalComplexMath.acos(complex("2", "0"), more),
                DecimalComplexMath.acos(complex("2", "-1E-300"), mc)));
        pairs.put("acos of a negative number", List.of(DecimalComplexMath.acos(complex("-2", "0"), more),
                DecimalComplexMath.acos(complex("-2", "1E-300"), mc)));
        pairs.put("atan", List.of(DecimalComplexMath.atan(complex("0", "2"), more),
                DecimalComplexMath.atan(complex("1E-300", "2"), mc)));
        pairs.put("atan below -i", List.of(DecimalComplexMath.atan(complex("0", "-2"), more),
                DecimalComplexMath.atan(complex("-1E-300", "-2"), mc)));
        pairs.put("pow", List.of(DecimalComplexMath.pow(complex("-2.5", "0"), complex("0.3", "0.1"), more),
                DecimalComplexMath.pow(complex("-2.5", "1E-300"), complex("0.3", "0.1"), mc)));
        for (final Map.Entry<String, List<DecimalComplex>> pair : pairs.entrySet()) {
            assertWithinOneUlp(pair.getValue().get(0), pair.getValue().get(1), 30, pair.getKey(), "");
        }
    }


    @Test
    void cbrtOfANegativeNumberIsThePrincipalRootAndNotTheRealOne() {
        final MathContext mc = new MathContext(34);
        final DecimalComplex root = DecimalComplexMath.cbrt(complex("-8", "0"), mc);
        assertWithinOneUlp(new DecimalComplex(ONE, DecimalMath.sqrt(THREE, new MathContext(50))), root, 34, "cbrt",
                -8);
        assertEquals(0, BigDecimal.valueOf(-2).compareTo(DecimalMath.cbrt(BigDecimal.valueOf(-8), mc)));
        assertEquals(DecimalComplex.of(DecimalMath.cbrt(BigDecimal.valueOf(8), mc)),
                DecimalComplexMath.cbrt(complex("8", "0"), mc));
        assertEquals(DecimalComplex.ZERO, DecimalComplexMath.cbrt(DecimalComplex.ZERO, mc));
        // Continuous from above
        assertWithinOneUlp(DecimalComplexMath.cbrt(complex("-7.25", "0"), new MathContext(50)),
                DecimalComplexMath.cbrt(complex("-7.25", "1E-100"), mc), 34, "cbrt", "-7.25 + 1E-100i");
    }

    @Test
    void aPartThatIsZeroByStructureIsExactlyZero() {
        final MathContext mc = new MathContext(30);
        final DecimalComplex imaginary = complex("0", "2.5");
        final DecimalComplex real = complex("2.5", "0");
        final List<DecimalComplex> imaginaryResults = List.of(
                DecimalComplexMath.sqrt(real.negate(), mc), DecimalComplexMath.sqrt(complex("-4", "0"), mc),
                DecimalComplexMath.acos(real, mc), DecimalComplexMath.asin(imaginary, mc),
                DecimalComplexMath.atan(complex("0", "0.5"), mc), DecimalComplexMath.sin(imaginary, mc),
                DecimalComplexMath.tan(imaginary, mc), DecimalComplexMath.sinh(imaginary, mc),
                DecimalComplexMath.tanh(imaginary, mc), DecimalComplexMath.log(I, mc),
                DecimalComplexMath.log(MINUS_ONE, mc), DecimalComplexMath.log2(MINUS_I, mc),
                DecimalComplexMath.log10(I, mc), DecimalComplexMath.log1p(complex("-2", "0"), mc),
                DecimalComplexMath.pow(complex("1", "1"), 2, mc), DecimalComplexMath.pow(I, 3, mc),
                DecimalComplexMath.pow(real.negate(), DecimalComplex.of(HALF), mc),
                DecimalComplexMath.signum(imaginary.negate(), mc));
        for (final DecimalComplex result : imaginaryResults) {
            assertEquals(ZERO, result.re(), result.toString());
            assertTrue(result.im().signum() != 0, result.toString());
        }
        final List<DecimalComplex> realResults = List.of(
                DecimalComplexMath.cos(imaginary, mc), DecimalComplexMath.cosh(imaginary, mc),
                DecimalComplexMath.pow(I, 2, mc), DecimalComplexMath.pow(I, complex("4", "0"), mc),
                DecimalComplexMath.pow(complex("1", "-1"), -4, mc), DecimalComplexMath.exp(real, mc),
                DecimalComplexMath.log(real, mc), DecimalComplexMath.sqrt(real, mc),
                DecimalComplexMath.cbrt(real, mc), DecimalComplexMath.signum(real.negate(), mc),
                DecimalComplexMath.atan(real.negate(), mc), DecimalComplexMath.asin(complex("-0.5", "0"), mc));
        for (final DecimalComplex result : realResults) {
            assertEquals(ZERO, result.im(), result.toString());
            assertTrue(result.re().signum() != 0, result.toString());
        }
    }

    // ---- identities ----

    /** Of which the error is that of the two functions, not that of the argument. */
    private static List<DecimalComplex> identityArguments(final int digits) {
        final List<DecimalComplex> numbers = new ArrayList<>(manyDigits(digits, digits > 100 ? 4 : 30));
        numbers.addAll(List.of(complex("0.3", "0.4"), complex("-1.5", "2.5"), complex("-7.25", "-0.001"),
                complex("2", "0"), complex("0", "-0.5"), complex("-0.25", "0"), complex("12.5", "-20.25")));
        return numbers;
    }

    /** With 15 more digits than are compared: the second function multiplies the error of the first. */
    @ParameterizedTest
    @ValueSource(ints = {20, 34, 100, 300})
    void aFunctionOfItsInverseIsTheNumber(final int digits) {
        final MathContext mc = new MathContext(digits + 15);
        final DecimalComplex two = complex("2", "0");
        final DecimalComplex ten = complex("10", "0");
        for (final DecimalComplex z : identityArguments(digits)) {
            assertClose(z, DecimalComplexMath.exp(DecimalComplexMath.log(z, mc), mc), digits, "exp(log)", z);
            final DecimalComplex sqrt = DecimalComplexMath.sqrt(z, mc);
            assertClose(z, Textbook.times(sqrt, sqrt), digits, "sqrt squared", z);
            assertTrue(sqrt.re().signum() > 0 || sqrt.re().signum() == 0 && sqrt.im().signum() >= 0, z.toString());
            final DecimalComplex cbrt = DecimalComplexMath.cbrt(z, mc);
            assertClose(z, Textbook.times(cbrt, Textbook.times(cbrt, cbrt)), digits, "cbrt cubed", z);
            assertClose(z, DecimalComplexMath.sin(DecimalComplexMath.asin(z, mc), mc), digits, "sin(asin)", z);
            assertClose(z, DecimalComplexMath.cos(DecimalComplexMath.acos(z, mc), mc), digits, "cos(acos)", z);
            assertClose(z, DecimalComplexMath.tan(DecimalComplexMath.atan(z, mc), mc), digits, "tan(atan)", z);
            assertClose(z, DecimalComplexMath.expm1(DecimalComplexMath.log1p(z, mc), mc), digits, "expm1(log1p)", z);
            assertClose(z, DecimalComplexMath.pow(two, DecimalComplexMath.log2(z, mc), mc), digits, "2^log2", z);
            assertClose(z, DecimalComplexMath.pow(ten, DecimalComplexMath.log10(z, mc), mc), digits, "10^log10", z);
        }
    }

    @ParameterizedTest
    @ValueSource(ints = {20, 34, 100, 300})
    void satisfiesTheIdentitiesOfTheTrigonometricAndHyperbolicFunctions(final int digits) {
        final MathContext mc = new MathContext(digits);
        final MathContext more = new MathContext(digits + 15);
        final DecimalComplex one = DecimalComplex.ONE;
        final DecimalComplex halfPi = DecimalComplex.of(DecimalConstants.pi(more).multiply(HALF));
        for (final DecimalComplex z : identityArguments(digits)) {
            final DecimalComplex sin = DecimalComplexMath.sin(z, more);
            final DecimalComplex cos = DecimalComplexMath.cos(z, more);
            final DecimalComplex sinh = DecimalComplexMath.sinh(z, more);
            final DecimalComplex cosh = DecimalComplexMath.cosh(z, more);
            // The squares cancel: what is left of their errors is as large as they are
            final DecimalComplex circular = Textbook.plus(Textbook.times(sin, sin), Textbook.times(cos, cos));
            assertSmall(Textbook.minus(circular, one), Textbook.squaredAbs(sin).add(Textbook.squaredAbs(cos)), digits,
                    "sin^2 + cos^2 - 1 of " + z);
            final DecimalComplex hyperbolic = Textbook.minus(Textbook.times(cosh, cosh), Textbook.times(sinh, sinh));
            assertSmall(Textbook.minus(hyperbolic, one), Textbook.squaredAbs(sinh).add(Textbook.squaredAbs(cosh)),
                    digits, "cosh^2 - sinh^2 - 1 of " + z);
            assertWithinOneUlp(Textbook.over(sin, cos, more), DecimalComplexMath.tan(z, mc), digits, "tan", z);
            assertWithinOneUlp(Textbook.over(sinh, cosh, more), DecimalComplexMath.tanh(z, mc), digits, "tanh", z);
            // sin(iz) = i sinh(z) and cos(iz) = cosh(z)
            final DecimalComplex turned = Textbook.timesI(z);
            assertWithinOneUlp(Textbook.timesI(sinh), DecimalComplexMath.sin(turned, mc), digits, "sin(iz)", z);
            assertWithinOneUlp(cosh, DecimalComplexMath.cos(turned, mc), digits, "cos(iz)", z);
            assertWithinOneUlp(Textbook.minus(halfPi, DecimalComplexMath.asin(z, more)),
                    DecimalComplexMath.acos(z, mc), digits, "pi/2 - asin", z);
            // atan(z) = asin(z / sqrt(1 + z^2)) off the imaginary axis
            if (z.re().signum() != 0) {
                final DecimalComplex root = DecimalComplexMath.sqrt(Textbook.plus(one, Textbook.times(z, z)), more);
                assertWithinOneUlp(DecimalComplexMath.asin(Textbook.over(z, root, more), more),
                        DecimalComplexMath.atan(z, mc), digits, "atan", z);
            }
        }
    }

    @ParameterizedTest
    @ValueSource(ints = {20, 34, 100, 300})
    void theFunctionsThatAreAccurateNearZeroAgreeWithThePlainOnes(final int digits) {
        final MathContext mc = new MathContext(digits);
        // The plain ones cancel as many digits as z is small
        final MathContext more = new MathContext(digits + 60);
        final List<DecimalComplex> numbers = identityArguments(digits);
        numbers.addAll(List.of(complex("1E-10", "-3E-12"), complex("-1E-25", "1E-10"), complex("0", "1E-18"),
                complex("-0.5", "0.5"), complex("-0.4999999999", "-0.5000000001"), complex("0.5", "0"),
                complex("-0.999999", "0.000001"), complex("-1.5", "0.8660254037844386467637231707529361834714")));
        final BigDecimal ln2 = DecimalConstants.ln2(more);
        final BigDecimal ln10 = DecimalConstants.ln10(more);
        for (final DecimalComplex z : numbers) {
            assertWithinOneUlp(Textbook.minus(DecimalComplexMath.exp(z, more), DecimalComplex.ONE),
                    DecimalComplexMath.expm1(z, mc), digits, "expm1", z);
            assertWithinOneUlp(DecimalComplexMath.log(Textbook.plus(DecimalComplex.ONE, z), more),
                    DecimalComplexMath.log1p(z, mc), digits, "log1p", z);
            final DecimalComplex log = DecimalComplexMath.log(z, more);
            assertWithinOneUlp(new DecimalComplex(log.re().divide(ln2, more), log.im().divide(ln2, more)),
                    DecimalComplexMath.log2(z, mc), digits, "log2", z);
            assertWithinOneUlp(new DecimalComplex(log.re().divide(ln10, more), log.im().divide(ln10, more)),
                    DecimalComplexMath.log10(z, mc), digits, "log10", z);
            assertWithinOneUlp(log.divide(DecimalComplexMath.log(I, more), more), DecimalComplexMath.logb(I, z, mc),
                    digits, "logb i", z);
        }
    }

    // ---- powers ----

    private static List<DecimalComplex> bases() {
        final List<DecimalComplex> bases = new ArrayList<>(manyDigits(34, 8));
        final String[][] parts = {{"0", "1"}, {"0", "-1"}, {"1", "1"}, {"-1", "1"}, {"0.6", "0.8"}, {"3", "-4"},
                {"-2.5", "0.5"}, {"-2", "0"}, {"2", "0"}, {"0.5", "0"}, {"-0.5", "0"}, {"1.00001", "0.00001"},
                {"0.99999", "-0.00002"}, {"1E-30", "1E-30"}, {"1E+30", "-1E-30"}, {"-7.25", "-0.001"}, {"-1", "1E-40"},
                {"-1", "-1E-40"}, {"10", "0"}, {"-1", "0"}, {"0", "2"}, {"0.1", "0.2"}, {"123.456", "-789.012"}};
        for (final String[] part : parts) {
            bases.add(complex(part[0], part[1]));
        }
        return bases;
    }

    private static List<DecimalComplex> exponents() {
        final List<DecimalComplex> exponents = new ArrayList<>();
        final String[][] parts = {{"2", "0"}, {"3", "0"}, {"-1", "0"}, {"-7", "0"}, {"10", "0"}, {"1000", "0"},
                {"-1000", "0"}, {"0.5", "0"}, {"-0.5", "0"}, {"1.5", "0"}, {"-2.5", "0"},
                {"0.3333333333333333333333333333333333333333333333333333", "0"}, {"0", "1"}, {"1", "1"},
                {"-2.5", "0.5"}, {"0", "1000"}, {"100", "100"}, {"12345.678", "0"}, {"1E+6", "0"}, {"999999999", "0"},
                {"1E+9", "0"}, {"-123456789012", "0"}, {"98765432109876543", "0"}, {"1E+18", "0"}, {"1E+25", "0"},
                {"1E-30", "0"}, {"1E-30", "1E-30"}, {"2", "1E-30"}, {"0.001", "-0.001"}, {"-3", "7.5"},
                {"1000000.5", "0"}, {"2.0", "0"}, {"0", "-1E+6"}, {"1", "0"}};
        for (final String[] part : parts) {
            exponents.add(complex(part[0], part[1]));
        }
        return exponents;
    }

    /** exponent * log(base), roughly. */
    private static DecimalComplex product(final DecimalComplex base, final DecimalComplex exponent) {
        return Textbook.times(exponent, Textbook.log(base, MathContext.DECIMAL64));
    }

    /** As {@link #ample}, and the digits before the point of {@code exponent * log(base)}: they are lost. */
    private static MathContext ampleForPower(final int digits, final DecimalComplex base,
            final DecimalComplex exponent) {
        final DecimalComplex product = product(base, exponent);
        final int lost = Math.max(0, Math.max(exponent(product.re()), exponent(product.im())) + 1);
        return new MathContext(ample(digits, base, exponent).getPrecision() + lost, RoundingMode.HALF_EVEN);
    }

    @ParameterizedTest
    @ValueSource(ints = {20, 34})
    void powIsWithinOneUlpOfTheExponentialOfTheLogarithm(final int digits) {
        final MathContext mc = new MathContext(digits);
        // Larger powers come close to the exponent range of BigDecimal, which is about 4.9E+9 here
        final BigDecimal largest = new BigDecimal("2E+9");
        for (final DecimalComplex base : bases()) {
            for (final DecimalComplex exponent : exponents()) {
                if (product(base, exponent).re().abs().compareTo(largest) > 0) {
                    continue;
                }
                final DecimalComplex expected = Textbook.pow(base, exponent, ampleForPower(digits, base, exponent));
                final String argument = base + ", " + exponent;
                assertWithinOneUlp(expected, DecimalComplexMath.pow(base, exponent, mc), digits, "pow", argument);
                final BigDecimal power = exponent.re();
                if (exponent.isReal() && power.stripTrailingZeros().scale() <= 0
                        && power.abs().compareTo(BigDecimal.valueOf(Integer.MAX_VALUE)) <= 0) {
                    assertEquals(DecimalComplexMath.pow(base, exponent, mc),
                            DecimalComplexMath.pow(base, power.intValueExact(), mc), argument);
                }
            }
        }
    }

    @Test
    void aWholePowerOfANumberCloseToTheUnitCircleIsWithinOneUlp() {
        final Random random = new Random(SEED);
        for (final int digits : new int[] {20, 34}) {
            final MathContext mc = new MathContext(digits);
            for (int i = 0; i < 150; i++) {
                // On the circle, or as far from it as lets the power grow by a few thousand digits
                final int exponent = (int) Math.pow(10d, 9.3 * random.nextDouble()) * (random.nextBoolean() ? 1 : -1);
                final BigDecimal size = ONE.add(new BigDecimal(random.nextGaussian() / Math.abs(exponent)));
                final BigDecimal angle = new BigDecimal(2d * Math.PI * random.nextDouble());
                final MathContext given = new MathContext(1 + random.nextInt(2 * digits));
                final DecimalComplex base = new DecimalComplex(size.multiply(DecimalMath.cos(angle, given), given),
                        size.multiply(DecimalMath.sin(angle, given), given));
                final DecimalComplex whole = DecimalComplex.of(BigDecimal.valueOf(exponent));
                final DecimalComplex expected = Textbook.pow(base, whole, ampleForPower(digits, base, whole));
                assertWithinOneUlp(expected, DecimalComplexMath.pow(base, exponent, mc), digits, "pow",
                        base + ", " + exponent);
            }
        }
    }

    @Test
    void aWholePowerIsMultipliedOutExactly() {
        final MathContext mc = new MathContext(20);
        assertValue("-1", "0", DecimalComplexMath.pow(I, 2, mc));
        assertValue("-1", "0", DecimalComplexMath.pow(I, complex("2", "0"), mc));
        assertValue("-1", "0", DecimalComplexMath.pow(I, complex("2.000", "0"), mc));
        assertValue("0", "-1", DecimalComplexMath.pow(I, 3, mc));
        assertValue("1", "0", DecimalComplexMath.pow(I, 4, mc));
        assertValue("0", "-1", DecimalComplexMath.pow(I, -1, mc));
        assertValue("-1", "0", DecimalComplexMath.pow(I, complex("-2", "0"), mc));
        assertValue("0", "2", DecimalComplexMath.pow(complex("1", "1"), 2, mc));
        assertValue("-4", "0", DecimalComplexMath.pow(complex("1", "1"), complex("4", "0"), mc));
        assertValue("0", "32", DecimalComplexMath.pow(complex("1", "1"), 10, mc));
        assertValue("0", "32", DecimalComplexMath.pow(complex("1", "1"), complex("1E+1", "0"), mc));
        assertValue("-1125899906842624", "0", DecimalComplexMath.pow(complex("1", "1"), 100, mc));
        assertValue("122", "-597", DecimalComplexMath.pow(complex("2", "3"), 5, mc));
        assertValue("-7", "-24", DecimalComplexMath.pow(complex("3", "-4"), 2, mc));
        assertValue("0", "0.5", DecimalComplexMath.pow(complex("1", "-1"), -2, mc));
        assertValue("-0.25", "0", DecimalComplexMath.pow(complex("1", "1"), complex("-4", "0"), mc));
        assertValue("-0.125", "0", DecimalComplexMath.pow(complex("-2", "0"), complex("-3", "0"), mc));
        assertValue("0.0625", "0", DecimalComplexMath.pow(complex("0.5", "0.5"), 8, mc));
        assertValue("-0.11", "0.6", DecimalComplexMath.pow(complex("0.5", "0.6"), 2, mc));
        // Far beyond what plain multiplication does in a lifetime
        assertValue("1", "0", DecimalComplexMath.pow(I, complex("1000000000", "0"), mc));
        assertValue("0", "-1", DecimalComplexMath.pow(I, complex("999999999999999999", "0"), mc));
        assertValue("0", "-1", DecimalComplexMath.pow(I, Integer.MAX_VALUE, mc));
        assertValue("1", "0", DecimalComplexMath.pow(I, Integer.MIN_VALUE, mc));
        assertValue("0", "1", DecimalComplexMath.pow(MINUS_I, complex("-100000000000000001", "0"), mc));
        assertValue("-0.0004", "0", DecimalComplexMath.pow(complex("0.1", "-0.1"), 4, mc));
    }

    private static DecimalComplex multipliedOut(final DecimalComplex base, final int exponent) {
        DecimalComplex power = base;
        for (int factor = 1; factor < exponent; factor++) {
            power = Textbook.times(power, base);
        }
        return power;
    }

    private static int significantDigits(final BigDecimal x) {
        return x.stripTrailingZeros().precision();
    }

    @Test
    void aWholePowerIsExactAsLongAsItHasNoMoreDigitsThanThePrecision() {
        final Random random = new Random(SEED);
        final int digits = 34;
        final MathContext mc = new MathContext(digits);
        for (int i = 0; i < 300; i++) {
            // Parts like -7, 0.4 or 30
            final DecimalComplex base = new DecimalComplex(
                    BigDecimal.valueOf(random.nextInt(19) - 9L, random.nextInt(3) - 1),
                    BigDecimal.valueOf(random.nextInt(19) - 9L, random.nextInt(3) - 1));
            final int exponent = 2 + random.nextInt(14);
            final DecimalComplex exact = multipliedOut(base, exponent);
            final DecimalComplex whole = DecimalComplex.of(BigDecimal.valueOf(exponent));
            final String argument = base + ", " + exponent;
            for (final DecimalComplex power : List.of(DecimalComplexMath.pow(base, exponent, mc),
                    DecimalComplexMath.pow(base, whole, mc))) {
                if (significantDigits(exact.re()) <= digits && significantDigits(exact.im()) <= digits) {
                    assertTrue(isSame(exact, power), () -> argument + ": expected " + exact + " but was " + power);
                } else {
                    assertWithinOneUlp(exact, power, digits, "pow", argument);
                }
            }
            if (!base.isZero()) {
                assertWithinOneUlp(Textbook.over(DecimalComplex.ONE, exact, new MathContext(digits + 30)),
                        DecimalComplexMath.pow(base, -exponent, mc), digits, "pow", base + ", -" + exponent);
            }
        }
    }

    @Test
    void aNegativeWholePowerThatHasABigDecimalIsNotAnOverflow() {
        final int digits = 20;
        final MathContext mc = new MathContext(digits);
        final DecimalComplex base = complex("3", "4");
        final DecimalComplex exponent = complex("-1600000000", "0");
        // As large as 5^-1600000000, which is 1.15E-1118352007
        final DecimalComplex expected = Textbook.pow(base, exponent, ampleForPower(digits, base, exponent));
        assertWithinOneUlp(expected, DecimalComplexMath.pow(base, -1600000000, mc), digits, "pow", "3 + 4i as int");
        assertWithinOneUlp(expected, DecimalComplexMath.pow(base, exponent, mc), digits, "pow", "3 + 4i");
    }

    @Test
    void theExponentOneHalfIsTheSquareRoot() {
        final MathContext mc = new MathContext(25);
        for (final DecimalComplex base : List.of(complex("-4", "0"), complex("3", "4"), complex("-1.5", "-2.5"),
                complex("0", "1E+300"), complex("1E-300", "-1E-300"), complex("-1E+300", "-1E-300"))) {
            assertEquals(DecimalComplexMath.sqrt(base, mc), DecimalComplexMath.pow(base, DecimalComplex.of(HALF), mc));
            assertEquals(DecimalComplexMath.sqrt(base, mc), DecimalComplexMath.pow(base, complex("0.500", "0"), mc));
        }
    }

    @Test
    void anyNumberToThePowerOfZeroIsOne() {
        final MathContext mc = new MathContext(25);
        for (final DecimalComplex base : List.of(DecimalComplex.ZERO, DecimalComplex.ONE, I, complex("-1.5", "2.5"),
                complex("1E+300", "-1E+300"), complex("1E-300", "0"), complex("-2", "0"))) {
            assertEquals(DecimalComplex.ONE, DecimalComplexMath.pow(base, 0, mc), base.toString());
            for (final String zero : List.of("0", "0.000", "0E+20")) {
                assertEquals(DecimalComplex.ONE, DecimalComplexMath.pow(base, complex(zero, "0"), mc), base.toString());
            }
        }
    }

    @Test
    void zeroToAPowerWithAPositiveRealPartIsZero() {
        final MathContext mc = new MathContext(25);
        for (final DecimalComplex exponent : List.of(DecimalComplex.ONE, complex("0.5", "0"), complex("1E-300", "0"),
                complex("3", "0"), complex("1", "1"), complex("0.25", "-100"), complex("2000.5", "0"),
                complex("1E-300", "1E+300"), complex("1E+30", "0"))) {
            assertEquals(DecimalComplex.ZERO, DecimalComplexMath.pow(DecimalComplex.ZERO, exponent, mc),
                    exponent.toString());
            assertEquals(DecimalComplex.ZERO, DecimalComplexMath.pow(complex("0.00", "0E-9"), exponent, mc),
                    exponent.toString());
        }
        assertEquals(DecimalComplex.ZERO, DecimalComplexMath.pow(DecimalComplex.ZERO, Integer.MAX_VALUE, mc));
        for (final DecimalComplex exponent : List.of(MINUS_ONE, I, MINUS_I, complex("-1", "1"), complex("0", "-2.5"),
                complex("-1E-300", "5"), complex("-0.5", "0"))) {
            assertThrows(ArithmeticException.class,
                    () -> DecimalComplexMath.pow(DecimalComplex.ZERO, exponent, mc), exponent.toString());
        }
        assertThrows(ArithmeticException.class, () -> DecimalComplexMath.pow(DecimalComplex.ZERO, -1, mc));
        assertThrows(ArithmeticException.class,
                () -> DecimalComplexMath.pow(DecimalComplex.ZERO, Integer.MIN_VALUE, mc));
    }

    @ParameterizedTest
    @ValueSource(ints = {20, 34})
    void logbIsWithinOneUlpOfTheQuotientOfTheLogarithms(final int digits) {
        final MathContext mc = new MathContext(digits);
        final List<DecimalComplex> numbers = bases();
        final List<DecimalComplex> logarithms = new ArrayList<>();
        for (final DecimalComplex number : numbers) {
            logarithms.add(Textbook.log(number, ample(digits + 20, number)));
        }
        final MathContext more = new MathContext(digits + 20);
        for (int base = 0; base < numbers.size(); base++) {
            for (int x = 0; x < numbers.size(); x++) {
                assertWithinOneUlp(Textbook.over(logarithms.get(x), logarithms.get(base), more),
                        DecimalComplexMath.logb(numbers.get(base), numbers.get(x), mc), digits, "logb",
                        numbers.get(base) + ", " + numbers.get(x));
            }
        }
    }

    // ---- far from the axes ----

    @ParameterizedTest
    @ValueSource(ints = {5, 20, 34})
    void tanhFarFromTheImaginaryAxisIsOneWithASmallImaginaryPart(final int digits) {
        final MathContext mc = new MathContext(digits);
        final MathContext more = new MathContext(digits + 30);
        final BigDecimal far = BigDecimal.valueOf(100);
        // Also on both sides of the place where sinh and cosh are no longer worked out
        for (final String text : List.of("25.9", "26.1", "40", "55.9", "56", "56.1", "83.9", "84", "84.1", "100",
                "1000", "1E+6")) {
            for (final String angle : List.of("1", "-0.5", "2.5", "1E-20", "100")) {
                final BigDecimal x = new BigDecimal(text);
                final BigDecimal y = new BigDecimal(angle);
                // tanh(z) = (1 - w) / (1 + w) with w = e^(-2z), which is 1 - 2w when w^2 is far too small to count
                final BigDecimal decay = DecimalMath.exp(x.multiply(TWO).negate(), more);
                final DecimalComplex w = new DecimalComplex(decay.multiply(DecimalMath.cos(y.multiply(TWO), more)),
                        decay.multiply(DecimalMath.sin(y.multiply(TWO), more)).negate());
                final DecimalComplex one = DecimalComplex.ONE;
                final DecimalComplex expected = x.compareTo(far) < 0
                        ? Textbook.over(Textbook.minus(one, w), Textbook.plus(one, w), more)
                        : new DecimalComplex(ONE.subtract(w.re().multiply(TWO), more), w.im().multiply(TWO).negate());
                final DecimalComplex z = new DecimalComplex(x, y);
                final DecimalComplex tanh = DecimalComplexMath.tanh(z, mc);
                assertWithinOneUlp(expected, tanh, digits, "tanh", z);
                if (x.compareTo(far) >= 0) {
                    // The small part has all its digits here
                    assertWithinOneUlp(DecimalComplex.of(expected.im()), DecimalComplex.of(tanh.im()), digits,
                            "the imaginary part of tanh", z);
                }
                assertEquals(tanh.negate(), DecimalComplexMath.tanh(z.negate(), mc));
                assertEquals(tanh.conjugate(), DecimalComplexMath.tanh(z.conjugate(), mc));
                // tan(z) = -i tanh(iz)
                assertWithinOneUlp(new DecimalComplex(expected.im(), expected.re().negate()),
                        DecimalComplexMath.tan(new DecimalComplex(y, x.negate()), mc), digits, "tan", z);
            }
        }
    }

    @Test
    void tanhAndTanHaveNoSmallPartWhereThatIsBelowTheExponentRange() {
        final MathContext mc = new MathContext(20);
        assertValue("1", "0", DecimalComplexMath.tanh(complex("1E+10", "1"), mc));
        assertValue("-1", "0", DecimalComplexMath.tanh(complex("-1E+500", "-2.5"), mc));
        assertValue("0", "1", DecimalComplexMath.tan(complex("1", "1E+500"), mc));
        assertValue("0", "-1", DecimalComplexMath.tan(complex("-2.5", "-1E+10"), mc));
        // Just inside the range: e^(-2E+9) is 1.56E-868588964
        final DecimalComplex inside = DecimalComplexMath.tanh(complex("1E+9", "1"), mc);
        assertEquals(0, ONE.compareTo(inside.re()));
        assertEquals(-868588964, exponent(inside.im()));
        assertEquals(1, inside.im().signum());
    }

    @Test
    void directedRoundingOfTanhFarFromTheImaginaryAxisIsOnTheRightSideOfOne() {
        // The real part is 1 - 2 cos(2y) e^(-2x): below 1 for y = 0.1 and above it for y = 1.5
        final BigDecimal below = new BigDecimal("0.99999999999999999999");
        final BigDecimal above = new BigDecimal("1.0000000000000000001");
        final MathContext floor = new MathContext(20, RoundingMode.FLOOR);
        final MathContext ceiling = new MathContext(20, RoundingMode.CEILING);
        for (final String x : List.of("100", "1000", "1E+10")) {
            assertEquals(0, below.compareTo(DecimalComplexMath.tanh(complex(x, "0.1"), floor).re()));
            assertEquals(0, ONE.compareTo(DecimalComplexMath.tanh(complex(x, "0.1"), ceiling).re()));
            assertEquals(0, ONE.compareTo(DecimalComplexMath.tanh(complex(x, "1.5"), floor).re()));
            assertEquals(0, above.compareTo(DecimalComplexMath.tanh(complex(x, "1.5"), ceiling).re()));
            assertEquals(0, below.negate().compareTo(DecimalComplexMath.tanh(complex("-" + x, "0.1"), ceiling).re()));
            assertEquals(0, below.compareTo(DecimalComplexMath.tan(complex("0.1", x), floor).im()));
        }
    }

    @Test
    void largeArgumentsOfTheExponentialFunctionsKeepAllDigits() {
        final int digits = 30;
        final MathContext mc = new MathContext(digits);
        final MathContext more = new MathContext(digits + 30);
        final BigDecimal thousand = BigDecimal.valueOf(1000);
        final BigDecimal sine = DecimalMath.sin(ONE, more);
        final BigDecimal cosine = DecimalMath.cos(ONE, more);
        final BigDecimal sinh = DecimalMath.sinh(thousand, more);
        final BigDecimal cosh = DecimalMath.cosh(thousand, more);
        final DecimalComplex up = complex("1", "1000");
        final DecimalComplex right = complex("1000", "1");
        assertWithinOneUlp(new DecimalComplex(sine.multiply(cosh), cosine.multiply(sinh)),
                DecimalComplexMath.sin(up, mc), digits, "sin", up);
        assertWithinOneUlp(new DecimalComplex(cosine.multiply(cosh), sine.multiply(sinh).negate()),
                DecimalComplexMath.cos(up, mc), digits, "cos", up);
        assertWithinOneUlp(new DecimalComplex(sinh.multiply(cosine), cosh.multiply(sine)),
                DecimalComplexMath.sinh(right, mc), digits, "sinh", right);
        assertWithinOneUlp(new DecimalComplex(cosh.multiply(cosine), sinh.multiply(sine)),
                DecimalComplexMath.cosh(right, mc), digits, "cosh", right);
        final BigDecimal size = DecimalMath.exp(thousand, more);
        assertWithinOneUlp(new DecimalComplex(size.multiply(cosine), size.multiply(sine)),
                DecimalComplexMath.exp(right, mc), digits, "exp", right);
        // The angle has 21 digits before the point
        final BigDecimal angle = new BigDecimal("123456789012345678901.25");
        final DecimalComplex far = new DecimalComplex(ONE, angle);
        final BigDecimal e = DecimalConstants.e(more);
        assertWithinOneUlp(new DecimalComplex(e.multiply(DecimalMath.cos(angle, more)),
                e.multiply(DecimalMath.sin(angle, more))), DecimalComplexMath.exp(far, mc), digits, "exp", far);
        // 2^(1E+20 i) turns by 1E+20 ln(2)
        final BigDecimal turned = DecimalConstants.ln2(new MathContext(digits + 60)).scaleByPowerOfTen(20);
        assertWithinOneUlp(new DecimalComplex(DecimalMath.cos(turned, more), DecimalMath.sin(turned, more)),
                DecimalComplexMath.pow(complex("2", "0"), complex("0", "1E+20"), mc), digits, "pow", "2, 1E+20i");
    }

    // ---- exceptions ----

    @Test
    void thePrecisionZeroIsRefused() {
        final MathContext unlimited = MathContext.UNLIMITED;
        for (final DecimalComplex z : List.of(complex("1.5", "-2.5"), complex("0.5", "0"), complex("0", "-0.5"))) {
            for (final Unary unary : Unary.values()) {
                assertThrows(IllegalArgumentException.class, () -> unary.function.apply(z, unlimited),
                        unary + "(" + z + ")");
            }
            assertThrows(IllegalArgumentException.class, () -> DecimalComplexMath.abs(z, unlimited));
            assertThrows(IllegalArgumentException.class, () -> DecimalComplexMath.arg(z, unlimited));
            assertThrows(IllegalArgumentException.class, () -> DecimalComplexMath.logb(z, z, unlimited));
            assertThrows(IllegalArgumentException.class, () -> DecimalComplexMath.pow(z, z, unlimited));
            assertThrows(IllegalArgumentException.class, () -> DecimalComplexMath.pow(z, I, unlimited));
            assertThrows(IllegalArgumentException.class, () -> DecimalComplexMath.pow(z, 2, unlimited));
            assertThrows(IllegalArgumentException.class, () -> DecimalComplexMath.pow(z, 0, unlimited));
        }
    }

    @Test
    void whereThereIsNoValueAnArithmeticExceptionIsThrown() {
        final MathContext mc = new MathContext(20);
        final DecimalComplex zero = complex("0.00", "0E-10");
        final DecimalComplex five = complex("5", "0");
        final List<Executable> calls = List.of(
                () -> DecimalComplexMath.log(DecimalComplex.ZERO, mc), () -> DecimalComplexMath.log(zero, mc),
                () -> DecimalComplexMath.log2(DecimalComplex.ZERO, mc), () -> DecimalComplexMath.log10(zero, mc),
                () -> DecimalComplexMath.log1p(MINUS_ONE, mc),
                () -> DecimalComplexMath.log1p(complex("-1.000", "0"), mc),
                () -> DecimalComplexMath.atan(I, mc), () -> DecimalComplexMath.atan(MINUS_I, mc),
                () -> DecimalComplexMath.atan(complex("0.0", "1.000"), mc),
                () -> DecimalComplexMath.logb(DecimalComplex.ONE, five, mc),
                () -> DecimalComplexMath.logb(DecimalComplex.ONE, five.negate(), mc),
                () -> DecimalComplexMath.logb(DecimalComplex.ONE, I, mc),
                () -> DecimalComplexMath.logb(complex("1.00", "0.0"), I, mc),
                () -> DecimalComplexMath.logb(DecimalComplex.ZERO, five, mc),
                () -> DecimalComplexMath.logb(DecimalComplex.ZERO, I, mc),
                () -> DecimalComplexMath.logb(five, DecimalComplex.ZERO, mc),
                () -> DecimalComplexMath.logb(I, DecimalComplex.ZERO, mc),
                () -> DecimalComplexMath.logb(five.negate(), zero, mc));
        for (int i = 0; i < calls.size(); i++) {
            assertThrows(ArithmeticException.class, calls.get(i), "call " + i);
        }
    }

    @Test
    void rightNextToAPlaceWithoutAValueThereIsOne() {
        final int digits = 20;
        final MathContext mc = new MathContext(digits);
        final MathContext more = new MathContext(60);
        final BigDecimal halfPi = DecimalConstants.pi(more).multiply(HALF);
        final BigDecimal ln10 = DecimalConstants.ln10(more);
        final BigDecimal large = ln10.multiply(BigDecimal.valueOf(-300));
        assertWithinOneUlp(new DecimalComplex(large, halfPi), DecimalComplexMath.log(complex("0", "1E-300"), mc),
                digits, "log", "1E-300i");
        assertWithinOneUlp(new DecimalComplex(large, halfPi.negate()),
                DecimalComplexMath.log1p(complex("-1", "-1E-300"), mc), digits, "log1p", "-1 - 1E-300i");
        // atan(i + d) = pi/4 + i/2 ln(2 / d) and atan(i + di) = pi/2 + i/2 ln(2 / d) for a small d
        final BigDecimal im = DecimalConstants.ln2(more).subtract(large).multiply(HALF);
        assertWithinOneUlp(new DecimalComplex(halfPi.multiply(HALF), im),
                DecimalComplexMath.atan(complex("1E-300", "1"), mc), digits, "atan", "i + 1E-300");
        assertWithinOneUlp(new DecimalComplex(halfPi.multiply(HALF).negate(), im.negate()),
                DecimalComplexMath.atan(complex("-1E-300", "-1"), mc), digits, "atan", "-i - 1E-300");
        assertWithinOneUlp(new DecimalComplex(halfPi, im), DecimalComplexMath.atan(new DecimalComplex(ZERO,
                ONE.add(new BigDecimal("1E-300"))), mc), digits, "atan", "i + 1E-300i");
        assertWithinOneUlp(new DecimalComplex(ZERO, im), DecimalComplexMath.atan(new DecimalComplex(ZERO,
                ONE.subtract(new BigDecimal("1E-300"))), mc), digits, "atan", "i - 1E-300i");
        // The logarithm to a base next to 1 is large
        assertWithinOneUlp(new DecimalComplex(ZERO, ln10.scaleByPowerOfTen(300).negate()),
                DecimalComplexMath.logb(complex("1", "1E-300"), complex("10", "0"), mc), digits, "logb",
                "1 + 1E-300i");
    }

    @Test
    void asinAndAcosOfAHugeNumberAreAsFastAsItsLogarithm() {
        final int digits = 20;
        final MathContext mc = new MathContext(digits);
        final MathContext more = new MathContext(digits + 20);
        final BigDecimal halfPi = DecimalConstants.pi(more).multiply(HALF);
        // acosh(x) is ln(2x) for a large x
        final BigDecimal size = DecimalConstants.ln10(more).multiply(BigDecimal.valueOf(10_000_000))
                .add(DecimalConstants.ln2(more));
        final DecimalComplex huge = complex("1E+10000000", "0");
        assertTimeoutPreemptively(Duration.ofSeconds(1), () -> {
            assertWithinOneUlp(DecimalComplex.of(size), DecimalComplexMath.log(Textbook.scaled(huge, TWO), mc),
                    digits, "log", "2E+10000000");
            assertWithinOneUlp(new DecimalComplex(halfPi, size.negate()), DecimalComplexMath.asin(huge, mc), digits,
                    "asin", huge);
            assertWithinOneUlp(new DecimalComplex(ZERO, size), DecimalComplexMath.acos(huge, mc), digits, "acos",
                    huge);
        });
    }

    @Test
    void aResultBeyondTheExponentRangeOfBigDecimalIsAnArithmeticException() {
        final MathContext mc = new MathContext(20);
        final DecimalComplex right = complex("1E+10", "1");
        final DecimalComplex up = complex("1", "1E+10");
        final List<Executable> calls = List.of(
                () -> DecimalComplexMath.exp(complex("1E+10", "0"), mc), () -> DecimalComplexMath.exp(right, mc),
                () -> DecimalComplexMath.exp(right.negate(), mc), () -> DecimalComplexMath.expm1(right, mc),
                () -> DecimalComplexMath.sinh(right, mc), () -> DecimalComplexMath.cosh(right.negate(), mc),
                () -> DecimalComplexMath.sin(up, mc), () -> DecimalComplexMath.cos(up.negate(), mc),
                () -> DecimalComplexMath.pow(complex("10", "1"), complex("1E+10", "0"), mc),
                () -> DecimalComplexMath.pow(complex("10", "1"), complex("1E+10", "1"), mc),
                () -> DecimalComplexMath.pow(complex("10", "1"), complex("-1E+30", "0.5"), mc),
                () -> DecimalComplexMath.pow(I, complex("0", "1E+10"), mc),
                () -> DecimalComplexMath.pow(complex("1E-5", "1E-5"), Integer.MAX_VALUE, mc),
                () -> DecimalComplexMath.pow(complex("1E+5", "1E-5"), Integer.MAX_VALUE, mc));
        for (int i = 0; i < calls.size(); i++) {
            assertThrows(ArithmeticException.class, calls.get(i), "call " + i);
        }
    }

    @Test
    void anAngleThatIsTooLargeIsAnArithmeticException() {
        final MathContext mc = new MathContext(20);
        final DecimalComplex up = complex("1", "1E+10000");
        final DecimalComplex right = complex("1E+10000", "1");
        final List<Executable> calls = List.of(
                () -> DecimalComplexMath.exp(up, mc), () -> DecimalComplexMath.expm1(up, mc),
                () -> DecimalComplexMath.sinh(up, mc), () -> DecimalComplexMath.cosh(up, mc),
                () -> DecimalComplexMath.tanh(up, mc), () -> DecimalComplexMath.sin(right, mc),
                () -> DecimalComplexMath.cos(right, mc), () -> DecimalComplexMath.tan(right, mc),
                () -> DecimalComplexMath.pow(complex("10", "0"), up, mc),
                () -> DecimalComplexMath.pow(I, right, mc));
        for (int i = 0; i < calls.size(); i++) {
            assertThrows(ArithmeticException.class, calls.get(i), "call " + i);
        }
        // Just below the limit
        assertTrue(DecimalComplexMath.exp(complex("1", "9E+9999"), mc).re().abs().compareTo(THREE) < 0);
    }

    @Test
    void theRoundingModeUnnecessaryGivesAnExactResultOrAnArithmeticException() {
        final MathContext mc = new MathContext(10, RoundingMode.UNNECESSARY);
        assertValue("-1", "0", DecimalComplexMath.pow(I, 2, mc));
        assertValue("0", "32", DecimalComplexMath.pow(complex("1", "1"), complex("10", "0"), mc));
        assertValue("0", "2", DecimalComplexMath.sqrt(complex("-4", "0"), mc));
        assertValue("-1", "0", DecimalComplexMath.signum(complex("-4", "0"), mc));
        assertThrows(ArithmeticException.class, () -> DecimalComplexMath.sqrt(complex("1", "1"), mc));
        assertThrows(ArithmeticException.class, () -> DecimalComplexMath.exp(I, mc));
        assertThrows(ArithmeticException.class, () -> DecimalComplexMath.pow(complex("1.5", "1"), 50, mc));
    }

    // ---- abs and arg ----

    @ParameterizedTest
    @ValueSource(ints = {1, 5, 20, 34})
    void absAndArgAreWithinOneUlp(final int digits) {
        final MathContext mc = new MathContext(digits);
        final List<DecimalComplex> numbers = arguments(digits);
        numbers.addAll(extreme(500));
        // Neither formula cancels
        final MathContext more = new MathContext(digits + 60);
        for (final DecimalComplex z : numbers) {
            final BigDecimal abs = DecimalComplexMath.abs(z, mc);
            final BigDecimal arg = DecimalComplexMath.arg(z, mc);
            assertWithinOneUlp(DecimalComplex.of(Textbook.abs(z, more)), DecimalComplex.of(abs), digits, "abs", z);
            assertWithinOneUlp(DecimalComplex.of(Textbook.arg(z, more)), DecimalComplex.of(arg), digits, "arg", z);
        }
    }

    @Test
    void theAngleOfTheNegativeRealAxisIsPiAndThatOfZeroIsZero() {
        final MathContext mc = new MathContext(40);
        assertEquals(DecimalConstants.pi(mc), DecimalComplexMath.arg(complex("-1E-500", "0"), mc));
        assertEquals(DecimalConstants.pi(mc), DecimalComplexMath.log(complex("-1E+500", "0"), mc).im());
        assertEquals(0, DecimalComplexMath.arg(DecimalComplex.ZERO, mc).signum());
        assertEquals(DecimalComplex.ZERO, DecimalComplexMath.signum(DecimalComplex.ZERO, mc));
        assertEquals(-1, DecimalComplexMath.arg(complex("-1E+500", "-1E-500"), mc).signum());
    }

    // ---- arguments ----

    /** All four quadrants and both axes. */
    static List<DecimalComplex> ordinary() {
        final List<BigDecimal> parts = new ArrayList<>();
        for (final String text : List.of("0", "0.001", "0.3", "1", "1.5", "7.25", "30.5")) {
            final BigDecimal part = new BigDecimal(text);
            parts.add(part);
            if (part.signum() != 0) {
                parts.add(part.negate());
            }
        }
        final List<DecimalComplex> numbers = new ArrayList<>();
        for (final BigDecimal re : parts) {
            for (final BigDecimal im : parts) {
                numbers.add(new DecimalComplex(re, im));
            }
        }
        return numbers;
    }

    /** Around 0 and the branch points 1, -1, i and -i, on the cuts and on both sides of them. */
    static List<DecimalComplex> nearBranchPoints() {
        final List<BigDecimal> offsets = new ArrayList<>(List.of(ZERO));
        for (final String text : List.of("1E-3", "1E-12", "1E-40")) {
            offsets.add(new BigDecimal(text));
            offsets.add(new BigDecimal(text).negate());
        }
        final List<DecimalComplex> numbers = new ArrayList<>();
        for (final DecimalComplex centre : List.of(DecimalComplex.ZERO, DecimalComplex.ONE, MINUS_ONE, I, MINUS_I)) {
            for (final BigDecimal re : offsets) {
                for (final BigDecimal im : offsets) {
                    numbers.add(Textbook.plus(centre, new DecimalComplex(re, im)));
                }
            }
        }
        return numbers;
    }

    /**
     * Very large and very small numbers, and parts of very different sizes.
     *
     * @param largest the largest power of ten; that of the parts of different sizes is 300 at most
     */
    static List<DecimalComplex> extreme(final int largest) {
        final List<DecimalComplex> numbers = new ArrayList<>();
        final String[][] directions = {{"1", "0"}, {"0", "1"}, {"-1", "0"}, {"0", "-1"}, {"1", "1"}, {"-3", "2"},
                {"-2", "-7"}, {"5", "-1"}};
        for (final int power : new int[] {-largest, largest}) {
            for (final String[] direction : directions) {
                numbers.add(Textbook.scaled(complex(direction[0], direction[1]), ONE.scaleByPowerOfTen(power)));
            }
        }
        final String large = "1E+" + Math.min(largest, 300);
        final String small = "1E-" + Math.min(largest, 300);
        final String[][] mixed = {{large, small}, {large, "-" + small}, {"-" + large, small},
                {"-" + large, "-" + small}, {small, large}, {"-" + small, large}, {small, "-" + large},
                {"-" + small, "-" + large}, {"2", small}, {"2", "-" + small}, {"-2", small}, {"-2", "-" + small},
                {small, "2"}, {"-" + small, "2"}, {small, "-2"}, {"-" + small, "-2"}, {"0.5", small}, {small, "0.5"},
                {"1E+40", "1"}, {"1", "1E+40"}, {"-1E+40", "-1"}, {"3E-40", "-7E+20"}};
        for (final String[] parts : mixed) {
            numbers.add(complex(parts[0], parts[1]));
        }
        return numbers;
    }

    /** Arguments with up to twice as many digits as the result: they must not be rounded. */
    static List<DecimalComplex> manyDigits(final int digits, final int count) {
        final Random random = new Random(SEED + digits);
        final List<DecimalComplex> numbers = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            numbers.add(new DecimalComplex(random(random, 1 + random.nextInt(2 * digits), 2),
                    random(random, 1 + random.nextInt(2 * digits), 2)));
        }
        return numbers;
    }

    /** A random number of either sign between 10^-maxExponent and 10^(maxExponent + 1). */
    static BigDecimal random(final Random random, final int digits, final int maxExponent) {
        final StringBuilder text = new StringBuilder(random.nextBoolean() ? "-" : "").append(1 + random.nextInt(9));
        for (int i = 1; i < digits; i++) {
            text.append(random.nextInt(10));
        }
        final int exponent = random.nextInt(2 * maxExponent + 1) - maxExponent;
        return new BigDecimal(text.toString()).scaleByPowerOfTen(exponent - digits + 1);
    }

    /** Parts of very different sizes, each with many digits. */
    static List<DecimalComplex> skewed(final int digits, final int count) {
        final Random random = new Random(SEED - digits);
        final List<DecimalComplex> numbers = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            numbers.add(new DecimalComplex(random(random, 1 + random.nextInt(2 * digits), 40),
                    random(random, 1 + random.nextInt(2 * digits), 40)));
        }
        return numbers;
    }

    /**
     * Numbers with many digits at a distance of 10^-1 to 10^-30 from the places where digits cancel: branch points,
     * the unit circle, zeros and poles.
     */
    static List<DecimalComplex> nearSpecialPlaces(final int digits, final int countForEach) {
        final MathContext mc = new MathContext(2 * digits);
        final BigDecimal pi = DecimalConstants.pi(mc);
        final BigDecimal halfPi = pi.multiply(HALF);
        final List<DecimalComplex> places = List.of(DecimalComplex.ONE, MINUS_ONE, I, MINUS_I, DecimalComplex.ZERO,
                complex("0.6", "0.8"), complex("-0.28", "-0.96"), complex("-0.5", "0.5"), complex("-2", "0"),
                complex("-1.6", "0.8"), complex("2", "0"), complex("0", "2"), complex("10", "0"),
                complex("0", "-100"), DecimalComplex.of(halfPi), DecimalComplex.of(pi.negate()),
                new DecimalComplex(ZERO, halfPi), new DecimalComplex(ZERO, pi.multiply(TWO)),
                new DecimalComplex(ONE, halfPi.negate()), new DecimalComplex(pi, ONE),
                DecimalComplex.of(DecimalConstants.e(mc)));
        final Random random = new Random(SEED + 31L * digits);
        final List<DecimalComplex> numbers = new ArrayList<>();
        for (final DecimalComplex place : places) {
            for (int i = 0; i < countForEach; i++) {
                final BigDecimal re = offset(random, digits);
                final BigDecimal im = offset(random, digits);
                // Every third number is on the horizontal or the vertical line through the place
                numbers.add(Textbook.plus(place, new DecimalComplex(i % 3 == 1 ? ZERO : re, i % 3 == 2 ? ZERO : im)));
            }
        }
        return numbers;
    }

    private static BigDecimal offset(final Random random, final int digits) {
        return random(random, 1 + random.nextInt(digits), 0).scaleByPowerOfTen(-1 - random.nextInt(30));
    }
}
