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
package net.objecthunter.exp4j;

import net.objecthunter.exp4j.syntax.Syntax;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The 0.4 API keeps the names it had: what was added later stays free for variables.
 */
class LegacyNamesTest {

    @Test
    void theNamesOfTheComplexModeAreStillVariables() {
        final Expression expression = new ExpressionBuilder("re*re - im*im + 2i + arg + conj")
                .variables("re", "im", "i", "arg", "conj")
                .build()
                .setVariable("re", 3).setVariable("im", 2).setVariable("i", 10)
                .setVariable("arg", 100).setVariable("conj", 1000);
        assertEquals(1125d, expression.evaluate());
    }

    @ParameterizedTest
    @ValueSource(strings = {"2i", "i^2", "re(2)", "im(2)", "arg(2)", "conj(2)"})
    void theyAreUnknownIfNotDeclared(final String source) {
        final IllegalArgumentException e =
                assertThrows(IllegalArgumentException.class, () -> new ExpressionBuilder(source).build());
        assertTrue(e.getMessage().startsWith("Unknown function or variable"), e.getMessage());
    }

    @Test
    void theFormulaApiHasThemAsFunctions() {
        assertThrows(IllegalArgumentException.class, () -> Syntax.builder().variable("re").build());
        assertTrue(Syntax.builder().variable("i").build().isVariable("i"));
    }

    @Test
    void everythingOfVersion05IsStillThere() {
        final Expression expression = new ExpressionBuilder(
                "abs(-1) + signum(2) + ceil(0.5) + floor(1.5) + sqrt(4) + cbrt(8) + exp(0) + expm1(0) + log(1)"
                        + " + log1p(0) + log2(2) + log10(10) + logb(2, 4) + pow(2, 2) + sin(0) + cos(0) + tan(0)"
                        + " + csc(1) + sec(0) + cot(1) + asin(0) + acos(1) + atan(0) + sinh(0) + cosh(0) + tanh(0)"
                        + " + csch(1) + sech(0) + coth(1) + toradian(0) + todegree(0) + 7 % 4 + 6 ÷ 3 - 2 * 3 / 2^1"
                        + " + pi - π + e - e + φ - φ")
                .build();
        final double trigonometric = 1 / Math.sin(1) + 1 / Math.tan(1) + 1 / Math.sinh(1) + 1 / Math.tanh(1);
        assertEquals(23 + trigonometric, expression.evaluate(), 1e-12);
    }
}
