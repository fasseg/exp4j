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

import net.objecthunter.exp4j.eval.DoubleEvaluator;

import java.util.List;
import java.util.Map;

/**
 * A formula evaluated in {@code double} precision. Immutable and thread-safe.
 */
public final class DoubleFormula {

    private final Formula formula;
    private final DoubleEvaluator evaluator;

    DoubleFormula(final Formula formula, final DoubleEvaluator evaluator) {
        this.formula = formula;
        this.evaluator = evaluator;
    }

    /**
     * The fastest way to evaluate.
     *
     * @param values one value per declared variable, in declaration order
     */
    public double evaluate(final double... values) {
        Variables.checkCount(formula, values.length);
        return evaluator.evaluate(values);
    }

    /** @param values the variables by name; declared variables that the formula does not use may be missing */
    public double evaluate(final Map<String, Double> values) {
        Variables.checkNames(formula, values);
        final List<String> names = formula.variables();
        final double[] slots = new double[names.size()];
        for (int i = 0; i < slots.length; i++) {
            slots[i] = values.getOrDefault(names.get(i), Double.NaN);
        }
        return evaluator.evaluate(slots);
    }

    public Formula formula() {
        return formula;
    }
}
