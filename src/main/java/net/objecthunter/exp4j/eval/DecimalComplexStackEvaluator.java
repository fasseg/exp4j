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

import net.objecthunter.exp4j.complex.DecimalComplex;
import net.objecthunter.exp4j.syntax.DecimalComplexBody;

import java.math.MathContext;
import java.util.Arrays;
import java.util.List;
import java.util.function.BiConsumer;

/**
 * Runs a {@link Program} on a stack of complex numbers with BigDecimal parts.
 */
public final class DecimalComplexStackEvaluator implements DecimalComplexEvaluator {

    private final Program program;
    private final MathContext context;
    /** What a push instruction pushes; the index is that of the instruction. */
    private final DecimalComplex[] numbers;
    /** What an apply instruction calls; the index is that of the instruction. */
    private final DecimalComplexBody[] bodies;

    /**
     * @param context the precision of every single step
     * @throws UnsupportedOperationException if a function or operator has no BigDecimal implementation
     */
    public DecimalComplexStackEvaluator(final Program program, final MathContext context) {
        final int length = program.instructions().size();
        this.program = program;
        this.context = context;
        this.numbers = new DecimalComplex[length];
        this.bodies = new DecimalComplexBody[length];
        for (int i = 0; i < length; i++) {
            switch (program.instructions().get(i)) {
                case Instruction.PushLiteral(String text) -> numbers[i] = DecimalComplexes.parse(text);
                case Instruction.Apply apply -> bodies[i] = DecimalComplexes.body(apply.target());
                case Instruction.PushConstant push -> {
                    // Calculated at evaluation, because it can fail
                }
                case Instruction.LoadVariable load -> {
                    // Read from the variables at evaluation
                }
            }
        }
    }

    @Override
    public DecimalComplex evaluate(final DecimalComplex[] variables) {
        return run(variables, null);
    }

    /** Like {@link #evaluate}, but reports the stack after every instruction. */
    public DecimalComplex trace(final DecimalComplex[] variables,
                                final BiConsumer<Instruction, List<DecimalComplex>> observer) {
        return run(variables, observer);
    }

    private DecimalComplex run(final DecimalComplex[] variables,
                               final BiConsumer<Instruction, List<DecimalComplex>> observer) {
        final List<Instruction> instructions = program.instructions();
        final DecimalComplex[] stack = new DecimalComplex[program.stackSize()];
        int size = 0;
        for (int i = 0; i < instructions.size(); i++) {
            switch (instructions.get(i)) {
                case Instruction.LoadVariable load -> stack[size++] = variables[load.slot()];
                case Instruction.Apply apply -> {
                    final int first = size - apply.argumentCount();
                    stack[first] = bodies[i].apply(context, Arrays.copyOfRange(stack, first, size));
                    size = first + 1;
                }
                case Instruction.PushLiteral push -> stack[size++] = numbers[i];
                case Instruction.PushConstant push -> stack[size++] = push.constant().decimalComplexValue(context);
            }
            if (observer != null) {
                observer.accept(instructions.get(i), List.of(Arrays.copyOf(stack, size)));
            }
        }
        return stack[0];
    }
}
