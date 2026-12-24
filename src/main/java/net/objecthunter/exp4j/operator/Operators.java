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

import net.objecthunter.exp4j.syntax.Fixity;
import net.objecthunter.exp4j.syntax.OperatorDef;
import net.objecthunter.exp4j.syntax.Syntax;

import java.util.Optional;

/**
 * Class representing the builtin operators available for use in expressions
 *
 * @deprecated use {@link Syntax#prefixOperator(String)} and {@link Syntax#trailingOperator(String)} of
 * {@link Syntax#standard()}
 */
@Deprecated
public abstract class Operators {

    /**
     * Get the builtin operator for a symbol
     *
     * @param symbol       the symbol of the operator
     * @param numArguments 1 for the sign operators, anything else for the binary operators
     * @return an Operator instance, or null if there is none
     * @deprecated use {@link Syntax#prefixOperator(String)} for a sign and
     * {@link Syntax#trailingOperator(String)} for the other operators, both of {@link Syntax#standard()}
     */
    @Deprecated
    public static Operator getBuiltinOperator(final char symbol, final int numArguments) {
        final Syntax syntax = Syntax.standard();
        final String text = String.valueOf(symbol);
        final Optional<OperatorDef> sign = numArguments == 1 ? syntax.prefixOperator(text) : Optional.empty();
        return sign.or(() -> syntax.trailingOperator(text)).map(Operators::adapt).orElse(null);
    }

    private static Operator adapt(final OperatorDef definition) {
        final boolean leftAssociative = definition.fixity() == Fixity.INFIX_LEFT;
        return new Operator(definition.symbol(), definition.arity(), leftAssociative, definition.precedence()) {
            @Override
            public double apply(final double... args) {
                return definition.doubleBody().apply(args);
            }
        };
    }

}
