# Changelog

## Unreleased

### Added

- Complex numbers: `Formula.toComplex()` calculates in `double` precision with the new type `Complex`, so that
  `sqrt(-4)` is `2i`. Every built-in operator and function gives the `double` result for real numbers, and the
  complex one where that is NaN. `ComplexMath` has the functions for direct use.
- Complex numbers in any precision: `Formula.toDecimalComplex(MathContext)` calculates with the new type
  `DecimalComplex`, which has `BigDecimal` parts. It continues `BigDecimal` mode in the same way: the `BigDecimal`
  result for real numbers, and the complex one where there is no real result. `DecimalComplexMath` has the
  functions for direct use.
- The constant `i` and the functions `re`, `im`, `arg` and `conj`.
- `complexBody` and `decimalComplexBody` in the builders of `FunctionDef` and `OperatorDef`, `ConstantDef.ofComplex`
  and `ConstantDef.decimalComplexValue`. A function or operator without a body for complex numbers takes real
  numbers in the complex modes.
- The command line option `--complex`. Together with `--precision N` it calculates with N digits.
- Functions can take a varying number of arguments: a range such as 1 to 2, or any number. In the new API it is
  `FunctionDef.builder().arity(1, FunctionDef.UNLIMITED)`, in the old one `new Function("sum", 1, Function.UNLIMITED)`.
- `Applicable.minArity()`, `maxArity()` and `accepts(count)`.
- `Syntax.builder().without("re", "i")` leaves out built-in functions, constants and operators by name.
- `Syntax.emptyBuilder()` starts without the built-in operators, functions and constants, so that an expression can
  use only what was added. `builtinOperators`, `builtinFunctions` and `builtinConstants` add built-in ones by name.
- Operator symbols can use any punctuation or symbol character, for example `≤`, `×` or `°`. Letters, digits and
  the characters `( ) [ ] { } , . _` can not be used.

### Changed

- `OperatorDef.isSymbolCharacter` and `Operator.isAllowedOperatorChar` accept the new operator characters.
- The record `FunctionDef` has the components `minArity` and `maxArity` instead of `arity`. The method `arity()` still
  exists and returns the smallest number.
- The record `Instruction.Apply` has the new component `argumentCount`, the number of arguments of the call.
- The records `FunctionDef` and `OperatorDef` have the new components `complexBody` and `decimalComplexBody`, and
  `ConstantDef` has `complexValue`.
- The constructors of 0.5.0 still exist for these records. A pattern that takes one of them apart needs the new
  components.
- `i`, `re`, `im`, `arg` and `conj` are built-in names now. The old API with `ExpressionBuilder` is not affected.
  With `Formula`:
  - A variable named `i` still works with `toDouble()` and `toDecimal()` and hides the constant. `toComplex()`
    and `toDecimalComplex()` refuse it with an `IllegalArgumentException`, because the name is reserved for the
    imaginary unit there. An expression that uses `i` without declaring it is no longer refused by `Formula.parse`
    with a `SyntaxException`, but by `toDouble()` and `toDecimal()` with an `IllegalArgumentException`.
  - A variable or constant named `re`, `im`, `arg` or `conj`, and a function named `i`, is refused, as a variable
    named `sin` is.
  - With one-letter variables, `re(x)` used to mean `r*e*x`, and `im(x)` and `arg(x)` likewise. They are calls of
    the new functions now.
  - `Syntax.builder().without("i", "re", "im", "arg", "conj")` gives the names of 0.5.0 back.

### Fixed

- `log2` of an infinite number is infinite, not 1024.

### Deprecated

- The API of 0.4: `ExpressionBuilder`, `Expression`, `ValidationResult`, `Function`, `Functions`, `Operator` and
  `Operators`. It keeps working. Use `Formula` with `Syntax`, `FunctionDef` and `OperatorDef`: the Javadoc of each
  class and method names its replacement, and the README shows them side by side under "Coming from 0.4".
