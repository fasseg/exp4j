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
package net.objecthunter.exp4j.eval;

import net.objecthunter.exp4j.syntax.Applicable;
import net.objecthunter.exp4j.syntax.DecimalBody;
import net.objecthunter.exp4j.syntax.Node;

import java.math.BigDecimal;

/**
 * What the two BigDecimal evaluators share.
 */
final class Decimals {

    private Decimals() {
    }

    static BigDecimal parse(final String literal) {
        try {
            return new BigDecimal(literal);
        } catch (final NumberFormatException e) {
            // The lexer checked the format, so only the exponent can be the problem
            throw new ArithmeticException("The number " + literal + " is out of range");
        }
    }

    static DecimalBody body(final Applicable target) {
        return target.decimalBody().orElseThrow(() -> new UnsupportedOperationException(
                "'" + target.label() + "' has no BigDecimal implementation"));
    }

    /** Fails early instead of falling back to {@code double} precision. */
    static void requireBodies(final Node root) {
        for (final Node node : Node.postOrder(root)) {
            if (node instanceof Node.ApplyNode apply) {
                body(apply.target());
            }
        }
    }
}
