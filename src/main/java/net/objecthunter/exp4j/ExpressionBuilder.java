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

import net.objecthunter.exp4j.function.Function;
import net.objecthunter.exp4j.operator.Operator;
import net.objecthunter.exp4j.syntax.Fixity;
import net.objecthunter.exp4j.syntax.FunctionDef;
import net.objecthunter.exp4j.syntax.OperatorDef;
import net.objecthunter.exp4j.syntax.Syntax;

import java.util.*;

/**
 * Factory class for {@link Expression} instances: the entry point of the API of exp4j 0.4.
 *
 * @deprecated use {@link net.objecthunter.exp4j.formula.Formula#parse(String, String...) Formula.parse}, with a
 * {@link Syntax} from {@link Syntax#builder()} for custom functions and operators. A formula is immutable and
 * thread-safe, and it also calculates with BigDecimal and complex numbers.
 * <pre>{@code
 * // new ExpressionBuilder("3 * x + y").variables("x", "y").build().setVariable("x", 2).setVariable("y", 1).evaluate()
 * Formula.parse("3 * x + y", "x", "y").toDouble().evaluate(2, 1)
 * }</pre>
 * There, {@code i}, {@code re}, {@code im}, {@code arg} and {@code conj} are built-in names, unless they are left
 * out with {@link Syntax.Builder#without(String...)}.
 */
@Deprecated
public class ExpressionBuilder {

    /** Built-in names that came after 0.5. Here they stay free for variables and functions. */
    private static final String[] NAMES_AFTER_05 = {"i", "re", "im", "arg", "conj"};

    private final String expression;

    private final Map<String, Function> userFunctions;

    private final Map<String, Operator> userOperators;

    private final Set<String> variableNames;

    private boolean implicitMultiplication = true;

    /**
     * Create a new ExpressionBuilder instance and initialize it with a given expression string.
     *
     * @param expression the expression to be parsed
     * @deprecated use {@link net.objecthunter.exp4j.formula.Formula#parse(String, String...)} or
     * {@link net.objecthunter.exp4j.formula.Formula#parse(String, Syntax)}
     */
    @Deprecated
    public ExpressionBuilder(String expression) {
        if (expression == null || expression.trim().length() == 0) {
            throw new IllegalArgumentException("Expression can not be empty");
        }
        this.expression = expression;
        this.userOperators = new HashMap<>(4);
        this.userFunctions = new HashMap<>(4);
        this.variableNames = new HashSet<>(4);
    }

    /**
     * Add a {@link net.objecthunter.exp4j.function.Function} implementation available for use in the expression
     *
     * @param function the custom {@link net.objecthunter.exp4j.function.Function} implementation that should be available for use in the expression.
     * @return the ExpressionBuilder instance
     * @deprecated use {@link Syntax.Builder#function(FunctionDef)}
     */
    @Deprecated
    public ExpressionBuilder function(Function function) {
        this.userFunctions.put(function.getName(), function);
        return this;
    }

    /**
     * Add multiple {@link net.objecthunter.exp4j.function.Function} implementations available for use in the expression
     *
     * @param functions the custom {@link net.objecthunter.exp4j.function.Function} implementations
     * @return the ExpressionBuilder instance
     * @deprecated use {@link Syntax.Builder#function(FunctionDef)}
     */
    @Deprecated
    public ExpressionBuilder functions(Function... functions) {
        for (Function f : functions) {
            this.userFunctions.put(f.getName(), f);
        }
        return this;
    }

    /**
     * Add multiple {@link net.objecthunter.exp4j.function.Function} implementations available for use in the expression
     *
     * @param functions A {@link java.util.List} of custom {@link net.objecthunter.exp4j.function.Function} implementations
     * @return the ExpressionBuilder instance
     * @deprecated use {@link Syntax.Builder#function(FunctionDef)}
     */
    @Deprecated
    public ExpressionBuilder functions(List<Function> functions) {
        for (Function f : functions) {
            this.userFunctions.put(f.getName(), f);
        }
        return this;
    }

    /**
     * Declare variable names used in the expression
     *
     * @param variableNames the variables used in the expression
     * @return the ExpressionBuilder instance
     * @deprecated name the variables in {@link net.objecthunter.exp4j.formula.Formula#parse(String, String...)}, or use
     * {@link Syntax.Builder#variables(String...)}
     */
    @Deprecated
    public ExpressionBuilder variables(Set<String> variableNames) {
        this.variableNames.addAll(variableNames);
        return this;
    }

    /**
     * Declare variable names used in the expression
     *
     * @param variableNames the variables used in the expression
     * @return the ExpressionBuilder instance
     * @deprecated name the variables in {@link net.objecthunter.exp4j.formula.Formula#parse(String, String...)}, or use
     * {@link Syntax.Builder#variables(String...)}
     */
    @Deprecated
    public ExpressionBuilder variables(String... variableNames) {
        Collections.addAll(this.variableNames, variableNames);
        return this;
    }

