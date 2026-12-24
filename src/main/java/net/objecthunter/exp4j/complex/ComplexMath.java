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

/**
 * Elementary functions of complex numbers in {@code double} precision.
 * <p>
 * Functions with several values return the principal one. On a branch cut they follow the usual formulas, for
 * example {@code asin(z) = -i log(iz + sqrt(1 - z^2))} with the principal {@code sqrt} and {@code log}.
 * <p>
 * A result is accurate to a few units in the last place of the larger part, also for very large and very small
 * numbers. A part that is much smaller than the other one can have fewer correct digits. Only a power with an
 * exponent that is not whole loses more: about as many digits as {@code exponent * log(base)} has before the
 * decimal point.
 */
public final class ComplexMath {

    private static final double LN_2 = Math.log(2d);

    private static final double LN_10 = Math.log(10d);

    /** The square of a larger number overflows. */
    private static final double LARGEST_SQUARED = 1e150;

    /** {@code exp} of a number that is this much larger than another one is taken in two steps. */
    private static final double EXP_STEP = 700d;

    private static final double EXP_OF_STEP = Math.exp(EXP_STEP);

    /** The binary exponent that a very large argument of asin and acos is brought down to. */
    private static final int LARGE_EXPONENT = 500;

    /** {@code tanh(x)} is 1 in {@code double} precision above this. */
    private static final double TANH_IS_ONE = 22d;

    private ComplexMath() {
    }

    /** The number on the unit circle in the same direction; zero for zero. */
    public static Complex signum(final Complex z) {
        final int exponent = z.extremeExponent();
        if (exponent != 0) {
            // |z| itself would overflow or lose digits
            return signum(z.scalb(-exponent));
        }
        if (z.isInfinite() && !z.isNaN()) {
            // The direction of the infinite parts
            return signum(new Complex(direction(z.re()), direction(z.im())));
        }
        final double abs = z.abs();
        return abs == 0d ? Complex.ZERO : new Complex(z.re() / abs, z.im() / abs);
    }

    private static double direction(final double part) {
        return Double.isInfinite(part) ? Math.copySign(1d, part) : 0d;
    }

    /**
     * The power of two that brings a very large or very small number to an ordinary size: a multiple of 6, so that
     * a square root and a cube root can be scaled back exactly. 0 for other numbers.
     */
    private static int scale(final Complex z) {
        final int exponent = z.extremeExponent();
        return exponent - Math.floorMod(exponent, 6);
    }

    /**
     * z times a power of two. A part that becomes too small for a {@code double} keeps its sign, because that says
     * on which side of a branch cut z is.
     */
    private static Complex scaled(final Complex z, final int exponent) {
        return new Complex(scaledPart(z.re(), exponent), scaledPart(z.im(), exponent));
    }

    private static double scaledPart(final double part, final int exponent) {
        final double scaled = Math.scalb(part, exponent);
        return scaled == 0d && part != 0d ? Math.copySign(Double.MIN_VALUE, part) : scaled;
    }

    /** The square root with a real part that is not negative; {@code sqrt(-4)} is {@code 2i}. */
    public static Complex sqrt(final Complex z) {
        if (z.isZero()) {
            return Complex.ZERO;
        }
        final int scale = scale(z);
        if (scale != 0) {
            return sqrt(scaled(z, -scale)).scalb(scale / 2);
        }
        if (Double.isInfinite(z.im())) {
            return new Complex(Double.POSITIVE_INFINITY, z.im());
        }
        final double x = Math.abs(z.re());
        final double y = Math.abs(z.im());
        final double t = Math.sqrt((x + Math.hypot(x, y)) / 2d);
        return z.re() >= 0d
                ? new Complex(t, z.im() / (2d * t))
                : new Complex(y / (2d * t), z.im() < 0d ? -t : t);
    }

    /** The cube root closest to the positive real axis. For a negative real number it is not the real root. */
    public static Complex cbrt(final Complex z) {
        if (z.isReal() && z.re() >= 0d) {
            return Complex.of(Math.cbrt(z.re()));
        }
        final int scale = scale(z);
        if (scale != 0) {
            return cbrt(scaled(z, -scale)).scalb(scale / 3);
        }
        return Complex.ofPolar(Math.cbrt(z.abs()), z.arg() / 3d);
    }

