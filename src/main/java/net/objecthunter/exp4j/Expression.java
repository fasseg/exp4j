/*
 * Copyright 2014 Frank Asseg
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
package net.objecthunter.exp4j;

import net.objecthunter.exp4j.eval.DoubleEvaluator;
import net.objecthunter.exp4j.eval.DoubleStackEvaluator;
import net.objecthunter.exp4j.eval.Program;
import net.objecthunter.exp4j.syntax.Lexer;
import net.objecthunter.exp4j.syntax.ShuntingYardParser;
import net.objecthunter.exp4j.syntax.Syntax;
import net.objecthunter.exp4j.syntax.SyntaxException;
import net.objecthunter.exp4j.syntax.Token;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;

/**
 * An expression in {@code double} precision with settable variables. Not thread-safe because of
 * {@link #setVariable}; see {@link net.objecthunter.exp4j.formula.Formula} for the immutable API with BigDecimal
 * support.
 */
public class Expression {

    /** The constants are variables here, so that they can be changed. */
    static final Map<String, Double> CONSTANTS = Map.of(
            "pi", Math.PI,
            "π", Math.PI,
            "e", Math.E,
            "φ", (1d + Math.sqrt(5d)) / 2d);

    private final Syntax syntax;

    /** The slots of the variables that the expression uses. */
    private final int[] usedSlots;

    /** Null if {@link #problem} is set. */
    private final DoubleEvaluator evaluator;

    /** A missing operand or a wrong number of arguments; reported by validate() and evaluate(). */
    private final SyntaxException problem;

    /** The values by slot, the index in the list of declared variables. */
    private final double[] values;

    private final boolean[] assigned;

    /**
     * Creates a new expression that is a copy of the existing one.
     *
     * @param existing the expression to copy
     */
    public Expression(final Expression existing) {
        this.syntax = existing.syntax;
        this.usedSlots = existing.usedSlots;
        this.evaluator = existing.evaluator;
        this.problem = existing.problem;
        this.values = existing.values.clone();
        this.assigned = existing.assigned.clone();
    }

    Expression(final String source, final Syntax syntax) {
        final List<Token> tokens = tokenize(source, syntax);
        DoubleEvaluator compiled = null;
        SyntaxException deferred = null;
        try {
            compiled = new DoubleStackEvaluator(
                    Program.compile(new ShuntingYardParser().parse(tokens, syntax), syntax.variables()));
        } catch (final SyntaxException e) {
            if (e.kind() != SyntaxException.Kind.MISSING_OPERAND && e.kind() != SyntaxException.Kind.ARGUMENT_COUNT) {
                throw e;
            }
            deferred = e;
        }
        this.syntax = syntax;
        this.evaluator = compiled;
        this.problem = deferred;
        this.usedSlots = findUsedSlots(tokens, syntax.variables());
        this.values = new double[syntax.variables().size()];
        this.assigned = new boolean[values.length];
        this.clearVariables();
    }

    private static int[] findUsedSlots(final List<Token> tokens, final List<String> variables) {
        final int[] slots = new int[variables.size()];
        int count = 0;
        for (int slot = 0; slot < slots.length; slot++) {
            if (uses(tokens, variables.get(slot))) {
                slots[count++] = slot;
            }
        }
        return Arrays.copyOf(slots, count);
    }

    private static boolean uses(final List<Token> tokens, final String variable) {
        for (final Token token : tokens) {
            if (token instanceof Token.VariableToken(String name, int position) && name.equals(variable)) {
                return true;
            }
        }
        return false;
    }

    private static List<Token> tokenize(final String source, final Syntax syntax) {
        try {
            return Lexer.tokenize(source, syntax);
        } catch (final SyntaxException e) {
            if (e.kind() == SyntaxException.Kind.MALFORMED_NUMBER) {
                throw new NumberFormatException(e.getMessage());
            }
            throw e;
        }
    }

    public Expression setVariable(final String name, final double value) {
        this.checkVariableName(name);
        final int slot = this.syntax.variables().indexOf(name);
        if (slot >= 0) {
            this.values[slot] = value;
            this.assigned[slot] = true;
        }
        return this;
    }

    private void checkVariableName(final String name) {
        if (this.syntax.function(name).isPresent()) {
            throw new IllegalArgumentException("The variable name '" + name + "' is invalid. Since there exists a function with the same name");
        }
    }

    public Expression setVariables(final Map<String, Double> variables) {
        for (final Map.Entry<String, Double> v : variables.entrySet()) {
            this.setVariable(v.getKey(), v.getValue());
        }
        return this;
    }

    /**
     * Forget all variable values. The constants get their original values back.
     *
     * @return this expression
     */
    public Expression clearVariables() {
        Arrays.fill(this.assigned, false);
        CONSTANTS.forEach(this::setVariable);
        return this;
    }

    public Set<String> getVariableNames() {
        final Set<String> names = new HashSet<>();
        for (final int slot : this.usedSlots) {
            names.add(this.syntax.variables().get(slot));
        }
        return names;
    }

    public ValidationResult validate(final boolean checkVariablesSet) {
        final List<String> errors = new ArrayList<>(0);
        if (checkVariablesSet) {
            for (final int slot : this.usedSlots) {
                if (!this.assigned[slot]) {
                    errors.add("The variable '" + this.syntax.variables().get(slot) + "' has not been set");
                }
            }
        }
        if (this.problem != null) {
            // Callers may compare this text, so it stays as it was in 0.4
            errors.add(this.problem.kind() == SyntaxException.Kind.MISSING_OPERAND
                    ? "Too many operators"
                    : this.problem.getMessage());
        }
        return errors.isEmpty() ? ValidationResult.SUCCESS : new ValidationResult(false, errors);
    }

    public ValidationResult validate() {
        return validate(true);
    }

    public Future<Double> evaluateAsync(final ExecutorService executor) {
        return executor.submit(this::evaluate);
    }

    public double evaluate() {
        if (this.problem != null) {
            throw new IllegalArgumentException(this.problem.getMessage(), this.problem);
        }
        for (final int slot : this.usedSlots) {
            if (!this.assigned[slot]) {
                throw new IllegalArgumentException("No value has been set for the variable '"
                        + this.syntax.variables().get(slot) + "'.");
            }
        }
        return this.evaluator.evaluate(this.values);
    }
}
