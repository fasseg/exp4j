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