    public static Complex exp(final Complex z) {
        return z.isReal()
                ? Complex.of(Math.exp(z.re()))
                : new Complex(expTimes(z.re(), Math.cos(z.im())), expTimes(z.re(), Math.sin(z.im())));
    }

    /** {@code exp(x) * factor}, also where {@code exp(x)} overflows but the product does not. */
    private static double expTimes(final double x, final double factor) {
        final double size = Math.exp(x);
        if (size != Double.POSITIVE_INFINITY || factor == 0d || x == Double.POSITIVE_INFINITY) {
            return Complex.times(size, factor);
        }
        // Two steps are enough: beyond them the product overflows with every factor
        double product = factor * EXP_OF_STEP;
        double rest = x - EXP_STEP;
        if (rest > EXP_STEP) {
            product *= EXP_OF_STEP;
            rest -= EXP_STEP;
        }
        return product * Math.exp(rest);
    }

    /** {@code cosh(x) * factor}, also where {@code cosh(x)} overflows but the product does not. */
    private static double coshTimes(final double x, final double factor) {
        final double size = Math.cosh(x);
        return Double.isInfinite(size) ? expTimes(Math.abs(x), 0.5 * factor) : Complex.times(size, factor);
    }

    /** {@code sinh(x) * factor}, also where {@code sinh(x)} overflows but the product does not. */
    private static double sinhTimes(final double x, final double factor) {
        final double size = Math.sinh(x);
        return Double.isInfinite(size)
                ? expTimes(Math.abs(x), Math.copySign(0.5, x) * factor)
                : Complex.times(size, factor);
    }

    /** {@code exp(z) - 1}, accurate near zero. */
    public static Complex expm1(final Complex z) {
        final double halfSine = Math.sin(z.im() / 2d);
        // e^x cos(y) - 1 = expm1(x) cos(y) + (cos(y) - 1), and cos(y) - 1 = -2 sin(y/2)^2
        final double growth = Math.expm1(z.re());
        final double grown = growth == Double.POSITIVE_INFINITY
                ? expTimes(z.re(), Math.cos(z.im()))
                : growth * Math.cos(z.im());
        return new Complex(grown - 2d * halfSine * halfSine, expTimes(z.re(), Math.sin(z.im())));
    }

    /** The natural logarithm. Its imaginary part is the angle of z: more than -pi, at most pi. */
    public static Complex log(final Complex z) {
        return new Complex(logAbs(z), z.arg());
    }

    /** {@code log(1 + z)}, accurate near zero. */
    public static Complex log1p(final Complex z) {
        final double x = z.re();
        final double y = z.im();
        if (Math.abs(x) >= 0.5 || Math.abs(y) >= 0.5) {
            return log(new Complex(1d + x, y));
        }
        // |1 + z|^2 - 1 = x (2 + x) + y^2
        return new Complex(0.5 * Math.log1p(x * (2d + x) + y * y), Math.atan2(y, 1d + x));
    }

    public static Complex log2(final Complex z) {
        final double abs = z.abs();
        final int exponent = Math.getExponent(abs);
        // Exact for the powers of two; close to 1 the rounded |z| says too little
        final boolean powerOfTwo = !isCloseToUnitCircle(z)
                && exponent <= Double.MAX_EXPONENT && abs == Math.scalb(1d, exponent);
        return new Complex(powerOfTwo ? exponent : logAbs(z) / LN_2, z.arg() / LN_2);
    }

    public static Complex log10(final Complex z) {
        // Math.log10 is exact for the powers of ten, but can not be helped where |z| is close to 1 or inexact
        final boolean direct = !isCloseToUnitCircle(z) && z.extremeExponent() == 0;
        return new Complex(direct ? Math.log10(z.abs()) : logAbs(z) / LN_10, z.arg() / LN_10);
    }

