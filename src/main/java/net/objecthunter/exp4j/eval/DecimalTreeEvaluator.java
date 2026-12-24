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

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.List;

/**
 * Evaluates a syntax tree by evaluating the children first.
 */
public final class DecimalTreeEvaluator implements DecimalEvaluator {

    private final Node root;
    private final List<String> variables;
    private final MathContext context;

    /** @param context the precision of every single step */
    public DecimalTreeEvaluator(final Node root, final List<String> variables, final MathContext context) {
        TreeDepth.check(root);
        Decimals.requireBodies(root);
        Reals.requireConstants(root);
        this.root = root;
        this.variables = List.copyOf(variables);
        this.context = context;
    }

    @Override
    public BigDecimal evaluate(final BigDecimal[] values) {
        return evaluate(root, values);
    }

    private BigDecimal evaluate(final Node node, final BigDecimal[] values) {
        return switch (node) {
            case Node.LiteralNode(String text) -> Decimals.parse(text);
            case Node.ConstantNode constant -> constant.constant().decimalValue().apply(context);
            case Node.VariableNode(String name) -> values[variables.indexOf(name)];
            case Node.ApplyNode(Applicable target, List<Node> children) -> {
                final BigDecimal[] arguments = new BigDecimal[children.size()];
                for (int i = 0; i < arguments.length; i++) {
                    arguments[i] = evaluate(children.get(i), values);
                }
                yield Decimals.body(target).apply(context, arguments);
            }
        };
    }
}
