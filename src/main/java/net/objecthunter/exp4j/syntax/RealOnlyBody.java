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
 * A {@code double} implementation in complex mode. A record, so that two of the same body are equal.
 *
 * @param label the name for the message if an argument is not real
 */
record RealOnlyBody(String label, DoubleBody body) implements ComplexBody {

    /** @throws ArithmeticException if an argument is not real */
    @Override
    public Complex apply(final Complex... args) {
        final double[] reals = new double[args.length];
        for (int i = 0; i < args.length; i++) {
            if (!args[i].isReal()) {
                throw new ArithmeticException("'" + label + "' needs real numbers, but got " + args[i]);
            }
            reals[i] = args[i].re();
        }
        return Complex.of(body.apply(reals));
    }
}
