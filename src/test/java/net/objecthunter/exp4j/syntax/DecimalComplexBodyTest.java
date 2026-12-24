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

import net.objecthunter.exp4j.complex.DecimalComplex;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.math.MathContext;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DecimalComplexBodyTest {

    private static final DecimalBody SUM = (context, args) -> args[0].add(args[1], context);

    private static DecimalComplex number(final String re, final String im) {
        return new DecimalComplex(new BigDecimal(re), new BigDecimal(im));
    }

    @Test
    void aDecimalBodyTakesRealNumbers() {
        final DecimalComplexBody body = DecimalComplexBody.ofReal("sum", SUM);
        assertEquals(number("5", "0"), body.apply(MathContext.DECIMAL64, number("2", "0"), number("3", "0.00")));
        assertEquals(number("0.67", "0"),
                body.apply(new MathContext(2), number("0.333", "0"), number("0.333", "0")));
    }

    @Test
    void otherNumbersAreRefusedWithTheName() {
        final DecimalComplexBody body = DecimalComplexBody.ofReal("sum", SUM);
        final ArithmeticException e = assertThrows(ArithmeticException.class,
                () -> body.apply(MathContext.DECIMAL64, number("2", "0"), number("3", "-1")));
        assertEquals("'sum' needs real numbers, but got 3 - 1i", e.getMessage());
    }

    @Test
    void twoWrappersOfTheSameBodyAreEqual() {
        assertEquals(DecimalComplexBody.ofReal("sum", SUM), DecimalComplexBody.ofReal("sum", SUM));
    }
}