- `Function.getNumArguments()`, which is only the smallest number for a function with a range.
- `Operator.ALLOWED_OPERATOR_CHARS`, which is no longer the whole set. Use `OperatorDef.isSymbolCharacter(char)`.

## 0.5.0

A rewrite. Requires Java 21. Still no dependencies.

### Added

- `Formula`: an immutable, thread-safe API with `double` and arbitrary-precision `BigDecimal` evaluation.
- Three interchangeable parsers (Pratt, shunting-yard, recursive descent) and two evaluators (stack, tree walk).
- Access to tokens, syntax tree and postfix program.
- A command line program: `java -jar exp4j.jar --explain "2 sin(x)" x=1`.
- A Java module, `net.objecthunter.exp4j`.

### Fixed

- The number of arguments is checked for each call. `pow(log(2,3))` used to return a number.
- `logb(base, value)` was documented but not available.
- `log2` is exact for powers of two.
- `φ` has full precision instead of 11 decimals.
- `coth` of large values is 1 instead of NaN.
- `csch(0)` is a division by zero instead of 0.
- `2e+x` is read as `2*e + x` instead of failing as a malformed number.
- Brackets must match: `(1+2]` is an error.
- Unbalanced closing brackets give a message with a position instead of an `EmptyStackException`.
- With implicit multiplication off, `x y +` is an error instead of being read as postfix notation.
- `clearVariables()` no longer removes the constants.

### Changed

- `ExpressionBuilder`, `Expression`, `Function` and `Operator` keep their API and now use the new core.
- Functions need parentheses: `sin 2` is an error. It used to work, but `sin 2 * 3` meant `sin(2*3)`.
- An infix operator after a custom postfix operator with a lower precedence applies to its result: with a postfix `$`,
  `3$^2` is `(3$)^2`.

### Removed

- The packages `tokenizer` and `shuntingyard`, which were internal.

## Older versions

### 0.4.6

- add: Added signum function
- add: Added numerical constants
- fix: fix for https://github.com/fasseg/exp4j/issues/59
- fix: Avoiding Auto-Boxing/Unboxing for performance reasons
- fix: Removed unnecessary argument array reversal

### 0.4.5

- add: Added check for same function and variable name
- add: Added validation for number of function arguments

### 0.4.3

- add: Unicode names support in variables and functions

### 0.4.1-ALPHA-1

- add: New Future API

### 0.4.0-ALPHA-1

- add: New Tokenizer
- add: New Shunting Yard
- add: New API

### 0.3.11

- fix: fix for https://www.objecthunter.net/jira/browse/EXP-32

### 0.3.10

- fix: fix for https://www.objecthunter.net/jira/browse/EXP-25

### 0.3.9

- fix: fix for https://www.objecthunter.net/jira/browse/EXP-24

### 0.3.6

- fix: added check for Division by zero in division operations: https://www.objecthunter.net/jira/browse/EXP-22
- fix: added exception when using empty expressions: https://www.objecthunter.net/jira/browse/EXP-23

### 0.3.5

- add: added feature https://www.objecthunter.net/jira/browse/EXP-17
- add: added feature https://www.objecthunter.net/jira/browse/EXP-18
- fix: fix for https://www.objecthunter.net/jira/browse/EXP-21
- fix: fix for https://www.objecthunter.net/jira/browse/EXP-19
- fix: fix for https://www.objecthunter.net/jira/browse/EXP-20

### 0.3.0

- add: added CustomOperator to exp4j. see http://jira.congrace.de/jira/browse/EXP-1

### 0.2.5

- fix: added check for custom function names
- add: added InvalidCustomFunctionNameException
- add: added references to site
- add: added multi-variable custom function handling

### 0.2.3

- add: marked PostfixExpression.fromInfix() as deprecated. ExpressionBuilder is now the recommended way to use exp4j
- fix: fixed doc typo

### 0.2.2

- fix: exp4j now checks if the variable names clash with a custom function name

### 0.2.1

- add: added ExpressionBuilder API
- add: added Calculable Interface
- fix: refactored for better visibility
