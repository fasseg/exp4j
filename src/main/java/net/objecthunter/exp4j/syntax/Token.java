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

/**
 * The smallest meaningful piece of an expression.
 */
public sealed interface Token {

    /** Zero-based index into the expression text. */
    int position();

    /** The token as shown to users. */
    String text();

    /** The digits stay text, so each precision mode can convert them exactly. */
    record NumberToken(String text, int position) implements Token {
    }

    record VariableToken(String name, int position) implements Token {
        @Override
        public String text() {
            return name;
        }
    }

    record ConstantToken(ConstantDef constant, int position) implements Token {
        @Override
        public String text() {
            return constant.name();
        }
    }

    /** Always followed by an {@link OpenToken}. */
    record FunctionToken(FunctionDef function, int position) implements Token {
        @Override
        public String text() {
            return function.name();
        }
    }

    /** @param implicit true for a multiplication that was not written, as in {@code 2x} */
    record OperatorToken(OperatorDef operator, int position, boolean implicit) implements Token {
        @Override
        public String text() {
            return operator.symbol();
        }
    }

    record OpenToken(char bracket, int position) implements Token {
        @Override
        public String text() {
            return String.valueOf(bracket);
        }
    }

    record CloseToken(char bracket, int position) implements Token {
        @Override
        public String text() {
            return String.valueOf(bracket);
        }
    }

    record SeparatorToken(int position) implements Token {
        @Override
        public String text() {
            return ",";
        }
    }

    /** Marks the end of the expression; always the last token. */
    record EndToken(int position) implements Token {
        @Override
        public String text() {
            return "end of expression";
        }
    }
}
