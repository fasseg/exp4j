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
package net.objecthunter.exp4j.cli;

import net.objecthunter.exp4j.eval.Strategy;
import net.objecthunter.exp4j.syntax.Parser;
import net.objecthunter.exp4j.syntax.PrattParser;
import net.objecthunter.exp4j.syntax.RecursiveDescentParser;
import net.objecthunter.exp4j.syntax.ShuntingYardParser;

import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;

/**
 * The parsed command line.
 */
final class Options {

    private boolean help;
    private boolean explain;
    private boolean complex;
    private OptionalInt precision = OptionalInt.empty();
    private Parser parser = new PrattParser();
    private Strategy strategy = Strategy.STACK;
    private String expression;
    private final Map<String, String> variables = new LinkedHashMap<>();

    private Options() {
    }

    static Options parse(final String... args) {
        final Options options = new Options();
        final Deque<String> remaining = new ArrayDeque<>(List.of(args));
        boolean optionsAllowed = true;
        while (!remaining.isEmpty()) {
            final String argument = remaining.pop();
            if (optionsAllowed && argument.equals("--")) {
                optionsAllowed = false;
            } else if (optionsAllowed && argument.startsWith("--")) {
                options.readOption(argument, remaining);
            } else if (options.expression == null) {
                options.expression = argument;
            } else {
                options.readVariable(argument);
            }
        }
        if (options.expression == null && !options.help) {
            throw new UsageException("No expression given");
        }
        if (options.complex && options.precision.isPresent()) {
            throw new UsageException("--complex calculates in double precision and can not be used with --precision");
        }
        return options;
    }

    private void readOption(final String name, final Deque<String> remaining) {
        switch (name) {
            case "--help" -> help = true;
            case "--explain" -> explain = true;
            case "--complex" -> complex = true;
            case "--precision" -> precision = OptionalInt.of(readPrecision(readValue(name, remaining)));
            case "--parser" -> parser = readParser(readValue(name, remaining));
            case "--evaluator" -> strategy = readStrategy(readValue(name, remaining));
            default -> throw new UsageException("Unknown option " + name);
        }
    }

    private static String readValue(final String name, final Deque<String> remaining) {
        if (remaining.isEmpty()) {
            throw new UsageException("Option " + name + " needs a value");
        }
        return remaining.pop();
    }

    private static int readPrecision(final String value) {
        try {
            final int digits = Integer.parseInt(value);
            if (digits > 0) {
                return digits;
            }
        } catch (final NumberFormatException e) {
            // Reported below
        }
        throw new UsageException("The precision must be a positive number of digits, not '" + value + "'");
    }

    private static Parser readParser(final String value) {
        return switch (value) {
            case "pratt" -> new PrattParser();
            case "shunting-yard" -> new ShuntingYardParser();
            case "recursive-descent" -> new RecursiveDescentParser();
            default -> throw new UsageException("Unknown parser '" + value + "'");
        };
    }

    private static Strategy readStrategy(final String value) {
        return switch (value) {
            case "stack" -> Strategy.STACK;
            case "tree" -> Strategy.TREE;
            default -> throw new UsageException("Unknown evaluator '" + value + "'");
        };
    }

    private void readVariable(final String argument) {
        final int equals = argument.indexOf('=');
        if (equals < 1) {
            throw new UsageException("Expected name=value, not '" + argument + "'");
        }
        variables.put(argument.substring(0, equals).strip(), argument.substring(equals + 1).strip());
    }

    boolean help() {
        return help;
    }

    boolean explain() {
        return explain;
    }

    /** Whether to calculate with complex numbers. */
    boolean complex() {
        return complex;
    }

    /** The number of digits in BigDecimal mode; empty for {@code double} mode. */
    OptionalInt precision() {
        return precision;
    }

    Parser parser() {
        return parser;
    }

    Strategy strategy() {
        return strategy;
    }

    String expression() {
        return expression;
    }

    /** The variables with their values as text. */
    Map<String, String> variables() {
        return Collections.unmodifiableMap(variables);
    }
}