    /**
     * Declare a variable used in the expression
     *
     * @param variableName the variable used in the expression
     * @return the ExpressionBuilder instance
     * @deprecated name the variables in {@link net.objecthunter.exp4j.formula.Formula#parse(String, String...)}, or use
     * {@link Syntax.Builder#variables(String...)}
     */
    @Deprecated
    public ExpressionBuilder variable(String variableName) {
        this.variableNames.add(variableName);
        return this;
    }

    /**
     * @deprecated use {@link Syntax.Builder#implicitMultiplication(boolean)}
     */
    @Deprecated
    public ExpressionBuilder implicitMultiplication(boolean enabled) {
        this.implicitMultiplication = enabled;
        return this;
    }

    /**
     * Add an {@link net.objecthunter.exp4j.operator.Operator} which should be available for use in the expression
     *
     * @param operator the custom {@link net.objecthunter.exp4j.operator.Operator} to add
     * @return the ExpressionBuilder instance
     * @deprecated use {@link Syntax.Builder#operator(OperatorDef)}
     */
    @Deprecated
    public ExpressionBuilder operator(Operator operator) {
        this.checkOperatorSymbol(operator);
        this.userOperators.put(operator.getSymbol(), operator);
        return this;
    }

    private void checkOperatorSymbol(Operator op) {
        String name = op.getSymbol();
        for (char ch : name.toCharArray()) {
            if (!Operator.isAllowedOperatorChar(ch)) {
                throw new IllegalArgumentException("The operator symbol '" + name + "' is invalid");
            }
        }
    }

    /**
     * Add multiple {@link net.objecthunter.exp4j.operator.Operator} implementations which should be available for use in the expression
     *
     * @param operators the set of custom {@link net.objecthunter.exp4j.operator.Operator} implementations to add
     * @return the ExpressionBuilder instance
     * @deprecated use {@link Syntax.Builder#operator(OperatorDef)}
     */
    @Deprecated
    public ExpressionBuilder operator(Operator... operators) {
        for (Operator o : operators) {
            this.operator(o);
        }
        return this;
    }

    /**
     * Add multiple {@link net.objecthunter.exp4j.operator.Operator} implementations which should be available for use in the expression
     *
     * @param operators the {@link java.util.List} of custom {@link net.objecthunter.exp4j.operator.Operator} implementations to add
     * @return the ExpressionBuilder instance
     * @deprecated use {@link Syntax.Builder#operator(OperatorDef)}
     */
    @Deprecated
    public ExpressionBuilder operator(List<Operator> operators) {
        for (Operator o : operators) {
            this.operator(o);
        }
        return this;
    }

    /**
     * Build the {@link Expression} instance using the custom operators and functions set.
     *
     * @return an {@link Expression} instance which can be used to evaluate the result of the expression
     * @deprecated use {@link net.objecthunter.exp4j.formula.Formula#parse(String, Syntax)} and
     * {@link net.objecthunter.exp4j.formula.Formula#toDouble()}
     */
    @Deprecated
    public Expression build() {
        final Syntax.Builder syntax = Syntax.builder()
                .without(NAMES_AFTER_05)
                .implicitMultiplication(this.implicitMultiplication);
        Expression.CONSTANTS.keySet().forEach(syntax::variable);
        // Other names could be declared in 0.4, but never matched anything
        this.variableNames.stream().filter(Syntax::isValidName).forEach(syntax::variable);
        this.userFunctions.values().forEach(f -> syntax.function(convert(f)));
        this.userOperators.values().forEach(o -> addOperator(syntax, o));
        return new Expression(this.expression, syntax.build());
    }

    private static FunctionDef convert(final Function function) {
        return FunctionDef.builder()
                .name(function.getName())
                .arity(function.getMinArguments(), function.getMaxArguments())
                .doubleBody(function::apply)
                .build();
    }

    private static void addOperator(final Syntax.Builder syntax, final Operator operator) {
        switch (operator.getNumOperands()) {
            case 1 -> {
                syntax.operator(convert(operator, Fixity.PREFIX));
                if (operator.isLeftAssociative()) {
                    // 0.4 did not distinguish the two positions
                    syntax.operator(convert(operator, Fixity.POSTFIX));
                }
            }
            case 2 -> syntax.operator(
                    convert(operator, operator.isLeftAssociative() ? Fixity.INFIX_LEFT : Fixity.INFIX_RIGHT));
            default -> throw new IllegalArgumentException(
                    "The operator '" + operator.getSymbol() + "' must have one or two operands");
        }
    }

    private static OperatorDef convert(final Operator operator, final Fixity fixity) {
        return OperatorDef.builder()
                .symbol(operator.getSymbol())
                .fixity(fixity)
                .precedence(operator.getPrecedence())
                .doubleBody(operator::apply)
                .build();
    }

}
