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
import net.objecthunter.exp4j.formula.ComplexFormula;
import net.objecthunter.exp4j.formula.DecimalComplexFormula;
import net.objecthunter.exp4j.formula.Formula;
import net.objecthunter.exp4j.syntax.Syntax;
import net.objecthunter.exp4j.syntax.SyntaxException;

import java.io.PrintStream;
import java.math.BigDecimal;
import java.math.MathContext;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;

/**
 * Evaluates an expression given on the command line.
 */
public final class Main {

    static final int OK = 0;
    static final int EXPRESSION_ERROR = 1;
    static final int USAGE_ERROR = 2;

    private static final String USAGE = """
            Usage: java -jar exp4j.jar [options] expression [name=value ...]

              --precision N      calculate with BigDecimal and N digits instead of double
              --complex          calculate with complex numbers: "sqrt(-4)", "(1 + 2i)^2";
                                 together with --precision they have N digits
              --parser NAME      pratt (default), shunting-yard or recursive-descent
              --evaluator NAME   stack (default) or tree
              --explain          show tokens, syntax tree, postfix form and stack steps
              --help             show this text
              --                 end of options, for expressions that start with --

            Example: java -jar exp4j.jar --precision 50 "2 sin(x)" x=0.1
            """;

    private Main() {
    }

    public static void main(final String[] args) {
        final int status = run(System.out, System.err, args);
        if (status != OK) {
            System.exit(status);
        }
    }

    static int run(final PrintStream out, final PrintStream err, final String... args) {
        try {
            final Options options = Options.parse(args);
            if (options.help()) {
                out.print(USAGE);
            } else {
                out.print(evaluate(options));
            }
            return OK;
        } catch (final UsageException e) {
            err.println("Error: " + e.getMessage());
            err.println();
            err.print(USAGE);
            return USAGE_ERROR;
        } catch (final ExpressionException e) {
            err.println(e.getMessage());
            return EXPRESSION_ERROR;
        } catch (final ArithmeticException | IllegalArgumentException e) {
            err.println("Error: " + e.getMessage());
            return EXPRESSION_ERROR;
        }
    }

    /** A syntax error, already formatted with the expression and a marker. */
    private static final class ExpressionException extends RuntimeException {
        private static final long serialVersionUID = 1L;

        private ExpressionException(final String source, final SyntaxException cause) {
            super(source + System.lineSeparator()
                    + " ".repeat(cause.position()) + "^" + System.lineSeparator()
                    + "Error: " + cause.getMessage(), cause);
        }
    }

    private static String evaluate(final Options options) {
        final Formula formula = parse(options);
        final StringBuilder output = new StringBuilder();
        if (options.explain()) {
            output.append(Explanation.structure(formula));
        }
        if (options.complex() && options.precision().isPresent()) {
            final MathContext context = new MathContext(options.precision().getAsInt());
            // Before the steps, because it refuses a variable named i
            final DecimalComplexFormula precise = formula.toDecimalComplex(context, options.strategy());
            final Map<String, DecimalComplex> values = values(options, text -> readDecimalComplex(text, context));
            if (options.explain()) {
                output.append(Explanation.decimalComplexSteps(formula, values, context));
            }
            output.append(Explanation.format(precise.evaluate(values)));
        } else if (options.complex()) {
            final ComplexFormula complex = formula.toComplex(options.strategy());
            final Map<String, Complex> values = values(options, Main::readComplex);
            if (options.explain()) {
                output.append(Explanation.complexSteps(formula, values));
            }
            output.append(complex.evaluate(values));
        } else if (options.precision().isPresent()) {
            final MathContext context = new MathContext(options.precision().getAsInt());
            final Map<String, BigDecimal> values = values(options, BigDecimal::new);
            if (options.explain()) {
                output.append(Explanation.steps(formula, values, context));
            }
            output.append(Explanation.format(formula.toDecimal(context, options.strategy()).evaluate(values)));
        } else {
            final Map<String, Double> values = values(options, Double::valueOf);
            if (options.explain()) {
                output.append(Explanation.steps(formula, values));
            }
            output.append(formula.toDouble(options.strategy()).evaluate(values));
        }
        return output.append(System.lineSeparator()).toString();
    }

    private static Formula parse(final Options options) {
        final String source = options.expression();
        final Syntax syntax;
        try {
            syntax = Syntax.builder().variables(options.variables().keySet().toArray(String[]::new)).build();
        } catch (final IllegalArgumentException e) {
            throw new UsageException(e.getMessage());
        }
        try {
            return Formula.parse(source, syntax, options.parser());
        } catch (final SyntaxException e) {
            throw new ExpressionException(source, e);
        }
    }

    /**
     * Reads a value such as {@code 2}, {@code -3i} or {@code 1+2i}, which is an expression without variables.
     *
     * @throws ArithmeticException if the expression has no value, as {@code 1/0}
     */
    private static Complex readComplex(final String text) {
        try {
            return Formula.parse(text).toComplex().evaluate();
        } catch (final SyntaxException e) {
            // What double mode reads too, such as NaN and Infinity
            return Complex.of(Double.parseDouble(text));
        }
    }

    /** Like {@link #readComplex}, with all the digits of the text. */
    private static DecimalComplex readDecimalComplex(final String text, final MathContext context) {
        try {
            // No number in the text has more digits than the text has characters, so that none is rounded
            final int digits = Math.max(text.length(), Formula.workingContext(context).getPrecision());
            return Formula.parse(text).toDecimalComplex(new MathContext(digits)).evaluate();
        } catch (final SyntaxException e) {
            // What BigDecimal mode reads too
            return DecimalComplex.of(new BigDecimal(text));
        }
    }

    private static <T> Map<String, T> values(final Options options, final Function<String, T> reader) {
        final Map<String, T> values = new TreeMap<>();
        options.variables().forEach((name, text) -> {
            try {
                values.put(name, reader.apply(text));
            } catch (final NumberFormatException e) {
                throw new UsageException("The value of " + name + " is not a number: '" + text + "'");
            } catch (final ArithmeticException e) {
                // A complex value is an expression, which can be without a result
                throw new UsageException(
                        "The value of " + name + " has no result: '" + text + "' (" + e.getMessage() + ")");
            }
        });
        return values;
    }
}
