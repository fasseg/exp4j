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
package net.objecthunter.exp4j.syntax;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;

/**
 * A node of the immutable syntax tree.
 */
public sealed interface Node {

    /** The operands, left to right. */
    List<Node> children();

    /** The node without its children, for display. */
    String label();

    /** @param text the number as written, so that {@code 0.1} stays exact in BigDecimal mode */
    record LiteralNode(String text) implements Node {
        @Override
        public List<Node> children() {
            return List.of();
        }

        @Override
        public String label() {
            return text;
        }
    }

    record VariableNode(String name) implements Node {
        @Override
        public List<Node> children() {
            return List.of();
        }

        @Override
        public String label() {
            return name;
        }
    }

    record ConstantNode(ConstantDef constant) implements Node {
        @Override
        public List<Node> children() {
            return List.of();
        }

        @Override
        public String label() {
            return constant.name();
        }
    }

    /** An operator or function with its arguments. */
    record ApplyNode(Applicable target, List<Node> children) implements Node {
        public ApplyNode {
            children = List.copyOf(children);
            if (!target.accepts(children.size())) {
                throw new IllegalArgumentException("'" + target.label() + "' takes "
                        + FunctionDef.argumentCounts(target) + " argument(s) but got " + children.size());
            }
        }

        static ApplyNode of(final Applicable target, final Node... children) {
            return new ApplyNode(target, List.of(children));
        }

        @Override
        public String label() {
            return target instanceof OperatorDef operator && operator.fixity() == Fixity.PREFIX
                    ? "unary " + target.label()
                    : target.label();
        }
    }

    /**
     * Lists the nodes so that every node follows its operands: the order in which a stack machine needs them.
     * Works without recursion, because a long sum is a very deep tree.
     */
    static List<Node> postOrder(final Node root) {
        final List<Node> nodes = new ArrayList<>();
        final Deque<Node> pending = new ArrayDeque<>();
        pending.push(root);
        while (!pending.isEmpty()) {
            final Node node = pending.pop();
            nodes.add(node);
            node.children().forEach(pending::push);
        }
        // Collected as node, right, left; reversed that is left, right, node
        Collections.reverse(nodes);
        return nodes;
    }

    /** The number of levels in the tree; 1 for a single node. */
    static int depth(final Node root) {
        final Deque<Integer> depths = new ArrayDeque<>();
        for (final Node node : postOrder(root)) {
            int deepest = 0;
            for (int i = 0; i < node.children().size(); i++) {
                deepest = Math.max(deepest, depths.pop());
            }
            depths.push(deepest + 1);
        }
        return depths.pop();
    }
}
