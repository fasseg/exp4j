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

import java.util.Optional;

/**
 * Something that takes arguments and yields a value: an operator or a function.
 */
public sealed interface Applicable permits OperatorDef, FunctionDef {

    /** The operator symbol or function name. */
    String label();

    /** The number of arguments; the smallest number if it varies. */
    int arity();

    /** The smallest number of arguments. */
    default int minArity() {
        return arity();
    }

    /** The largest number of arguments; {@link FunctionDef#UNLIMITED} if there is no limit. */
    default int maxArity() {
        return arity();
    }

    /** Whether this many arguments are allowed. */
    default boolean accepts(final int count) {
        return count >= minArity() && count <= maxArity();
    }

    DoubleBody doubleBody();

    /** Empty if this definition has no BigDecimal implementation. */
    Optional<DecimalBody> decimalBody();

    /** Empty if this definition has no complex implementation. Complex mode then accepts real arguments only. */
    Optional<ComplexBody> complexBody();

    /**
     * Empty if this definition has no implementation for complex numbers with BigDecimal parts. That mode then uses
     * the BigDecimal implementation and accepts real arguments only.
     */
    Optional<DecimalComplexBody> decimalComplexBody();
}
