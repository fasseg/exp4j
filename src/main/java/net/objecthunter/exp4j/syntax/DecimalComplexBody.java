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

import net.objecthunter.exp4j.complex.DecimalComplex;

import java.math.MathContext;

/**
 * The implementation of a function or operator for complex numbers with BigDecimal parts.
 */
@FunctionalInterface
public interface DecimalComplexBody {

    /**
     * @param context the working precision; results should be accurate to about this many digits
     * @param args    the arguments, unrounded
     */
    DecimalComplex apply(MathContext context, DecimalComplex... args);

    /**
     * Makes a BigDecimal implementation usable for complex numbers, for real arguments only. The complex BigDecimal
     * mode does this by itself for a function or operator without an implementation of its own.
     *
     * @param label the name for the message if an argument is not real
     */
    static DecimalComplexBody ofReal(final String label, final DecimalBody body) {
        return new RealOnlyDecimalBody(label, body);
    }
}
