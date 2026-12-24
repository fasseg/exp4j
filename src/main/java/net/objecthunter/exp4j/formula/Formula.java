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
package net.objecthunter.exp4j.formula;

import net.objecthunter.exp4j.complex.Complex;
import net.objecthunter.exp4j.eval.ComplexEvaluator;
import net.objecthunter.exp4j.eval.ComplexStackEvaluator;
import net.objecthunter.exp4j.eval.ComplexTreeEvaluator;
import net.objecthunter.exp4j.eval.DecimalComplexEvaluator;
import net.objecthunter.exp4j.eval.DecimalComplexStackEvaluator;
import net.objecthunter.exp4j.eval.DecimalComplexTreeEvaluator;
import net.objecthunter.exp4j.eval.DecimalEvaluator;
import net.objecthunter.exp4j.eval.DecimalStackEvaluator;
import net.objecthunter.exp4j.eval.DecimalTreeEvaluator;
import net.objecthunter.exp4j.eval.DoubleEvaluator;
import net.objecthunter.exp4j.eval.DoubleStackEvaluator;
import net.objecthunter.exp4j.eval.DoubleTreeEvaluator;
import net.objecthunter.exp4j.eval.Program;
import net.objecthunter.exp4j.eval.Strategy;
import net.objecthunter.exp4j.syntax.ConstantDef;
import net.objecthunter.exp4j.syntax.Lexer;
import net.objecthunter.exp4j.syntax.Node;
import net.objecthunter.exp4j.syntax.Parser;
import net.objecthunter.exp4j.syntax.PrattParser;
import net.objecthunter.exp4j.syntax.Syntax;
import net.objecthunter.exp4j.syntax.SyntaxException;
import net.objecthunter.exp4j.syntax.Token;

import java.math.MathContext;
import java.util.List;

/**
 * A parsed expression. It has no kind of number yet: choose one with {@link #toDouble()},
 * {@link #toDecimal(MathContext)}, {@link #toComplex()} or {@link #toDecimalComplex(MathContext)}.
 * <pre>{@code
 * final Formula formula = Formula.parse("3 sin(y) - 2/(x - 2)", "x", "y");
 * final double result = formula.toDouble().evaluate(Map.of("x", 2.3, "y", 3.14));
 * }</pre>
 * Immutable and thread-safe.
 */
public final class Formula {

    /** Extra digits for intermediate results, so that {@code 1/3*3} is 1. */
    static final int GUARD_DIGITS = 10;

    private static final String IMAGINARY_UNIT = "i";

    private final String source;
    private final Syntax syntax;
    private final List<Token> tokens;
    private final Node root;
    private final Program program;

    private Formula(final String source, final Syntax syntax, final Parser parser) {
        this.source = source;
        this.syntax = syntax;
        this.tokens = Lexer.tokenize(source, syntax);
        this.root = parser.parse(tokens, syntax);
        this.program = Program.compile(root, syntax.variables());
    }

    /**
     * Parses with the built-in operators, functions and constants.
     *
     * @throws SyntaxException if the expression is not valid
     */
    public static Formula parse(final String source, final String... variables) {
        return parse(source, Syntax.builder().variables(variables).build());
    }

    /** @throws SyntaxException if the expression is not valid */
    public static Formula parse(final String source, final Syntax syntax) {
        return parse(source, syntax, new PrattParser());
    }

    /** @throws SyntaxException if the expression is not valid */
    public static Formula parse(final String source, final Syntax syntax, final Parser parser) {
        return new Formula(source, syntax, parser);
    }

    /** @throws IllegalArgumentException if the expression uses a constant that is not real, such as i */
    public DoubleFormula toDouble() {
        return toDouble(Strategy.STACK);
    }

    /** Like {@link #toDouble()}, with a choice of the evaluation method. */
    public DoubleFormula toDouble(final Strategy strategy) {
        final DoubleEvaluator evaluator = switch (strategy) {
            case STACK -> new DoubleStackEvaluator(program);
            case TREE -> new DoubleTreeEvaluator(root, variables());
        };
        return new DoubleFormula(this, evaluator);
    }

    /** Uses {@link MathContext#DECIMAL128}, which has 34 digits. */
    public DecimalFormula toDecimal() {
        return toDecimal(MathContext.DECIMAL128);
    }

    /**
     * @param context the precision and rounding of the result; the precision must not be 0 (unlimited)
     * @throws UnsupportedOperationException if a custom function or operator has no BigDecimal implementation
     * @throws IllegalArgumentException      if the expression uses a constant that is not real, such as i
     */
    public DecimalFormula toDecimal(final MathContext context) {
        return toDecimal(context, Strategy.STACK);
    }

