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

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/**
 * Runs a {@link Program} on a stack of BigDecimals.
 */
public final class DecimalStackEvaluator implements DecimalEvaluator {

    private final Program program;
    private final MathContext context;

    /** @param context the precision of every single step */
    public DecimalStackEvaluator(final Program program, final MathContext context) {
        for (final Instruction instruction : program.instructions()) {
            if (instruction instanceof Instruction.Apply apply) {
                Decimals.body(apply.target());
            } else if (instruction instanceof Instruction.PushConstant push) {
                Reals.require(push.constant());
            }
        }
        this.program = program;
        this.context = context;
    }

    @Override
    public BigDecimal evaluate(final BigDecimal[] variables) {
        return run(variables, null);
    }

    /** Like {@link #evaluate}, but reports the stack after every instruction. */
    public BigDecimal trace(final BigDecimal[] variables, final BiConsumer<Instruction, List<BigDecimal>> observer) {
        return run(variables, observer);
    }

    private BigDecimal run(final BigDecimal[] variables, final BiConsumer<Instruction, List<BigDecimal>> observer) {
        final List<BigDecimal> stack = new ArrayList<>(program.stackSize());
        for (final Instruction instruction : program.instructions()) {
            switch (instruction) {
                case Instruction.PushLiteral(String text) -> stack.add(Decimals.parse(text));
                case Instruction.PushConstant push -> stack.add(push.constant().decimalValue().apply(context));
                case Instruction.LoadVariable load -> stack.add(variables[load.slot()]);
                case Instruction.Apply apply -> apply(apply, stack);
            }
            if (observer != null) {
                observer.accept(instruction, List.copyOf(stack));
            }
        }
        return stack.getFirst();
    }

    private void apply(final Instruction.Apply apply, final List<BigDecimal> stack) {
        final List<BigDecimal> top = stack.subList(stack.size() - apply.argumentCount(), stack.size());
        final BigDecimal[] arguments = top.toArray(BigDecimal[]::new);
        top.clear();
        stack.add(Decimals.body(apply.target()).apply(context, arguments));
    }
}
