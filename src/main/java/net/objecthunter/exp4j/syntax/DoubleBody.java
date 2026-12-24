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

import java.util.function.DoubleBinaryOperator;
import java.util.function.DoubleUnaryOperator;

/**
 * The {@code double} implementation of a function or operator.
 */
@FunctionalInterface
public interface DoubleBody {

    double apply(double... args);

    /**
     * Wraps a one-argument function. Evaluators call it without allocating an argument array. It reads only the
     * first argument, so it needs at least one.
     */
    static DoubleBody unary(final DoubleUnaryOperator operator) {
        return new Unary(operator);
    }

    /**
     * Wraps a two-argument function. Evaluators call it without allocating an argument array. It reads only the
     * first two arguments, so it needs at least two.
     */
    static DoubleBody binary(final DoubleBinaryOperator operator) {
        return new Binary(operator);
    }

    record Unary(DoubleUnaryOperator operator) implements DoubleBody {
        @Override
        public double apply(final double... args) {
            return operator.applyAsDouble(args[0]);
        }
    }

    record Binary(DoubleBinaryOperator operator) implements DoubleBody {
        @Override
        public double apply(final double... args) {
            return operator.applyAsDouble(args[0], args[1]);
        }
    }
}
