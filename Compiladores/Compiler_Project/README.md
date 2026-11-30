# Analizador semantico de esquemas de bases de datos

Proyecto pequeno para practicar analisis semantico con una descripcion sencilla de un esquema relacional. No usa Maven ni librerias externas.

## Requisito

Java 17 o posterior. Comprueba que Java esta disponible en la terminal:

```powershell
java -version
```

## Ejecutar

Abre la terminal de VS Code en esta carpeta y escribe:

```powershell
.\ejecutar.cmd
```

Sin argumentos, ejecuta casos integrados validos e invalidos.

Para analizar un archivo:

```powershell
.\ejecutar.cmd tienda.schema
```

Para probar una base incorrecta:

```powershell
.\ejecutar.cmd referencia_invalida.schema
```

Para comparar reglas permitidas con errores intencionales y funciones que aun no se implementan:

```powershell
.\ejecutar.cmd ejemplo_reglas.schema
```

El programa imprime el AST/esquema relacional. Cada columna se marca como `[OBLIGATORIO]` o `[OPCIONAL]`; las columnas sin la palabra `obligatorio` son opcionales por defecto. Una clave primaria siempre se muestra como obligatoria, aunque no se escriba esa restriccion. Cada tabla muestra sus claves foraneas como `FK -> Tabla.columna`; al final tambien enumera todas las relaciones. Si una regla semantica falla, muestra el esquema con `[ERROR]` en las lineas afectadas y despues lista todos los diagnosticos con linea y columna.

## Como se representan las relaciones

Las tablas no comparten fisicamente una columna. La tabla relacionada guarda su propia clave primaria y la otra tabla guarda una clave foranea con valores que apuntan a esa clave:

```text
tabla Cliente {
    id: entero clave;
}

tabla Pedido {
    id: entero clave;
    cliente_id: entero obligatorio referencia Cliente.id;
}
```

`Cliente.id` identifica al cliente; `Pedido.cliente_id` guarda a que cliente pertenece el pedido. Esto representa una relacion uno-a-muchos: un cliente puede tener varios pedidos. En la salida del AST se muestra `cliente_id: entero [OBLIGATORIO] [FK -> Cliente.id]`, y en la lista de relaciones se muestra `Pedido.cliente_id -> Cliente.id`. Una columna sin `obligatorio`, como `telefono: texto;`, se mostrara como `[OPCIONAL]`.

El AST organiza las declaraciones por inclusion (`Base` contiene `Tabla`; cada `Tabla` contiene `Columna`). Las claves foraneas agregan enlaces entre nodos de distintas tablas, por lo que el esquema relacional completo se entiende mejor como un grafo. Una tabla de detalle con una referencia a `Pedido.id` y otra a `Producto.id` representa el patron habitual para relacionar pedidos y productos.

Para ver como el analizador sigue despues de detectar problemas y reporta varios errores de una vez:

```powershell
.\ejecutar.cmd errores_multiples.schema
```

El programa devuelve codigo 0 cuando el esquema es valido, 1 si encuentra errores o no puede construir el AST y 2 si no puede abrir el archivo o se invoca incorrectamente.

## Lenguaje del esquema

```text
base Tienda {
    tabla Cliente {
        id: entero clave;
        nombre: texto obligatorio;
        correo: texto unico;
    }

    tabla Venta {
        id: entero clave;
        cliente_id: entero referencia Cliente.id;
    }
}
```

Palabras del lenguaje: `base`, `tabla`, tipos `entero`, `decimal`, `texto`, `booleano`, `fecha`, y restricciones `clave`, `obligatorio`, `unico`, `referencia`.

Reglas implementadas: una base debe contener al menos una tabla y cada tabla al menos una columna; tipos permitidos (`entero`, `decimal`, `texto`, `booleano`, `fecha`); nombres unicos para tablas y columnas; exactamente una columna de clave primaria por tabla; y referencias a una tabla y columna existentes, cuyo destino debe ser clave primaria o unica y tener el mismo tipo. Tambien se detectan restricciones repetidas. La ausencia de `obligatorio` significa que la columna acepta un valor nulo; la clave primaria es obligatoria por definicion. Se permiten referencias a tablas declaradas mas adelante.

Esto no incluye todas las reglas posibles de bases de datos: el proyecto no valida los valores de filas, claves compuestas, longitudes o rangos de tipos, valores por defecto, acciones al borrar/actualizar (`ON DELETE`/`ON UPDATE`), ni genera o ejecuta SQL. Por eso valida un subconjunto educativo de reglas de esquemas relacionales, no reemplaza un gestor de bases de datos.

## Como conecta con el laboratorio

| Laboratorio Cool | Este proyecto |
|---|---|
| Lexer y tokens | `Lexer`: convierte caracteres en palabras, llaves, `:` y `;` |
| Parser y construccion del AST | `Parser`: reconoce `base`, `tabla`, columnas y restricciones |
| `class_c` | Nodo `Tabla` |
| `attr` | Nodo `Columna` |
| `TreeConstants` | Enum `TipoDato`, que centraliza los tipos permitidos |
| `ClassTable` | `AnalizadorSemantico`, con mapas de tablas/columnas y comprobaciones |
| Busqueda de clases y herencia | Busqueda de la tabla y columna destino de una referencia |
| `semantError` | Lista de `Diagnostico` con linea y columna |

El analizador semantico hace dos pasadas principales: primero registra todas las tablas y columnas en mapas; despues comprueba claves y referencias. Por eso puede resolver una referencia aunque la tabla destino aparezca mas adelante.

## Archivos

- `AnalizadorBD.java`: punto de entrada, impresion del AST y pruebas integradas.
- `Lexer.java`: convierte el texto en tokens.
- `Parser.java`: valida la estructura y construye el AST.
- `ModeloBD.java`: nodos del AST, tipos y diagnosticos.
- `AnalizadorSemantico.java`: valida tablas, columnas, claves y referencias.
- `ejecutar.cmd`: compila esos archivos y ejecuta el analizador; no hay que escribir classpath ni nombre de clase.
- `tienda.schema`: ejemplo valido.
- `referencia_invalida.schema`: ejemplo grande de relaciones validas e invalidas; concentra errores de claves foraneas.
- `ejemplo_reglas.schema`: guia comentada con construcciones permitidas, errores intencionales y funciones aun no implementadas.
- `errores_multiples.schema`: ejemplo mas grande con varios errores independientes.
- `README.md`: instrucciones y mapa de conceptos del laboratorio.
