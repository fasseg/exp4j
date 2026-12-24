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

import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.stream.Stream;

/**
 * The immutable set of names and operators an expression may use.
 */
public final class Syntax {

    private static final Syntax STANDARD = new Builder(true).build();

    /** False if only the additions exist. */
    private final boolean withBuiltins;
    // Only the additions; if there are built-ins, everything else is looked up in Builtins
    private final Map<String, OperatorDef> prefixOperators;
    private final Map<String, OperatorDef> trailingOperators;
    private final Map<String, FunctionDef> functions;
    private final Map<String, ConstantDef> constants;
    /** Built-in names and symbols that are left out. */
    private final Set<String> removed;
    private final Set<String> variableSet;
    private final List<String> variables;
    private final boolean implicitMultiplication;
    private final int longestSymbol;
    private final int longestName;
    private final String symbolCharacters;

    private Syntax(final Builder builder) {
        this.withBuiltins = builder.withBuiltins;
        this.prefixOperators = Map.copyOf(builder.prefixOperators);
        this.trailingOperators = Map.copyOf(builder.trailingOperators);
        this.functions = Map.copyOf(builder.functions);
        this.constants = Map.copyOf(builder.constants);
        this.removed = Set.copyOf(builder.removed);
        this.variableSet = Set.copyOf(builder.variables);
        this.variables = List.copyOf(builder.variables);
        this.implicitMultiplication = builder.implicitMultiplication;
        this.longestSymbol = longest(Builtins.LONGEST_SYMBOL, prefixOperators.keySet(), trailingOperators.keySet());
        this.longestName = longest(Builtins.LONGEST_NAME, functions.keySet(), constants.keySet(), variableSet);
        this.symbolCharacters = symbolCharacters(prefixOperators.keySet(), trailingOperators.keySet());
    }

    @SafeVarargs
    private static String symbolCharacters(final Set<String>... groups) {
        final StringBuilder characters = new StringBuilder(OperatorDef.SYMBOL_CHARACTERS);
        for (final Set<String> group : groups) {
            for (final String symbol : group) {
                symbol.chars().filter(c -> characters.indexOf(String.valueOf((char) c)) < 0)
                        .forEach(c -> characters.append((char) c));
            }
        }
        return characters.toString();
    }

    @SafeVarargs
    private static int longest(final int minimum, final Set<String>... groups) {
        int longest = minimum;
        for (final Set<String> group : groups) {
            for (final String text : group) {
                longest = Math.max(longest, text.length());
            }
        }
        return longest;
    }

    /** The lexer needs to look no further ahead than this. */
    int longestSymbol() {
        return longestSymbol;
    }

    /** The lexer needs to look no further ahead than this. */
    int longestName() {
        return longestName;
    }

    /** Whether the lexer reads the character as part of an operator: an operator here uses it, or it always is. */
    boolean isSymbolCharacter(final char c) {
        return symbolCharacters.indexOf(c) >= 0;
    }

    /** The built-in operators, functions and constants, without variables. */
    public static Syntax standard() {
        return STANDARD;
    }

    /** Starts with everything in {@link #standard()}. */
    public static Builder builder() {
        return new Builder(true);
    }

    /**
     * Starts without operators, functions and constants, so that an expression can use only what is added. Built-in
     * ones are added by name with {@link Builder#builtinOperators}, {@link Builder#builtinFunctions} and
     * {@link Builder#builtinConstants}. Implicit multiplication is separate and still on.
     */
    public static Builder emptyBuilder() {
        return new Builder(false);
    }

    public static boolean isValidName(final String name) {
        return name != null && !name.isEmpty() && isNameStart(name.charAt(0))
                && name.chars().allMatch(c -> isNamePart((char) c));
    }

    static boolean isNameStart(final char c) {
        return Character.isLetter(c) || c == '_';
    }

