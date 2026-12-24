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

import net.objecthunter.exp4j.complex.Complex;
import net.objecthunter.exp4j.syntax.ComplexBody;

import java.util.Arrays;
import java.util.List;
import java.util.function.BiConsumer;

/**
 * Runs a {@link Program} on a stack of complex numbers.
 */
public final class ComplexStackEvaluator implements ComplexEvaluator {

    private final Program program;
    /** What a push instruction pushes; the index is that of the instruction. */
    private final Complex[] numbers;
    /** What an apply instruction calls; the index is that of the instruction. */
    private final ComplexBody[] bodies;

    public ComplexStackEvaluator(final Program program) {
        final int length = program.instructions().size();
        this.program = program;
        this.numbers = new Complex[length];
        this.bodies = new ComplexBody[length];
        for (int i = 0; i < length; i++) {
            switch (program.instructions().get(i)) {
                case Instruction.PushLiteral(String text) -> numbers[i] = Complexes.parse(text);
                case Instruction.PushConstant push -> numbers[i] = push.constant().complexValue();
                case Instruction.Apply apply -> bodies[i] = Complexes.body(apply.target());
                case Instruction.LoadVariable load -> {
                    // Read from the variables at evaluation
                }
            }
        }
    }

    @Override
    public Complex evaluate(final Complex[] variables) {
        return run(variables, null);
    }

    /** Like {@link #evaluate}, but reports the stack after every instruction. */
    public Complex trace(final Complex[] variables, final BiConsumer<Instruction, List<Complex>> observer) {
        return run(variables, observer);
    }

    private Complex run(final Complex[] variables, final BiConsumer<Instruction, List<Complex>> observer) {
        final List<Instruction> instructions = program.instructions();
        final Complex[] stack = new Complex[program.stackSize()];
        int size = 0;
        for (int i = 0; i < instructions.size(); i++) {
            switch (instructions.get(i)) {
                case Instruction.LoadVariable load -> stack[size++] = variables[load.slot()];
                case Instruction.Apply apply -> {
                    final int first = size - apply.argumentCount();
                    stack[first] = bodies[i].apply(Arrays.copyOfRange(stack, first, size));
                    size = first + 1;
                }
                case Instruction.PushLiteral push -> stack[size++] = numbers[i];
                case Instruction.PushConstant push -> stack[size++] = numbers[i];
            }
            if (observer != null) {
                observer.accept(instructions.get(i), List.of(Arrays.copyOf(stack, size)));
            }
        }
        return stack[0];
    }
}
