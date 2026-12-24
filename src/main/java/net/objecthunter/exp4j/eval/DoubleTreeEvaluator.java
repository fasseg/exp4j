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
import net.objecthunter.exp4j.syntax.Node;

import java.util.List;

/**
 * Evaluates a syntax tree by evaluating the children first.
 */
public final class DoubleTreeEvaluator implements DoubleEvaluator {

    private final Node root;
    private final List<String> variables;

    /** @throws UnsupportedOperationException if the tree uses a constant that is not real, such as i */
    public DoubleTreeEvaluator(final Node root, final List<String> variables) {
        TreeDepth.check(root);
        Reals.requireConstants(root);
        this.root = root;
        this.variables = List.copyOf(variables);
    }

    @Override
    public double evaluate(final double[] values) {
        return evaluate(root, values);
    }

    private double evaluate(final Node node, final double[] values) {
        return switch (node) {
            case Node.LiteralNode(String text) -> Double.parseDouble(text);
            case Node.ConstantNode constant -> constant.constant().doubleValue();
            case Node.VariableNode(String name) -> values[variables.indexOf(name)];
            case Node.ApplyNode(Applicable target, List<Node> children) -> {
                final double[] arguments = new double[children.size()];
                for (int i = 0; i < arguments.length; i++) {
                    arguments[i] = evaluate(children.get(i), values);
                }
                yield target.doubleBody().apply(arguments);
            }
        };
    }
}
