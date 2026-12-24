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

package net.objecthunter.exp4j.function;

import net.objecthunter.exp4j.syntax.FunctionDef;

/**
 * A class representing a Function which can be used in an expression
 *
 * @deprecated use a {@link FunctionDef}, which can also have an implementation for BigDecimal and for complex
 * numbers, and add it with {@link net.objecthunter.exp4j.syntax.Syntax.Builder#function(FunctionDef)}:
 * {@code FunctionDef.of("max", 2, args -> Math.max(args[0], args[1]))}
 */
@Deprecated
public abstract class Function {

    /**
     * As the largest number of arguments: any number
     * @deprecated use {@link FunctionDef#UNLIMITED}
     */
    @Deprecated
    public static final int UNLIMITED = FunctionDef.UNLIMITED;

    private final String name;

    /**
     * The smallest number of arguments, which is the only one unless the function takes a range
     */
    protected final int numArguments;

    private final int maxArguments;

    /**
     * Create a new Function with a given name and number of arguments
     *
     * @param name         the name of the Function
     * @param numArguments the number of arguments the function takes
     * @deprecated use {@link FunctionDef#of(String, int, net.objecthunter.exp4j.syntax.DoubleBody)}
     */
    @Deprecated
    public Function(final String name, final int numArguments) {
        this(name, numArguments, numArguments);
    }

    /**
     * Create a new Function with a given name that takes a varying number of arguments
     *
     * @param name         the name of the Function
     * @param minArguments the smallest number of arguments the function takes
     * @param maxArguments the largest number of arguments the function takes, or {@link #UNLIMITED}
     * @deprecated use {@link FunctionDef#builder()} with {@link FunctionDef.Builder#arity(int, int)}
     */
    @Deprecated
    public Function(final String name, final int minArguments, final int maxArguments) {
        if (minArguments < 0) {
            throw new IllegalArgumentException("The number of function arguments can not be less than 0 for '" +
                    name + "'");
        }
        if (maxArguments < minArguments) {
            throw new IllegalArgumentException("The largest number of function arguments can not be less than the " +
                    "smallest for '" + name + "'");
        }
        if (!isValidFunctionName(name)) {
            throw new IllegalArgumentException("The function name '" + name + "' is invalid");
        }
        this.name = name;
        this.numArguments = minArguments;
        this.maxArguments = maxArguments;
    }

    /**
     * Create a new Function with a given name that takes a single argument
     *
     * @param name the name of the Function
     * @deprecated use {@link FunctionDef#of(String, int, net.objecthunter.exp4j.syntax.DoubleBody)}
     */
    @Deprecated
    public Function(final String name) {
        this(name, 1);
    }

    /**
     * Get the name of the Function
     *
     * @return the name
     * @deprecated use {@link FunctionDef#name()}
     */
    @Deprecated
    public String getName() {
        return name;
    }

    /**
     * Get the number of arguments for this function
     *
     * @return the number of arguments, or the smallest number if the function takes a range
     * @deprecated the number can vary; use {@link #getMinArguments()} and {@link #getMaxArguments()}. A function
     * that wraps another one and passes only this number on accepts only the smallest number of arguments.
     */
    @Deprecated
    public int getNumArguments() {
        return numArguments;
    }

    /**
     * Get the smallest number of arguments for this function
     *
     * @return the smallest number of arguments
     * @deprecated use {@link FunctionDef#minArity()}
     */
    @Deprecated
    public int getMinArguments() {
        return getNumArguments();
    }

    /**
     * Get the largest number of arguments for this function. A subclass that overrides this method or
     * {@link #getMinArguments()} has to keep the two consistent.
     *
     * @return the largest number of arguments, or {@link #UNLIMITED}
     * @deprecated use {@link FunctionDef#maxArity()}
     */
    @Deprecated
    public int getMaxArguments() {
        // A fixed number follows the smallest one, which subclasses could always override
        return maxArguments == numArguments ? getMinArguments() : maxArguments;
    }

    /**
     * Method that does the actual calculation of the function value given the arguments
     *
     * @param args the set of arguments used for calculating the function
     * @return the result of the function evaluation
     * @deprecated use {@link FunctionDef#doubleBody()}
     */
    @Deprecated
    public abstract double apply(double... args);

    /**
     * Get the set of characters which are allowed for use in Function names.
     *
     * @return the set of characters allowed
     * @deprecated since 0.4.5 All unicode letters are allowed to be used in function names since 0.4.3. This API
     * Function can be safely ignored. Checks for function name validity can be done using Character.isLetter() et al.
     */
    @Deprecated
    public static char[] getAllowedFunctionCharacters() {
        char[] chars = new char[53];
        int count = 0;
        for (int i = 65; i < 91; i++) {
            chars[count++] = (char) i;
        }
        for (int i = 97; i < 123; i++) {
            chars[count++] = (char) i;
        }
        chars[count] = '_';
        return chars;
    }

    /**
     * @deprecated use {@link FunctionDef#isValidName(String)}
     */
    @Deprecated
    public static boolean isValidFunctionName(final String name) {
        return FunctionDef.isValidName(name);
    }
}
