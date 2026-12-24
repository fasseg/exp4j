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

import net.objecthunter.exp4j.complex.Complex;

/**
 * The complex implementation of a function or operator.
 */
@FunctionalInterface
public interface ComplexBody {

    Complex apply(Complex... args);

    /**
     * Makes a {@code double} implementation usable in complex mode, for real arguments only. Complex mode does this
     * by itself for a function or operator without a complex implementation.
     *
     * @param label the name for the message if an argument is not real
     */
    static ComplexBody ofReal(final String label, final DoubleBody body) {
        return new RealOnlyBody(label, body);
    }
}
