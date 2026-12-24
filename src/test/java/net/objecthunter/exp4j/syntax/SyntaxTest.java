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
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SyntaxTest {

    private static final List<Parser> PARSERS =
            List.of(new PrattParser(), new ShuntingYardParser(), new RecursiveDescentParser());

    private static final Syntax EMPTY = Syntax.emptyBuilder().variables("x", "y").build();

    private static final Syntax ALLOWED = Syntax.emptyBuilder()
            .variables("x", "y")
            .builtinOperators("+", "-", "÷")
            .builtinFunctions("sqrt", "pow")
            .builtinConstants("pi")
            .build();

    private static String postfixForm(final Parser parser, final String source, final Syntax syntax) {
        return Node.postOrder(parser.parse(Lexer.tokenize(source, syntax), syntax)).stream()
                .map(node -> node.label().replace("unary ", "u")).collect(Collectors.joining(" "));
    }

    private static void assertParses(final String expected, final String source, final Syntax syntax) {
        for (final Parser parser : PARSERS) {
            assertEquals(expected, postfixForm(parser, source, syntax), parser.getClass().getSimpleName());
        }
    }

    private static void assertFails(final Kind kind, final int position, final String source, final Syntax syntax) {
        for (final Parser parser : PARSERS) {
            final SyntaxException e = assertThrows(SyntaxException.class,
                    () -> parser.parse(Lexer.tokenize(source, syntax), syntax), parser.getClass().getSimpleName());
            assertEquals(kind, e.kind(), e.getMessage());
            assertEquals(position, e.position(), e.getMessage());
        }
    }

    private static Syntax only(final boolean implicitMultiplication, final OperatorDef... operators) {
        final Syntax.Builder builder = Syntax.emptyBuilder()
                .variables("x", "y").implicitMultiplication(implicitMultiplication);
        for (final OperatorDef operator : operators) {
            builder.operator(operator);
        }
        return builder.build();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            42        | 42
            x         | x
            ((x))     | x
            2x        | 2 x *
            2x(y)3    | 2 x * y * 3 *
            """)
    void anEmptySyntaxHasNumbersVariablesBracketsAndImplicitMultiplication(final String source, final String expected) {
        assertParses(expected, source, EMPTY);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            1 + 2     | UNKNOWN_OPERATOR     | 2
            -x        | UNKNOWN_OPERATOR     | 0
            2 * x     | UNKNOWN_OPERATOR     | 2
            x ^ 2     | UNKNOWN_OPERATOR     | 2
            sin(x)    | UNKNOWN_NAME         | 0
            pi        | UNKNOWN_NAME         | 0
            2 e       | UNKNOWN_NAME         | 2
            x ≤ y     | UNEXPECTED_CHARACTER | 2
            """)
    void anEmptySyntaxHasNoOperatorsFunctionsOrConstants(final String source, final Kind kind, final int position) {
        assertFails(kind, position, source, EMPTY);
    }

    @Test
    void implicitMultiplicationCanBeSwitchedOffToo() {
        final Syntax syntax = Syntax.emptyBuilder().variable("x").implicitMultiplication(false).build();
        assertParses("x", "(x)", syntax);
        assertFails(Kind.MISSING_OPERATOR, 1, "2x", syntax);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            x + -y - pi           | x y u- + pi -
            sqrt(x) + pow(x, 2)   | x sqrt x 2 pow +
            8 ÷ 2 - +x            | 8 2 / x u+ -
            2 pi sqrt(x)          | 2 pi * x sqrt *
            """)
    void whatWasAddedByNameWorks(final String source, final String expected) {
        assertParses(expected, source, ALLOWED);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            2 * x     | UNKNOWN_OPERATOR | 2
            8 / 2     | UNKNOWN_OPERATOR | 2
            x ^ 2     | UNKNOWN_OPERATOR | 2
            x % 2     | UNKNOWN_OPERATOR | 2
            sin(x)    | UNKNOWN_NAME     | 0
            cbrt(x)   | UNKNOWN_NAME     | 0
            x + e     | UNKNOWN_NAME     | 4
            π         | UNKNOWN_NAME     | 0
            """)
    void whatWasNotAddedIsUnknown(final String source, final Kind kind, final int position) {
        assertFails(kind, position, source, ALLOWED);
    }

    @Test
    void theListOfFunctionsHasOnlyTheAddedOnes() {
        assertEquals(List.of(), List.copyOf(EMPTY.functions()));
        assertEquals(List.of("pow", "sqrt"), ALLOWED.functions().stream().map(FunctionDef::name).sorted().toList());
        assertTrue(Syntax.standard().functions().size() > 20);
    }

    @Test
    void ownDefinitionsCanBeAdded() {
        final Syntax syntax = Syntax.emptyBuilder()
                .operator(ParserTest.infix("≤", Fixity.INFIX_LEFT, 4))
                .function(FunctionDef.of("twice", 1, args -> 2 * args[0]))
                .constant(new ConstantDef("tau", 2 * Math.PI, context -> null))
                .build();
        assertParses("1 twice tau ≤", "twice(1) ≤ tau", syntax);
        assertFails(Kind.UNKNOWN_OPERATOR, 2, "1 + tau", syntax);
    }

    @Test
    void aSyntaxCanHaveOnlyPrefixOperators() {
        final OperatorDef not = ParserTest.prefix("¬", OperatorDef.PRECEDENCE_SIGN);
        assertParses("x u¬ u¬", "¬¬x", only(true, not));
        assertParses("2 u¬ x *", "¬2x", only(true, not));
        assertParses("x u¬ u¬", "¬(¬x)", only(false, not));
        assertFails(Kind.MISSING_OPERATOR, 2, "¬2x", only(false, not));
    }

    @Test
    void aSyntaxCanHaveOnlyPostfixOperators() {
        final OperatorDef degrees = ParserTest.postfix("°", OperatorDef.PRECEDENCE_POWER + 1);
        assertParses("x ° °", "x°°", only(true, degrees));
        assertParses("2 x ° *", "2x°", only(true, degrees));
        assertParses("30 ° x *", "30°x", only(true, degrees));
        assertParses("x ° °", "(x°)°", only(false, degrees));
        assertFails(Kind.MISSING_OPERATOR, 3, "30°x", only(false, degrees));
    }

    @Test
    void aSyntaxCanHaveOnlyInfixOperators() {
        final OperatorDef atMost = ParserTest.infix("≤", Fixity.INFIX_LEFT, 4);
        final OperatorDef implies = ParserTest.infix("⇒", Fixity.INFIX_RIGHT, 2);
        assertParses("x y ≤ 2 ≤", "x ≤ y ≤ 2", only(true, atMost));
        assertParses("x y 2 ⇒ ⇒", "x ⇒ y ⇒ 2", only(true, implies));
        assertParses("x y 2 ≤ x ⇒ ⇒", "x ⇒ y ≤ 2 ⇒ x", only(true, atMost, implies));
        assertParses("2 x * 3 y * ≤", "2x ≤ 3y", only(true, atMost, implies));
        assertParses("x y 2 ≤ x ⇒ ⇒", "x ⇒ y ≤ 2 ⇒ x", only(false, atMost, implies));
        assertFails(Kind.MISSING_OPERATOR, 1, "2x ≤ 3y", only(false, atMost, implies));
    }

    @Test
    void aVariableCanNotHaveTheNameOfAnAddedFunction() {
        assertThrows(IllegalArgumentException.class,
                () -> Syntax.emptyBuilder().variable("sin").builtinFunctions("sin").build());
    }

    @Test
    void aVariableHidesAnAddedConstant() {
        final Syntax syntax = Syntax.emptyBuilder().variable("pi").builtinConstants("pi").build();
        assertInstanceOf(Token.VariableToken.class, Lexer.tokenize("pi", syntax).getFirst());
    }

    @Test
    void aBuiltSyntaxDoesNotFollowItsBuilder() {
        final Syntax.Builder builder = Syntax.emptyBuilder().variable("x").builtinOperators("+");
        final Syntax before = builder.build();
        builder.builtinOperators("*").builtinFunctions("sin");
        assertFails(Kind.UNKNOWN_OPERATOR, 2, "x * x", before);
        assertFails(Kind.UNKNOWN_NAME, 0, "sin(x)", before);
        assertParses("x x * x sin +", "x * x + sin(x)", builder.build());
    }

    @Test
    void fewerPrecedencesAllowDeeperNestingInRecursiveDescent() {
        final Syntax syntax = Syntax.emptyBuilder().variable("x").implicitMultiplication(false).build();
        final Parser parser = new RecursiveDescentParser();
        final String deepest = "(".repeat(TokenCursor.MAX_NESTING) + "x" + ")".repeat(TokenCursor.MAX_NESTING);
        assertEquals("x", postfixForm(parser, deepest, syntax));
        final SyntaxException e = assertThrows(SyntaxException.class,
                () -> postfixForm(parser, "(" + deepest + ")", syntax));
        assertEquals(Kind.NESTING_TOO_DEEP, e.kind());
    }

    @ParameterizedTest
    @ValueSource(strings = {"sin", "pi", "e"})
    void aNameThatIsNotTakenCanBeAVariable(final String name) {
        assertParses(name, name, Syntax.emptyBuilder().variable(name).build());
    }

    @Test
    void onlyBuiltinNamesCanBeAddedByName() {
        assertThrows(IllegalArgumentException.class, () -> Syntax.emptyBuilder().builtinFunctions("twice"));
        assertThrows(IllegalArgumentException.class, () -> Syntax.emptyBuilder().builtinOperators("≤"));
        assertThrows(IllegalArgumentException.class, () -> Syntax.emptyBuilder().builtinConstants("tau"));
    }

    @Test
    void builtinsCanBeLeftOutByName() {
        final Syntax syntax = Syntax.builder().without("i", "re", "sin", "^", "-").variables("r", "x").build();
        assertParses("r e * x *", "re(x)", syntax);
        assertParses("x cos 2 +", "cos(x) + 2", syntax);
        assertFails(Kind.UNKNOWN_NAME, 1, "2i", syntax);
        assertFails(Kind.UNKNOWN_NAME, 0, "sin(x)", syntax);
        assertFails(Kind.UNKNOWN_OPERATOR, 1, "x^2", syntax);
        assertFails(Kind.UNKNOWN_OPERATOR, 2, "x - 2", syntax);
        assertFails(Kind.UNKNOWN_OPERATOR, 0, "-x", syntax);
        assertTrue(syntax.functions().stream().map(FunctionDef::name).noneMatch(List.of("re", "sin")::contains));
        assertTrue(syntax.functions().stream().map(FunctionDef::name).anyMatch("cos"::equals));
    }

    @Test
    void aNameThatWasLeftOutIsFree() {
        final FunctionDef function = FunctionDef.of("i", 1, args -> -args[0]);
        final IllegalArgumentException clash = assertThrows(IllegalArgumentException.class,
                () -> Syntax.builder().function(function).build());
        assertTrue(clash.getMessage().contains("without(\"i\")"), clash.getMessage());
        assertParses("2 i", "i(2)", Syntax.builder().without("i").function(function).build());

        assertThrows(IllegalArgumentException.class, () -> Syntax.builder().variable("re").build());
        assertParses("re", "re", Syntax.builder().without("re").variable("re").build());

        final ConstantDef constant = new ConstantDef("arg", 7, context -> null);
        assertThrows(IllegalArgumentException.class, () -> Syntax.builder().constant(constant).build());
        assertParses("arg", "arg", Syntax.builder().without("arg").constant(constant).build());
    }

    @Test
    void onlyBuiltinsCanBeLeftOut() {
        final IllegalArgumentException e =
                assertThrows(IllegalArgumentException.class, () -> Syntax.builder().without("sine"));
        assertEquals("There is nothing built-in named 'sine'", e.getMessage());
        assertThrows(IllegalArgumentException.class, () -> Syntax.builder().without("≤"));
    }

    @Test
    void whatWasAddedIsNotLeftOut() {
        final Syntax syntax = Syntax.builder().without("sqrt", "+")
                .function(FunctionDef.of("sqrt", 1, args -> 0))
                .operator(ParserTest.infix("+", Fixity.INFIX_LEFT, OperatorDef.PRECEDENCE_ADDITION))
                .build();
        assertParses("4 sqrt 1 +", "sqrt(4) + 1", syntax);
    }

    @Test
    void theUsualBuilderStillStartsWithEverything() {
        assertParses("x sin pi + 2 ^", "(sin(x) + pi)^2", Syntax.builder().variable("x").build());
        assertThrows(IllegalArgumentException.class, () -> Syntax.builder().variable("sin").build());
    }
}
