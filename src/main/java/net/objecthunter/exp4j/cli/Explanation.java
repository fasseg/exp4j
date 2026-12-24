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
package net.objecthunter.exp4j.cli;

import net.objecthunter.exp4j.complex.Complex;
import net.objecthunter.exp4j.complex.DecimalComplex;
import net.objecthunter.exp4j.eval.ComplexStackEvaluator;
import net.objecthunter.exp4j.eval.DecimalComplexStackEvaluator;
import net.objecthunter.exp4j.eval.DecimalStackEvaluator;
import net.objecthunter.exp4j.eval.DoubleStackEvaluator;
import net.objecthunter.exp4j.eval.Instruction;
import net.objecthunter.exp4j.formula.Formula;
import net.objecthunter.exp4j.syntax.Node;
import net.objecthunter.exp4j.syntax.Token;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Shows how an expression is read and calculated. Uses ASCII only, so that it works on every terminal.
 */
final class Explanation {

    private static final String NEW_LINE = System.lineSeparator();

    /** Drawing is recursive and unreadable for deep trees anyway. */
    private static final int MAX_DRAWN_DEPTH = 100;

    /** Longer numbers are shown with an exponent. */
    private static final int MAX_PLAIN_ZEROS = 6;

    private Explanation() {
    }

    /** Tokens, syntax tree and postfix form. */
    static String structure(final Formula formula) {
        final StringBuilder text = new StringBuilder("Tokens:  ");
        text.append(formula.tokens().stream()
                .filter(token -> !(token instanceof Token.EndToken))
                .map(Explanation::describe)
                .collect(Collectors.joining(" ")));
        if (formula.tokens().stream().anyMatch(Explanation::isImplicit)) {
            text.append("    ([*] was not written)");
        }
        text.append(NEW_LINE).append("Postfix: ").append(Node.postOrder(formula.root()).stream()
                .map(node -> node.label().replace("unary ", "unary"))
                .collect(Collectors.joining(" ")));
        text.append(NEW_LINE).append("Tree:").append(NEW_LINE);
        if (Node.depth(formula.root()) > MAX_DRAWN_DEPTH) {
            return text.append("  (too deep to draw)").append(NEW_LINE).toString();
        }
        text.append("  ").append(formula.root().label()).append(NEW_LINE);
        drawChildren(formula.root(), "  ", text);
        return text.toString();
    }

    private static boolean isImplicit(final Token token) {
        return token instanceof Token.OperatorToken operator && operator.implicit();
    }

    private static String describe(final Token token) {
        return isImplicit(token) ? "[" + token.text() + "]" : token.text();
    }

    private static void drawChildren(final Node parent, final String indent, final StringBuilder text) {
        final List<Node> children = parent.children();
        for (int i = 0; i < children.size(); i++) {
            final boolean last = i == children.size() - 1;
            text.append(indent).append(last ? "\\- " : "+- ").append(children.get(i).label()).append(NEW_LINE);
            drawChildren(children.get(i), indent + (last ? "   " : "|  "), text);
        }
    }

    static String steps(final Formula formula, final Map<String, Double> values) {
        final StringBuilder text = header();
        final double[] slots = formula.variables().stream().mapToDouble(values::get).toArray();
        new DoubleStackEvaluator(formula.program()).trace(slots, (instruction, stack) ->
                appendStep(text, instruction, stack.stream().map(String::valueOf).toList()));
        return text.append(NEW_LINE).toString();
    }

    /** Shows the intermediate results rounded to the requested precision. */
    static String steps(final Formula formula, final Map<String, BigDecimal> values, final MathContext context) {
        final StringBuilder text = header();
        final BigDecimal[] slots = formula.variables().stream().map(values::get).toArray(BigDecimal[]::new);
        new DecimalStackEvaluator(formula.program(), Formula.workingContext(context)).trace(slots,
                (instruction, stack) -> appendStep(text, instruction,
                        stack.stream().map(value -> format(value.round(context))).toList()));
        return text.append(NEW_LINE).toString();
    }

    static String complexSteps(final Formula formula, final Map<String, Complex> values) {
        final StringBuilder text = header();
        final Complex[] slots = formula.variables().stream().map(values::get).toArray(Complex[]::new);
        new ComplexStackEvaluator(formula.program()).trace(slots, (instruction, stack) ->
                appendStep(text, instruction, stack.stream().map(Complex::toString).toList()));
        return text.append(NEW_LINE).toString();
    }

    /** Shows the intermediate results rounded to the requested precision. */
    static String decimalComplexSteps(final Formula formula, final Map<String, DecimalComplex> values,
                                      final MathContext context) {
        final StringBuilder text = header();
        final DecimalComplex[] slots =
                formula.variables().stream().map(values::get).toArray(DecimalComplex[]::new);
        new DecimalComplexStackEvaluator(formula.program(), Formula.workingContext(context)).trace(slots,
                (instruction, stack) -> appendStep(text, instruction,
                        stack.stream().map(value -> format(value.round(context))).toList()));
        return text.append(NEW_LINE).toString();
    }

    private static StringBuilder header() {
        return new StringBuilder("Stack after each step:").append(NEW_LINE);
    }

    private static void appendStep(final StringBuilder text, final Instruction instruction, final List<String> stack) {
        text.append(String.format("  %-16s %s", instruction, String.join("  ", stack))).append(NEW_LINE);
    }

    /** {@code 3}, {@code 2i} or {@code 3 - 2i}, with the parts as {@link #format(BigDecimal)} writes them. */
    static String format(final DecimalComplex value) {
        if (value.isReal()) {
            return format(value.re());
        }
        final String im = format(value.im().abs()) + "i";
        if (value.re().signum() == 0) {
            return value.im().signum() < 0 ? "-" + im : im;
        }
        return format(value.re()) + (value.im().signum() < 0 ? " - " : " + ") + im;
    }

    /** Without trailing zeros, and with an exponent only if the number would need many zeros. */
    static String format(final BigDecimal value) {
        final BigDecimal stripped = value.stripTrailingZeros();
        final long digitsBeforePoint = (long) stripped.precision() - stripped.scale();
        final boolean plain = digitsBeforePoint > -MAX_PLAIN_ZEROS
                && -(long) stripped.scale() <= MAX_PLAIN_ZEROS;
        return plain ? stripped.toPlainString() : stripped.toString();
    }
}