    static boolean isNamePart(final char c) {
        return isNameStart(c) || Character.isDigit(c) || c == '.';
    }

    /** The operator to use where an operand is expected. */
    public Optional<OperatorDef> prefixOperator(final String symbol) {
        return find(symbol, prefixOperators, Builtins.PREFIX_OPERATORS);
    }

    /** The infix or postfix operator to use after an operand. */
    public Optional<OperatorDef> trailingOperator(final String symbol) {
        return find(symbol, trailingOperators, Builtins.TRAILING_OPERATORS);
    }

    public Optional<FunctionDef> function(final String name) {
        return find(name, functions, Builtins.FUNCTIONS_BY_NAME);
    }

    private <T> Optional<T> find(final String name, final Map<String, T> additions, final Map<String, T> builtin) {
        final T addition = additions.get(name);
        final boolean onlyAdditions = addition != null || !withBuiltins || removed.contains(name);
        return Optional.ofNullable(onlyAdditions ? addition : builtin.get(name));
    }

    /** A constant, unless a variable of the same name hides it. */
    public Optional<ConstantDef> constant(final String name) {
        return isVariable(name) ? Optional.empty() : find(name, constants, Builtins.CONSTANTS_BY_NAME);
    }

    public Collection<FunctionDef> functions() {
        final Map<String, FunctionDef> all = new HashMap<>();
        if (withBuiltins) {
            Builtins.FUNCTIONS_BY_NAME.forEach((name, function) -> {
                if (!removed.contains(name)) {
                    all.put(name, function);
                }
            });
        }
        all.putAll(functions);
        return List.copyOf(all.values());
    }

    public boolean isVariable(final String name) {
        return variableSet.contains(name);
    }

    /** The variables in the order they were declared. */
    public List<String> variables() {
        return variables;
    }

    public boolean implicitMultiplication() {
        return implicitMultiplication;
    }

    private void rejectClash(final String name) {
        if (function(name).isEmpty()) {
            return;
        }
        if (isVariable(name)) {
            throw new IllegalArgumentException("A variable can not have the same name as a function [" + name + "]");
        }
        if (constant(name).isPresent()) {
            throw new IllegalArgumentException("A constant can not have the same name as a function [" + name
                    + "]. A built-in one can be left out with without(\"" + name + "\")");
        }
    }

    /** The distinct precedences of all infix and prefix operators, weakest first. */
    SortedSet<Integer> precedences() {
        final SortedSet<Integer> precedences = new TreeSet<>();
        final Collection<OperatorDef> builtin = !withBuiltins ? List.of() : Builtins.OPERATORS.stream()
                .filter(operator -> !removed.contains(operator.symbol())).toList();
        Stream.of(builtin, prefixOperators.values(), trailingOperators.values())
                .flatMap(Collection::stream)
                .filter(operator -> operator.fixity() != Fixity.POSTFIX)
                .forEach(operator -> precedences.add(operator.precedence()));
        if (implicitMultiplication) {
            // The lexer inserts it even where the syntax has no multiplication
            precedences.add(Builtins.MULTIPLICATION.precedence());
        }
        return precedences;
    }

    public static final class Builder {
        private final Map<String, OperatorDef> prefixOperators = new HashMap<>();
        private final Map<String, OperatorDef> trailingOperators = new HashMap<>();
        private final Map<String, FunctionDef> functions = new HashMap<>();
        private final Map<String, ConstantDef> constants = new HashMap<>();
        private final Set<String> removed = new HashSet<>();
        private final Set<String> variables = new LinkedHashSet<>();
        private final boolean withBuiltins;
        private boolean implicitMultiplication = true;

        private Builder(final boolean withBuiltins) {
            this.withBuiltins = withBuiltins;
        }

        /** Hides a constant of the same name. */
        public Builder variable(final String name) {
            if (!isValidName(name)) {
                throw new IllegalArgumentException("The variable name '" + name + "' is invalid");
            }
            variables.add(name);
            return this;
        }

