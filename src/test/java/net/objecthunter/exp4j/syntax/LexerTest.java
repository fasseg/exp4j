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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Duration;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LexerTest {

    private static final Syntax SYNTAX = Syntax.builder()
            .variables("x", "y", "xlog", "var_1", "SALARY.Basic")
            .function(FunctionDef.of("avg", 2, args -> (args[0] + args[1]) / 2))
            .operator(ParserTest.postfix("!", OperatorDef.PRECEDENCE_POWER + 1))
            .operator(ParserTest.infix(">", Fixity.INFIX_LEFT, 4))
            .operator(ParserTest.infix(">=", Fixity.INFIX_LEFT, 4))
            .build();

    /** Marks signs with u, postfix operators with p and implicit multiplications with i. */
    private static String describe(final Token token) {
        if (!(token instanceof Token.OperatorToken(OperatorDef operator, int position, boolean implicit))) {
            return token.text();
        }
        return switch (operator.fixity()) {
            case PREFIX -> "u" + token.text();
            case POSTFIX -> "p" + token.text();
            default -> implicit ? "i" + token.text() : token.text();
        };
    }

    private static String tokenize(final String source, final Syntax syntax) {
        final List<Token> tokens = Lexer.tokenize(source, syntax);
        assertTrue(tokens.getLast() instanceof Token.EndToken);
        return tokens.subList(0, tokens.size() - 1).stream()
                .map(LexerTest::describe).collect(Collectors.joining(" "));
    }

    // The first block are the cases of the 0.4 TokenizerTest
    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            1.222331                      | 1.222331
            .222331                       | .222331
            3e2                           | 3e2
            3+1                           | 3 + 1
            +3                            | u+ 3
            -3                            | u- 3
            ---++-3                       | u- u- u- u+ u+ u- 3
            ---++-3.004                   | u- u- u- u+ u+ u- 3.004
            3+-1                          | 3 + u- 1
            3+-1-.32++2                   | 3 + u- 1 - .32 + u+ 2
            2+                            | 2 +
            log(1)                        | log ( 1 )
            x                             | x
            2*x-log(3)                    | 2 * x - log ( 3 )
            2*xlog+log(3)                 | 2 * xlog + log ( 3 )
            2*x+-log(3)                   | 2 * x + u- log ( 3 )
            2 * x + -log(3)               | 2 * x + u- log ( 3 )
            log2(4)                       | log2 ( 4 )
            avg(1,2)                      | avg ( 1 , 2 )
            2!                            | 2 p!
            log(x) - y * (sqrt(x^cos(y))) | log ( x ) - y * ( sqrt ( x ^ cos ( y ) ) )
            --2 * (-14)                   | u- u- 2 * ( u- 14 )

            2x                            | 2 i* x
            x2y                           | x i* 2 i* y
            xysin(x)                      | x i* y i* sin ( x )
            (x)(y)                        | ( x ) i* ( y )
            var_12                        | var_1 i* 2
            2*SALARY.Basic                | 2 * SALARY.Basic
            3!x                           | 3 p! i* x
            3!!-2!                        | 3 p! p! - 2 p!
            x>=-1                         | x >= u- 1
            2e                            | 2 i* e
            2epi                          | 2 i* e i* pi
            2e+x                          | 2 i* e + x
            2e+3                          | 2e+3
            2ee                           | 2 i* e i* e
            sin (x)                       | sin ( x )
            {[(x)]}                       | { [ ( x ) ] }
            8÷2                           | 8 / 2
            """)
    void splitsIntoTokens(final String source, final String expected) {
        assertEquals(expected, tokenize(source, SYNTAX));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '"', textBlock = """
            ""         | EMPTY_EXPRESSION     | 0
            "   "      | EMPTY_EXPRESSION     | 0
            2 @ 3      | UNEXPECTED_CHARACTER | 2
            1.2.3      | MALFORMED_NUMBER     | 0
            1+.        | MALFORMED_NUMBER     | 2
            6.0E2E3    | MALFORMED_NUMBER     | 0
            3 + foo    | UNKNOWN_NAME         | 4
            foo(1) + 3 | UNKNOWN_NAME         | 0
            1 <> 2     | UNKNOWN_OPERATOR     | 2
            1 + 2)     | MISMATCHED_BRACKETS  | 5
            )          | MISMATCHED_BRACKETS  | 0
            (1+2]*3    | MISMATCHED_BRACKETS  | 4
            2*(1       | MISMATCHED_BRACKETS  | 2
            1 1        | MISSING_OPERATOR     | 2
            sin 2      | MISSING_ARGUMENT_LIST| 0
            x + sin    | MISSING_ARGUMENT_LIST| 4
            """)
    void reportsKindAndPosition(final String source, final Kind kind, final int position) {
        final SyntaxException e = assertThrows(SyntaxException.class, () -> Lexer.tokenize(source, SYNTAX));
        assertEquals(kind, e.kind());
        assertEquals(position, e.position());
    }

    /** Operators with symbols outside {@link OperatorDef#SYMBOL_CHARACTERS}. */
    private static final Syntax SYMBOLS = Syntax.builder()
            .variables("x", "y")
            .operator(ParserTest.infix("≤", Fixity.INFIX_LEFT, 4))
            .operator(ParserTest.infix("×", Fixity.INFIX_LEFT, OperatorDef.PRECEDENCE_MULTIPLICATION))
            .operator(ParserTest.infix("?:", Fixity.INFIX_LEFT, 4))
            .operator(ParserTest.postfix("°", OperatorDef.PRECEDENCE_POWER + 1))
            .operator(ParserTest.prefix("¬", OperatorDef.PRECEDENCE_SIGN))
            .build();

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            x≤-1     | x ≤ u- 1
            2×x°     | 2 × x p°
            30°x     | 30 p° i* x
            x ?: ¬y  | x ?: u¬ y
            x≤¬y+1   | x ≤ u¬ y + 1
            """)
    void operatorsCanUseOtherSymbols(final String source, final String expected) {
        assertEquals(expected, tokenize(source, SYMBOLS));
    }

    /** Symbols that start with another symbol. */
    private static final Syntax OVERLAPPING = Syntax.builder()
            .variables("x", "y")
            .operator(ParserTest.postfix("?", OperatorDef.PRECEDENCE_POWER + 1))
            .operator(ParserTest.infix("?:", Fixity.INFIX_LEFT, 4))
            .operator(ParserTest.infix("≤", Fixity.INFIX_LEFT, 4))
            .operator(ParserTest.infix("≤-", Fixity.INFIX_LEFT, 4))
            .build();

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            x?:y     | x ?: y
            x??      | x p? p?
            x?≤y     | x p? ≤ y
            x≤-1     | x ≤- 1
            x≤ -1    | x ≤ u- 1
            """)
    void theLongestSymbolWins(final String source, final String expected) {
        assertEquals(expected, tokenize(source, OVERLAPPING));
    }

    @Test
    void aSpaceEndsASymbol() {
        final SyntaxException e = assertThrows(SyntaxException.class, () -> Lexer.tokenize("x? :y", OVERLAPPING));
        assertEquals(Kind.UNKNOWN_OPERATOR, e.kind());
        assertEquals(3, e.position());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            x ? y    | UNKNOWN_OPERATOR     | 2
            x ?? y   | UNKNOWN_OPERATOR     | 2
            x @ y    | UNEXPECTED_CHARACTER | 2
            x ≠ y    | UNEXPECTED_CHARACTER | 2
            x≤@y     | UNEXPECTED_CHARACTER | 2
            """)
    void onlyTheSymbolsInUseAreRead(final String source, final Kind kind, final int position) {
        final SyntaxException e = assertThrows(SyntaxException.class, () -> Lexer.tokenize(source, SYMBOLS));
        assertEquals(kind, e.kind());
        assertEquals(position, e.position());
        // Without such operators the character itself is the problem
        assertEquals(Kind.UNEXPECTED_CHARACTER,
                assertThrows(SyntaxException.class, () -> Lexer.tokenize(source, SYNTAX)).kind());
    }

    @Test
    void implicitMultiplicationCanBeDisabled() {
        final Syntax strict = Syntax.builder().variables("x", "y").implicitMultiplication(false).build();
        for (final String source : List.of("2x", "x y +", "(x)(y)", "x sin(y)")) {
            final SyntaxException e = assertThrows(SyntaxException.class, () -> Lexer.tokenize(source, strict));
            assertEquals(Kind.MISSING_OPERATOR, e.kind());
        }
        assertEquals("2 * x", tokenize("2*x", strict));
    }

    @Test
    void longRunsTakeLinearTime() {
        assertTimeoutPreemptively(Duration.ofSeconds(5), () -> {
            assertEquals(200_002, Lexer.tokenize("-".repeat(200_000) + "1", SYNTAX).size());
            assertEquals(400_000, Lexer.tokenize("x".repeat(200_000), SYNTAX).size());
        });
    }

    @Test
    void variablesHideConstants() {
        final Syntax syntax = Syntax.builder().variable("e").build();
        assertEquals(List.of(new Token.VariableToken("e", 0), new Token.EndToken(1)), Lexer.tokenize("e", syntax));
    }

    @Test
    void aSymbolAfterAnOperandHasOneMeaning() {
        // A postfix percent sign replaces the modulo operator
        final Syntax syntax = Syntax.builder().operator(ParserTest.postfix("%", 20000)).build();
        assertEquals("5 p% + 1", tokenize("5% + 1", syntax));
    }

    @Test
    void namesMustNotClash() {
        assertThrows(IllegalArgumentException.class, () -> Syntax.builder().variable("sin").build());
        assertThrows(IllegalArgumentException.class,
                () -> Syntax.builder().function(FunctionDef.of("pi", 0, args -> 3)).build());
        assertThrows(IllegalArgumentException.class, () -> Syntax.builder().variable("2x"));
        assertThrows(IllegalArgumentException.class, () -> ParserTest.postfix("a", 1));
    }
}
