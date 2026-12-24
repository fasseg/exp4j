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

import net.objecthunter.exp4j.complex.DecimalComplex;
import net.objecthunter.exp4j.eval.DecimalComplexEvaluator;

import java.math.MathContext;
import java.util.Map;

/**
 * A formula evaluated with complex numbers that have BigDecimal parts, for any precision. Immutable and
 * thread-safe.
 * <p>
 * It continues BigDecimal mode: every built-in operator and function gives the BigDecimal result for real numbers,
 * and the complex result where there is no real one, as for {@code sqrt(-1)}. What has no value at all, such as
 * {@code 1/0} or {@code log(0)}, throws an {@link ArithmeticException}.
 * <p>
 * Intermediate results carry extra digits and both parts of the final result are rounded once. Subtracting nearly
 * equal values can still lose digits, as with any fixed precision.
 */
public final class DecimalComplexFormula {

    private final Formula formula;
    private final DecimalComplexEvaluator evaluator;
    private final MathContext context;

    DecimalComplexFormula(final Formula formula, final DecimalComplexEvaluator evaluator,
                          final MathContext context) {
        this.formula = formula;
        this.evaluator = evaluator;
        this.context = context;
    }

    /**
     * @param values one value per declared variable, in declaration order
     * @throws IllegalArgumentException if the count is wrong or the value of a used variable is null
     * @throws ArithmeticException where there is no value, or if something that is only defined for real
     *                             numbers, such as {@code %} or {@code floor}, gets another number
     */
    public DecimalComplex evaluate(final DecimalComplex... values) {
        Variables.checkCount(formula, values.length);
        Variables.checkValues(formula, values);
        return evaluator.evaluate(values).round(context);
    }

    /**
     * @param values the variables by name; declared variables that the formula does not use may be missing
     * @throws ArithmeticException where there is no value, or if something that is only defined for real
     *                             numbers gets another number
     */
    public DecimalComplex evaluate(final Map<String, DecimalComplex> values) {
        Variables.checkNames(formula, values);
        final DecimalComplex[] slots =
                formula.variables().stream().map(values::get).toArray(DecimalComplex[]::new);
        return evaluator.evaluate(slots).round(context);
    }

    public Formula formula() {
        return formula;
    }

    public MathContext context() {
        return context;
    }
}
