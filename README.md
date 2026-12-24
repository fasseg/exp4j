# exp4j

exp4j evaluates mathematical expressions in Java: with real or complex numbers, in `double` or with as many digits
as you like.

```java
final double result = Formula.parse("3 sin(y) - 2/(x - 2)", "x", "y")
        .toDouble()
        .evaluate(Map.of("x", 2.3, "y", 3.14));
```

- **One small jar, no dependencies.** Even the `BigDecimal` versions of `sin`, `exp` and `log` are written from scratch.
- **Four kinds of numbers.** Real or [complex](https://en.wikipedia.org/wiki/Complex_number), each in fast `double` or in [arbitrary precision](https://en.wikipedia.org/wiki/Arbitrary-precision_arithmetic) with `BigDecimal`.
- **Made for learning.** Three parsers and two evaluators to compare, with access to every step in between.

> [!NOTE]
> Version 0.5.0 is a new implementation based on the original exp4j, which was written by Frank Asseg and
> [contributors](pom.xml). It was developed with the help of [Claude](https://claude.com), Anthropic's AI assistant.

## Table of contents

- [Getting started](#getting-started)
- [Command line](#command-line)
- [Expression reference](#expression-reference)
- [The four modes](#the-four-modes)
- [Examples](#examples)
  - [Evaluating](#evaluating)
  - [Precision](#precision)
  - [Complex numbers](#complex-numbers)
  - [Extending](#extending)
  - [Looking inside](#looking-inside)
  - [Small projects](#small-projects)
- [How it works](#how-it-works)
  - [Reading the text](#reading-the-text)
  - [Parsing](#parsing)
  - [Evaluation](#evaluation)
  - [Arbitrary-precision functions](#arbitrary-precision-functions)
- [Coming from 0.4](#coming-from-04)
- [Building](#building)
- [License](#license)

## Getting started

exp4j requires Java 21 and is available from [Maven Central](https://central.sonatype.com/artifact/net.objecthunter/exp4j):

```xml
<dependency>
    <groupId>net.objecthunter</groupId>
    <artifactId>exp4j</artifactId>
    <version>0.5.0</version>
</dependency>
```

Using it takes three steps: parse, choose the kind of number, evaluate.

```java
final Formula formula = Formula.parse("x^2 / 3", "x");

System.out.println(formula.toDouble().evaluate(5));
System.out.println(formula.toDecimal(new MathContext(50)).evaluate(new BigDecimal(5)));
```

```text
8.333333333333334
8.3333333333333333333333333333333333333333333333333
```

`formula.toComplex()` and `formula.toDecimalComplex(context)` calculate with [complex numbers](#complex-numbers).

## Command line

The jar is also a program:

```console
$ java -jar exp4j.jar "2 sin(x)" x=0.1
0.1996668332936563
$ java -jar exp4j.jar --precision 50 "2 sin(x)" x=0.1
0.19966683329365630461362839682124405397983077603596
$ java -jar exp4j.jar --complex "sqrt(-4) + (1 + 2i)^2"
-3.0 + 6.0i
$ java -jar exp4j.jar --complex --precision 30 "sqrt(-2) + (1 + 2i)^2"
-3 + 5.41421356237309504880168872421i
```

<details>
<summary>Show how an expression is read and calculated</summary>

```console
$ java -jar exp4j.jar --explain "2 sin(x) + 1" x=1
Tokens:  2 [*] sin ( x ) + 1    ([*] was not written)
Postfix: 2 x sin * 1 +
Tree:
  +
  +- *
  |  +- 2
  |  \- sin
  |     \- x
  \- 1
Stack after each step:
  push 2           2.0
  load x           2.0  1.0
  apply sin/1      2.0  0.8414709848078965
  apply */2        1.682941969615793
  push 1           1.682941969615793  1.0
  apply +/2        2.682941969615793

2.682941969615793
```

</details>

<details>
<summary>Find a mistake</summary>

```console
$ java -jar exp4j.jar "2 * (3 + 4]"
2 * (3 + 4]
          ^
Error: Mismatched parentheses: unexpected ']' at position 10
```

</details>

<details>
<summary>All options</summary>

| Option | Meaning |
|---|---|
| `--precision N` | Calculate with `BigDecimal` and N digits |
| `--complex` | Calculate with complex numbers: in `double`, or together with `--precision N` in N digits. A value is written like an expression: `z=1+2i` |
| `--parser NAME` | `pratt` (default), `shunting-yard` or `recursive-descent` |
| `--evaluator NAME` | `stack` (default) or `tree` |
| `--explain` | Show tokens, postfix form, syntax tree and stack steps |
| `--help` | Show the usage |
| `--` | End of options, for expressions that start with `--` |

The exit code is 0 for a result, 1 for a problem with the expression and 2 for a wrong command line.

</details>

## Expression reference

| | |
|---|---|
| Operators | `+` `-` `*` `/` `÷` `%` `^`, and the signs `+x` `-x` |
| Brackets | `( )` `[ ]` `{ }` |
| Constants | `pi` `π` `e` `φ` ([golden ratio](https://en.wikipedia.org/wiki/Golden_ratio)), and `i` ([imaginary unit](https://en.wikipedia.org/wiki/Imaginary_unit)) in complex mode |
| Numbers | `12` `.5` `6.02e23` |

<details>
<summary>All functions</summary>

| Group | Functions |
|---|---|
| Rounding and sign | `abs` `signum` `ceil` `floor` |
| Powers and roots | `sqrt` `cbrt` `pow(x, y)` `exp` `expm1` |
| Logarithms | `log` (natural) `log1p` `log2` `log10` `logb(base, x)` |
| Trigonometry | `sin` `cos` `tan` `csc` `sec` `cot` `asin` `acos` `atan` |
| Hyperbolic | `sinh` `cosh` `tanh` `csch` `sech` `coth` |
| Angles | `toradian` `todegree` |
| Complex numbers | `re` `im` `arg` `conj`; `abs` is the distance to zero |

</details>

<details>
<summary>Precedence and other rules</summary>

From strongest to weakest, following the usual
[order of operations](https://en.wikipedia.org/wiki/Order_of_operations):

| Operator | [Groups to the](https://en.wikipedia.org/wiki/Operator_associativity) | Example |
|---|---|---|
| `^` | right | `2^3^2` is `2^(3^2)` = 512 |
| signs | | `-3^2` is `-(3^2)` = -9 |
| `*` `/` `÷` `%` | left | `8/4/2` is `(8/4)/2` = 1 |
| `+` `-` | left | `5-3-1` is `(5-3)-1` = 1 |

- A missing multiplication sign is added: `2x`, `2(x+1)`, `x sin(x)`. It has the precedence of a written `*`, so `1/2x`
  is `(1/2)*x`.
- `2e+3` is the number 2000, but `2e+x` is `2*e + x`.
- Functions always need brackets: `sin(2)`, not `sin 2`.
- `%` is the remainder and takes the sign of the left operand: `-7 % 3` is -1.

</details>

## The four modes

| | `toDouble()` | `toDecimal(context)` | `toComplex()` | `toDecimalComplex(context)` |
|---|---|---|---|---|
| Result | `double` | `BigDecimal` | [`Complex`](src/main/java/net/objecthunter/exp4j/complex/Complex.java) | [`DecimalComplex`](src/main/java/net/objecthunter/exp4j/complex/DecimalComplex.java) |
| Precision | [about 16 digits](https://en.wikipedia.org/wiki/Double-precision_floating-point_format) | as requested, 34 digits by default | about 16 digits | as requested, 34 digits by default |
| `0.1+0.2` | 0.30000000000000004 | 0.3 | 0.30000000000000004 | 0.3 |
| `sqrt(-1)` | NaN | `ArithmeticException` | 1.0i | 1i |
| `log(0)` | -Infinity | `ArithmeticException` | -Infinity | `ArithmeticException` |
| `1/0`, `1%0` | `ArithmeticException` | `ArithmeticException` | `ArithmeticException` | `ArithmeticException` |
| `2i` | `IllegalArgumentException` | `IllegalArgumentException` | 2.0i | 2i |

The modes with `BigDecimal` calculate with 10 extra digits and round once at the end, so `1/3*3` is 1. That does not
make them exact: `sin(pi)` is tiny but not 0, because π is rounded.

Complex mode continues `double` mode. Every built-in operator and function gives the `double` result for real
numbers. Where that is NaN because no real number fits, it gives the complex result.

In the same way `toDecimalComplex` continues `BigDecimal` mode. It gives the `BigDecimal` result for real numbers,
and the complex result where `BigDecimal` mode fails because no real number fits. What has no value at all, such as
`log(0)`, still fails.

The following holds for both complex modes:

- `i` is the imaginary unit: `2i`, `3 - 2i`, `i^2`. The name is reserved: `toComplex()` and `toDecimalComplex()`
  refuse a syntax with a variable, a function or another constant named `i` with an `IllegalArgumentException`.
- In the modes for real numbers a variable named `i` hides the constant, and `toDouble()` and `toDecimal()` refuse
  an expression that uses the constant.
- A function with several possible values returns the
  [principal value](https://en.wikipedia.org/wiki/Principal_value): `sqrt(-4)` is `2i` and `log(-1)` is `πi`.
- `cbrt(-8)` is -2 as in `double` mode, but `(-8)^(1/3)` is the principal root `1 + 1.732i`.
- `%`, `floor` and `ceil` are for real numbers and fail for others.

## Examples

Imports are left out. The text under each example is its output.

### Evaluating

<details>
<summary>Evaluate with named variables</summary>

```java
final DoubleFormula area = Formula.parse("pi r^2", "r").toDouble();

for (final double r : new double[]{1, 2, 3}) {
    System.out.println(area.evaluate(Map.of("r", r)));
}
```

```text
3.141592653589793
12.566370614359172
28.274333882308138
```

A missing value or an unknown name is an `IllegalArgumentException`.

</details>

<details>
<summary>Evaluate fast, with values in order</summary>

The values follow the order in which the variables were declared. This avoids the map.

```java
final DoubleFormula line = Formula.parse("m x + b", "m", "x", "b").toDouble();

System.out.println(line.evaluate(2, 10, 1));
```

```text
21.0
```

</details>

<details>
<summary>Leave out multiplication signs</summary>

```java
final Formula formula = Formula.parse("2x(x+1)cos(0)", "x");

System.out.println(formula.toDouble().evaluate(3));
```

```text
24.0
```

It can be switched off:

```java
final Syntax strict = Syntax.builder().variable("x").implicitMultiplication(false).build();
try {
    Formula.parse("2x", strict);
} catch (final SyntaxException e) {
    System.out.println(e.getMessage());
}
```

```text
Missing operator at position 1
```

</details>

<details>
<summary>Handle mistakes in the input</summary>

Every `SyntaxException` has a kind and a position.

```java
for (final String source : List.of("2 * (3 + 4", "1 + * 2", "pow(2)", "2 * foo", "1.2.3")) {
    try {
        Formula.parse(source);
    } catch (final SyntaxException e) {
        System.out.println(source + " -> " + e.kind() + " at " + e.position());
    }
}
```

```text
2 * (3 + 4 -> MISMATCHED_BRACKETS at 4
1 + * 2 -> MISSING_OPERAND at 4
pow(2) -> ARGUMENT_COUNT at 0
2 * foo -> UNKNOWN_NAME at 4
1.2.3 -> MALFORMED_NUMBER at 0
```

</details>

<details>
<summary>Share a formula between threads</summary>

Formulas are immutable, so this needs no locks.

```java
final DoubleFormula square = Formula.parse("x^2", "x").toDouble();
final double sum = IntStream.rangeClosed(1, 1000).parallel().mapToDouble(x -> square.evaluate(x)).sum();

System.out.println(sum);
```

```text
3.338335E8
```

</details>

### Precision

<details>
<summary>Choose the number of digits</summary>

```java
final Formula formula = Formula.parse("sqrt(2)");

for (final int digits : new int[]{5, 20, 60}) {
    System.out.println(formula.toDecimal(new MathContext(digits)).evaluate());
}
```

```text
1.4142
1.4142135623730950488
1.41421356237309504880168872420969807856967187537694807317668
```

</details>

<details>
<summary>Choose the rounding</summary>

```java
final Formula formula = Formula.parse("2/3");

for (final RoundingMode mode : List.of(RoundingMode.HALF_UP, RoundingMode.DOWN)) {
    System.out.println(mode + " " + formula.toDecimal(new MathContext(4, mode)).evaluate());
}
```

```text
HALF_UP 0.6667
DOWN 0.6666
```

</details>

<details>
<summary>See double fail completely (Rump's example)</summary>

Siegfried Rump found an expression in which huge terms almost cancel. In `double`, not even the sign is right. This is
[catastrophic cancellation](https://en.wikipedia.org/wiki/Catastrophic_cancellation).

```java
final Formula rump = Formula.parse(
        "333.75b^6 + a^2 * (11a^2*b^2 - b^6 - 121b^4 - 2) + 5.5b^8 + a/(2b)", "a", "b");

System.out.println(rump.toDouble().evaluate(77617, 33096));
System.out.println(rump.toDecimal(new MathContext(34)).evaluate(new BigDecimal(77617), new BigDecimal(33096)));
```

```text
-1.1805916207174113E21
-0.8273960599468213681411650954798163
```

</details>

<details>
<summary>Watch chaos eat the digits</summary>

The [logistic map](https://en.wikipedia.org/wiki/Logistic_map) `4x(1-x)` roughly doubles an error in every step. After 80 steps,
`double` has lost everything.

```java
final Formula map = Formula.parse("4x(1-x)", "x");
final DoubleFormula fast = map.toDouble();
final DecimalFormula precise = map.toDecimal(new MathContext(100));

double x = 0.1;
BigDecimal y = new BigDecimal("0.1");
for (int step = 1; step <= 80; step++) {
    x = fast.evaluate(x);
    y = precise.evaluate(y);
    if (step % 20 == 0) {
        System.out.printf(Locale.ROOT, "%d: %.6f %.6f%n", step, x, y);
    }
}
```

```text
20: 0.820014 0.820014
40: 0.097905 0.097917
60: 0.872399 0.368811
80: 0.336551 0.049538
```

</details>

<details>
<summary>Use the BigDecimal functions directly</summary>

```java
final MathContext context = new MathContext(40);

System.out.println(DecimalConstants.pi(context));
System.out.println(DecimalMath.exp(BigDecimal.ONE, context));
System.out.println(DecimalMath.log2(new BigDecimal(1024), context));
```

```text
3.141592653589793238462643383279502884197
2.718281828459045235360287471352662497757
10
```

</details>

### Complex numbers

<details>
<summary>Calculate with complex numbers</summary>

```java
for (final String source : List.of("sqrt(-4)", "(1 + 2i)(3 - i)", "i^2", "abs(3 + 4i)", "log(-1)")) {
    System.out.println(source + " = " + Formula.parse(source).toComplex().evaluate());
}
```

```text
sqrt(-4) = 2.0i
(1 + 2i)(3 - i) = 5.0 + 5.0i
i^2 = -1.0
abs(3 + 4i) = 5.0
log(-1) = 3.141592653589793i
```

</details>

<details>
<summary>Calculate with complex numbers in any precision</summary>

```java
final MathContext context = new MathContext(40);

for (final String source : List.of("sqrt(-2)", "i^i", "(1 + i)^20", "(1 + 2i) / 3", "log(-1)")) {
    System.out.println(source + " = " + Formula.parse(source).toDecimalComplex(context).evaluate());
}
```

```text
sqrt(-2) = 1.414213562373095048801688724209698078570i
i^i = 0.2078795763507619085469556198349787700339
(1 + i)^20 = -1024
(1 + 2i) / 3 = 0.3333333333333333333333333333333333333333 + 0.6666666666666666666666666666666666666667i
log(-1) = 3.141592653589793238462643383279502884197i
```

</details>

<details>
<summary>Solve a quadratic equation</summary>

The same formula has no result in `double` mode if the roots are not real.

```java
final Formula root = Formula.parse("(-b + sqrt(b^2 - 4a c)) / (2a)", "a", "b", "c");

System.out.println(root.toDouble().evaluate(1, 2, 5));
System.out.println(root.toComplex().evaluate(Complex.of(1), Complex.of(2), Complex.of(5)));
System.out.println(root.toComplex().evaluate(Complex.of(1), Complex.of(-3), Complex.of(2)));
```

```text
NaN
-1.0 + 2.0i
2.0
```

</details>

<details>
<summary>Take a result apart</summary>

```java
final Complex z = Formula.parse("(3 + 4i) / (1 - 2i)").toComplex().evaluate();

System.out.println(z);
System.out.println(z.re() + " " + z.im() + " " + z.abs() + " " + z.arg());
System.out.println(Formula.parse("re(z) + im(z)", "z").toComplex().evaluate(new Complex(3, 4)));
```

```text
-1.0 + 2.0i
-1.0 2.0 2.23606797749979 2.0344439357957027
7.0
```

A [`DecimalComplex`](src/main/java/net/objecthunter/exp4j/complex/DecimalComplex.java) has `BigDecimal` parts, and
`abs` and `arg` take the precision:

```java
final DecimalComplex z = Formula.parse("(3 + 4i) / (1 - 2i)").toDecimalComplex().evaluate();

System.out.println(z);
System.out.println(z.re() + " " + z.im() + " " + z.abs(MathContext.DECIMAL64) + " " + z.arg(MathContext.DECIMAL64));
System.out.println(z.toComplex());
```

```text
-1 + 2i
-1 2 2.236067977499790 2.034443935795703
-1.0 + 2.0i
```

</details>

<details>
<summary>Draw the Mandelbrot set</summary>

A point belongs to the [Mandelbrot set](https://en.wikipedia.org/wiki/Mandelbrot_set) if repeating `z^2 + c` from
zero stays small.

```java
final ComplexFormula step = Formula.parse("z^2 + c", "z", "c").toComplex();

for (double im = 1; im >= -1; im -= 0.25) {
    final StringBuilder row = new StringBuilder();
    for (double re = -2; re <= 0.5; re += 0.0625) {
        final Complex c = new Complex(re, im);
        Complex z = Complex.ZERO;
        int steps = 0;
        while (steps < 50 && z.abs() <= 2) {
            z = step.evaluate(z, c);
            steps++;
        }
        row.append(steps == 50 ? '#' : steps > 5 ? '+' : '.');
    }
    System.out.println(row);
}
```

```text
............................++++#........
.......................++++++###++++.....
...................+++++##############++.
..........++++###++++##################+.
#####################################+++.
..........++++###++++##################+.
...................+++++##############++.
.......................++++++###++++.....
............................++++#........
```

</details>

<details>
<summary>Add a function for complex numbers</summary>

A function without a complex body, like `twice` here, still works in complex mode, but only for real numbers.

```java
final Syntax syntax = Syntax.builder()
        .function(FunctionDef.builder()
                .name("norm")
                .doubleBody(args -> args[0] * args[0])
                .complexBody(args -> Complex.of(args[0].re() * args[0].re() + args[0].im() * args[0].im()))
                .build())
        .function(FunctionDef.of("twice", 1, args -> 2 * args[0]))
        .build();

System.out.println(Formula.parse("norm(3 + 4i) + twice(1)", syntax).toComplex().evaluate());
try {
    Formula.parse("twice(i)", syntax).toComplex().evaluate();
} catch (final ArithmeticException e) {
    System.out.println(e.getMessage());
}
```

```text
27.0
'twice' needs real numbers, but got 1.0i
```

`toDecimalComplex` works the same way with a `decimalComplexBody`. Without one it uses the `BigDecimal` body, for
real numbers only:

```java
final Syntax syntax = Syntax.builder()
        .function(FunctionDef.builder()
                .name("norm")
                .doubleBody(args -> args[0] * args[0])
                .decimalComplexBody((context, args) ->
                        DecimalComplex.of(args[0].multiply(args[0].conjugate(), context).re()))
                .build())
        .function(FunctionDef.of("twice", 1,
                args -> 2 * args[0],
                (context, args) -> args[0].multiply(BigDecimal.TWO, context)))
        .build();

System.out.println(Formula.parse("norm(3 + 4i) + twice(1)", syntax).toDecimalComplex().evaluate());
try {
    Formula.parse("twice(i)", syntax).toDecimalComplex().evaluate();
} catch (final ArithmeticException e) {
    System.out.println(e.getMessage());
}
```

```text
27
'twice' needs real numbers, but got 1i
```

</details>

<details>
<summary>Use the complex functions directly</summary>

```java
System.out.println(new Complex(1, 2).multiply(new Complex(3, -1)));
System.out.println(ComplexMath.sqrt(Complex.of(-4)));
System.out.println(ComplexMath.pow(Complex.I, 2));
```

```text
5.0 + 5.0i
2.0i
-1.0
```

[`DecimalComplexMath`](src/main/java/net/objecthunter/exp4j/complex/DecimalComplexMath.java) has the same functions
for any precision:

```java
final MathContext context = new MathContext(30);

System.out.println(new DecimalComplex(BigDecimal.ONE, BigDecimal.TWO).multiply(DecimalComplex.I, context));
System.out.println(DecimalComplexMath.sqrt(DecimalComplex.of(new BigDecimal(-2)), context));
System.out.println(DecimalComplexMath.pow(DecimalComplex.I, DecimalComplex.I, context));
```

```text
-2 + 1i
1.41421356237309504880168872421i
0.207879576350761908546955619835
```

</details>

### Extending

<details>
<summary>Add a function</summary>

The second body is for `BigDecimal` mode. It is optional; without it, `toDecimal` fails instead of quietly using
`double`. In the complex modes such a function takes real numbers; it can also get a
[body for complex numbers](#complex-numbers).

```java
final Syntax syntax = Syntax.builder()
        .function(FunctionDef.of("avg", 2,
                args -> (args[0] + args[1]) / 2,
                (context, args) -> args[0].add(args[1]).divide(BigDecimal.TWO, context)))
        .build();
final Formula formula = Formula.parse("avg(1, 4) * 2", syntax);

System.out.println(formula.toDouble().evaluate());
System.out.println(formula.toDecimal().evaluate());
```

```text
5.0
5.0
```

</details>

<details>
<summary>Add a function with a varying number of arguments</summary>

A function takes a fixed number of arguments, a range, or any number. The body gets them as an array, so it sees how
many there are.

```java
final FunctionDef sum = FunctionDef.builder()
        .name("sum")
        .arity(1, FunctionDef.UNLIMITED)
        .doubleBody(args -> DoubleStream.of(args).sum())
        .build();
final FunctionDef percentage = FunctionDef.builder()
        .name("percentage")
        .arity(1, 2)
        .doubleBody(args -> args.length == 1 ? args[0] / 100 : args[0] * args[1] / 100)
        .build();
final Syntax syntax = Syntax.builder().function(sum).function(percentage).build();

System.out.println(Formula.parse("sum(1, 2, 3) + percentage(50) + percentage(50, 200)", syntax).toDouble().evaluate());
System.out.println(Formula.parse("sum(1, 2, 3)", syntax).program().instructions().getLast());
```

```text
106.5
apply sum/3
```

Any other number of arguments is an error when the expression is parsed: `percentage()` gives
`Function 'percentage' takes 1 to 2 argument(s) but got 0 at position 0`.

</details>

<details>
<summary>Add a postfix operator: factorial</summary>

```java
final OperatorDef factorial = OperatorDef.builder()
        .symbol("!")
        .fixity(Fixity.POSTFIX)
        .precedence(OperatorDef.PRECEDENCE_POWER + 1)
        .doubleBody(args -> IntStream.rangeClosed(1, (int) args[0]).asDoubleStream().reduce(1, (a, b) -> a * b))
        .build();
final Syntax syntax = Syntax.builder().operator(factorial).build();

System.out.println(Formula.parse("2^3! + 5!", syntax).toDouble().evaluate());
```

```text
184.0
```

</details>

<details>
<summary>Add an infix operator: comparison</summary>

```java
final OperatorDef atLeast = OperatorDef.builder()
        .symbol(">=")
        .fixity(Fixity.INFIX_LEFT)
        .precedence(OperatorDef.PRECEDENCE_ADDITION - 1)
        .doubleBody(args -> args[0] >= args[1] ? 1 : 0)
        .build();
final Syntax syntax = Syntax.builder().variable("x").operator(atLeast).build();
final DoubleFormula bonus = Formula.parse("100 + 50 * (x >= 10)", syntax).toDouble();

System.out.println(bonus.evaluate(9) + " " + bonus.evaluate(10));
```

```text
100.0 150.0
```

</details>

<details>
<summary>Use any symbol: degrees</summary>

A symbol is made of punctuation or symbol characters, for example `>=`, `≤`, `×` or `°`. Letters, digits and the
characters `( ) [ ] { } , . _` can not be used. Some lookalikes are refused as well: `²` is a number and `º` a letter.

```java
final OperatorDef degrees = OperatorDef.builder()
        .symbol("°")
        .fixity(Fixity.POSTFIX)
        .precedence(OperatorDef.PRECEDENCE_POWER + 1)
        .doubleBody(args -> Math.toRadians(args[0]))
        .build();
final Syntax syntax = Syntax.builder().operator(degrees).build();

System.out.println(Formula.parse("sin(90°) + 180° / pi", syntax).toDouble().evaluate());
```

```text
2.0
```

</details>

<details>
<summary>Choose between two values: if</summary>

There is no built-in condition, but a function with three arguments does it. Zero counts as false.

```java
final OperatorDef atLeast = OperatorDef.builder()
        .symbol(">=")
        .fixity(Fixity.INFIX_LEFT)
        .precedence(OperatorDef.PRECEDENCE_ADDITION - 1)
        .doubleBody(args -> args[0] >= args[1] ? 1 : 0)
        .build();
final FunctionDef choose = FunctionDef.of("if", 3, args -> args[0] != 0 ? args[1] : args[2]);
final Syntax syntax = Syntax.builder().variable("x").operator(atLeast).function(choose).build();
final DoubleFormula price = Formula.parse("if(x >= 10, 0.9 x, x)", syntax).toDouble();

System.out.println(price.evaluate(5) + " " + price.evaluate(20));
```

```text
5.0 18.0
```

Both values are calculated before `if` chooses one, so `if(x, 1/x, 0)` still divides by zero for `x` = 0.

</details>

<details>
<summary>Allow only some functions and operators</summary>

`Syntax.emptyBuilder()` starts with nothing, so an expression can use only what was added. Everything else is
unknown when the expression is parsed. Multiplication without a sign, as in `2x`, stays on unless it is switched off.

```java
final Syntax syntax = Syntax.emptyBuilder()
        .builtinOperators("+", "-", "*", "/")
        .builtinFunctions("sqrt", "abs")
        .variable("x")
        .build();

System.out.println(Formula.parse("sqrt(x) * 2 - 1", syntax).toDouble().evaluate(9));
try {
    Formula.parse("sin(x)^2", syntax);
} catch (final SyntaxException e) {
    System.out.println(e.kind() + ": " + e.getMessage());
}
```

```text
5.0
UNKNOWN_NAME: Unknown function or variable 'sin' at pos 0 in expression 'sin(x)^2'
```

</details>

<details>
<summary>Leave out a built-in name</summary>

`without` removes built-in functions, constants and operators by name, for example to use the name for a variable.

```java
final Syntax syntax = Syntax.builder().without("re", "im").variables("re", "im").build();

System.out.println(Formula.parse("sqrt(re^2 + im^2)", syntax).toDouble().evaluate(3, 4));
```

```text
5.0
```

</details>

<details>
<summary>Add a constant</summary>

```java
final Syntax syntax = Syntax.builder()
        .variable("m")
        .constant(new ConstantDef("c", 299792458, context -> new BigDecimal(299792458)))
        .build();

System.out.println(Formula.parse("m c^2", syntax).toDecimal().evaluate(new BigDecimal("0.001")));
```

```text
89875517873681.764
```

</details>

### Looking inside

<details>
<summary>List the tokens</summary>

```java
for (final Token token : Formula.parse("-2x", "x").tokens()) {
    System.out.println(token.position() + " " + token.getClass().getSimpleName() + " " + token.text());
}
```

```text
0 OperatorToken -
1 NumberToken 2
2 OperatorToken *
2 VariableToken x
3 EndToken end of expression
```

</details>

<details>
<summary>Walk the syntax tree</summary>

`Node` is a sealed interface, so the compiler checks that the `switch` covers every kind of node.

```java
static String lisp(final Node node) {
    return switch (node) {
        case Node.LiteralNode literal -> literal.text();
        case Node.VariableNode variable -> variable.name();
        case Node.ConstantNode constant -> constant.label();
        case Node.ApplyNode(Applicable target, List<Node> children) -> children.stream()
                .map(child -> lisp(child))
                .collect(Collectors.joining(" ", "(" + target.label() + " ", ")"));
    };
}

public static void main(final String[] args) {
    System.out.println(lisp(Formula.parse("2 sin(x) - 3^4", "x").root()));
}
```

```text
(- (* 2 (sin x)) (^ 3 4))
```

</details>

<details>
<summary>Print the postfix program</summary>

```java
Formula.parse("(1 + x) * 3", "x").program().instructions().forEach(System.out::println);
```

```text
push 1
load x
apply +/2
push 3
apply */2
```

</details>

<details>
<summary>Watch the stack</summary>

```java
final Formula formula = Formula.parse("1 + 2 * 3");

new DoubleStackEvaluator(formula.program()).trace(new double[0],
        (instruction, stack) -> System.out.println(stack + " after " + instruction));
```

```text
[1.0] after push 1
[1.0, 2.0] after push 2
[1.0, 2.0, 3.0] after push 3
[1.0, 6.0] after apply */2
[7.0] after apply +/2
```

</details>

<details>
<summary>Compare the parsers and evaluators</summary>

```java
final Syntax syntax = Syntax.standard();
final Node expected = Formula.parse("2^3^2 - 1", syntax).root();

for (final Parser parser : List.of(new PrattParser(), new ShuntingYardParser(), new RecursiveDescentParser())) {
    final Formula formula = Formula.parse("2^3^2 - 1", syntax, parser);
    System.out.println(parser.getClass().getSimpleName()
            + " same tree: " + formula.root().equals(expected)
            + ", stack: " + formula.toDouble(Strategy.STACK).evaluate()
            + ", tree: " + formula.toDouble(Strategy.TREE).evaluate());
}
```

```text
PrattParser same tree: true, stack: 511.0, tree: 511.0
ShuntingYardParser same tree: true, stack: 511.0, tree: 511.0
RecursiveDescentParser same tree: true, stack: 511.0, tree: 511.0
```

</details>

### Small projects

<details>
<summary>Solve an equation with Newton's method</summary>

[Newton's method](https://en.wikipedia.org/wiki/Newton%27s_method) about doubles the number of correct digits in each
step. This solves `x^3 = 2x + 5`, Newton's own example.

```java
final DecimalFormula next = Formula.parse("x - (x^3 - 2x - 5) / (3x^2 - 2)", "x").toDecimal(new MathContext(40));

BigDecimal x = BigDecimal.TWO;
for (int step = 1; step <= 6; step++) {
    x = next.evaluate(x);
    System.out.println(x);
}
```

```text
2.1
2.094568121104185218165627782724844167409
2.094551481698199302883823703544265865481
2.094551481542326591496064847153713995469
2.094551481542326591482386540579302963857
2.094551481542326591482386540579302963857
```

</details>

<details>
<summary>Sum over an index</summary>

A function gets its arguments as numbers, so it can not calculate one of them again for every index. Parse the term
once and loop in Java. This is the sum of `x^i` for `i` from 1 to 10:

```java
final DoubleFormula term = Formula.parse("x^i", "x", "i").toDouble();
final double x = 2;

System.out.println(IntStream.rangeClosed(1, 10).mapToDouble(i -> term.evaluate(x, i)).sum());
```

```text
2046.0
```

A product works the same way with `reduce(1, (a, b) -> a * b)` instead of `sum()`.

</details>

<details>
<summary>Integrate a function</summary>

The trapezoidal rule for the area under a curve:

```java
final DoubleFormula curve = Formula.parse("sin(x)", "x").toDouble();
final int steps = 1000;
final double width = Math.PI / steps;

double area = (curve.evaluate(0) + curve.evaluate(Math.PI)) / 2;
for (int i = 1; i < steps; i++) {
    area += curve.evaluate(i * width);
}
System.out.printf(Locale.ROOT, "%.4f%n", area * width);
```

```text
2.0000
```

</details>

<details>
<summary>Plot a function as text</summary>

```java
final DoubleFormula wave = Formula.parse("10 + 10 sin(x)", "x").toDouble();

for (int i = 0; i <= 12; i++) {
    System.out.println("|" + " ".repeat((int) Math.round(wave.evaluate(i * Math.PI / 6))) + "*");
}
```

```text
|          *
|               *
|                   *
|                    *
|                   *
|               *
|          *
|     *
| *
|*
| *
|     *
|          *
```

</details>

## How it works

```mermaid
flowchart LR
    text([text]) --> lexer[Lexer] -->|tokens| parser["Parser<br>Pratt, shunting-yard<br>or recursive descent"]
    parser -->|syntax tree| program[Program]
    parser -->|syntax tree| walk[Tree walk]
    program -->|postfix form| stack[Stack machine]
    stack --> result([double, BigDecimal, Complex or DecimalComplex])
    walk --> result
```

Numbers stay text until the evaluation. That is why `0.1` is exactly 0.1 in `BigDecimal` mode.

### Reading the text

The [`Lexer`](src/main/java/net/objecthunter/exp4j/syntax/Lexer.java) does the
[lexical analysis](https://en.wikipedia.org/wiki/Lexical_analysis). It takes the longest name or symbol it knows
([maximal munch](https://en.wikipedia.org/wiki/Maximal_munch)), tells signs from subtractions, adds missing
multiplication signs and checks the brackets.

### Parsing

A parser turns the tokens into an [abstract syntax tree](https://en.wikipedia.org/wiki/Abstract_syntax_tree). All three
build the same tree.

| Algorithm | Idea | Nesting limit |
|---|---|---|
| [Pratt parser](https://en.wikipedia.org/wiki/Operator-precedence_parser#Pratt_parsing) ([code](src/main/java/net/objecthunter/exp4j/syntax/PrattParser.java)), default | One recursive method that compares precedences | 100 |
| [Shunting-yard](https://en.wikipedia.org/wiki/Shunting_yard_algorithm) ([code](src/main/java/net/objecthunter/exp4j/syntax/ShuntingYardParser.java)) | [Dijkstra](https://en.wikipedia.org/wiki/Edsger_W._Dijkstra)'s two stacks, no recursion | none |
| [Recursive descent](https://en.wikipedia.org/wiki/Recursive_descent_parser) ([code](src/main/java/net/objecthunter/exp4j/syntax/RecursiveDescentParser.java)) | One rule of the [grammar](https://en.wikipedia.org/wiki/Formal_grammar) per precedence level | 240 divided by the number of precedences, at most 100: 60 with the built-in operators |

<details>
<summary>Shunting-yard by hand: <code>1 + 2 * 3</code></summary>

| Token | Operands | Waiting operators | Why |
|---|---|---|---|
| `1` | `1` | | Numbers go to the operands |
| `+` | `1` | `+` | Its right operand is not known yet |
| `2` | `1` `2` | `+` | |
| `*` | `1` `2` | `+` `*` | `*` binds tighter, so `+` keeps waiting |
| `3` | `1` `2` `3` | `+` `*` | |
| end | `1` `(2*3)` | `+` | The last operator is applied first |
| end | `(1+(2*3))` | | Done |

</details>

<details>
<summary>Other algorithms that are not included</summary>

[Parsing expression grammars](https://en.wikipedia.org/wiki/Parsing_expression_grammar) and
[LR parsers](https://en.wikipedia.org/wiki/LR_parser) can handle whole programming languages. For expressions, they need
a generator or tables without giving anything back.

</details>

### Evaluation

| Algorithm | Idea |
|---|---|
| [Stack machine](https://en.wikipedia.org/wiki/Stack_machine) ([code](src/main/java/net/objecthunter/exp4j/eval/DoubleStackEvaluator.java)), default | Runs the [postfix form](https://en.wikipedia.org/wiki/Reverse_Polish_notation). Fast, and has no size limit |
| [Tree walk](https://en.wikipedia.org/wiki/Tree_traversal) ([code](src/main/java/net/objecthunter/exp4j/eval/DoubleTreeEvaluator.java)) | Evaluates the children, then the node. Simple, but limited to 1000 levels |

### Arbitrary-precision functions

The JDK has `sqrt` and whole-number powers for `BigDecimal`, but no `sin`, `exp` or `log`. The code is in
[`Approximation`](src/main/java/net/objecthunter/exp4j/decimal/Approximation.java),
[`Powers`](src/main/java/net/objecthunter/exp4j/decimal/Powers.java) and
[`DecimalConstants`](src/main/java/net/objecthunter/exp4j/decimal/DecimalConstants.java).

| Function | Algorithm |
|---|---|
| π | [Chudnovsky series](https://en.wikipedia.org/wiki/Chudnovsky_algorithm) with [binary splitting](https://en.wikipedia.org/wiki/Binary_splitting) |
| ln 2, ln 10 | [Machin-like formulas](https://en.wikipedia.org/wiki/Machin-like_formula) for logarithms |
| `exp` | [Taylor series](https://en.wikipedia.org/wiki/Taylor_series) after making the argument small |
| `log` | [Halley's method](https://en.wikipedia.org/wiki/Halley%27s_method), or the series of [artanh](https://en.wikipedia.org/wiki/Inverse_hyperbolic_functions) near 1 |
| `sin`, `cos`, `tan` | Taylor series, with [triple-angle identities](https://en.wikipedia.org/wiki/List_of_trigonometric_identities) to make the angle small |
| `asin`, `acos`, `atan` | Series of `atan` after halving the angle |
| `sqrt`, `cbrt` | [Integer roots](https://en.wikipedia.org/wiki/Integer_square_root); [Newton's method](https://en.wikipedia.org/wiki/Newton%27s_method) for `cbrt` |
| `x^y` | [Repeated squaring](https://en.wikipedia.org/wiki/Exponentiation_by_squaring) for whole `y`, otherwise `exp(y log(x))` |

The functions for complex numbers in
[`DecimalComplexMath`](src/main/java/net/objecthunter/exp4j/complex/DecimalComplexMath.java) are built from these
real ones, for example `exp(x + yi) = exp(x) (cos(y) + i sin(y))`. They are calculated with extra digits and
rounded once. Where two terms nearly cancel, as in `ln|z|` for `|z|` close to 1, the sum is taken exactly.

<details>
<summary>How the last digit is made right</summary>

Results are calculated with [guard digits](https://en.wikipedia.org/wiki/Guard_digit). If the error could still change the
rounded result, the calculation is repeated with twice the digits. How many digits are enough can not be known in advance,
which is called the
[table-maker's dilemma](https://en.wikipedia.org/wiki/Rounding#Table-maker's_dilemma). Each function is within one
[unit in the last place](https://en.wikipedia.org/wiki/Unit_in_the_last_place).

</details>

<details>
<summary>Alternatives worth trying as an exercise</summary>

- π with the [Gauss–Legendre algorithm](https://en.wikipedia.org/wiki/Gauss%E2%80%93Legendre_algorithm), which doubles the
  number of digits in each step
- `log` with the [arithmetic–geometric mean](https://en.wikipedia.org/wiki/Arithmetic%E2%80%93geometric_mean), which wins
  at very high precision
- `sin` and `cos` with [CORDIC](https://en.wikipedia.org/wiki/CORDIC), which needs only additions and shifts

</details>

## Coming from 0.4

The old classes still work, in `double` precision, on top of the new code, but they are deprecated. Their Javadoc
names the replacement of each class and method. [CHANGELOG.md](CHANGELOG.md) lists the differences.

| 0.4 | Now |
|---|---|
| `new ExpressionBuilder(text).variables("x").build()` | `Formula.parse(text, "x").toDouble()` |
| `.function(…)`, `.operator(…)`, `.implicitMultiplication(…)` | the same methods of `Syntax.builder()`, then `Formula.parse(text, syntax)` |
| `expression.setVariable("x", 2).evaluate()` | `formula.evaluate(2)` or `formula.evaluate(Map.of("x", 2d))` |
| `expression.validate()` | `Formula.parse` throws a `SyntaxException` with a kind and a position |
| `expression.evaluateAsync(executor)` | `executor.submit(() -> formula.evaluate(2))` |
| `new Function("max", 2) {…}` | `FunctionDef.of("max", 2, args -> …)` |
| `new Operator("%", 1, true, precedence) {…}` | `OperatorDef.builder()` with a `Fixity` for the place of the operator |
| `Functions.getBuiltinFunction("sin")` | `Syntax.standard().function("sin")` |
| `Operators.getBuiltinOperator('+', 2)` | `Syntax.standard().trailingOperator("+")` |

In the new API `i`, `re`, `im`, `arg` and `conj` are built-in names. `Syntax.builder().without(…)` leaves them out.

<details>
<summary>Variables and validation</summary>

Before:

```java
final Expression expression = new ExpressionBuilder("3 * sin(y) - 2 / (x - 2)")
        .variables("x", "y")
        .build()
        .setVariable("x", 2.3);

System.out.println(expression.validate().getErrors());
System.out.println(expression.setVariable("y", 3.14).evaluate());
```

```text
[The variable 'y' has not been set]
-6.66188870791721
```

An `Expression` can be changed, so do not share it between threads.

Now:

```java
final DoubleFormula formula = Formula.parse("3 * sin(y) - 2 / (x - 2)", "x", "y").toDouble();

try {
    formula.evaluate(Map.of("x", 2.3));
} catch (final IllegalArgumentException e) {
    System.out.println(e.getMessage());
}
System.out.println(formula.evaluate(2.3, 3.14));

try {
    Formula.parse("3 * sin(y) - 2 / (x - 2", "x", "y");
} catch (final SyntaxException e) {
    System.out.println(e.kind() + " at " + e.position() + ": " + e.getMessage());
}
```

```text
No value has been set for variable 'y'
-6.66188870791721
MISMATCHED_BRACKETS at 17: Mismatched parentheses: '(' is never closed, opened at position 17
```

A `DoubleFormula` can not be changed, so it can be shared between threads.

</details>

<details>
<summary>Custom functions and operators</summary>

Before:

```java
final Function max = new Function("max", 2) {
    @Override
    public double apply(final double... args) {
        return Math.max(args[0], args[1]);
    }
};
final Operator percent = new Operator("%", 1, true, Operator.PRECEDENCE_POWER + 1) {
    @Override
    public double apply(final double... args) {
        return args[0] / 100;
    }
};

System.out.println(new ExpressionBuilder("max(20, 30) * 50%").function(max).operator(percent).build().evaluate());
```

```text
15.0
```

A `Function` can also take a varying number of arguments: `new Function("sum", 1, Function.UNLIMITED)`.

Now:

```java
final FunctionDef max = FunctionDef.of("max", 2, args -> Math.max(args[0], args[1]));
final OperatorDef percent = OperatorDef.builder()
        .symbol("%")
        .fixity(Fixity.POSTFIX)
        .precedence(OperatorDef.PRECEDENCE_POWER + 1)
        .doubleBody(args -> args[0] / 100)
        .build();
final Syntax syntax = Syntax.builder().function(max).operator(percent).build();

System.out.println(Formula.parse("max(20, 30) * 50%", syntax).toDouble().evaluate());
```

```text
15.0
```

A varying number of arguments is `FunctionDef.builder().name("sum").arity(1, FunctionDef.UNLIMITED)`.

</details>

## Building

`mvn verify` builds and tests the jar. JUnit is used for the tests only. `mvn verify -Prelease` also signs the files.

<details>
<summary>Releasing a new version</summary>

[`release.sh`](release.sh) sets the next version, then tests, signs and publishes the files to Maven Central. Then it
creates and pushes the tag `exp4j-<version>` and publishes a GitHub release with the same signed jar and the changelog
section as its text. It runs on your machine and needs:

- the GPG key, uploaded to a public keyserver
- a user token from the [Central Portal](https://central.sonatype.com/usertoken) in `~/.m2/settings.xml`, as a server
  with the id `central`
- the [GitHub CLI](https://cli.github.com); the script starts the login if needed

Steps:

1. List the changes under `## Unreleased` in [CHANGELOG.md](CHANGELOG.md). The script turns that heading into the
   version, so add it again for the next release.
2. Commit and push.
3. Run `./release.sh`. It publishes without asking again, and a version on Maven Central can't be changed or deleted.

| Command | Raises | After 1.2.3 comes |
|---|---|---|
| `./release.sh` | the last number | 1.2.4 |
| `./release.sh --minor` | the middle number | 1.3.0 |
| `./release.sh --major` | the first number | 2.0.0 |

The script writes the new version to `pom.xml`, to this file and to the heading in the changelog, and commits and
pushes that as `Release <version>`.

If the script stops after that commit, run it again without an option: it continues with the version in `pom.xml`,
skips Maven Central if the files are already there, and finishes the tag and the GitHub release. Push the commit first
if the script could not. If it stops before the commit and leaves changed files, undo them with
`git checkout HEAD -- pom.xml README.md CHANGELOG.md` and start again. To only upload and validate, run
`mvn clean deploy -Prelease`.

</details>

## License

[Apache License 2.0](LICENSE)
