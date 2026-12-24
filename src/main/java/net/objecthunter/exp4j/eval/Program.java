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

import net.objecthunter.exp4j.syntax.Node;

import java.util.ArrayList;
import java.util.List;

/**
 * An expression in postfix order (reverse Polish notation) for a stack machine.
 *
 * @param instructions the steps in execution order
 * @param stackSize    the largest number of values on the stack at any time
 */
public record Program(List<Instruction> instructions, int stackSize) {

    public Program {
        instructions = List.copyOf(instructions);
    }

    /** @param variables the declared variables; the position of a name is its slot */
    public static Program compile(final Node root, final List<String> variables) {
        final List<Instruction> instructions = new ArrayList<>();
        int size = 0;
        int largest = 0;
        for (final Node node : Node.postOrder(root)) {
            instructions.add(translate(node, variables));
            size += 1 - node.children().size();
            largest = Math.max(largest, size);
        }
        return new Program(instructions, largest);
    }

    private static Instruction translate(final Node node, final List<String> variables) {
        return switch (node) {
            case Node.LiteralNode(String text) -> new Instruction.PushLiteral(text);
            case Node.ConstantNode constant -> new Instruction.PushConstant(constant.constant());
            case Node.VariableNode(String name) -> new Instruction.LoadVariable(name, variables.indexOf(name));
            case Node.ApplyNode apply -> new Instruction.Apply(apply.target(), apply.children().size());
        };
    }
}
