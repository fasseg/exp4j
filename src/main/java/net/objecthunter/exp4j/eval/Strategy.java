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

/**
 * How an expression is evaluated. The results are the same.
 */
public enum Strategy {
    /** Runs a flat {@link Program} on a stack. Fast, and handles expressions of any size. */
    STACK,
    /** Walks the syntax tree recursively. The simplest method; limited to {@link TreeDepth#MAX} levels. */
    TREE
}
