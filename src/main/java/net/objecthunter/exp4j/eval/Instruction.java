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
package net.objecthunter.exp4j.eval;

import net.objecthunter.exp4j.syntax.Applicable;
import net.objecthunter.exp4j.syntax.ConstantDef;

/**
 * One step of a {@link Program}.
 */
public sealed interface Instruction {

    /** Pushes a number. */
    record PushLiteral(String text) implements Instruction {
        @Override
        public String toString() {
            return "push " + text;
        }
    }

    /** Pushes a constant such as pi. */
    record PushConstant(ConstantDef constant) implements Instruction {
        @Override
        public String toString() {
            return "push " + constant.name();
        }
    }

    /** Pushes the value of a variable. The slot is its index in the list of declared variables. */
    record LoadVariable(String name, int slot) implements Instruction {
        @Override
        public String toString() {
            return "load " + name;
        }
    }

    /**
     * Pops the arguments of an operator or function and pushes the result.
     *
     * @param argumentCount how many values to pop
     */
    record Apply(Applicable target, int argumentCount) implements Instruction {
        public Apply {
            if (!target.accepts(argumentCount)) {
                throw new IllegalArgumentException(
                        "'" + target.label() + "' does not take " + argumentCount + " argument(s)");
            }
        }

        /** For a target with a fixed number of arguments. */
        public Apply(final Applicable target) {
            this(target, fixedCount(target));
        }

        private static int fixedCount(final Applicable target) {
            if (target.minArity() != target.maxArity()) {
                throw new IllegalArgumentException(
                        "'" + target.label() + "' takes a varying number of arguments, so the count is needed");
            }
            return target.minArity();
        }

        @Override
        public String toString() {
            return "apply " + target.label() + "/" + argumentCount;
        }
    }
}