    /** Like {@link #toDecimal(MathContext)}, with a choice of the evaluation method. */
    public DecimalFormula toDecimal(final MathContext context, final Strategy strategy) {
        final MathContext working = workingContext(context);
        final DecimalEvaluator evaluator = switch (strategy) {
            case STACK -> new DecimalStackEvaluator(program, working);
            case TREE -> new DecimalTreeEvaluator(root, variables(), working);
        };
        return new DecimalFormula(this, evaluator, context);
    }

    /**
     * Calculates with complex numbers in {@code double} precision, so that {@code sqrt(-4)} is {@code 2i}. A function
     * or operator without a complex implementation still works for real numbers.
     *
     * @throws IllegalArgumentException if the syntax has a variable, a function or another constant named
     *                                  {@code i}, which is reserved for the imaginary unit here
     */
    public ComplexFormula toComplex() {
        return toComplex(Strategy.STACK);
    }

    /** Like {@link #toComplex()}, with a choice of the evaluation method. */
    public ComplexFormula toComplex(final Strategy strategy) {
        requireImaginaryUnit();
        final ComplexEvaluator evaluator = switch (strategy) {
            case STACK -> new ComplexStackEvaluator(program);
            case TREE -> new ComplexTreeEvaluator(root, variables());
        };
        return new ComplexFormula(this, evaluator);
    }

    /** Like {@link #toDecimalComplex(MathContext)} with {@link MathContext#DECIMAL128}, which has 34 digits. */
    public DecimalComplexFormula toDecimalComplex() {
        return toDecimalComplex(MathContext.DECIMAL128);
    }

    /**
     * Calculates with complex numbers that have BigDecimal parts, so that {@code sqrt(-2)} has as many digits as
     * the context asks for. A function or operator without an implementation for them still works for real
     * numbers, if it has a BigDecimal implementation.
     *
     * @param context the precision and rounding of both parts of the result; the precision must not be 0
     *                (unlimited)
     * @throws UnsupportedOperationException if a custom function or operator has no BigDecimal implementation
     * @throws IllegalArgumentException      if the syntax has a variable, a function or another constant named
     *                                       {@code i}, which is reserved for the imaginary unit here
     */
    public DecimalComplexFormula toDecimalComplex(final MathContext context) {
        return toDecimalComplex(context, Strategy.STACK);
    }

    /** Like {@link #toDecimalComplex(MathContext)}, with a choice of the evaluation method. */
    public DecimalComplexFormula toDecimalComplex(final MathContext context, final Strategy strategy) {
        requireImaginaryUnit();
        final MathContext working = workingContext(context);
        final DecimalComplexEvaluator evaluator = switch (strategy) {
            case STACK -> new DecimalComplexStackEvaluator(program, working);
            case TREE -> new DecimalComplexTreeEvaluator(root, variables(), working);
        };
        return new DecimalComplexFormula(this, evaluator, context);
    }

    /** In the complex modes the name i means nothing but the imaginary unit, whether the expression uses it or not. */
    private void requireImaginaryUnit() {
        final String kind;
        if (syntax.isVariable(IMAGINARY_UNIT)) {
            kind = "a variable";
        } else if (syntax.function(IMAGINARY_UNIT).isPresent()) {
            kind = "a function";
        } else if (syntax.constant(IMAGINARY_UNIT).map(ConstantDef::complexValue)
                .filter(value -> !Complex.I.equals(value)).isPresent()) {
            kind = "another constant";
        } else {
            return;
        }
        throw new IllegalArgumentException("In complex mode '" + IMAGINARY_UNIT
                + "' is reserved for the imaginary unit: it can not be " + kind);
    }

    /** The context used for intermediate results. */
    public static MathContext workingContext(final MathContext context) {
        if (context.getPrecision() == 0) {
            throw new IllegalArgumentException("Unlimited precision is not possible: 1/3 has infinitely many digits");
        }
        return new MathContext(Math.addExact(context.getPrecision(), GUARD_DIGITS));
    }

    public String source() {
        return source;
    }

    /** The declared variables, in declaration order. */
    public List<String> variables() {
        return syntax.variables();
    }

    public Syntax syntax() {
        return syntax;
    }

    public List<Token> tokens() {
        return tokens;
    }

    /** The root of the syntax tree. */
    public Node root() {
        return root;
    }

    /** The postfix form. */
    public Program program() {
        return program;
    }

    @Override
    public String toString() {
        return source;
    }
}
