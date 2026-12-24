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
 * A complex number in {@code double} precision. Immutable.
 * <p>
 * There is no negative zero: both parts are stored with a positive zero. A number on a branch cut, such as a
 * negative real number for {@code sqrt} and {@code log}, therefore always belongs to the same side.
 *
 * @param re the real part
 * @param im the imaginary part
 */
public record Complex(double re, double im) {

    public static final Complex ZERO = new Complex(0d, 0d);

    public static final Complex ONE = new Complex(1d, 0d);

    /** The imaginary unit. */
    public static final Complex I = new Complex(0d, 1d);

    public Complex {
        // -0.0 + 0.0 is 0.0; every other value stays as it is
        re += 0d;
        im += 0d;
    }

    /** A real number. */
    public static Complex of(final double re) {
        return new Complex(re, 0d);
    }

    /**
     * @param abs the distance to zero
     * @param arg the angle in radians
     */
    public static Complex ofPolar(final double abs, final double arg) {
        return new Complex(abs * Math.cos(arg), abs * Math.sin(arg));
    }

    public boolean isReal() {
        return im == 0d;
    }

    public boolean isZero() {
        return re == 0d && im == 0d;
    }

    public boolean isNaN() {
        return Double.isNaN(re) || Double.isNaN(im);
    }

    /** The distance to zero. */
    public double abs() {
        return Math.hypot(re, im);
    }

    /** The angle in radians: more than -pi, at most pi. It is pi for a negative real number and 0 for zero. */
    public double arg() {
        return Math.atan2(im, re);
    }

    public Complex conjugate() {
        return new Complex(re, -im);
    }

    public Complex negate() {
        return new Complex(-re, -im);
    }

    public Complex add(final Complex other) {
        return new Complex(re + other.re, im + other.im);
    }

    public Complex subtract(final Complex other) {
        return new Complex(re - other.re, im - other.im);
    }

    public Complex multiply(final Complex other) {
        return new Complex(re * other.re - im * other.im, re * other.im + im * other.re);
    }

    public Complex multiply(final double factor) {
        return new Complex(re * factor, im * factor);
    }

    /** Dividing by zero gives NaN in both parts. */
    public Complex divide(final Complex other) {
        // Smith's method: dividing by the larger part first avoids overflow in the squares
        if (Math.abs(other.re) >= Math.abs(other.im)) {
            final double ratio = other.im / other.re;
            final double divisor = other.re + other.im * ratio;
            return new Complex((re + im * ratio) / divisor, (im - re * ratio) / divisor);
        }
        final double ratio = other.re / other.im;
        final double divisor = other.re * ratio + other.im;
        return new Complex((re * ratio + im) / divisor, (im * ratio - re) / divisor);
    }

    /** {@code 1/z} */
    public Complex reciprocal() {
        return ONE.divide(this);
    }

    /** {@code 3.0}, {@code 2.0i} or {@code 3.0 - 2.0i}; a part that is zero is left out. */
    @Override
    public String toString() {
        if (im == 0d) {
            return String.valueOf(re);
        }
        if (re == 0d) {
            return im + "i";
        }
        return re + (im < 0d ? " - " + -im : " + " + im) + "i";
    }
}
