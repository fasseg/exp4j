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

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FunctionDefTest {

    private static final DoubleBody BODY = args -> args.length;

    private static FunctionDef ranged(final int minArity, final int maxArity) {
        return FunctionDef.builder().name("f").arity(minArity, maxArity).doubleBody(BODY).build();
    }

    @Test
    void aFixedCountIsARangeOfOneNumber() {
        for (final FunctionDef function : new FunctionDef[]{
                FunctionDef.of("f", 2, BODY),
                new FunctionDef("f", 2, BODY, Optional.empty()),
                FunctionDef.builder().name("f").arity(2).doubleBody(BODY).build()}) {
            assertEquals(2, function.arity());
            assertEquals(2, function.minArity());
            assertEquals(2, function.maxArity());
            assertFalse(function.accepts(1));
            assertTrue(function.accepts(2));
            assertFalse(function.accepts(3));
            assertEquals("f/2", function.toString());
            assertEquals(ranged(2, 2), function);
        }
    }

    @Test
    void theBuilderDefaultsToOneArgument() {
        final FunctionDef function = FunctionDef.builder().name("f").doubleBody(BODY).build();
        assertEquals(1, function.minArity());
        assertEquals(1, function.maxArity());
        assertTrue(function.decimalBody().isEmpty());
        assertTrue(function.complexBody().isEmpty());
    }

    @Test
    void aComplexBodyIsOptional() {
        assertTrue(new FunctionDef("f", 2, BODY, Optional.empty()).complexBody().isEmpty());
        assertTrue(FunctionDef.of("f", 2, BODY, (context, args) -> args[0]).complexBody().isEmpty());
        final ComplexBody body = args -> args[0];
        assertEquals(Optional.of(body),
                FunctionDef.builder().name("f").doubleBody(BODY).complexBody(body).build().complexBody());
    }

    @Test
    void anImplementationForDecimalComplexNumbersIsOptional() {
        assertTrue(new FunctionDef("f", 2, BODY, Optional.empty()).decimalComplexBody().isEmpty());
        assertTrue(FunctionDef.of("f", 2, BODY, (context, args) -> args[0]).decimalComplexBody().isEmpty());
        assertTrue(FunctionDef.builder().name("f").doubleBody(BODY).build().decimalComplexBody().isEmpty());
        final DecimalComplexBody body = (context, args) -> args[0];
        assertEquals(Optional.of(body), FunctionDef.builder().name("f").doubleBody(BODY)
                .decimalComplexBody(body).build().decimalComplexBody());
    }

    @Test
    void aRangeAcceptsEveryCountInIt() {
        final FunctionDef function = ranged(1, 3);
        assertEquals(1, function.arity());
        assertFalse(function.accepts(0));
        assertTrue(function.accepts(1));
        assertTrue(function.accepts(3));
        assertFalse(function.accepts(4));
        assertEquals("f/1..3", function.toString());
    }

    @Test
    void anUnlimitedRangeHasNoLargestCount() {
        final FunctionDef function = ranged(2, FunctionDef.UNLIMITED);
        assertFalse(function.accepts(1));
        assertTrue(function.accepts(2));
        assertTrue(function.accepts(1_000_000));
        assertEquals("f/2..", function.toString());
    }

    @Test
    void operatorsHaveAFixedCount() {
        final OperatorDef minus = Syntax.standard().trailingOperator("-").orElseThrow();
        assertEquals(2, minus.minArity());
        assertEquals(2, minus.maxArity());
        assertFalse(minus.accepts(1));
        assertTrue(minus.accepts(2));
    }

    @Test
    void invalidDefinitionsAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> ranged(-1, 2));
        assertThrows(IllegalArgumentException.class, () -> ranged(3, 2));
        assertThrows(IllegalArgumentException.class, () -> FunctionDef.of("f", -1, BODY));
        assertThrows(IllegalArgumentException.class,
                () -> FunctionDef.builder().name("2f").doubleBody(BODY).build());
        assertThrows(NullPointerException.class, () -> FunctionDef.builder().name("f").build());
    }
}
