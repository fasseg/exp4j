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

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Optional;

/**
 * Splits text into tokens.
 * <p>
 * The parsers can rely on this: brackets are balanced, a function name is followed by an opening bracket, implicit
 * multiplications are inserted, and {@code -} is already known to be a sign or a subtraction.
 */
public final class Lexer {

    @FunctionalInterface
    private interface CharacterTest {
        boolean matches(char c);
    }

    private static final String OPENING = "([{";
    private static final String CLOSING = ")]}";

    private final String source;
    private final Syntax syntax;
    private final List<Token> tokens = new ArrayList<>();
    private final Deque<Token.OpenToken> openBrackets = new ArrayDeque<>();
    private int position;
    /** True where a value must follow, false directly after a value. */
    private boolean operandExpected = true;

    private Lexer(final String source, final Syntax syntax) {
        this.source = source;
        this.syntax = syntax;
    }

    /**
     * @return the tokens, ending with an {@link Token.EndToken}
     * @throws SyntaxException if the text contains something that is not a token
     */
    public static List<Token> tokenize(final String source, final Syntax syntax) {
        return new Lexer(source, syntax).run();
    }

    private List<Token> run() {
        if (source.isBlank()) {
            throw new SyntaxException(Kind.EMPTY_EXPRESSION, 0, "Expression can not be empty");
        }
        while (position < source.length()) {
            final char c = source.charAt(position);
            if (Character.isWhitespace(c)) {
                position++;
            } else {
                readToken(c);
            }
        }
        if (!openBrackets.isEmpty()) {
            final Token.OpenToken open = openBrackets.pop();
            throw SyntaxException.at(Kind.MISMATCHED_BRACKETS, open.position(),
                    "Mismatched parentheses: '" + open.bracket() + "' is never closed, opened");
        }
        tokens.add(new Token.EndToken(source.length()));
        return List.copyOf(tokens);
    }

    private void readToken(final char c) {
        if (isNumberStart(c)) {
            beforeOperand();
            readNumber();
        } else if (Syntax.isNameStart(c)) {
            beforeOperand();
            readName();
        } else if (OPENING.indexOf(c) >= 0) {
            beforeOperand();
            readOpeningBracket(c);
        } else if (CLOSING.indexOf(c) >= 0) {
            readClosingBracket(c);
        } else if (c == ',') {
            tokens.add(new Token.SeparatorToken(position++));
            operandExpected = true;
        } else if (OperatorDef.isSymbolCharacter(c)) {
            readOperator();
        } else {
            throw SyntaxException.at(Kind.UNEXPECTED_CHARACTER, position,
                    "Unable to parse char '" + c + "' (Code:" + (int) c + ")");
        }
    }

    /** Inserts the multiplication in {@code 2x}, {@code (a)(b)} or {@code 2sin(x)}. */
    private void beforeOperand() {
        if (operandExpected) {
            return;
        }
        final boolean twoNumbers = tokens.getLast() instanceof Token.NumberToken && isNumberStart(source.charAt(position));
        if (!syntax.implicitMultiplication() || twoNumbers) {
            throw SyntaxException.at(Kind.MISSING_OPERATOR, position, "Missing operator");
        }
        tokens.add(new Token.OperatorToken(Builtins.MULTIPLICATION, position, true));
        operandExpected = true;
    }

    private static boolean isNumberStart(final char c) {
        return isDigit(c) || c == '.';
    }

    private void readNumber() {
        final int start = position;
        skipDigits();
        if (at(position) == '.') {
            position++;
            skipDigits();
        }
        final boolean hasExponent = skipExponent();
        // Catches 1.2.3 and 1e2e3, but leaves 2e and 2ex as a product with the constant e
        final boolean continues = at(position) == '.' || hasExponent && exponentEnd(position) > position;
        final String text = source.substring(start, position);
        if (continues || text.equals(".")) {
            throw SyntaxException.at(Kind.MALFORMED_NUMBER, start, "Malformed number");
        }
        tokens.add(new Token.NumberToken(text, start));
        operandExpected = false;
    }

    private void skipDigits() {
        while (isDigit(at(position))) {
            position++;
        }
    }

    private boolean skipExponent() {
        final int end = exponentEnd(position);
        final boolean found = end > position;
        position = end;
        return found;
    }

