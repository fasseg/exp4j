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

import java.util.List;
import java.util.Optional;

/**
 * Pratt parser, also known as precedence climbing.
 * <p>
 * One recursive method does all the work: it reads an operand, then keeps extending it while the next operator binds
 * tighter than the operator the caller is working on.
 */
public final class PrattParser implements Parser {

    @Override
    public Node parse(final List<Token> tokens, final Syntax syntax) {
        final TokenCursor cursor = new TokenCursor(tokens, TokenCursor.MAX_NESTING);
        return cursor.parseAll(() -> parseExpression(cursor, null));
    }

    /**
     * @param caller the operator whose operand is being read, or null at the start of an expression
     */
    private Node parseExpression(final TokenCursor cursor, final OperatorDef caller) {
        Node left = parseOperand(cursor);
        Optional<OperatorDef> next = cursor.peekOperator();
        while (next.isPresent() && bindsTighter(next.get(), caller)) {
            final OperatorDef operator = next.get();
            cursor.advance();
            left = operator.fixity() == Fixity.POSTFIX
                    ? Node.ApplyNode.of(operator, left)
                    : Node.ApplyNode.of(operator, left, parseRightOperand(cursor, operator));
            next = cursor.peekOperator();
        }
        return left;
    }

    private Node parseOperand(final TokenCursor cursor) {
        final Optional<OperatorDef> prefix = cursor.takePrefixOperator();
        return prefix.isPresent()
                ? Node.ApplyNode.of(prefix.get(), cursor.nested(() -> parseExpression(cursor, prefix.get())))
                : cursor.parsePrimary(() -> parseExpression(cursor, null));
    }

    private Node parseRightOperand(final TokenCursor cursor, final OperatorDef operator) {
        // Only right-grouping chains such as a^b^c can recurse without limit
        return operator.fixity() == Fixity.INFIX_RIGHT
                ? cursor.nested(() -> parseExpression(cursor, operator))
                : parseExpression(cursor, operator);
    }

    private static boolean bindsTighter(final OperatorDef next, final OperatorDef caller) {
        if (caller == null || next.fixity() == Fixity.POSTFIX && caller.fixity().isInfix()) {
            return true;
        }
        return caller.yieldsTo(next);
    }
}
