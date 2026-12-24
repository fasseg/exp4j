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
package net.objecthunter.exp4j.formula;

import net.objecthunter.exp4j.complex.Complex;
import net.objecthunter.exp4j.eval.ComplexEvaluator;

import java.util.Map;

/**
 * A formula evaluated with complex numbers in {@code double} precision. Immutable and thread-safe.
 * <p>
 * It continues {@code double} mode: every built-in operator and function gives the {@code double} result for real
 * numbers, and the complex result where that is NaN for lack of a real one, as for {@code sqrt(-1)}. Only the sign
 * of a zero is not kept, see {@link Complex}; the few results that depend on it, such as the sign of
 * {@code (0 * -1)^-1}, can differ.
 */
public final class ComplexFormula {

    private final Formula formula;
    private final ComplexEvaluator evaluator;

    ComplexFormula(final Formula formula, final ComplexEvaluator evaluator) {
        this.formula = formula;
        this.evaluator = evaluator;
    }

    /**
     * @param values one value per declared variable, in declaration order
     * @throws IllegalArgumentException if the count is wrong or the value of a used variable is null
     * @throws ArithmeticException if something that is only defined for real numbers, such as {@code %} or
     *                             {@code floor}, gets another number
     */
    public Complex evaluate(final Complex... values) {
        Variables.checkCount(formula, values.length);
        Variables.checkValues(formula, values);
        return evaluator.evaluate(values);
    }

    /**
     * @param values the variables by name; declared variables that the formula does not use may be missing
     * @throws ArithmeticException if something that is only defined for real numbers gets another number
     */
    public Complex evaluate(final Map<String, Complex> values) {
        Variables.checkNames(formula, values);
        return evaluator.evaluate(formula.variables().stream().map(values::get).toArray(Complex[]::new));
    }

    public Formula formula() {
        return formula;
    }
}
