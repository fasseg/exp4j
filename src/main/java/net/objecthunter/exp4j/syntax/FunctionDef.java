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

import java.util.Objects;
import java.util.Optional;

/**
 * A function that can be called in an expression.
 *
 * @param name        letters, digits and underscores, not starting with a digit
 * @param arity       the exact number of arguments
 * @param doubleBody  the {@code double} implementation
 * @param decimalBody the BigDecimal implementation, if there is one
 */
public record FunctionDef(String name, int arity, DoubleBody doubleBody, Optional<DecimalBody> decimalBody)
        implements Applicable {

    public FunctionDef {
        if (!isValidName(name)) {
            throw new IllegalArgumentException("The function name '" + name + "' is invalid");
        }
        if (arity < 0) {
            throw new IllegalArgumentException("The number of arguments of '" + name + "' can not be negative");
        }
        Objects.requireNonNull(doubleBody, "doubleBody");
        Objects.requireNonNull(decimalBody, "decimalBody");
    }

    /** A function for {@code double} mode only. */
    public static FunctionDef of(final String name, final int arity, final DoubleBody doubleBody) {
        return new FunctionDef(name, arity, doubleBody, Optional.empty());
    }

    /** A function for both precision modes. */
    public static FunctionDef of(final String name, final int arity, final DoubleBody doubleBody,
                                 final DecimalBody decimalBody) {
        return new FunctionDef(name, arity, doubleBody, Optional.of(decimalBody));
    }

    public static boolean isValidName(final String name) {
        return Syntax.isValidName(name) && name.indexOf('.') < 0;
    }

    @Override
    public String label() {
        return name;
    }

    @Override
    public String toString() {
        return name + "/" + arity;
    }
}
