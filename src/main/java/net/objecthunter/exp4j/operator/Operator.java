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
package net.objecthunter.exp4j.operator;

import net.objecthunter.exp4j.syntax.OperatorDef;

/**
 * Class representing operators that can be used in an expression
 *
 * @deprecated use an {@link OperatorDef}, which names the place of the operator with a
 * {@link net.objecthunter.exp4j.syntax.Fixity} and can also have an implementation for BigDecimal and for complex
 * numbers, and add it with {@link net.objecthunter.exp4j.syntax.Syntax.Builder#operator(OperatorDef)}
 */
@Deprecated
public abstract class Operator {
    /**
     * The precedence value for the addition operation
     * @deprecated use {@link OperatorDef#PRECEDENCE_ADDITION}
     */
    @Deprecated
    public static final int PRECEDENCE_ADDITION = OperatorDef.PRECEDENCE_ADDITION;
    /**
     * The precedence value for the subtraction operation
     * @deprecated use {@link OperatorDef#PRECEDENCE_ADDITION}
     */
    @Deprecated
    public static final int PRECEDENCE_SUBTRACTION = PRECEDENCE_ADDITION;
    /**
     * The precedence value for the multiplication operation
     * @deprecated use {@link OperatorDef#PRECEDENCE_MULTIPLICATION}
     */
    @Deprecated
    public static final int PRECEDENCE_MULTIPLICATION = OperatorDef.PRECEDENCE_MULTIPLICATION;
    /**
     * The precedence value for the division operation
     * @deprecated use {@link OperatorDef#PRECEDENCE_MULTIPLICATION}
     */
    @Deprecated
    public static final int PRECEDENCE_DIVISION = PRECEDENCE_MULTIPLICATION;
    /**
     * The precedence value for the modulo operation
     * @deprecated use {@link OperatorDef#PRECEDENCE_MULTIPLICATION}
     */
    @Deprecated
    public static final int PRECEDENCE_MODULO = PRECEDENCE_DIVISION;
    /**
     * The precedence value for the power operation
     * @deprecated use {@link OperatorDef#PRECEDENCE_POWER}
     */
    @Deprecated
    public static final int PRECEDENCE_POWER = OperatorDef.PRECEDENCE_POWER;
    /**
     * The precedence value for the unary minus operation
     * @deprecated use {@link OperatorDef#PRECEDENCE_SIGN}
     */
    @Deprecated
    public static final int PRECEDENCE_UNARY_MINUS = OperatorDef.PRECEDENCE_SIGN;
    /**
     * The precedence value for the unary plus operation
     * @deprecated use {@link OperatorDef#PRECEDENCE_SIGN}
     */
    @Deprecated
    public static final int PRECEDENCE_UNARY_PLUS = PRECEDENCE_UNARY_MINUS;

    /**
     * The operator chars that were allowed up to 0.5.0
     *
     * @deprecated any punctuation or symbol is allowed now, so this is no longer the whole set; use
     * {@link OperatorDef#isSymbolCharacter(char)}
     */
    @Deprecated
    public static final char[] ALLOWED_OPERATOR_CHARS = OperatorDef.SYMBOL_CHARACTERS.toCharArray();

    private final int numOperands;
    private final boolean leftAssociative;
    private final String symbol;
    private final int precedence;

    /**
     * Create a new operator for use in expressions
     *
     * @param symbol           the symbol of the operator
     * @param numberOfOperands the number of operands the operator takes (1 or 2)
     * @param leftAssociative  set to true if the operator is left associative, false if it is right associative
     * @param precedence       the precedence value of the operator
     * @deprecated use {@link OperatorDef#builder()}
     */
    @Deprecated
    public Operator(final String symbol, final int numberOfOperands, final boolean leftAssociative,
                    final int precedence) {
        this.numOperands = numberOfOperands;
        this.leftAssociative = leftAssociative;
        this.symbol = symbol;
        this.precedence = precedence;
    }

    /**
     * Check if a character is an allowed operator char
     *
     * @param ch the char to check
     * @return true if the char is allowed an an operator symbol, false otherwise
     * @deprecated use {@link OperatorDef#isSymbolCharacter(char)}
     */
    @Deprecated
    public static boolean isAllowedOperatorChar(final char ch) {
        return OperatorDef.isSymbolCharacter(ch);
    }

    /**
     * Check if the operator is left associative
     *
     * @return true os the operator is left associative, false otherwise
     * @deprecated use {@link OperatorDef#fixity()}
     */
    @Deprecated
    public boolean isLeftAssociative() {
        return leftAssociative;
    }

    /**
     * Check the precedence value for the operator
     *
     * @return the precedence value
     * @deprecated use {@link OperatorDef#precedence()}
     */
    @Deprecated
    public int getPrecedence() {
        return precedence;
    }

    /**
     * Apply the operation on the given operands
     *
     * @param args the operands for the operation
     * @return the calculated result of the operation
     * @deprecated use {@link OperatorDef#doubleBody()}
     */
    @Deprecated
    public abstract double apply(double... args);

    /**
     * Get the operator symbol
     *
     * @return the symbol
     * @deprecated use {@link OperatorDef#symbol()}
     */
    @Deprecated
    public String getSymbol() {
        return symbol;
    }

    /**
     * Get the number of operands
     *
     * @return the number of operands
     * @deprecated use {@link OperatorDef#arity()}
     */
    @Deprecated
    public int getNumOperands() {
        return numOperands;
    }
}
