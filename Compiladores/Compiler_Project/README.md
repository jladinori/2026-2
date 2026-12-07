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

Para analizar y generar un diagrama SVG de cualquier archivo `.schema` que use este lenguaje:

```powershell
.\ejecutar.cmd tienda.schema --graficar
```

El SVG se guarda junto al esquema, por ejemplo `tienda.svg`. Puedes elegir otra ruta:

```powershell
.\ejecutar.cmd tienda.schema --graficar .\tienda-diagrama.svg
```

La opcion tambien genera el diagrama si hay errores semanticos. Las referencias incorrectas aparecen rojas y discontinuas con el motivo al lado; un recuadro enumera todos los errores con linea y columna. Si el archivo tiene errores de sintaxis y no se puede construir el AST, no se puede graficar.

Para traducir un esquema valido a un archivo SQL compatible con PostgreSQL:

```powershell
.\ejecutar.cmd tienda.schema --sql
```

Esto crea `tienda.sql` junto al archivo `.schema`. Tambien puedes dar una ruta de salida:

```powershell
.\ejecutar.cmd tienda.schema --sql .\tienda-generada.sql
```

Se puede generar el diagrama y el SQL en una misma ejecucion:

```powershell
.\ejecutar.cmd tienda.schema --graficar --sql
```

El exportador solo escribe SQL si el esquema pasa el analisis semantico; no ejecuta el script ni crea una base de datos. El SQL incluye `CREATE TABLE`, tipos PostgreSQL, nulabilidad, claves primarias y unicas, y las claves foraneas. Revisa el archivo generado y ejecutalo en PostgreSQL (por ejemplo, con `psql -d nombre_base -f tienda.sql`) despues de tener PostgreSQL instalado y una base destino creada.

Para probar una base incorrecta:

```powershell
.\ejecutar.cmd referencia_invalida.schema
```

Para comparar reglas permitidas con errores intencionales y funciones que aun no se implementan:

```powershell
.\ejecutar.cmd ejemplo_reglas.schema
```

## Interfaz de ventana

Abre la interfaz con:

```powershell
.\interfaz.cmd
```

La lista de la izquierda incluye los ejemplos `.schema` del proyecto y los esquemas guardados en `esquemas`. Al seleccionar un esquema, se carga en el editor, se analiza y se abre su diagrama SVG en el navegador externo. El editor grande permite pegar un esquema nuevo; escribe un nombre y pulsa **Guardar en mis esquemas**. Los diagramas creados desde la interfaz se guardan en `diagramas`. Pulsa **Exportar a SQL** para guardar el DDL PostgreSQL de un esquema valido en la carpeta `sql`. **Analizar y abrir diagrama** vuelve a procesar lo que haya en el editor.

El boton pequeno **?**, en la esquina superior derecha de la ventana, abre una guia con la sintaxis del lenguaje, tipos, restricciones, reglas verificadas y funciones que todavia no se implementan.

## Graphviz

El programa usa Graphviz para convertir el esquema en SVG. Graphviz es una herramienta externa y debe estar instalada y disponible como `dot` en el `PATH`.

Instala Graphviz primero:

- Windows: `winget install --id Graphviz.Graphviz -e` (o usa el instalador oficial). Luego abre una terminal nueva.
- Ubuntu: `sudo apt update` y `sudo apt install graphviz`.

Comprueba la instalacion:

```text
dot -V
```

El archivo de salida SVG se puede abrir en el navegador o desde VS Code. No hace falta escribir ni modificar archivos `.dot` a mano.

El programa imprime el AST/esquema relacional. Cada columna se marca como `[OBLIGATORIO]` o `[OPCIONAL]`; las columnas sin la palabra `obligatorio` son opcionales por defecto. Las columnas de una clave primaria compuesta tambien son obligatorias. El analizador clasifica las relaciones como uno-a-uno, uno-a-muchos o muchos-a-muchos, y muestra advertencias de ciclos entre tablas sin invalidar el esquema. Si una regla semantica falla, muestra el esquema con `[ERROR]` en las lineas afectadas y despues lista los diagnosticos con linea y columna.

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

`Cliente.id` identifica al cliente; `Pedido.cliente_id` guarda a que cliente pertenece el pedido. Esto representa una relacion uno-a-muchos: un cliente puede tener varios pedidos. Una FK local que tambien es unica representa una relacion uno-a-uno. Una tabla intermedia con dos FKs y una clave unica sobre ambas representa una relacion muchos-a-muchos. Una columna sin `obligatorio`, como `telefono: texto;`, se mostrara como `[OPCIONAL]`.

