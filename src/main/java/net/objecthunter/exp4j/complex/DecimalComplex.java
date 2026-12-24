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

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * A complex number with {@link BigDecimal} parts, for any precision. Immutable.
 * <p>
 * Like {@code BigDecimal} it has no infinity and no NaN: what has no value throws an {@link ArithmeticException}.
 * As in {@link Complex}, a number on a branch cut always belongs to the same side.
 * <p>
 * Two numbers are equal if their parts are equal as {@code BigDecimal}, so that {@code 2.0} is not equal to
 * {@code 2}. Compare the parts with {@link BigDecimal#compareTo} to ignore trailing zeros. Only a part that is zero
 * is always {@link BigDecimal#ZERO}, whatever scale it was given with.
 * <p>
 * A product multiplies the parts with each other on the way. Parts with a decimal exponent beyond about a billion
 * can therefore cause an {@code ArithmeticException} although the result would fit a {@code BigDecimal}.
 *
 * @param re the real part
 * @param im the imaginary part
 */
public record DecimalComplex(BigDecimal re, BigDecimal im) {

    public static final DecimalComplex ZERO = new DecimalComplex(BigDecimal.ZERO, BigDecimal.ZERO);

    public static final DecimalComplex ONE = new DecimalComplex(BigDecimal.ONE, BigDecimal.ZERO);

    /** The imaginary unit. */
    public static final DecimalComplex I = new DecimalComplex(BigDecimal.ZERO, BigDecimal.ONE);

    /** Digits beyond the requested precision for the sums of a quotient. */
    private static final int SPARE_DIGITS = 8;

    public DecimalComplex {
        Objects.requireNonNull(re, "re");
        Objects.requireNonNull(im, "im");
        // A zero has no scale, so that 0E-20 is not another number than 0
        re = re.signum() == 0 ? BigDecimal.ZERO : re;
        im = im.signum() == 0 ? BigDecimal.ZERO : im;
    }

    /** A real number. */
    public static DecimalComplex of(final BigDecimal re) {
        return new DecimalComplex(re, BigDecimal.ZERO);
    }

    /**
     * The parts with the digits that {@link Double#toString} shows; a whole number gets none after the point.
     *
     * @throws ArithmeticException if a part is infinite or NaN
     */
    public static DecimalComplex of(final Complex z) {
        return new DecimalComplex(decimal(z.re()), decimal(z.im()));
    }

    private static BigDecimal decimal(final double part) {
        if (!Double.isFinite(part)) {
            throw new ArithmeticException("A BigDecimal can not be " + part);
        }
        final BigDecimal value = BigDecimal.valueOf(part);
        return part == Math.rint(part) ? value.setScale(0, RoundingMode.UNNECESSARY) : value;
    }

    public boolean isReal() {
        return im.signum() == 0;
    }

    public boolean isZero() {
        return re.signum() == 0 && im.signum() == 0;
    }

    /** The distance to zero. */
    public BigDecimal abs(final MathContext mc) {
        return DecimalComplexMath.abs(this, mc);
    }

    /** The angle in radians: more than -pi, at most pi. It is pi for a negative real number and 0 for zero. */
    public BigDecimal arg(final MathContext mc) {
        return DecimalComplexMath.arg(this, mc);
    }

    public DecimalComplex conjugate() {
        return new DecimalComplex(re, im.negate());
    }

    public DecimalComplex negate() {
        return new DecimalComplex(re.negate(), im.negate());
    }

    /** Both parts rounded as the context says. */
    public DecimalComplex round(final MathContext mc) {
        return new DecimalComplex(re.round(mc), im.round(mc));
    }

    public DecimalComplex add(final DecimalComplex other, final MathContext mc) {
        return new DecimalComplex(re.add(other.re, mc), im.add(other.im, mc));
    }

    public DecimalComplex subtract(final DecimalComplex other, final MathContext mc) {
        return new DecimalComplex(re.subtract(other.re, mc), im.subtract(other.im, mc));
    }

    /** Each part is the exact one, rounded once. */
    public DecimalComplex multiply(final DecimalComplex other, final MathContext mc) {
        if (isReal() && other.isReal()) {
            return of(re.multiply(other.re, mc));
        }
        if (isReal()) {
            return new DecimalComplex(re.multiply(other.re, mc), re.multiply(other.im, mc));
        }
        if (other.isReal()) {
            return new DecimalComplex(re.multiply(other.re, mc), im.multiply(other.re, mc));
        }
        return new DecimalComplex(
                re.multiply(other.re).subtract(im.multiply(other.im), mc),
                re.multiply(other.im).add(im.multiply(other.re), mc));
    }

    /** @throws ArithmeticException if the divisor is zero */
    public DecimalComplex divide(final DecimalComplex other, final MathContext mc) {
        if (other.isZero()) {
            throw new ArithmeticException("Division by zero");
        }
        if (other.isReal()) {
            return isReal()
                    ? of(re.divide(other.re, mc))
                    : new DecimalComplex(re.divide(other.re, mc), im.divide(other.re, mc));
        }
        // z times the conjugate of the divisor, over the squared size of the divisor
        final MathContext work = mc.getPrecision() == 0
                ? mc
                : new MathContext(mc.getPrecision() + SPARE_DIGITS, RoundingMode.HALF_EVEN);
        // The divisor is taken as whole digits times a power of ten, so that its squares are in the exponent range
        final int scale = other.re.abs().max(other.im.abs()).scale();
        final BigDecimal x = other.re.scaleByPowerOfTen(scale);
        final BigDecimal y = other.im.scaleByPowerOfTen(scale);
        final BigDecimal divisor = x.multiply(x).add(y.multiply(y), work);
        return new DecimalComplex(
                re.multiply(x).add(im.multiply(y), work).divide(divisor, mc).scaleByPowerOfTen(scale),
                im.multiply(x).subtract(re.multiply(y), work).divide(divisor, mc).scaleByPowerOfTen(scale));
    }

    /**
     * {@code 1/z}
     *
     * @throws ArithmeticException if this number is zero
     */
    public DecimalComplex reciprocal(final MathContext mc) {
        return ONE.divide(this, mc);
    }

    /** The nearest number in {@code double} precision. A part that is too large becomes infinite. */
    public Complex toComplex() {
        return new Complex(re.doubleValue(), im.doubleValue());
    }

    /** {@code 3}, {@code 2i} or {@code 3 - 2i}; a part that is zero is left out. */
    @Override
    public String toString() {
        if (im.signum() == 0) {
            return re.toString();
        }
        if (re.signum() == 0) {
            return im + "i";
        }
        return re + (im.signum() < 0 ? " - " + im.negate() : " + " + im) + "i";
    }
}
