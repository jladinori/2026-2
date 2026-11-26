# Compiladores

Lab 1 - 15 % - Aprox. 1 de octubre
Lab 2 - 15 % - Aprox. 29 de octubre
Lab 3 - 15 % - Aprox. 24 de noviembre
Quices, Ejercicios y Tareas 30%: Sobre los quices, se realizará socialización de la respuesta utilizando una ruleta, la persona llamada debe tener el procedimiento o razonamiento a la mano para poder explicarlo a sus compañeros(a)s. De no tenerlo a la mano, la nota del quiz es 0.0.
Proyecto Final 25% - Aprox. 9 de diciembre


## Preguntas

./lexer ../cool/examples/hello.cl
que problema hay con recursion a izauierda, como solucionar elproblema de tracking y que consuma todo los caracteres

## Intro

sudo usermod -a -G vboxsf compilers

setxkmbmap es

Intérprete vs. Compilador
Tanto el intérprete como el compilador son traductores de código, pero difieren en su estrategia de ejecución:

Compilador: Traduce todo el programa fuente (escrito en un lenguaje de alto nivel como C++ o Rust) a código máquina o binario de una sola vez antes de ejecutarlo. Genera un archivo ejecutable independiente (.exe, .out).

Ventaja: Ejecución muy rápida.

Desventaja: El proceso de compilación inicial toma tiempo.

Intérprete: Lee, analiza y ejecuta el código fuente instrucción por instrucción en tiempo de ejecución (como en Python o JavaScript). No genera un archivo ejecutable previo.

Ventaja: Flujo de trabajo rápido y facilidad para depurar.

Desventaja: Ejecución más lenta comparada con código compilado.

## COOL

COOL (*Classroom Object-Oriented Language*) es un lenguaje pequeño creado para
aprender cómo funcionan los lenguajes orientados a objetos y los compiladores.
Su idea principal es organizar el programa en **clases**, que sirven como
plantillas para crear objetos.

### Estructura mínima de un programa

Todo programa necesita una clase `Main` con un método `main`. Las instrucciones
terminan en punto y coma (`;`), y los bloques de código se escriben entre
llaves:

```cool
class Main {
    main(): Object {
        (new IO).out_string("Hola, COOL!\n")
    };
};
```

En este ejemplo:

- `class Main` declara la clase principal.
- `main(): Object` declara un método llamado `main` que devuelve un objeto de
  tipo `Object`.
- `new IO` crea un objeto de la clase `IO`.
- `out_string(...)` imprime un texto.
- `\n` representa un salto de línea.

### Clases y objetos

Una clase puede tener **atributos** (datos) y **métodos** (acciones):

´´´cool
class Persona {
    nombre: String <- "Sin nombre";
    edad: Int <- 0;

    presentarse(): String {
        nombre.concat(" tiene ").concat(i2a(edad)).concat(" años.")
    };
};
´´´

`nombre` y `edad` son atributos. La expresión `<-` asigna un valor. Si un
atributo no se inicializa, recibe el valor por defecto de su tipo: `0` para
`Int`, `false` para `Bool` y `void` para los tipos de objetos.

Para crear y usar un objeto se utiliza `new` y el operador punto:

```cool
let p: Persona <- new Persona in
    p.presentarse()
```

### Herencia

Una clase puede reutilizar y extender otra clase mediante `inherits`:

```cool
class Estudiante inherits Persona {
    universidad: String <- "Sin universidad";
};
```

`Estudiante` hereda los atributos y métodos de `Persona`. También puede
redefinir un método, siempre conservando la misma cantidad y los mismos tipos
de parámetros.

### Tipos básicos

COOL tiene tres tipos básicos:

- `Int`: números enteros, por ejemplo `10` o `-3`.
- `Bool`: valores `true` y `false`.
- `String`: texto entre comillas, por ejemplo `"Hola"`.

También existen tipos importantes de objetos:

- `Object`: es el tipo más general; todas las clases heredan de él.
- `IO`: permite leer y escribir en la consola.
- `SELF_TYPE`: representa el tipo de la clase del objeto actual.

Los operadores aritméticos son `+`, `-`, `*` y `/`. Las comparaciones son
`<`, `<=` y `=`. Para negar un booleano se usa `not` y para cambiar el signo
de un entero se usa `~`.

### Expresiones de control

Las expresiones `if` siempre deben incluir `then` y `else`, y producen un
valor:

```cool
if 18 <= edad then
    "Mayor de edad"
else
    "Menor de edad"
fi
```

Un ciclo `while` repite una acción mientras la condición sea verdadera:

```cool
while contador < 5 loop
    contador <- contador + 1
pool
```

`let` crea variables locales. Se pueden declarar varias separándolas por
comas:

```cool
let a: Int <- 3, b: Int <- 4 in
    a + b
```

`case` permite elegir una acción según el tipo de una expresión:

```cool
case valor of
    n: Int => n + 1;
    texto: String => texto.length();
esac
```

### Métodos y parámetros

Un método tiene esta forma:

```cool
sumar(a: Int, b: Int): Int {
    a + b
};
```

La última expresión del cuerpo es el valor que devuelve el método; no se usa
la palabra `return`. Los parámetros se pasan por valor y dentro de un método
se puede acceder a los atributos de la clase directamente.

Para llamar un método sobre un objeto se usa un **dispatch**:

```cool
objeto.metodo(argumento)
```

También se puede llamar un método de la clase padre con dispatch estático:

```cool
objeto@Persona.presentarse()
```

### Entrada y salida

La clase `IO` incluye métodos para trabajar con la consola:

- `out_string(texto)` imprime un `String`.
- `out_int(numero)` imprime un `Int`.
- `in_string()` lee una línea y devuelve un `String`.
- `in_int()` lee un entero y devuelve un `Int`.

Para convertir entre números y texto se usan los métodos de `A2I`, por
ejemplo `a2i("42")` convierte un `String` a `Int`, e `i2a(42)` hace la
conversión inversa.

### Comentarios y reglas importantes

Los comentarios de una línea empiezan con `--`. Los comentarios de varias
líneas se escriben entre `(*` y `*)`:

```cool
-- Este comentario ocupa una línea.
(*
   Este comentario puede ocupar
   varias líneas.
*)
```

Algunas reglas que conviene recordar:

1. COOL distingue mayúsculas y minúsculas: `Main` y `main` son nombres
   diferentes.
2. Una variable debe declararse con su tipo antes de usarse.
3. No se puede asignar un valor de un tipo incompatible a una variable.
4. `void` significa que un objeto no apunta a ninguna instancia. No se debe
   llamar un método sobre `void`; para comprobarlo se usa `isvoid`.
5. Los atributos y métodos son parte de los objetos, por lo que el acceso y la
   herencia se revisan durante el análisis semántico del compilador.

En resumen, un programa COOL combina clases, objetos, herencia, métodos y
expresiones de control. Aunque el lenguaje es pequeño, contiene las ideas
fundamentales de muchos lenguajes modernos orientados a objetos.
