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
import net.objecthunter.exp4j.syntax.Applicable;
import net.objecthunter.exp4j.syntax.ComplexBody;
import net.objecthunter.exp4j.syntax.Node;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Evaluates a syntax tree by evaluating the children first.
 */
public final class ComplexTreeEvaluator implements ComplexEvaluator {

    private final Node root;
    private final List<String> variables;
    private final Map<Applicable, ComplexBody> bodies;

    public ComplexTreeEvaluator(final Node root, final List<String> variables) {
        TreeDepth.check(root);
        final Map<Applicable, ComplexBody> found = new HashMap<>();
        for (final Node node : Node.postOrder(root)) {
            if (node instanceof Node.ApplyNode apply) {
                found.computeIfAbsent(apply.target(), Complexes::body);
            }
        }
        this.root = root;
        this.variables = List.copyOf(variables);
        this.bodies = Map.copyOf(found);
    }

    @Override
    public Complex evaluate(final Complex[] values) {
        return evaluate(root, values);
    }

    private Complex evaluate(final Node node, final Complex[] values) {
        return switch (node) {
            case Node.LiteralNode(String text) -> Complexes.parse(text);
            case Node.ConstantNode constant -> constant.constant().complexValue();
            case Node.VariableNode(String name) -> values[variables.indexOf(name)];
            case Node.ApplyNode(Applicable target, List<Node> children) -> {
                final Complex[] arguments = new Complex[children.size()];
                for (int i = 0; i < arguments.length; i++) {
                    arguments[i] = evaluate(children.get(i), values);
                }
                yield bodies.get(target).apply(arguments);
            }
        };
    }
}