    /**
     * {@code exp(exponent * log(base))}, with these exceptions: real numbers give the result of {@link Math#pow}
     * unless that is NaN, a whole exponent is multiplied out as in {@link #pow(Complex, int)}, and the exponent
     * 0.5 is the square root.
     */
    public static Complex pow(final Complex base, final Complex exponent) {
        if (exponent.isReal()) {
            final double power = exponent.re();
            final double real = base.isReal() ? Math.pow(base.re(), power) : Double.NaN;
            if (!Double.isNaN(real)) {
                return Complex.of(real);
            }
            if (power == Math.rint(power) && Math.abs(power) <= Integer.MAX_VALUE) {
                return pow(base, (int) power);
            }
            if (power == 0.5) {
                return sqrt(base);
            }
        }
        if (base.isZero()) {
            return exponent.re() > 0d ? Complex.ZERO : new Complex(Double.NaN, Double.NaN);
        }
        return exp(exponent.multiply(log(base)));
    }

    /**
     * Multiplied out with extra digits: the power of a number with whole parts is exact, so that {@code i^2} is
     * -1, and the error does not grow with the exponent. A negative exponent gives the reciprocal of the power.
     */
    public static Complex pow(final Complex base, final int exponent) {
        if (base.isReal()) {
            return Complex.of(Math.pow(base.re(), exponent));
        }
        if (exponent == 2) {
            // The most common power, and as accurate this way
            final double x = base.re();
            final double y = base.im();
            return new Complex(Complex.times(x - y, x + y), 2d * x * y);
        }
        final long count = Math.abs((long) exponent);
        Complex power = WholePower.of(base, count);
        if (exponent < 0) {
            // Where the power is too large or too small for a double, its reciprocal may still fit
            final double size = Math.max(Math.abs(power.re()), Math.abs(power.im()));
            final boolean fits = size >= Double.MIN_NORMAL && size <= Double.MAX_VALUE;
            power = fits ? power.reciprocal() : WholePower.of(base.reciprocal(), count);
        }
        if (!power.isNaN() || base.isNaN()) {
            return power;
        }
        // Overflowed on the way: the logarithm still gives the direction
        return exp(log(base).multiply(exponent));
    }

    public static Complex sin(final Complex z) {
        return new Complex(coshTimes(z.im(), Math.sin(z.re())), sinhTimes(z.im(), Math.cos(z.re())));
    }

    public static Complex cos(final Complex z) {
        return new Complex(coshTimes(z.im(), Math.cos(z.re())), -sinhTimes(z.im(), Math.sin(z.re())));
    }

    public static Complex tan(final Complex z) {
        // tan(z) = -i tanh(iz)
        final Complex rotated = tanh(new Complex(-z.im(), z.re()));
        return new Complex(rotated.im(), -rotated.re());
    }

    /** On the real axis beyond 1 the imaginary part is negative, beyond -1 positive. */
    public static Complex asin(final Complex z) {
        final int exponent = z.extremeExponent();
        if (exponent > 0) {
            return ofLarge(asin(scaled(z, LARGE_EXPONENT - exponent)), exponent - LARGE_EXPONENT);
        }
        // Kahan's formulas use the two roots instead of sqrt(1 - z^2), which loses digits near 1
        final Complex below = sqrt(new Complex(1d - z.re(), -z.im()));
        final Complex above = sqrt(new Complex(1d + z.re(), z.im()));
        final double re = Math.atan2(z.re(), below.multiply(above).re());
        return new Complex(re, asinh(below.conjugate().multiply(above).im()));
    }

    /** {@code pi/2 - asin(z)} */
    public static Complex acos(final Complex z) {
        final int exponent = z.extremeExponent();
        if (exponent > 0) {
            return ofLarge(acos(scaled(z, LARGE_EXPONENT - exponent)), exponent - LARGE_EXPONENT);
        }
        final Complex below = sqrt(new Complex(1d - z.re(), -z.im()));
        final Complex above = sqrt(new Complex(1d + z.re(), z.im()));
        final double re = 2d * Math.atan2(below.re(), above.re());
        return new Complex(re, asinh(above.conjugate().multiply(below).im()));
    }

    /**
     * The arc sine or cosine of a very large number from that of the number divided by a power of two: the real
     * part only depends on the direction, and the size of the imaginary part is {@code ln(2|z|)}.
     *
     * @param shift the exponent of the power of two
     */
    private static Complex ofLarge(final Complex scaled, final int shift) {
        return new Complex(scaled.re(), scaled.im() + Math.copySign(shift * LN_2, scaled.im()));
    }

