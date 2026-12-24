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
package net.objecthunter.exp4j.syntax;

import net.objecthunter.exp4j.complex.Complex;
import net.objecthunter.exp4j.complex.DecimalComplex;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.Objects;
import java.util.function.Function;

/**
 * A named constant.
 *
 * @param name         the name used in expressions
 * @param doubleValue  the closest {@code double}; NaN if the constant is not real. It must be the real part of
 *                     {@code complexValue} otherwise.
 * @param decimalValue computes the constant to any precision
 * @param complexValue the value in complex mode
 */
public record ConstantDef(String name, double doubleValue, Function<MathContext, BigDecimal> decimalValue,
                          Complex complexValue) {

    public ConstantDef {
        if (!Syntax.isValidName(name)) {
            throw new IllegalArgumentException("The constant name '" + name + "' is invalid");
        }
        Objects.requireNonNull(complexValue, "complexValue");
        final boolean fits = complexValue.isReal()
                ? doubleValue == complexValue.re() || Double.isNaN(doubleValue) && Double.isNaN(complexValue.re())
                : Double.isNaN(doubleValue);
        if (!fits) {
            throw new IllegalArgumentException("The constant '" + name + "' can not be " + doubleValue
                    + " as a double and " + complexValue + " as a complex number");
        }
    }

    /** A real constant. */
    public ConstantDef(final String name, final double doubleValue,
                       final Function<MathContext, BigDecimal> decimalValue) {
        this(name, doubleValue, decimalValue, Complex.of(doubleValue));
    }

    /**
     * A constant for the complex modes. Unless it is real, the modes for real numbers refuse an expression that
     * uses it.
     */
    public static ConstantDef ofComplex(final String name, final Complex value) {
        if (value.isReal() && Double.isFinite(value.re())) {
            return new ConstantDef(name, value.re(), context -> BigDecimal.valueOf(value.re()));
        }
        final String problem =
                "The constant '" + name + "' is not a " + (value.isReal() ? "finite" : "real") + " number";
        return new ConstantDef(name, value.isReal() ? value.re() : Double.NaN, context -> {
            throw new ArithmeticException(problem);
        }, value);
    }

    public boolean isReal() {
        return complexValue.isReal();
    }

    /**
     * The value as a complex number with BigDecimal parts. A real constant has {@link #decimalValue}. Another one
     * has the digits of the {@code double} parts of {@link #complexValue}, whatever the precision is.
     *
     * @throws ArithmeticException if a part is infinite or NaN
     */
    public DecimalComplex decimalComplexValue(final MathContext context) {
        return isReal() ? DecimalComplex.of(decimalValue.apply(context)) : DecimalComplex.of(complexValue);
    }

    @Override
    public String toString() {
        return name;
    }
}