    /** The index after an exponent such as {@code e-12}, or {@code start} if there is none. */
    private int exponentEnd(final int start) {
        if (at(start) != 'e' && at(start) != 'E') {
            return start;
        }
        int end = start + 1;
        if (at(end) == '+' || at(end) == '-') {
            end++;
        }
        if (!isDigit(at(end))) {
            return start;
        }
        while (isDigit(at(end))) {
            end++;
        }
        return end;
    }

    /** Takes the longest known name, so {@code xsin(x)} is {@code x*sin(x)} if {@code xsin} is unknown. */
    private void readName() {
        final int start = position;
        final int end = endOfRun(start, syntax.longestName(), Syntax::isNamePart);
        for (int candidateEnd = end; candidateEnd > start; candidateEnd--) {
            final Optional<Token> token = lookUp(source.substring(start, candidateEnd), start);
            if (token.isPresent()) {
                tokens.add(token.get());
                position = candidateEnd;
                afterName(token.get());
                return;
            }
        }
        final int wholeName = endOfRun(start, source.length(), Syntax::isNamePart);
        throw new SyntaxException(Kind.UNKNOWN_NAME, start, "Unknown function or variable '"
                + source.substring(start, wholeName) + "' at pos " + start + " in expression '" + source + "'");
    }

    private Optional<Token> lookUp(final String name, final int start) {
        if (syntax.isVariable(name)) {
            return Optional.of(new Token.VariableToken(name, start));
        }
        final Optional<Token> constant =
                syntax.constant(name).map(definition -> new Token.ConstantToken(definition, start));
        return constant.isPresent()
                ? constant
                : syntax.function(name).map(definition -> new Token.FunctionToken(definition, start));
    }

    private void afterName(final Token token) {
        if (!(token instanceof Token.FunctionToken)) {
            operandExpected = false;
            return;
        }
        while (Character.isWhitespace(at(position))) {
            position++;
        }
        if (OPENING.indexOf(at(position)) < 0) {
            throw SyntaxException.at(Kind.MISSING_ARGUMENT_LIST, token.position(),
                    "Function '" + token.text() + "' needs an argument list in parentheses");
        }
    }

    private void readOpeningBracket(final char c) {
        final Token.OpenToken open = new Token.OpenToken(c, position++);
        openBrackets.push(open);
        tokens.add(open);
        operandExpected = true;
    }

    private void readClosingBracket(final char c) {
        if (openBrackets.isEmpty() || OPENING.indexOf(openBrackets.pop().bracket()) != CLOSING.indexOf(c)) {
            throw SyntaxException.at(Kind.MISMATCHED_BRACKETS, position,
                    "Mismatched parentheses: unexpected '" + c + "'");
        }
        tokens.add(new Token.CloseToken(c, position++));
        operandExpected = false;
    }

    /** Takes the longest known symbol, so {@code >=} wins over {@code >}. */
    private void readOperator() {
        final int end = endOfRun(position, syntax.longestSymbol(), OperatorDef::isSymbolCharacter);
        for (int candidateEnd = end; candidateEnd > position; candidateEnd--) {
            final Optional<OperatorDef> operator = lookUpOperator(source.substring(position, candidateEnd));
            if (operator.isPresent()) {
                tokens.add(new Token.OperatorToken(operator.get(), position, false));
                operandExpected = operator.get().fixity() != Fixity.POSTFIX;
                position = candidateEnd;
                return;
            }
        }
        final int wholeSymbol = endOfRun(position, source.length(), OperatorDef::isSymbolCharacter);
        throw SyntaxException.at(Kind.UNKNOWN_OPERATOR, position,
                "Unknown operator '" + source.substring(position, wholeSymbol) + "'");
    }

    /** The index after the matching characters, looking at no more than {@code limit} of them. */
    private int endOfRun(final int start, final int limit, final CharacterTest test) {
        int end = start;
        while (end - start < limit && test.matches(at(end))) {
            end++;
        }
        return end;
    }

    /** An operator in the wrong place is still a token; the parser then reports the missing operand. */
    private Optional<OperatorDef> lookUpOperator(final String symbol) {
        final Optional<OperatorDef> trailing = syntax.trailingOperator(symbol);
        return operandExpected ? syntax.prefixOperator(symbol).or(() -> trailing) : trailing;
    }

    /** The character at an index, or NUL after the end. */
    private char at(final int index) {
        return index < source.length() ? source.charAt(index) : '\0';
    }

    private static boolean isDigit(final char c) {
        return c >= '0' && c <= '9';
    }
}
