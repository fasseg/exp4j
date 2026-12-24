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

import net.objecthunter.exp4j.syntax.SyntaxException.Kind;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * What the two recursive parsers share: a position in the token list, and everything that is not about precedence.
 */
final class TokenCursor {

    /** Recursion limit; leaves room even on a small 512 KB thread stack. */
    static final int MAX_NESTING = 100;

    private final List<Token> tokens;
    private final int maxNesting;
    private int index;
    private int nesting;

    TokenCursor(final List<Token> tokens, final int maxNesting) {
        this.tokens = tokens;
        this.maxNesting = maxNesting;
    }

    Token peek() {
        return tokens.get(index);
    }

    void advance() {
        index++;
    }

    /** The infix or postfix operator at the cursor, if there is one. */
    Optional<OperatorDef> peekOperator() {
        return peek() instanceof Token.OperatorToken token ? Optional.of(token.operator()) : Optional.empty();
    }

    /** Consumes and returns the prefix operator at the cursor, if there is one. */
    Optional<OperatorDef> takePrefixOperator() {
        final Optional<OperatorDef> prefix = peekOperator().filter(operator -> operator.fixity() == Fixity.PREFIX);
        prefix.ifPresent(operator -> advance());
        return prefix;
    }

    /** Runs a parsing step one level deeper. */
    Node nested(final Supplier<Node> step) {
        if (++nesting > maxNesting) {
            throw SyntaxException.at(Kind.NESTING_TOO_DEEP, peek().position(),
                    "Expression is nested more than " + maxNesting + " levels deep");
        }
        final Node node = step.get();
        nesting--;
        return node;
    }

    /** Parses the whole input. */
    Node parseAll(final Supplier<Node> expression) {
        final Node node = expression.get();
        // The lexer guarantees balanced brackets, so only a separator can be left over here
        if (!(peek() instanceof Token.EndToken)) {
            throw misplacedSeparator(peek());
        }
        return node;
    }

    /** Parses a number, a name, a function call or an expression in brackets. */
    Node parsePrimary(final Supplier<Node> expression) {
        final Token token = peek();
        advance();
        return switch (token) {
            case Token.NumberToken number -> new Node.LiteralNode(number.text());
            case Token.VariableToken variable -> new Node.VariableNode(variable.name());
            case Token.ConstantToken constant -> new Node.ConstantNode(constant.constant());
            case Token.OpenToken open -> parseGroup(expression);
            case Token.FunctionToken function -> parseCall(function, expression);
            default -> throw missingOperand(token);
        };
    }

    private Node parseGroup(final Supplier<Node> expression) {
        final Node node = nested(expression);
        if (peek() instanceof Token.SeparatorToken) {
            throw misplacedSeparator(peek());
        }
        advance();
        return node;
    }

    private Node parseCall(final Token.FunctionToken token, final Supplier<Node> expression) {
        advance();
        final List<Node> arguments = new ArrayList<>();
        if (!(peek() instanceof Token.CloseToken)) {
            arguments.add(nested(expression));
            while (peek() instanceof Token.SeparatorToken) {
                advance();
                arguments.add(nested(expression));
            }
        }
        advance();
        return call(token, arguments);
    }

    static Node call(final Token.FunctionToken token, final List<Node> arguments) {
        final FunctionDef function = token.function();
        if (!function.accepts(arguments.size())) {
            throw SyntaxException.at(Kind.ARGUMENT_COUNT, token.position(), "Function '" + token.text() + "' takes "
                    + FunctionDef.argumentCounts(function) + " argument(s) but got " + arguments.size());
        }
        return new Node.ApplyNode(function, arguments);
    }

    static SyntaxException missingOperand(final Token found) {
        return SyntaxException.at(Kind.MISSING_OPERAND, found.position(),
                "Missing operand before '" + found.text() + "'");
    }

    static SyntaxException misplacedSeparator(final Token found) {
        return SyntaxException.at(Kind.MISPLACED_SEPARATOR, found.position(),
                "Misplaced function separator ','");
    }
}
