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

import net.objecthunter.exp4j.operator.Operator;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Operators of the 0.4 API with symbols outside the fixed list of earlier versions.
 */
@SuppressWarnings("deprecation") // The API of 0.4 is tested on purpose
class OperatorSymbolTest {

    private static Operator atMost(final String symbol) {
        return new Operator(symbol, 2, true, Operator.PRECEDENCE_ADDITION - 1) {
            @Override
            public double apply(final double... args) {
                return args[0] <= args[1] ? 1 : 0;
            }
        };
    }

    @Test
    void anOperatorCanUseAnySymbol() {
        assertEquals(1, new ExpressionBuilder("2 ≤ 1 + 2").operator(atMost("≤")).build().evaluate());
        assertEquals(0, new ExpressionBuilder("4≤-1").operator(atMost("≤")).build().evaluate());
        assertEquals(1, new ExpressionBuilder("2 @ 3").operator(atMost("@")).build().evaluate());
    }

    @Test
    void wordsAreNotOperators() {
        final ExpressionBuilder builder = new ExpressionBuilder("1 le 2");
        assertThrows(IllegalArgumentException.class, () -> builder.operator(atMost("le")));
    }

    @Test
    void theCheckForOneCharacterFollowsTheSameRule() {
        assertTrue(Operator.isAllowedOperatorChar('≤'));
        assertTrue(Operator.isAllowedOperatorChar('+'));
        assertFalse(Operator.isAllowedOperatorChar('a'));
        assertFalse(Operator.isAllowedOperatorChar('('));
        assertFalse(Operator.isAllowedOperatorChar('_'));
    }

    @Test
    void aSymbolNoOperatorUsesIsStillAnError() {
        assertThrows(IllegalArgumentException.class, () -> new ExpressionBuilder("2 @ 3").build());
        assertThrows(IllegalArgumentException.class,
                () -> new ExpressionBuilder("2 @ 3").operator(atMost("≤")).build());
    }
}
