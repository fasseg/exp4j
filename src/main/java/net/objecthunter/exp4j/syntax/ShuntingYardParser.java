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

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;

/**
 * Dijkstra's shunting-yard algorithm, building a tree instead of a postfix token list.
 * <p>
 * Finished operands go to one stack. Operators wait on another until an operator that binds less tightly, or the end
 * of the brackets, shows that their operands are complete. There is no recursion, so nesting depth is not limited.
 */
public final class ShuntingYardParser implements Parser {

    @Override
    public Node parse(final List<Token> tokens, final Syntax syntax) {
        final Yard yard = new Yard();
        tokens.forEach(yard::accept);
        return yard.operands.pop();
    }

    /** What can wait on the operator stack. */
    private sealed interface Waiting {
    }

    private record WaitingOperator(OperatorDef operator) implements Waiting {
    }

    /** An open bracket. The function is null for plain grouping. */
    private static final class OpenBracket implements Waiting {
        private final Token.FunctionToken function;
        private int finishedArguments;

        private OpenBracket(final Token.FunctionToken function) {
            this.function = function;
        }
    }

    private static final class Yard {
        private final Deque<Node> operands = new ArrayDeque<>();
        private final Deque<Waiting> waiting = new ArrayDeque<>();
        private Token previous;
        private boolean operandExpected = true;

        private void accept(final Token token) {
            switch (token) {
                case Token.NumberToken number -> operand(new Node.LiteralNode(number.text()));
                case Token.VariableToken variable -> operand(new Node.VariableNode(variable.name()));
                case Token.ConstantToken constant -> operand(new Node.ConstantNode(constant.constant()));
                case Token.FunctionToken function -> { /* handled together with the bracket that follows */ }
                case Token.OpenToken open -> waiting.push(
                        new OpenBracket(previous instanceof Token.FunctionToken function ? function : null));
                case Token.OperatorToken operator -> operator(operator);
                case Token.SeparatorToken separator -> separator(separator);
                case Token.CloseToken close -> close(close);
                case Token.EndToken end -> {
                    requireOperand(end);
                    applyWaiting();
                }
            }
            previous = token;
        }

        private void operand(final Node node) {
            operands.push(node);
            operandExpected = false;
        }

        private void operator(final Token.OperatorToken token) {
            final OperatorDef next = token.operator();
            if (next.fixity() == Fixity.PREFIX) {
                waiting.push(new WaitingOperator(next));
                return;
            }
            requireOperand(token);
            while (waiting.peek() instanceof WaitingOperator(OperatorDef operator) && comesFirst(operator, next)) {
                waiting.pop();
                apply(operator);
            }
            if (next.fixity() == Fixity.POSTFIX) {
                apply(next);
            } else {
                waiting.push(new WaitingOperator(next));
                operandExpected = true;
            }
        }

        private static boolean comesFirst(final OperatorDef waiting, final OperatorDef next) {
            final boolean postfixAfterInfix = next.fixity() == Fixity.POSTFIX && waiting.fixity().isInfix();
            return !postfixAfterInfix && !waiting.yieldsTo(next);
        }

        private void separator(final Token token) {
            requireOperand(token);
            applyWaiting();
            if (!(waiting.peek() instanceof OpenBracket bracket) || bracket.function == null) {
                throw TokenCursor.misplacedSeparator(token);
            }
            bracket.finishedArguments++;
            operandExpected = true;
        }

        private void close(final Token token) {
            final boolean emptyArgumentList = previous instanceof Token.OpenToken
                    && waiting.peek() instanceof OpenBracket bracket && bracket.function != null;
            if (!emptyArgumentList) {
                requireOperand(token);
                applyWaiting();
            }
            final OpenBracket bracket = (OpenBracket) waiting.pop();
            if (bracket.function != null) {
                final int count = emptyArgumentList ? 0 : bracket.finishedArguments + 1;
                operands.push(TokenCursor.call(bracket.function, popOperands(count)));
            }
            operandExpected = false;
        }

        private void requireOperand(final Token found) {
            if (operandExpected) {
                throw TokenCursor.missingOperand(found);
            }
        }

        /** Applies every operator back to the nearest open bracket. */
        private void applyWaiting() {
            while (waiting.peek() instanceof WaitingOperator(OperatorDef operator)) {
                waiting.pop();
                apply(operator);
            }
        }

        private void apply(final OperatorDef operator) {
            operands.push(new Node.ApplyNode(operator, popOperands(operator.arity())));
        }

        private List<Node> popOperands(final int count) {
            final List<Node> popped = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                popped.add(operands.pop());
            }
            Collections.reverse(popped);
            return popped;
        }
    }
}