El AST organiza las declaraciones por inclusion (`Base` contiene `Tabla`; cada `Tabla` contiene `Columna`). Las claves foraneas agregan enlaces entre nodos de distintas tablas, por lo que el esquema relacional completo se entiende mejor como un grafo. Si ese grafo contiene ciclos, el programa avisa; no los rechaza automaticamente porque pueden ser validos. La revision es del esquema, no de las filas: el programa no puede saber si los valores concretos de los datos forman ciclos.

El ejemplo `tienda.schema` demuestra las funciones nuevas: `DetallePedido` tiene una clave primaria compuesta y conecta `Pedido` con `Producto` como muchos-a-muchos; `DevolucionDetalle` usa una FK compuesta; `PerfilCliente` muestra uno-a-uno; y `Cliente` junto con `Pedido` demuestra un ciclo permitido que se reporta como advertencia.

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

Palabras del lenguaje: `base`, `tabla`, tipos `entero`, `decimal`, `texto`, `booleano`, `fecha`, y restricciones `clave`, `obligatorio`, `unico`, `referencia`, `foranea`.

Las claves compuestas se declaran a nivel de tabla. Las columnas se declaran primero y luego se agrupan:

```text
tabla DetallePedido {
    pedido_id: entero obligatorio;
    producto_id: entero obligatorio;
    clave (pedido_id, producto_id);
}
```

Para una clave alternativa compuesta se usa `unico (columna_a, columna_b);`. Para referenciar una clave compuesta se usa `foranea (local_a, local_b) referencia TablaDestino (destino_a, destino_b);`. El numero de columnas debe coincidir; cada par debe tener tipos iguales; y las columnas destino deben corresponder a una clave primaria o unica.

Reglas implementadas: una base debe contener al menos una tabla y cada tabla al menos una columna; tipos permitidos (`entero`, `decimal`, `texto`, `booleano`, `fecha`); nombres unicos para tablas y columnas; una clave primaria simple o compuesta por tabla; y referencias simples o compuestas a una tabla y clave existentes, con tipos compatibles. Tambien se detectan repeticiones de las restricciones de columna `clave`, `obligatorio` y `unico`, y mas de una clave primaria por tabla. La ausencia de `obligatorio` significa que la columna acepta un valor nulo; las columnas de la clave primaria son obligatorias por definicion. Se permiten referencias a tablas declaradas mas adelante.

La cardinalidad se infiere de las restricciones: una FK no unica es uno-a-muchos; una FK unica es uno-a-uno; y una tabla con dos FKs cuya combinacion sea clave unica se presenta como tabla intermedia muchos-a-muchos. Los ciclos de referencias se reportan como advertencias y no invalidan el esquema.

Esto no incluye todas las reglas posibles de bases de datos: el proyecto no valida valores de filas, longitudes o rangos de tipos, valores por defecto ni acciones al borrar/actualizar (`ON DELETE`/`ON UPDATE`). Aunque puede generar DDL para PostgreSQL, no ejecuta el SQL ni crea una base de datos. Por eso valida un subconjunto educativo de reglas de esquemas relacionales y no reemplaza un gestor de bases de datos.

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
- `InterfazBD.java`: ventana para pegar, guardar y seleccionar esquemas; abre los diagramas en el navegador externo.
- `Lexer.java`: convierte el texto en tokens.
- `Parser.java`: valida la estructura y construye el AST.
- `ModeloBD.java`: nodos del AST, tipos y diagnosticos.
- `AnalizadorSemantico.java`: valida tablas, columnas, claves simples y compuestas, referencias, cardinalidades y ciclos.
- `ejecutar.cmd`: compila esos archivos y ejecuta el analizador; no hay que escribir classpath ni nombre de clase.
- `interfaz.cmd`: compila y abre la interfaz grafica.
- `GeneradorDiagrama.java`: construye el diagrama de tablas y relaciones y pide a Graphviz que lo guarde en SVG.
- `GeneradorSQL.java`: traduce el AST validado a instrucciones DDL para PostgreSQL.
- `tienda.schema`: ejemplo valido que demuestra claves compuestas, cardinalidades y una advertencia de ciclo.
- `referencia_invalida.schema`: ejemplo grande de relaciones validas e invalidas; concentra errores de claves foraneas.
- `ejemplo_reglas.schema`: guia comentada con construcciones permitidas, errores intencionales y funciones aun no implementadas.
- `errores_multiples.schema`: ejemplo mas grande con varios errores independientes.
- `README.md`: instrucciones y mapa de conceptos del laboratorio.
- `Informe_SemantiDB.tex`: informe academico del proyecto, su diseno, implementacion, validacion y limites.