    /** On the imaginary axis beyond i the real part is pi/2, beyond -i it is -pi/2. */
    public static Complex atan(final Complex z) {
        // atan(z) = i/2 (log(1 - iz) - log(1 + iz)), calculated where both parts of z are positive
        final double x = Math.abs(z.re());
        final double y = Math.abs(z.im());
        final double re;
        final double im;
        if (x > LARGEST_SQUARED || y > LARGEST_SQUARED) {
            // pi/2 - 1/z, of which the imaginary part is y / (x^2 + y^2)
            final double ratio = Math.min(x, y) / Math.max(x, y);
            re = Math.PI / 2d;
            im = Double.isInfinite(x) || Double.isInfinite(y)
                    ? 0d
                    : (x >= y ? ratio / x : 1d / y) / (1d + ratio * ratio);
        } else {
            // 1 - |z|^2: the part that is closer to 1 is the one that cancels
            final double inside = y > x ? (1d - y) * (1d + y) - x * x : (1d - x) * (1d + x) - y * y;
            re = 0.5 * Math.atan2(2d * x, inside);
            // The distance to i, squared
            final double distance = x * x + (1d - y) * (1d - y);
            im = distance < Double.MIN_NORMAL
                    ? 0.25 * Math.log(4d * y) - 0.5 * Math.log(Math.hypot(x, 1d - y))
                    : 0.25 * Math.log1p(4d * y / distance);
        }
        // On the imaginary axis the real part follows the imaginary one
        return new Complex(Math.copySign(re, z.re() == 0d ? z.im() : z.re()), Math.copySign(im, z.im()));
    }

    public static Complex sinh(final Complex z) {
        return new Complex(sinhTimes(z.re(), Math.cos(z.im())), coshTimes(z.re(), Math.sin(z.im())));
    }

    public static Complex cosh(final Complex z) {
        return new Complex(coshTimes(z.re(), Math.cos(z.im())), sinhTimes(z.re(), Math.sin(z.im())));
    }

    public static Complex tanh(final Complex z) {
        final double x = z.re();
        final double y = z.im();
        if (Math.abs(x) > TANH_IS_ONE) {
            // sinh and cosh would overflow long before the result changes
            return new Complex(Math.copySign(1d, x), 4d * Math.sin(y) * Math.cos(y) * Math.exp(-2d * Math.abs(x)));
        }
        // (sinh(x) cosh(x) + i sin(y) cos(y)) / (sinh(x)^2 + cos(y)^2), divided by cos(y)^2
        final double t = Math.tan(y);
        final double beta = 1d + t * t;
        final double s = Math.sinh(x);
        final double divisor = 1d + beta * s * s;
        return new Complex(beta * Math.sqrt(1d + s * s) * s / divisor, t / divisor);
    }

    /** ln|z| without the loss of digits that {@code log(hypot)} has where |z| is close to 1. */
    private static double logAbs(final Complex z) {
        final int exponent = z.extremeExponent();
        if (exponent != 0) {
            // |z| itself would overflow or lose digits
            return logAbs(z.scalb(-exponent)) + exponent * LN_2;
        }
        if (!isCloseToUnitCircle(z)) {
            return Math.log(z.abs());
        }
        final double larger = Math.max(Math.abs(z.re()), Math.abs(z.im()));
        final double smaller = Math.min(Math.abs(z.re()), Math.abs(z.im()));
        // |z|^2 - 1
        return 0.5 * Math.log1p((larger - 1d) * (larger + 1d) + smaller * smaller);
    }

    private static boolean isCloseToUnitCircle(final Complex z) {
        final double larger = Math.max(Math.abs(z.re()), Math.abs(z.im()));
        return larger > 0.5 && larger < 2d;
    }

    /** The inverse hyperbolic sine of a real number. */
    private static double asinh(final double x) {
        final double size = Math.abs(x);
        final double result = size > LARGEST_SQUARED
                ? Math.log(size) + LN_2
                : Math.log1p(size + size * size / (1d + Math.sqrt(1d + size * size)));
        return Math.copySign(result, x);
    }
}
