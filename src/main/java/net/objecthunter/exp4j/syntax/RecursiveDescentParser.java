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
 * Recursive descent parser that follows the grammar rule by rule.
 * <pre>
 * level(n)   := chain(n) { left-grouping operator of level n, chain(n) }
 * chain(n)   := level(n+1) [ right-grouping operator of level n, chain(n) ]
 * level(max) := operand
 * operand    := ( prefix operator, chain(level of that operator) | primary ) { postfix operator }
 * primary    := number | name | name "(" arguments ")" | "(" level(0) ")"
 * </pre>
 * A hand-written version has one method per level: expression, term, factor. Here the level is a parameter, so that
 * custom operators can add levels.
 */
public final class RecursiveDescentParser implements Parser {

    /** Each nesting step costs stack frames for every level: 60 steps with the 4 built-in levels, fewer with more. */
    private static final int MAX_NESTING_TIMES_LEVELS = 240;

    @Override
    public Node parse(final List<Token> tokens, final Syntax syntax) {
        return new Run(tokens, List.copyOf(syntax.precedences())).parse();
    }

    private static final class Run {
        private final TokenCursor cursor;
        /** The precedence of each level, weakest first. */
        private final List<Integer> levels;

        private Run(final List<Token> tokens, final List<Integer> levels) {
            this.levels = levels;
            this.cursor = new TokenCursor(tokens,
                    Math.clamp(MAX_NESTING_TIMES_LEVELS / Math.max(1, levels.size()), 1, TokenCursor.MAX_NESTING));
        }

        private Node parse() {
            return cursor.parseAll(this::expression);
        }

        private Node expression() {
            return level(0, null);
        }

        /** @param prefix the prefix operator directly before this part, or null */
        private Node level(final int level, final OperatorDef prefix) {
            if (level == levels.size()) {
                return operand(prefix);
            }
            Node left = chain(level, prefix);
            Optional<OperatorDef> operator = infix(level, Fixity.INFIX_LEFT);
            while (operator.isPresent()) {
                cursor.advance();
                left = Node.ApplyNode.of(operator.get(), left, chain(level, null));
                operator = infix(level, Fixity.INFIX_LEFT);
            }
            return left;
        }

        private Node chain(final int level, final OperatorDef prefix) {
            final Node left = level(level + 1, prefix);
            final Optional<OperatorDef> operator = infix(level, Fixity.INFIX_RIGHT);
            if (operator.isEmpty()) {
                return left;
            }
            cursor.advance();
            return Node.ApplyNode.of(operator.get(), left, cursor.nested(() -> chain(level, null)));
        }

        private Optional<OperatorDef> infix(final int level, final Fixity fixity) {
            return cursor.peekOperator().filter(operator ->
                    operator.fixity() == fixity && operator.precedence() == levels.get(level));
        }

        private Node operand(final OperatorDef outerPrefix) {
            final Optional<OperatorDef> prefix = cursor.takePrefixOperator();
            Node node = prefix.isPresent()
                    ? Node.ApplyNode.of(prefix.get(), cursor.nested(() -> prefixOperand(prefix.get())))
                    : cursor.parsePrimary(this::expression);
            Optional<OperatorDef> postfix = postfix(outerPrefix);
            while (postfix.isPresent()) {
                cursor.advance();
                node = Node.ApplyNode.of(postfix.get(), node);
                postfix = postfix(outerPrefix);
            }
            return node;
        }

        private Node prefixOperand(final OperatorDef prefix) {
            return chain(levels.indexOf(prefix.precedence()), prefix);
        }

        /** The next postfix operator, unless it belongs to the result of the prefix operator. */
        private Optional<OperatorDef> postfix(final OperatorDef prefix) {
            return cursor.peekOperator().filter(operator ->
                    operator.fixity() == Fixity.POSTFIX && (prefix == null || prefix.yieldsTo(operator)));
        }
    }
}
