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

/**
 * What the two complex evaluators share.
 */
final class Complexes {

    private Complexes() {
    }

    static Complex parse(final String literal) {
        return Complex.of(Double.parseDouble(literal));
    }

    /** Without a complex implementation the {@code double} one is used, which takes real numbers only. */
    static ComplexBody body(final Applicable target) {
        return target.complexBody().orElseGet(() -> ComplexBody.ofReal(target.label(), target.doubleBody()));
    }
}
