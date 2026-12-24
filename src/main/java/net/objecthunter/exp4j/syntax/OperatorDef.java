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

import java.util.Objects;
import java.util.Optional;

/**
 * An operator that can be used in an expression.
 * <p>
 * A higher precedence binds tighter. Postfix operators always bind tighter than infix operators; their precedence only
 * decides against prefix operators.
 *
 * @param symbol      one or more punctuation or symbol characters, see {@link #isSymbolCharacter(char)}
 * @param fixity      position and grouping
 * @param precedence  binding strength, for example {@link #PRECEDENCE_ADDITION}
 * @param doubleBody  the {@code double} implementation
 * @param decimalBody the BigDecimal implementation, if there is one
 * @param complexBody the complex implementation, if there is one
 * @param decimalComplexBody the implementation for complex numbers with BigDecimal parts, if there is one
 */
public record OperatorDef(String symbol, Fixity fixity, int precedence, DoubleBody doubleBody,
                          Optional<DecimalBody> decimalBody, Optional<ComplexBody> complexBody,
                          Optional<DecimalComplexBody> decimalComplexBody) implements Applicable {

    /**
     * The characters that are always read as part of an operator. Others are only read that way where an operator
     * uses them.
     */
    public static final String SYMBOL_CHARACTERS = "+-*/%^!#§$&;:~<>|=÷√∛⌈⌊";

    /** Punctuation that has another meaning. */
    private static final String RESERVED_CHARACTERS = "()[]{},._";

    public static final int PRECEDENCE_ADDITION = 500;
    public static final int PRECEDENCE_MULTIPLICATION = 1000;
    public static final int PRECEDENCE_SIGN = 5000;
    public static final int PRECEDENCE_POWER = 10000;

    public OperatorDef {
        Objects.requireNonNull(symbol, "symbol");
        Objects.requireNonNull(fixity, "fixity");
        Objects.requireNonNull(doubleBody, "doubleBody");
        Objects.requireNonNull(decimalBody, "decimalBody");
        Objects.requireNonNull(complexBody, "complexBody");
        Objects.requireNonNull(decimalComplexBody, "decimalComplexBody");
        if (symbol.isEmpty() || !symbol.chars().allMatch(c -> isSymbolCharacter((char) c))) {
            throw new IllegalArgumentException("The operator symbol '" + symbol + "' is invalid");
        }
    }

    /** An operator without a complex implementation. */
    public OperatorDef(final String symbol, final Fixity fixity, final int precedence, final DoubleBody doubleBody,
                       final Optional<DecimalBody> decimalBody) {
        this(symbol, fixity, precedence, doubleBody, decimalBody, Optional.empty(), Optional.empty());
    }

    public static Builder builder() {
        return new Builder();
    }

    /**
     * Whether an operator symbol may contain the character: any punctuation or symbol such as {@code <}, {@code ≤},
     * {@code ×} or {@code °}, except {@code ( ) [ ] { } , . _}. Which characters count as punctuation or symbol
     * follows the Unicode version of the running Java.
     */
    public static boolean isSymbolCharacter(final char c) {
        if (RESERVED_CHARACTERS.indexOf(c) >= 0) {
            return false;
        }
        return switch (Character.getType(c)) {
            case Character.CONNECTOR_PUNCTUATION, Character.DASH_PUNCTUATION, Character.START_PUNCTUATION,
                 Character.END_PUNCTUATION, Character.INITIAL_QUOTE_PUNCTUATION, Character.FINAL_QUOTE_PUNCTUATION,
                 Character.OTHER_PUNCTUATION, Character.MATH_SYMBOL, Character.CURRENCY_SYMBOL,
                 Character.MODIFIER_SYMBOL, Character.OTHER_SYMBOL -> true;
            default -> false;
        };
    }

    @Override
    public String label() {
        return symbol;
    }

    @Override
    public int arity() {
        return fixity.isInfix() ? 2 : 1;
    }

    /**
     * Decides {@code a this b next c}: true for {@code a this (b next c)}, false for {@code (a this b) next c}.
     */
    boolean yieldsTo(final OperatorDef next) {
        return next.precedence > precedence
                || next.precedence == precedence && next.fixity == Fixity.INFIX_RIGHT;
    }

    @Override
    public String toString() {
        return symbol + " (" + fixity + ", " + precedence + ")";
    }

    public static final class Builder {
        private String symbol;
        private Fixity fixity = Fixity.INFIX_LEFT;
        private int precedence = PRECEDENCE_ADDITION;
        private DoubleBody doubleBody;
        private DecimalBody decimalBody;
        private ComplexBody complexBody;
        private DecimalComplexBody decimalComplexBody;

        private Builder() {
        }

        public Builder symbol(final String symbol) {
            this.symbol = symbol;
            return this;
        }

        public Builder fixity(final Fixity fixity) {
            this.fixity = fixity;
            return this;
        }

        public Builder precedence(final int precedence) {
            this.precedence = precedence;
            return this;
        }

        public Builder doubleBody(final DoubleBody doubleBody) {
            this.doubleBody = doubleBody;
            return this;
        }

        /** Optional; without it the operator only works in {@code double} mode. */
        public Builder decimalBody(final DecimalBody decimalBody) {
            this.decimalBody = decimalBody;
            return this;
        }

        /** Optional; without it the operator takes only real numbers in complex mode. */
        public Builder complexBody(final ComplexBody complexBody) {
            this.complexBody = complexBody;
            return this;
        }

        /** Optional; without it the operator takes only real numbers in complex BigDecimal mode. */
        public Builder decimalComplexBody(final DecimalComplexBody decimalComplexBody) {
            this.decimalComplexBody = decimalComplexBody;
            return this;
        }

        public OperatorDef build() {
            return new OperatorDef(symbol, fixity, precedence, doubleBody, Optional.ofNullable(decimalBody),
                    Optional.ofNullable(complexBody), Optional.ofNullable(decimalComplexBody));
        }
    }
}
