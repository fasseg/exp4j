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
 * Factory class for {@link Expression} instances. This class is the main API entrypoint. Users should create new
 * {@link Expression} instances using this factory class.
 */
public class ExpressionBuilder {

    /** The built-in operators of 0.5. */
    private static final String[] BUILTIN_OPERATORS = {"+", "-", "*", "/", "÷", "%", "^"};

    /** The built-in functions of 0.5. */
    private static final String[] BUILTIN_FUNCTIONS = {
        "abs", "signum", "ceil", "floor", "sqrt", "cbrt", "exp", "expm1", "log", "log1p", "log2", "log10", "logb",
        "pow", "sin", "cos", "tan", "csc", "sec", "cot", "asin", "acos", "atan", "sinh", "cosh", "tanh", "csch",
        "sech", "coth", "toradian", "todegree"};

    private final String expression;

    private final Map<String, Function> userFunctions;

    private final Map<String, Operator> userOperators;

    private final Set<String> variableNames;

    private boolean implicitMultiplication = true;

    /**
     * Create a new ExpressionBuilder instance and initialize it with a given expression string.
     *
     * @param expression the expression to be parsed
     */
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
     */
    public ExpressionBuilder function(Function function) {
        this.userFunctions.put(function.getName(), function);
        return this;
    }

    /**
     * Add multiple {@link net.objecthunter.exp4j.function.Function} implementations available for use in the expression
     *
     * @param functions the custom {@link net.objecthunter.exp4j.function.Function} implementations
     * @return the ExpressionBuilder instance
     */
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
     */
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
     */
    public ExpressionBuilder variables(Set<String> variableNames) {
        this.variableNames.addAll(variableNames);
        return this;
    }

    /**
     * Declare variable names used in the expression
     *
     * @param variableNames the variables used in the expression
     * @return the ExpressionBuilder instance
     */
    public ExpressionBuilder variables(String... variableNames) {
        Collections.addAll(this.variableNames, variableNames);
        return this;
    }

    /**
     * Declare a variable used in the expression
     *
     * @param variableName the variable used in the expression
     * @return the ExpressionBuilder instance
     */
    public ExpressionBuilder variable(String variableName) {
        this.variableNames.add(variableName);
        return this;
    }

    public ExpressionBuilder implicitMultiplication(boolean enabled) {
        this.implicitMultiplication = enabled;
        return this;
    }

    /**
     * Add an {@link net.objecthunter.exp4j.operator.Operator} which should be available for use in the expression
     *
     * @param operator the custom {@link net.objecthunter.exp4j.operator.Operator} to add
     * @return the ExpressionBuilder instance
     */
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
     */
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
     */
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
     */
    public Expression build() {
        // Not everything in Syntax.builder(): names added after 0.5, such as i, stay free for variables
        final Syntax.Builder syntax = Syntax.emptyBuilder()
                .builtinOperators(BUILTIN_OPERATORS)
                .builtinFunctions(BUILTIN_FUNCTIONS)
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
