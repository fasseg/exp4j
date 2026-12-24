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
 */
public final class ComplexMath {

    private static final double LN_2 = Math.log(2d);

    private static final double LN_10 = Math.log(10d);

    /** The square of a larger number overflows. */
    private static final double LARGEST_SQUARED = 1e150;

    /** {@code tanh(x)} is 1 in {@code double} precision above this. */
    private static final double TANH_IS_ONE = 22d;

    /** Larger whole exponents are no more accurate multiplied out than with the logarithm. */
    private static final int LARGEST_MULTIPLIED_EXPONENT = 1024;

    private ComplexMath() {
    }

    /** The number on the unit circle in the same direction; zero for zero. */
    public static Complex signum(final Complex z) {
        final double abs = z.abs();
        return abs == 0d ? Complex.ZERO : new Complex(z.re() / abs, z.im() / abs);
    }

    /** The square root with a real part that is not negative; {@code sqrt(-4)} is {@code 2i}. */
    public static Complex sqrt(final Complex z) {
        if (z.isZero()) {
            return Complex.ZERO;
        }
        final double x = Math.abs(z.re());
        final double y = Math.abs(z.im());
        // t = sqrt((|re| + |z|) / 2); for large numbers the same with an eighth of them, times 2
        final double t = x > Double.MAX_VALUE / 4d || y > Double.MAX_VALUE / 4d
                ? 2d * Math.sqrt(x / 8d + Math.hypot(x / 8d, y / 8d))
                : Math.sqrt((x + Math.hypot(x, y)) / 2d);
        return z.re() >= 0d
                ? new Complex(t, z.im() / (2d * t))
                : new Complex(y / (2d * t), z.im() < 0d ? -t : t);
    }

    /** The cube root closest to the positive real axis. For a negative real number it is not the real root. */
    public static Complex cbrt(final Complex z) {
        return z.isReal() && z.re() >= 0d
                ? Complex.of(Math.cbrt(z.re()))
                : Complex.ofPolar(Math.cbrt(z.abs()), z.arg() / 3d);
    }

    public static Complex exp(final Complex z) {
        final double size = Math.exp(z.re());
        return z.isReal() ? Complex.of(size) : new Complex(size * Math.cos(z.im()), size * Math.sin(z.im()));
    }

    /** {@code exp(z) - 1}, accurate near zero. */
    public static Complex expm1(final Complex z) {
        final double halfSine = Math.sin(z.im() / 2d);
        // e^x cos(y) - 1 = expm1(x) cos(y) + (cos(y) - 1), and cos(y) - 1 = -2 sin(y/2)^2
        final double re = Math.expm1(z.re()) * Math.cos(z.im()) - 2d * halfSine * halfSine;
        return new Complex(re, Math.exp(z.re()) * Math.sin(z.im()));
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
        final double re = isCloseToUnitCircle(z) ? logAbs(z) / LN_2 : log2(z.abs());
        return new Complex(re, z.arg() / LN_2);
    }

    public static Complex log10(final Complex z) {
        final double re = isCloseToUnitCircle(z) ? logAbs(z) / LN_10 : Math.log10(z.abs());
        return new Complex(re, z.arg() / LN_10);
    }

    /**
     * {@code exp(exponent * log(base))}. A whole exponent is multiplied out instead, so that {@code i^2} is exactly
     * -1, and the exponent 0.5 is the square root.
     */
    public static Complex pow(final Complex base, final Complex exponent) {
        if (exponent.isReal()) {
            final double power = exponent.re();
            if (power == Math.rint(power) && Math.abs(power) <= LARGEST_MULTIPLIED_EXPONENT) {
                return pow(base, (int) power);
            }
            if (power == 0.5) {
                return sqrt(base);
            }
        }
        if (base.isZero()) {
            return exponent.re() > 0d ? Complex.ZERO : new Complex(Double.NaN, Double.NaN);
        }
        final Complex log = log(base);
        return exp(exponent.isReal() ? log.multiply(exponent.re()) : exponent.multiply(log));
    }

    /** By repeated squaring; for a negative exponent, of {@code 1/base}. */
    public static Complex pow(final Complex base, final int exponent) {
        Complex result = Complex.ONE;
        // Not 1/result at the end: that would be NaN instead of 0 where the power overflows
        Complex square = exponent < 0 ? base.reciprocal() : base;
        for (long remaining = Math.abs((long) exponent); remaining > 0; remaining >>= 1) {
            if ((remaining & 1) == 1) {
                result = result.multiply(square);
            }
            if (remaining > 1) {
                square = square.multiply(square);
            }
        }
        return result;
    }

    public static Complex sin(final Complex z) {
        return new Complex(Math.sin(z.re()) * Math.cosh(z.im()), Math.cos(z.re()) * Math.sinh(z.im()));
    }

    public static Complex cos(final Complex z) {
        return new Complex(Math.cos(z.re()) * Math.cosh(z.im()), -Math.sin(z.re()) * Math.sinh(z.im()));
    }

    public static Complex tan(final Complex z) {
        // tan(z) = -i tanh(iz)
        final Complex rotated = tanh(new Complex(-z.im(), z.re()));
        return new Complex(rotated.im(), -rotated.re());
    }

    /** On the real axis beyond 1 the imaginary part is negative, beyond -1 positive. */
    public static Complex asin(final Complex z) {
        // Kahan's formulas use the two roots instead of sqrt(1 - z^2), which loses digits near 1
        final Complex below = sqrt(new Complex(1d - z.re(), -z.im()));
        final Complex above = sqrt(new Complex(1d + z.re(), z.im()));
        final double re = Math.atan2(z.re(), below.multiply(above).re());
        return new Complex(re, asinh(below.conjugate().multiply(above).im()));
    }

    /** {@code pi/2 - asin(z)} */
    public static Complex acos(final Complex z) {
        final Complex below = sqrt(new Complex(1d - z.re(), -z.im()));
        final Complex above = sqrt(new Complex(1d + z.re(), z.im()));
        final double re = 2d * Math.atan2(below.re(), above.re());
        return new Complex(re, asinh(above.conjugate().multiply(below).im()));
    }

    /** On the imaginary axis beyond i the real part is pi/2, beyond -i it is -pi/2. */
    public static Complex atan(final Complex z) {
        final double x = z.re();
        final double y = z.im();
        // atan(z) = i/2 (log(1 - iz) - log(1 + iz))
        final double re = x == 0d && Math.abs(y) > 1d
                ? Math.copySign(Math.PI / 2d, y)
                : 0.5 * Math.atan2(2d * x, (1d - x) * (1d + x) - y * y);
        // The imaginary part is odd in y; the positive side is the accurate one
        final double distance = Math.abs(y) - 1d;
        final double im = 0.25 * Math.log1p(4d * Math.abs(y) / (x * x + distance * distance));
        return new Complex(re, Math.copySign(im, y));
    }

    public static Complex sinh(final Complex z) {
        return new Complex(Math.sinh(z.re()) * Math.cos(z.im()), Math.cosh(z.re()) * Math.sin(z.im()));
    }

    public static Complex cosh(final Complex z) {
        return new Complex(Math.cosh(z.re()) * Math.cos(z.im()), Math.sinh(z.re()) * Math.sin(z.im()));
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

    private static double log2(final double x) {
        // Powers of two are exact; the quotient below can be one rounding error off
        final int exponent = Math.getExponent(x);
        return x == Math.scalb(1d, exponent) ? exponent : Math.log(x) / LN_2;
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
