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
 * Thrown when the text of an expression is not valid.
 */
public final class SyntaxException extends IllegalArgumentException {

    private static final long serialVersionUID = 1L;

    public enum Kind {
        EMPTY_EXPRESSION,
        UNEXPECTED_CHARACTER,
        MALFORMED_NUMBER,
        UNKNOWN_NAME,
        UNKNOWN_OPERATOR,
        MISMATCHED_BRACKETS,
        /** A function name without an argument list. */
        MISSING_ARGUMENT_LIST,
        MISSING_OPERAND,
        MISSING_OPERATOR,
        ARGUMENT_COUNT,
        MISPLACED_SEPARATOR,
        NESTING_TOO_DEEP
    }

    private final Kind kind;
    private final int position;

    SyntaxException(final Kind kind, final int position, final String message) {
        super(message);
        this.kind = kind;
        this.position = position;
    }

    static SyntaxException at(final Kind kind, final int position, final String problem) {
        return new SyntaxException(kind, position, problem + " at position " + position);
    }

    public Kind kind() {
        return kind;
    }

    /** Zero-based index into the expression text. */
    public int position() {
        return position;
    }
}