        public Builder variables(final String... names) {
            Arrays.asList(names).forEach(this::variable);
            return this;
        }

        /** Replaces a function of the same name. */
        public Builder function(final FunctionDef function) {
            functions.put(function.name(), function);
            return this;
        }

        /**
         * Replaces an operator with the same symbol and place. Infix and postfix operators share a place, so that a
         * symbol after an operand has only one meaning.
         */
        public Builder operator(final OperatorDef operator) {
            final Map<String, OperatorDef> place =
                    operator.fixity() == Fixity.PREFIX ? prefixOperators : trailingOperators;
            place.put(operator.symbol(), operator);
            return this;
        }

        /** Replaces a constant of the same name. */
        public Builder constant(final ConstantDef constant) {
            constants.put(constant.name(), constant);
            return this;
        }

        /** Adds built-in functions such as {@code sqrt} to a builder that started empty. */
        public Builder builtinFunctions(final String... names) {
            for (final String name : names) {
                functions.put(name, builtin(Builtins.FUNCTIONS_BY_NAME, name, "function"));
            }
            return this;
        }

        /**
         * Adds built-in operators to a builder that started empty. An operator is added in every place it has:
         * {@code -} is both the subtraction and the sign. Each symbol counts for itself: {@code /} does not add
         * {@code ÷}.
         */
        public Builder builtinOperators(final String... symbols) {
            for (final String symbol : symbols) {
                final OperatorDef prefix = Builtins.PREFIX_OPERATORS.get(symbol);
                if (prefix != null) {
                    prefixOperators.put(symbol, prefix);
                }
                if (prefix == null || Builtins.TRAILING_OPERATORS.containsKey(symbol)) {
                    trailingOperators.put(symbol, builtin(Builtins.TRAILING_OPERATORS, symbol, "operator"));
                }
            }
            return this;
        }

        /** Adds built-in constants to a builder that started empty. {@code pi} does not add {@code π}. */
        public Builder builtinConstants(final String... names) {
            for (final String name : names) {
                constants.put(name, builtin(Builtins.CONSTANTS_BY_NAME, name, "constant"));
            }
            return this;
        }

        /**
         * Leaves out built-in operators, functions and constants of a builder that started with everything, for
         * example {@code without("i", "re")} to keep these names free. A symbol leaves out the operator in every
         * place it has.
         *
         * @throws IllegalArgumentException if nothing built-in has that name or symbol
         */
        public Builder without(final String... names) {
            for (final String name : names) {
                final boolean known = Builtins.FUNCTIONS_BY_NAME.containsKey(name)
                        || Builtins.CONSTANTS_BY_NAME.containsKey(name)
                        || Builtins.PREFIX_OPERATORS.containsKey(name)
                        || Builtins.TRAILING_OPERATORS.containsKey(name);
                if (!known) {
                    throw new IllegalArgumentException("There is nothing built-in named '" + name + "'");
                }
                removed.add(name);
            }
            return this;
        }

        private static <T> T builtin(final Map<String, T> all, final String name, final String kind) {
            final T definition = all.get(name);
            if (definition == null) {
                throw new IllegalArgumentException("There is no built-in " + kind + " '" + name + "'");
            }
            return definition;
        }

        /**
         * Whether {@code 2x} means {@code 2*x}. On by default. It is always the built-in multiplication, also where
         * {@code *} was replaced or not added.
         */
        public Builder implicitMultiplication(final boolean enabled) {
            this.implicitMultiplication = enabled;
            return this;
        }

        public Syntax build() {
            final Syntax syntax = new Syntax(this);
            // Built-in names never clash with each other, so checking the additions is enough
            variables.forEach(syntax::rejectClash);
            constants.keySet().forEach(syntax::rejectClash);
            functions.keySet().forEach(syntax::rejectClash);
            return syntax;
        }
    }
}
