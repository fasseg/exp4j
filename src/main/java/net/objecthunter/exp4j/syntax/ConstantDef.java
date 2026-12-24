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

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.function.Function;

/**
 * A named constant.
 *
 * @param name         the name used in expressions
 * @param doubleValue  the closest {@code double}
 * @param decimalValue computes the constant to any precision
 */
public record ConstantDef(String name, double doubleValue, Function<MathContext, BigDecimal> decimalValue) {

    public ConstantDef {
        if (!Syntax.isValidName(name)) {
            throw new IllegalArgumentException("The constant name '" + name + "' is invalid");
        }
    }

    @Override
    public String toString() {
        return name;
    }
}
