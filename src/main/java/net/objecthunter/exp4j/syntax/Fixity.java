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
 * Where an operator stands relative to its operands.
 */
public enum Fixity {
    /** Before its operand: {@code -x}. */
    PREFIX,
    /** After its operand: {@code x!}. */
    POSTFIX,
    /** Between two operands, grouping to the left: {@code a-b-c = (a-b)-c}. */
    INFIX_LEFT,
    /** Between two operands, grouping to the right: {@code a^b^c = a^(b^c)}. */
    INFIX_RIGHT;

    public boolean isInfix() {
        return this == INFIX_LEFT || this == INFIX_RIGHT;
    }
}
