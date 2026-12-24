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
 * A function that can be called in an expression.
 *
 * @param name        letters, digits and underscores, not starting with a digit
 * @param minArity    the smallest number of arguments
 * @param maxArity    the largest number of arguments, or {@link #UNLIMITED}
 * @param doubleBody  the {@code double} implementation
 * @param decimalBody the BigDecimal implementation, if there is one
 * @param complexBody the complex implementation, if there is one
 * @param decimalComplexBody the implementation for complex numbers with BigDecimal parts, if there is one
 */
public record FunctionDef(String name, int minArity, int maxArity, DoubleBody doubleBody,
                          Optional<DecimalBody> decimalBody, Optional<ComplexBody> complexBody,
                          Optional<DecimalComplexBody> decimalComplexBody) implements Applicable {

    /** As the largest number of arguments: any number. */
    public static final int UNLIMITED = Integer.MAX_VALUE;

    public FunctionDef {
        if (!isValidName(name)) {
            throw new IllegalArgumentException("The function name '" + name + "' is invalid");
        }
        if (minArity < 0) {
            throw new IllegalArgumentException("The number of arguments of '" + name + "' can not be negative");
        }
        if (maxArity < minArity) {
            throw new IllegalArgumentException(
                    "The largest number of arguments of '" + name + "' can not be less than the smallest");
        }
        Objects.requireNonNull(doubleBody, "doubleBody");
        Objects.requireNonNull(decimalBody, "decimalBody");
        Objects.requireNonNull(complexBody, "complexBody");
        Objects.requireNonNull(decimalComplexBody, "decimalComplexBody");
    }

    /** A function with a fixed number of arguments and no complex implementation. */
    public FunctionDef(final String name, final int arity, final DoubleBody doubleBody,
                       final Optional<DecimalBody> decimalBody) {
        this(name, arity, arity, doubleBody, decimalBody, Optional.empty(), Optional.empty());
    }

    /** A function with a {@code double} implementation only. In complex mode it takes real numbers. */
    public static FunctionDef of(final String name, final int arity, final DoubleBody doubleBody) {
        return new FunctionDef(name, arity, doubleBody, Optional.empty());
    }

    /** A function for {@code double} and BigDecimal mode. In the complex modes it takes real numbers. */
    public static FunctionDef of(final String name, final int arity, final DoubleBody doubleBody,
                                 final DecimalBody decimalBody) {
        return new FunctionDef(name, arity, doubleBody, Optional.of(decimalBody));
    }

    /** For a function with a complex implementation or a varying number of arguments. */
    public static Builder builder() {
        return new Builder();
    }

    public static boolean isValidName(final String name) {
        return Syntax.isValidName(name) && name.indexOf('.') < 0;
    }

    @Override
    public String label() {
        return name;
    }

    /** The smallest number of arguments, which is the only one unless the function takes a range. */
    @Override
    public int arity() {
        return minArity;
    }

    /** For messages: {@code 2}, {@code 1 to 2} or {@code at least 1}. */
    static String argumentCounts(final Applicable target) {
        if (target.minArity() == target.maxArity()) {
            return String.valueOf(target.minArity());
        }
        return target.maxArity() == UNLIMITED
                ? "at least " + target.minArity()
                : target.minArity() + " to " + target.maxArity();
    }

    /** {@code avg/2}, {@code percentage/1..2} or {@code sum/1..} */
    @Override
    public String toString() {
        if (minArity == maxArity) {
            return name + "/" + minArity;
        }
        return name + "/" + minArity + ".." + (maxArity == UNLIMITED ? "" : maxArity);
    }

    public static final class Builder {
        private String name;
        private int minArity = 1;
        private int maxArity = 1;
        private DoubleBody doubleBody;
        private DecimalBody decimalBody;
        private ComplexBody complexBody;
        private DecimalComplexBody decimalComplexBody;

        private Builder() {
        }

        public Builder name(final String name) {
            this.name = name;
            return this;
        }

        /** Exactly this many arguments. The default is one. */
        public Builder arity(final int arity) {
            return arity(arity, arity);
        }

        /** Any number of arguments in this range; {@link #UNLIMITED} for no upper limit. */
        public Builder arity(final int minArity, final int maxArity) {
            this.minArity = minArity;
            this.maxArity = maxArity;
            return this;
        }

        public Builder doubleBody(final DoubleBody doubleBody) {
            this.doubleBody = doubleBody;
            return this;
        }

        /** Optional; without it the function only works in {@code double} mode. */
        public Builder decimalBody(final DecimalBody decimalBody) {
            this.decimalBody = decimalBody;
            return this;
        }

        /** Optional; without it the function takes only real numbers in complex mode. */
        public Builder complexBody(final ComplexBody complexBody) {
            this.complexBody = complexBody;
            return this;
        }

        /** Optional; without it the function takes only real numbers in complex BigDecimal mode. */
        public Builder decimalComplexBody(final DecimalComplexBody decimalComplexBody) {
            this.decimalComplexBody = decimalComplexBody;
            return this;
        }

        public FunctionDef build() {
            return new FunctionDef(name, minArity, maxArity, doubleBody, Optional.ofNullable(decimalBody),
                    Optional.ofNullable(complexBody), Optional.ofNullable(decimalComplexBody));
        }
    }
}
