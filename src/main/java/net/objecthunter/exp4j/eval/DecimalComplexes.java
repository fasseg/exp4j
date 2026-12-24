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

import net.objecthunter.exp4j.complex.DecimalComplex;
import net.objecthunter.exp4j.syntax.Applicable;
import net.objecthunter.exp4j.syntax.DecimalComplexBody;

/**
 * What the two evaluators for complex numbers with BigDecimal parts share.
 */
final class DecimalComplexes {

    private DecimalComplexes() {
    }

    static DecimalComplex parse(final String literal) {
        return DecimalComplex.of(Decimals.parse(literal));
    }

    /**
     * Without an implementation for complex numbers the BigDecimal one is used, which takes real numbers only.
     *
     * @throws UnsupportedOperationException if there is no BigDecimal implementation either
     */
    static DecimalComplexBody body(final Applicable target) {
        return target.decimalComplexBody()
                .orElseGet(() -> DecimalComplexBody.ofReal(target.label(), Decimals.body(target)));
    }
}
