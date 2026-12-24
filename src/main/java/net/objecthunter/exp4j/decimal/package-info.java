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
/**
 * Arbitrary-precision elementary functions on {@link java.math.BigDecimal}, using nothing but the JDK.
 *
 * <p>How a call is answered:</p>
 * <ol>
 * <li>{@link net.objecthunter.exp4j.decimal.DecimalMath} checks the domain and answers exact cases.</li>
 * <li>{@code Approximation} evaluates the function with a few guard digits.</li>
 * <li>{@code Rounding} rounds once, or asks for more digits if the guard digits do not settle the rounding.</li>
 * </ol>
 */
package net.objecthunter.exp4j.decimal;
