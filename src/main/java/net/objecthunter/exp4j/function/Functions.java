/*
 * Copyright 2014 Frank Asseg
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
package net.objecthunter.exp4j.function;

import net.objecthunter.exp4j.syntax.FunctionDef;
import net.objecthunter.exp4j.syntax.Syntax;

import java.util.Map;
import java.util.stream.Collectors;

/**
 * Class representing the builtin functions available for use in expressions
 *
 * @deprecated use {@link Syntax#function(String)} or {@link Syntax#functions()} of {@link Syntax#standard()}
 */
@Deprecated
public class Functions {

    /** The functions of 0.5: the later ones are not part of this API, see ExpressionBuilder. */
    private static final Map<String, Function> BUILT_IN_FUNCTIONS =
            Syntax.builder().without("re", "im", "arg", "conj").build().functions().stream()
                    .collect(Collectors.toUnmodifiableMap(FunctionDef::name, Functions::adapt));

    private static Function adapt(final FunctionDef definition) {
        return new Function(definition.name(), definition.minArity(), definition.maxArity()) {
            @Override
            public double apply(final double... args) {
                return definition.doubleBody().apply(args);
            }
        };
    }

    /**
     * Get the builtin function for a given name
     *
     * @param name te name of the function
     * @return a Function instance, or null if there is none
     * @deprecated use {@link Syntax#function(String)} of {@link Syntax#standard()}
     */
    @Deprecated
    public static Function getBuiltinFunction(final String name) {
        return BUILT_IN_FUNCTIONS.get(name);
    }

}
