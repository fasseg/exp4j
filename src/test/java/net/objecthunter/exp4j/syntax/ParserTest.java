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
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Random;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ParserTest {

    private static final List<Parser> PARSERS =
            List.of(new PrattParser(), new ShuntingYardParser(), new RecursiveDescentParser());

    private static final List<Parser> RECURSIVE_PARSERS = List.of(new PrattParser(), new RecursiveDescentParser());

    /** Has operators of every fixity, below, between and on the built-in precedences. */
    private static final Syntax SYNTAX = Syntax.builder()
            .variables("x", "y")
            .operator(postfix("!", OperatorDef.PRECEDENCE_POWER + 1))
            .operator(postfix("$", OperatorDef.PRECEDENCE_MULTIPLICATION))
            .operator(prefix("~", 100))
            .operator(prefix("#", 20000))
            .operator(prefix("&", OperatorDef.PRECEDENCE_POWER))
            .operator(infix("<", Fixity.INFIX_LEFT, 400))
            .operator(infix("|", Fixity.INFIX_RIGHT, OperatorDef.PRECEDENCE_ADDITION))
            .operator(infix(":", Fixity.INFIX_LEFT, OperatorDef.PRECEDENCE_POWER))
            .operator(infix(";", Fixity.INFIX_LEFT, OperatorDef.PRECEDENCE_SIGN))
            .function(FunctionDef.of("f", 0, args -> 1))
            .function(FunctionDef.of("g", 2, args -> args[0]))
            .function(FunctionDef.of("h", 3, args -> args[0]))
            .function(FunctionDef.builder().name("r").arity(1, 2).doubleBody(args -> args[0]).build())
            .function(FunctionDef.builder().name("v").arity(0, FunctionDef.UNLIMITED)
                    .doubleBody(args -> args.length).build())
            .function(FunctionDef.builder().name("w").arity(2, FunctionDef.UNLIMITED)
                    .doubleBody(args -> args.length).build())
            .build();

    static OperatorDef prefix(final String symbol, final int precedence) {
        return operator(symbol, Fixity.PREFIX, precedence);
    }

    static OperatorDef postfix(final String symbol, final int precedence) {
        return operator(symbol, Fixity.POSTFIX, precedence);
    }

    static OperatorDef infix(final String symbol, final Fixity fixity, final int precedence) {
        return operator(symbol, fixity, precedence);
    }

    private static OperatorDef operator(final String symbol, final Fixity fixity, final int precedence) {
        return OperatorDef.builder().symbol(symbol).fixity(fixity).precedence(precedence)
                .doubleBody(args -> args[0]).build();
    }

    private static Node parse(final Parser parser, final String source) {
        return parser.parse(Lexer.tokenize(source, SYNTAX), SYNTAX);
    }

    private static String postfixForm(final Node root) {
        return Node.postOrder(root).stream()
                .map(node -> node.label().replace("unary ", "u")).collect(Collectors.joining(" "));
    }

    // The first block are the cases of the 0.4 ShuntingYardTest
    @ParameterizedTest
    @CsvSource(delimiter = '@', quoteCharacter = '"', textBlock = """
            2+3          @ 2 3 +
            3*x          @ 3 x *
            -3           @ 3 u-
            -2^2         @ 2 2 ^ u-
            2^-2         @ 2 2 u- ^
            2^---+2      @ 2 2 u+ u- u- u- ^
            2^-2!        @ 2 2 ! u- ^
            -3^2         @ 3 2 ^ u-
            1$           @ 1 $

            1-2-3        @ 1 2 - 3 -
            2^3^4        @ 2 3 4 ^ ^
            1/2x         @ 1 2 / x *
            1+2*3-4      @ 1 2 3 * + 4 -
            (1+2)*3      @ 1 2 + 3 *
            2^-1*3       @ 2 1 u- ^ 3 *
            6/3$         @ 6 3 $ /
            -3$          @ 3 u- $
            2*~3+4       @ 2 3 4 + u~ *
            "#x^2"       @ x u# 2 ^
            1|2-3        @ 1 2 | 3 -
            1-2|3        @ 1 2 3 | -
            -x;y         @ x u- y ;
            f()          @ f
            g(1+2,f())*2 @ 1 2 + f g 2 *
            h(1,g(2,3),4)@ 1 2 3 g 4 h
            r(1)         @ 1 r
            r(1,2)       @ 1 2 r
            v()          @ v
            v(1)         @ 1 v
            v(1,2,3,4,5) @ 1 2 3 4 5 v
            w(1,2)+w(1,2,3) @ 1 2 w 1 2 3 w +
            v(r(1),v(),g(2,3),r(4,5)) @ 1 r v 2 3 g 4 5 r v
            """)
    void buildsTheExpectedTree(final String source, final String expected) {
        for (final Parser parser : PARSERS) {
            assertEquals(expected, postfixForm(parse(parser, source)), parser.getClass().getSimpleName());
        }
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '"', textBlock = """
            "1 + "         | MISSING_OPERAND     | 4
            +              | MISSING_OPERAND     | 1
            * 2            | MISSING_OPERAND     | 0
            1 + * 2        | MISSING_OPERAND     | 4
            !3             | MISSING_OPERAND     | 0
            ()             | MISSING_OPERAND     | 1
            (1+)           | MISSING_OPERAND     | 3
            g(1,)          | MISSING_OPERAND     | 4
            g(,1)          | MISSING_OPERAND     | 2
            ,1             | MISSING_OPERAND     | 0
            f(-)           | MISSING_OPERAND     | 3
            sin()          | ARGUMENT_COUNT      | 0
            f(1)           | ARGUMENT_COUNT      | 0
            1+g(1)         | ARGUMENT_COUNT      | 2
            g(1,2,3)       | ARGUMENT_COUNT      | 0
            pow(log(2,3))  | ARGUMENT_COUNT      | 4
            r()            | ARGUMENT_COUNT      | 0
            r(1,2,3)       | ARGUMENT_COUNT      | 0
            1+w(1)         | ARGUMENT_COUNT      | 2
            v(w())         | ARGUMENT_COUNT      | 2
            v(1,)          | MISSING_OPERAND     | 4
            1,2            | MISPLACED_SEPARATOR | 1
            (1,2)          | MISPLACED_SEPARATOR | 2
            g((1,2))       | MISPLACED_SEPARATOR | 4
            """)
    void allParsersReportTheSameError(final String source, final Kind kind, final int position) {
        for (final Parser parser : PARSERS) {
            final SyntaxException e = assertThrows(SyntaxException.class, () -> parse(parser, source));
            assertEquals(kind, e.kind(), parser.getClass().getSimpleName());
            assertEquals(position, e.position(), parser.getClass().getSimpleName());
        }
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            g(1)     | Function 'g' takes 2 argument(s) but got 1 at position 0
            r()      | Function 'r' takes 1 to 2 argument(s) but got 0 at position 0
            r(1,2,3) | Function 'r' takes 1 to 2 argument(s) but got 3 at position 0
            w(1)     | Function 'w' takes at least 2 argument(s) but got 1 at position 0
            """)
    void theMessageNamesTheAllowedArgumentCounts(final String source, final String message) {
        for (final Parser parser : PARSERS) {
            final SyntaxException e = assertThrows(SyntaxException.class, () -> parse(parser, source));
            assertEquals(message, e.getMessage(), parser.getClass().getSimpleName());
        }
    }

    @Test
    void aNodeChecksItsArgumentCount() {
        final FunctionDef range = SYNTAX.function("r").orElseThrow();
        final Node one = new Node.LiteralNode("1");
        assertEquals(2, new Node.ApplyNode(range, List.of(one, one)).children().size());
        final IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> new Node.ApplyNode(range, List.of(one, one, one)));
        assertEquals("'r' takes 1 to 2 argument(s) but got 3", e.getMessage());
    }

    @Test
    void allParsersAgreeOnRandomExpressions() {
        final Random random = new Random(42);
        for (int i = 0; i < 50_000; i++) {
            final String source = randomExpression(random, 5);
            final Node expected = parse(PARSERS.getFirst(), source);
            for (final Parser parser : PARSERS) {
                assertEquals(expected, parse(parser, source), () -> parser.getClass().getSimpleName() + ": " + source);
            }
        }
    }

    /** Any of the three may be wrong on random garbage, so the outcome is compared, not predicted. */
    @Test
    void allParsersAgreeOnRandomTokenSequences() {
        final List<String> pieces = List.of("1", "x", "+", "-", "*", "^", "!", "$", "~", ";", ",", "(", ")", "f(", "g(",
                "sin(", "r(", "v(", "w(");
        final Random random = new Random(7);
        int valid = 0;
        for (int i = 0; i < 100_000; i++) {
            final String source = random.ints(1 + random.nextInt(8), 0, pieces.size())
                    .mapToObj(pieces::get).collect(Collectors.joining(" "));
            final String expected = outcome(PARSERS.getFirst(), source);
            valid += expected.startsWith("error") ? 0 : 1;
            for (final Parser parser : PARSERS) {
                assertEquals(expected, outcome(parser, source), () -> parser.getClass().getSimpleName() + ": " + source);
            }
        }
        assertTrue(valid > 1000, "too few valid expressions: " + valid);
    }

    private static String outcome(final Parser parser, final String source) {
        try {
            return parse(parser, source).toString();
        } catch (final SyntaxException e) {
            return "error " + e.kind() + " " + e.position();
        }
    }

    private static String randomExpression(final Random random, final int depth) {
        if (depth == 0) {
            return List.of("1", "2.5", "x", "y", "pi", "f()").get(random.nextInt(6));
        }
        final String a = randomExpression(random, random.nextInt(depth));
        return switch (random.nextInt(8)) {
            case 0 -> List.of("-", "+", "~", "#", "&").get(random.nextInt(5)) + " " + a;
            case 1 -> a + " " + List.of("!", "$").get(random.nextInt(2));
            case 2 -> "(" + a + ")";
            case 3 -> "g(" + a + "," + randomExpression(random, random.nextInt(depth)) + ")";
            case 4 -> {
                final String more = random.nextBoolean() ? "" : "," + randomExpression(random, random.nextInt(depth));
                yield List.of("v()", "v(" + a + more + ")", "r(" + a + more + ")", "w(" + a + "," + a + more + ")")
                        .get(random.nextInt(4));
            }
            default -> a + " " + List.of("+", "-", "*", "/", "^", "<", "|", ":", ";").get(random.nextInt(9)) + " "
                    + randomExpression(random, random.nextInt(depth));
        };
    }

    @ParameterizedTest
    @ValueSource(strings = {"( 1 )", "- 1 ", "2^ 1 ", "sin( 1 )"})
    void recursiveParsersLimitNesting(final String shape) throws InterruptedException {
        final AtomicReference<Throwable> failure = new AtomicReference<>();
        // A small stack proves that the limit takes effect before the stack overflows
        final Thread thread = new Thread(null, () -> {
            for (final Parser parser : RECURSIVE_PARSERS) {
                parseNested(parser, shape, 60, Syntax.standard());
                for (final Syntax syntax : List.of(Syntax.standard(), SYNTAX)) {
                    final SyntaxException e = assertThrows(SyntaxException.class,
                            () -> parseNested(parser, shape, 100_000, syntax));
                    assertEquals(Kind.NESTING_TOO_DEEP, e.kind());
                }
            }
        }, "small-stack", 512 * 1024);
        thread.setUncaughtExceptionHandler((t, e) -> failure.set(e));
        thread.start();
        thread.join();
        assertNull(failure.get(), () -> String.valueOf(failure.get()));
    }

    private static void parseNested(final Parser parser, final String shape, final int times, final Syntax syntax) {
        parser.parse(Lexer.tokenize(nest(shape.split(" ", -1), times), syntax), syntax);
    }

    @Test
    void shuntingYardHasNoNestingLimit() {
        final Node root = parse(new ShuntingYardParser(), nest(new String[]{"-(", "1", ")"}, 100_000));
        assertEquals(100_001, Node.depth(root));
    }

    @Test
    void longSumsAreNotNesting() {
        for (final Parser parser : PARSERS) {
            assertEquals(20_001, Node.depth(parse(parser, "1" + "+1".repeat(20_000))));
        }
    }

    private static String nest(final String[] shape, final int times) {
        return shape[0].repeat(times) + shape[1] + shape[2].repeat(times);
    }
}
