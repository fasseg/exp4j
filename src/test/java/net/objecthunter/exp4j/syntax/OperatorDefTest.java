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

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OperatorDefTest {

    private static OperatorDef operator(final String symbol) {
        return OperatorDef.builder().symbol(symbol).doubleBody(args -> args[0]).build();
    }

    @ParameterizedTest
    @ValueSource(strings = {"≤", "≥", "≠", "×", "·", "°", "?", "@", "'", "\"", "\\", "`", "€", "−", "¬", "⟨", "<=>",
            "?:"})
    void aSymbolCanUseAnyPunctuationOrSymbol(final String symbol) {
        assertEquals(symbol, operator(symbol).symbol());
    }

    @Test
    void theCharactersOfEarlierVersionsStillWork() {
        for (final char c : OperatorDef.SYMBOL_CHARACTERS.toCharArray()) {
            assertTrue(OperatorDef.isSymbolCharacter(c), String.valueOf(c));
        }
        assertEquals(OperatorDef.SYMBOL_CHARACTERS, operator(OperatorDef.SYMBOL_CHARACTERS).symbol());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "div", "a", "x≤", "≤x", "1", "٣", " ", "< =", "\t", "\u00A0", "\0", "(", ")", "[", "]",
            "{", "}", ",", ".", "_", "😀"})
    void lettersDigitsSpacesAndReservedPunctuationAreRejected(final String symbol) {
        assertThrows(IllegalArgumentException.class, () -> operator(symbol));
    }
}
