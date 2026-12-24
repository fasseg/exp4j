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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ComplexBodyTest {

    private static final DoubleBody SUM = args -> args[0] + args[1];

    @Test
    void aDoubleBodyTakesRealNumbers() {
        final ComplexBody body = ComplexBody.ofReal("sum", SUM);
        assertEquals(Complex.of(5), body.apply(Complex.of(2), Complex.of(3)));
        assertEquals(Complex.of(5), body.apply(Complex.of(2), new Complex(3, -0.0)));
    }

    @Test
    void otherNumbersAreRefusedWithTheName() {
        final ComplexBody body = ComplexBody.ofReal("sum", SUM);
        final ArithmeticException e =
                assertThrows(ArithmeticException.class, () -> body.apply(Complex.of(2), new Complex(3, -1)));
        assertEquals("'sum' needs real numbers, but got 3.0 - 1.0i", e.getMessage());
    }

    @Test
    void twoWrappersOfTheSameBodyAreEqual() {
        assertEquals(ComplexBody.ofReal("sum", SUM), ComplexBody.ofReal("sum", SUM));
    }
}
