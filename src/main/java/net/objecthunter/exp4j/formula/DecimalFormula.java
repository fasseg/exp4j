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

import net.objecthunter.exp4j.eval.DecimalEvaluator;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.Map;

/**
 * A formula evaluated with BigDecimal. Immutable and thread-safe.
 * <p>
 * Intermediate results carry extra digits and the final result is rounded once. Subtracting nearly equal values can
 * still lose digits, as with any fixed precision.
 */
public final class DecimalFormula {

    private final Formula formula;
    private final DecimalEvaluator evaluator;
    private final MathContext context;

    DecimalFormula(final Formula formula, final DecimalEvaluator evaluator, final MathContext context) {
        this.formula = formula;
        this.evaluator = evaluator;
        this.context = context;
    }

    /**
     * @param values one value per declared variable, in declaration order
     * @throws ArithmeticException where {@code double} would give NaN or infinity
     */
    public BigDecimal evaluate(final BigDecimal... values) {
        Variables.checkCount(formula, values.length);
        return evaluator.evaluate(values).round(context);
    }

    /**
     * @param values the variables by name; declared variables that the formula does not use may be missing
     * @throws ArithmeticException where {@code double} would give NaN or infinity
     */
    public BigDecimal evaluate(final Map<String, BigDecimal> values) {
        Variables.checkNames(formula, values);
        final BigDecimal[] slots = formula.variables().stream().map(values::get).toArray(BigDecimal[]::new);
        return evaluator.evaluate(slots).round(context);
    }

    public Formula formula() {
        return formula;
    }

    public MathContext context() {
        return context;
    }
}
