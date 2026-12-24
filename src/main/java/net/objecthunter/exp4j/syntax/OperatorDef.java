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
 * @param symbol      one or more of {@link #SYMBOL_CHARACTERS}
 * @param fixity      position and grouping
 * @param precedence  binding strength, for example {@link #PRECEDENCE_ADDITION}
 * @param doubleBody  the {@code double} implementation
 * @param decimalBody the BigDecimal implementation, if there is one
 */
public record OperatorDef(String symbol, Fixity fixity, int precedence, DoubleBody doubleBody,
                          Optional<DecimalBody> decimalBody) implements Applicable {

    public static final String SYMBOL_CHARACTERS = "+-*/%^!#§$&;:~<>|=÷√∛⌈⌊";

    public static final int PRECEDENCE_ADDITION = 500;
    public static final int PRECEDENCE_MULTIPLICATION = 1000;
    public static final int PRECEDENCE_SIGN = 5000;
    public static final int PRECEDENCE_POWER = 10000;

    public OperatorDef {
        Objects.requireNonNull(symbol, "symbol");
        Objects.requireNonNull(fixity, "fixity");
        Objects.requireNonNull(doubleBody, "doubleBody");
        Objects.requireNonNull(decimalBody, "decimalBody");
        if (symbol.isEmpty() || !symbol.chars().allMatch(c -> isSymbolCharacter((char) c))) {
            throw new IllegalArgumentException("The operator symbol '" + symbol + "' is invalid");
        }
    }

    public static Builder builder() {
        return new Builder();
    }

    public static boolean isSymbolCharacter(final char c) {
        return SYMBOL_CHARACTERS.indexOf(c) >= 0;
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

        public OperatorDef build() {
            return new OperatorDef(symbol, fixity, precedence, doubleBody, Optional.ofNullable(decimalBody));
        }
    }
}
