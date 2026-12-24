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
 * Whole powers of complex numbers, multiplied out with about 32 significant digits and rounded once at the end.
 * A power of a number with whole parts is therefore exact, as {@code i^2} is, and the error does not grow with the
 * exponent.
 */
final class WholePower {

    private WholePower() {
    }

    /**
     * @param count how often the base is multiplied; not negative
     * @return the power; with a NaN or infinite part where it overflows
     */
    static Complex of(final Complex base, final long count) {
        Precise re = new Precise(1d, 0d);
        Precise im = new Precise(0d, 0d);
        Precise squareRe = new Precise(base.re(), 0d);
        Precise squareIm = new Precise(base.im(), 0d);
        for (long remaining = count; remaining > 0; remaining >>= 1) {
            if ((remaining & 1) == 1) {
                final Precise product = re.times(squareRe).minus(im.times(squareIm));
                im = re.times(squareIm).plus(im.times(squareRe));
                re = product;
            }
            if (remaining > 1) {
                final Precise product = squareRe.times(squareRe).minus(squareIm.times(squareIm));
                squareIm = squareRe.times(squareIm).twice();
                squareRe = product;
            }
        }
        return new Complex(re.high(), im.high());
    }

    /**
     * A real number as the sum of two doubles, of which the first is the closest double.
     *
     * @param low what {@code high} lacks: at most half a unit in its last place
     */
    private record Precise(double high, double low) {

        /** {@code a + b} without a rounding error. */
        private static Precise sum(final double a, final double b) {
            final double sum = a + b;
            final double part = sum - a;
            return new Precise(sum, (a - (sum - part)) + (b - part));
        }

        Precise plus(final Precise other) {
            final Precise sum = sum(high, other.high);
            return sum(sum.high, sum.low + (low + other.low));
        }

        Precise minus(final Precise other) {
            return plus(new Precise(-other.high, -other.low));
        }

        Precise times(final Precise other) {
            final double product = high * other.high;
            // fma gives the rounding error of the product
            final double error = Math.fma(high, other.high, -product) + (high * other.low + low * other.high);
            return sum(product, error);
        }

        Precise twice() {
            return new Precise(2d * high, 2d * low);
        }
    }
}
