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

import net.objecthunter.exp4j.syntax.DoubleBody;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.DoubleBinaryOperator;
import java.util.function.DoubleUnaryOperator;
import java.util.stream.DoubleStream;

/**
 * Runs a {@link Program} on a stack of primitive doubles.
 */
public final class DoubleStackEvaluator implements DoubleEvaluator {

    /** What an instruction does; its operand is in the array of the same index. */
    private enum Code {
        PUSH, LOAD, UNARY, BINARY, CALL
    }

    private final Program program;
    private final Code[] codes;
    private final double[] numbers;
    private final int[] slots;
    private final DoubleUnaryOperator[] unary;
    private final DoubleBinaryOperator[] binary;
    private final DoubleBody[] calls;
    private final int[] argumentCounts;

    /** @throws UnsupportedOperationException if the program uses a constant that is not real, such as i */
    public DoubleStackEvaluator(final Program program) {
        final int length = program.instructions().size();
        this.program = program;
        this.codes = new Code[length];
        this.numbers = new double[length];
        this.slots = new int[length];
        this.unary = new DoubleUnaryOperator[length];
        this.binary = new DoubleBinaryOperator[length];
        this.calls = new DoubleBody[length];
        this.argumentCounts = new int[length];
        for (int i = 0; i < length; i++) {
            prepare(i, program.instructions().get(i));
        }
    }

    private void prepare(final int index, final Instruction instruction) {
        switch (instruction) {
            case Instruction.PushLiteral(String text) -> preparePush(index, Double.parseDouble(text));
            case Instruction.PushConstant push -> preparePush(index, Reals.require(push.constant()).doubleValue());
            case Instruction.LoadVariable load -> {
                codes[index] = Code.LOAD;
                slots[index] = load.slot();
            }
            case Instruction.Apply apply -> prepareApply(index, apply);
        }
    }

    private void preparePush(final int index, final double value) {
        codes[index] = Code.PUSH;
        numbers[index] = value;
    }

    private void prepareApply(final int index, final Instruction.Apply apply) {
        switch (apply.target().doubleBody()) {
            case DoubleBody.Unary body when apply.argumentCount() == 1 -> {
                codes[index] = Code.UNARY;
                unary[index] = body.operator();
            }
            case DoubleBody.Binary body when apply.argumentCount() == 2 -> {
                codes[index] = Code.BINARY;
                binary[index] = body.operator();
            }
            case DoubleBody body -> {
                codes[index] = Code.CALL;
                calls[index] = body;
                argumentCounts[index] = apply.argumentCount();
            }
        }
    }

    @Override
    public double evaluate(final double[] variables) {
        final double[] stack = new double[program.stackSize()];
        int size = 0;
        for (int i = 0; i < codes.length; i++) {
            size = step(i, stack, size, variables);
        }
        return stack[0];
    }

    /** Like {@link #evaluate}, but reports the stack after every instruction. */
    public double trace(final double[] variables, final BiConsumer<Instruction, List<Double>> observer) {
        final double[] stack = new double[program.stackSize()];
        int size = 0;
        for (int i = 0; i < codes.length; i++) {
            size = step(i, stack, size, variables);
            observer.accept(program.instructions().get(i), DoubleStream.of(stack).limit(size).boxed().toList());
        }
        return stack[0];
    }

    /** Executes one instruction and returns the new stack size. */
    private int step(final int index, final double[] stack, final int size, final double[] variables) {
        switch (codes[index]) {
            case PUSH -> {
                stack[size] = numbers[index];
                return size + 1;
            }
            case LOAD -> {
                stack[size] = variables[slots[index]];
                return size + 1;
            }
            case UNARY -> {
                stack[size - 1] = unary[index].applyAsDouble(stack[size - 1]);
                return size;
            }
            case BINARY -> {
                stack[size - 2] = binary[index].applyAsDouble(stack[size - 2], stack[size - 1]);
                return size - 1;
            }
            default -> {
                final int count = argumentCounts[index];
                final int first = size - count;
                final double[] arguments = new double[count];
                System.arraycopy(stack, first, arguments, 0, count);
                stack[first] = calls[index].apply(arguments);
                return first + 1;
            }
        }
    }
}
