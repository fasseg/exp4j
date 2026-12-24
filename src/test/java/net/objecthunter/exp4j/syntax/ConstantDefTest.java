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
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.math.MathContext;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConstantDefTest {

    @Test
    void aConstantOfVersion05IsReal() {
        final ConstantDef half = new ConstantDef("half", 0.5, context -> new BigDecimal("0.5"));
        assertTrue(half.isReal());
        assertEquals(Complex.of(0.5), half.complexValue());
        assertEquals("half", half.toString());
    }

    @Test
    void aComplexConstantHasNoRealValue() {
        final ConstantDef j = ConstantDef.ofComplex("j", Complex.I);
        assertFalse(j.isReal());
        assertEquals(Complex.I, j.complexValue());
        assertTrue(Double.isNaN(j.doubleValue()));
        final ArithmeticException e =
                assertThrows(ArithmeticException.class, () -> j.decimalValue().apply(MathContext.DECIMAL64));
        assertEquals("The constant 'j' is not a real number", e.getMessage());
    }

    @Test
    void aComplexConstantThatIsRealWorksInEveryMode() {
        final ConstantDef two = ConstantDef.ofComplex("two", Complex.of(2));
        assertTrue(two.isReal());
        assertEquals(2d, two.doubleValue());
        assertEquals(0, BigDecimal.TWO.compareTo(two.decimalValue().apply(MathContext.DECIMAL64)));
    }

    @Test
    void theValuesMustFitTogether() {
        assertThrows(IllegalArgumentException.class,
                () -> new ConstantDef("k", 2, context -> BigDecimal.TWO, Complex.of(3)));
        assertThrows(IllegalArgumentException.class,
                () -> new ConstantDef("k", 2, context -> BigDecimal.TWO, Complex.I));
        assertEquals(Complex.of(2), new ConstantDef("k", 2, context -> BigDecimal.TWO, Complex.of(2)).complexValue());
        assertTrue(new ConstantDef("unknown", Double.NaN, context -> null).isReal());
    }

    @Test
    void anInfiniteConstantHasNoDecimalValue() {
        final ConstantDef infinity = ConstantDef.ofComplex("infinity", Complex.of(Double.POSITIVE_INFINITY));
        assertEquals(Double.POSITIVE_INFINITY, infinity.doubleValue());
        final ArithmeticException e =
                assertThrows(ArithmeticException.class, () -> infinity.decimalValue().apply(MathContext.DECIMAL64));
        assertEquals("The constant 'infinity' is not a finite number", e.getMessage());
    }

    @Test
    void aRealConstantHasItsDecimalValueAsAComplexNumber() {
        final ConstantDef pi = Syntax.standard().constant("pi").orElseThrow();
        final MathContext context = new MathContext(60);
        assertEquals(DecimalComplex.of(pi.decimalValue().apply(context)), pi.decimalComplexValue(context));
    }

    @Test
    void aConstantThatIsNotRealHasTheDigitsOfItsDoubleParts() {
        final ConstantDef i = Syntax.standard().constant("i").orElseThrow();
        assertEquals(DecimalComplex.I, i.decimalComplexValue(MathContext.DECIMAL64));
        final ConstantDef tenth = ConstantDef.ofComplex("tenth", new Complex(-2.5, 0.1));
        assertEquals(new DecimalComplex(new BigDecimal("-2.5"), new BigDecimal("0.1")),
                tenth.decimalComplexValue(new MathContext(60)));
        final ConstantDef infinite = ConstantDef.ofComplex("infinite", new Complex(1, Double.NEGATIVE_INFINITY));
        assertThrows(ArithmeticException.class, () -> infinite.decimalComplexValue(MathContext.DECIMAL64));
    }

    @Test
    void theNameAndTheValueAreChecked() {
        assertThrows(IllegalArgumentException.class, () -> ConstantDef.ofComplex("2j", Complex.I));
        assertThrows(NullPointerException.class, () -> new ConstantDef("j", 1, context -> BigDecimal.ONE, null));
    }

    @Test
    void theImaginaryUnitIsBuiltIn() {
        final ConstantDef i = Syntax.standard().constant("i").orElseThrow();
        assertEquals(Complex.I, i.complexValue());
        assertFalse(i.isReal());
        assertTrue(Syntax.builder().variable("i").build().constant("i").isEmpty());
        assertTrue(Syntax.emptyBuilder().build().constant("i").isEmpty());
        assertEquals(Complex.I, Syntax.emptyBuilder().builtinConstants("i").build()
                .constant("i").orElseThrow().complexValue());
    }
}
