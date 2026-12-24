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

import net.objecthunter.exp4j.eval.Instruction;

import java.util.Map;

/**
 * Checks variable values before an evaluation.
 */
final class Variables {

    private Variables() {
    }

    static void checkCount(final Formula formula, final int count) {
        if (count != formula.variables().size()) {
            throw new IllegalArgumentException("Expected " + formula.variables().size() + " value(s) for "
                    + formula.variables() + " but got " + count);
        }
    }

    /** @param values the values by slot */
    static void checkValues(final Formula formula, final Object[] values) {
        for (final Instruction instruction : formula.program().instructions()) {
            if (instruction instanceof Instruction.LoadVariable load && values[load.slot()] == null) {
                throw new IllegalArgumentException("No value has been set for variable '" + load.name() + "'");
            }
        }
    }

    /** Every used variable needs a value; every name must be declared, to catch typing mistakes. */
    static void checkNames(final Formula formula, final Map<String, ?> values) {
        for (final String name : values.keySet()) {
            if (!formula.syntax().isVariable(name)) {
                throw new IllegalArgumentException("'" + name + "' is not a declared variable");
            }
        }
        for (final Instruction instruction : formula.program().instructions()) {
            if (instruction instanceof Instruction.LoadVariable load && values.get(load.name()) == null) {
                throw new IllegalArgumentException("No value has been set for variable '" + load.name() + "'");
            }
        }
    }
}
