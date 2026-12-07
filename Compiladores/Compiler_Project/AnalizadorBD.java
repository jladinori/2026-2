
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Punto de entrada, salida por consola y pruebas integradas del proyecto. */
public class AnalizadorBD {
    private AnalizadorBD() {
    }

    public static void main(String[] args) {
        if (args.length == 0) {
            System.exit(ejecutarPruebas());
        }
        OpcionesEjecucion opciones = leerOpciones(args);
        if (opciones == null) {
            System.err.println("Uso: ejecutar.cmd archivo.schema "
                + "[--graficar [salida.svg]] [--sql [salida.sql]]");
            System.exit(2);
        }

        Path archivo = opciones.archivo();
        if (!Files.isRegularFile(archivo)) {
            System.err.println("No existe el archivo: " + archivo);
            System.exit(2);
        }

        try {
            Resultado resultado = analizar(Files.readString(archivo));
            if (resultado.esquema() == null) {
                System.out.println("No se pudo construir el AST por un error de entrada.");
                imprimirErrores(resultado.errores());
                System.exit(1);
            }

            if (opciones.archivoSvg() != null) {
                try {
                    GeneradorDiagrama.generar(resultado, opciones.archivoSvg());
                    System.out.println("Diagrama Graphviz generado: "
                        + opciones.archivoSvg().toAbsolutePath());
                } catch (IOException error) {
                    System.err.println("No se pudo generar el diagrama: "
                        + error.getMessage());
                    System.exit(2);
                }
            }

            if (opciones.archivoSql() != null) {
                if (!resultado.errores().isEmpty()) {
                    System.err.println("No se genero SQL porque el esquema tiene "
                        + resultado.errores().size() + " error(es).");
                    imprimirErrores(resultado.errores());
                    System.exit(1);
                }
                Files.writeString(opciones.archivoSql(), GeneradorSQL.generar(
                    resultado.esquema()), java.nio.charset.StandardCharsets.UTF_8);
                System.out.println("SQL PostgreSQL generado: "
                    + opciones.archivoSql().toAbsolutePath());
            }

            if (resultado.errores().isEmpty()) {
                System.out.println("Base valida: " + resultado.esquema().nombre());
            } else {
                System.out.println("Base invalida: " + resultado.esquema().nombre());
                System.out.println("El AST se muestra con marcas [ERROR] en las lineas afectadas.");
            }

            imprimirArbol(resultado.esquema(), resultado.errores(), resultado.relaciones());
            System.out.println("Tablas: " + resultado.esquema().tablas().size());
            System.out.println("Columnas: " + contarColumnas(resultado.esquema()));
            imprimirAdvertencias(resultado.advertencias());

            if (resultado.errores().isEmpty()) {
                System.exit(0);
            }

            System.out.println("Errores semanticos encontrados: " + resultado.errores().size());
            imprimirErrores(resultado.errores());
            System.exit(1);
        } catch (IOException error) {
            System.err.println("No se pudo leer el archivo: " + error.getMessage());
            System.exit(2);
        }
    }

    private static OpcionesEjecucion leerOpciones(String[] args) {
        if (args.length == 0) {
            return null;
        }
        Path archivo = Path.of(args[0]);
        Path archivoSvg = null;
        Path archivoSql = null;
        for (int indice = 1; indice < args.length; indice++) {
            String opcion = args[indice];
            if (!opcion.equals("--graficar") && !opcion.equals("--sql")) {
                return null;
            }
            if (opcion.equals("--graficar")) {
                if (archivoSvg != null) {
                    return null;
                }
                archivoSvg = rutaSvgPredeterminada(archivo);
                if (indice + 1 < args.length && !args[indice + 1].startsWith("--")) {
                    archivoSvg = Path.of(args[++indice]);
                }
            } else {
                if (archivoSql != null) {
                    return null;
                }
                archivoSql = rutaSqlPredeterminada(archivo);
                if (indice + 1 < args.length && !args[indice + 1].startsWith("--")) {
                    archivoSql = Path.of(args[++indice]);
                }
            }
        }
        return new OpcionesEjecucion(archivo, archivoSvg, archivoSql);
    }

    private static Path rutaSvgPredeterminada(Path archivo) {
        return rutaConExtension(archivo, ".svg");
    }

    private static Path rutaSqlPredeterminada(Path archivo) {
        return rutaConExtension(archivo, ".sql");
    }

    private static Path rutaConExtension(Path archivo, String extensionNueva) {
        String nombre = archivo.getFileName().toString();
        int extension = nombre.lastIndexOf('.');
        if (extension > 0) {
            nombre = nombre.substring(0, extension);
        }
        return archivo.resolveSibling(nombre + extensionNueva);
    }

    static Resultado analizar(String fuente) {
        try {
            Esquema esquema = new Parser(fuente).analizar();
            return new AnalizadorSemantico(esquema).analizar();
        } catch (ErrorDeEntrada error) {
            return new Resultado(null, List.of(error.diagnostico()), List.of(), List.of());
        }
    }

    private static int contarColumnas(Esquema esquema) {
        int total = 0;
        for (Tabla tabla : esquema.tablas()) {
            total += tabla.columnas().size();
        }
        return total;
    }

    private static void imprimirErrores(List<Diagnostico> errores) {
        for (Diagnostico error : errores) {
            System.err.println("  " + error);
        }
    }

    /** Muestra el AST relacional y marca las lineas asociadas a errores. */
    private static void imprimirArbol(Esquema esquema, List<Diagnostico> errores,
            List<RelacionBD> relaciones) {
        Set<Integer> lineasConError = new HashSet<>();
        for (Diagnostico error : errores) {
            lineasConError.add(error.ubicacion().linea());
        }

        System.out.println("AST / esquema relacional:");
        System.out.println("Base " + esquema.nombre()
            + " (linea " + esquema.ubicacion().linea() + ")");

        for (Tabla tabla : esquema.tablas()) {
            imprimirMarca(lineasConError, tabla.ubicacion().linea());
            System.out.println("  Tabla " + tabla.nombre()
                + " (linea " + tabla.ubicacion().linea() + ")");

            for (Columna columna : tabla.columnas()) {
                StringBuilder descripcion = new StringBuilder("    ")
                    .append(columna.nombre()).append(": ").append(columna.tipo());
                boolean clavePrimariaSimple = false;
                boolean obligatoria = false;
                boolean unica = false;
                List<Referencia> referencias = new ArrayList<>();

                for (Restriccion restriccion : columna.restricciones()) {
                    if (restriccion instanceof ClavePrimaria) {
                        clavePrimariaSimple = true;
                    } else if (restriccion instanceof Obligatoria) {
                        obligatoria = true;
                    } else if (restriccion instanceof Unica) {
                        unica = true;
                    } else if (restriccion instanceof Referencia referencia) {
                        referencias.add(referencia);
                    }
                }

                boolean parteClaveCompuesta = tabla.restricciones().stream()
                    .filter(ClaveCompuesta.class::isInstance)
                    .map(ClaveCompuesta.class::cast)
                    .anyMatch(clave -> clave.columnas().contains(columna.nombre()));
                if (clavePrimariaSimple) {
                    descripcion.append(" [CLAVE PRIMARIA]");
                } else if (parteClaveCompuesta) {
                    descripcion.append(" [PARTE DE CLAVE PRIMARIA COMPUESTA]");
                }
                if (unica) {
                    descripcion.append(" [UNICO]");
                }
                for (Referencia referencia : referencias) {
                    descripcion.append(" [FK -> ").append(referencia.tabla()).append('.')
                        .append(referencia.columna()).append(']');
                }

                if (clavePrimariaSimple || parteClaveCompuesta || obligatoria) {
                    descripcion.append(" [OBLIGATORIO]");
                } else {
                    descripcion.append(" [OPCIONAL]");
                }

                if (lineasConError.contains(columna.ubicacion().linea())) {
                    descripcion.append(" [ERROR]");
                }
                descripcion.append(" (linea ").append(columna.ubicacion().linea()).append(')');
                System.out.println(descripcion);
            }

            for (RestriccionTabla restriccion : tabla.restricciones()) {
                String marcaError = lineasConError.contains(
                    restriccion.ubicacion().linea()) ? " [ERROR]" : "";
                String linea = " (linea " + restriccion.ubicacion().linea() + ")";
                if (restriccion instanceof ClaveCompuesta clave) {
                    System.out.println("    CLAVE PRIMARIA COMPUESTA "
                        + formatearColumnas(clave.columnas()) + marcaError + linea);
                } else if (restriccion instanceof UnicidadCompuesta unica) {
                    System.out.println("    UNICO COMPUESTO "
                        + formatearColumnas(unica.columnas()) + marcaError + linea);
                } else if (restriccion instanceof ReferenciaCompuesta referencia) {
                    System.out.println("    FK COMPUESTA "
                        + formatearColumnas(referencia.columnasOrigen()) + " -> "
                        + referencia.tablaDestino()
                        + formatearColumnas(referencia.columnasDestino())
                        + marcaError + linea);
                }
            }
        }

        if (!relaciones.isEmpty()) {
            imprimirRelaciones(esquema, relaciones);
        }
    }

    private static String formatearColumnas(List<String> columnas) {
        return "(" + String.join(", ", columnas) + ")";
    }

    private static void imprimirRelaciones(Esquema esquema, List<RelacionBD> relaciones) {
        System.out.println("Relaciones (cardinalidad deducida de las claves):");
        for (RelacionBD relacion : relaciones) {
            String detalle = relacion.tablaOrigen()
                + formatearColumnas(relacion.columnasOrigen()) + " -> "
                + relacion.tablaDestino()
                + formatearColumnas(relacion.columnasDestino());
            if (relacion.origenUnico()) {
                String obligatoriedad = relacion.origenObligatorio()
                    ? "FK obligatoria" : "FK opcional";
                System.out.println("  " + relacion.tablaDestino() + " <-> "
                    + relacion.tablaOrigen()
                    + " (1:1; maximo una fila relacionada por lado; "
                    + obligatoriedad + "): " + detalle);
            } else {
                String destinoPorOrigen = relacion.origenObligatorio()
                    ? "exactamente una" : "cero o una";
                System.out.println("  " + relacion.tablaDestino() + " -> "
                    + relacion.tablaOrigen()
                    + " (1:N; cada fila de origen referencia " + destinoPorOrigen
                    + " fila destino): " + detalle);
            }
        }
        imprimirRelacionesMuchosAMuchos(esquema, relaciones);
    }

    private static void imprimirRelacionesMuchosAMuchos(Esquema esquema,
            List<RelacionBD> relaciones) {
        for (Tabla tabla : esquema.tablas()) {
            List<RelacionBD> deTabla = relaciones.stream()
                .filter(relacion -> relacion.tablaOrigen().equals(tabla.nombre()))
                .toList();
            for (int i = 0; i < deTabla.size(); i++) {
                for (int j = i + 1; j < deTabla.size(); j++) {
                    RelacionBD primera = deTabla.get(i);
                    RelacionBD segunda = deTabla.get(j);
                    if (primera.tablaDestino().equals(segunda.tablaDestino())) {
                        continue;
                    }
                    Set<String> columnasLocales = new java.util.LinkedHashSet<>(
                        primera.columnasOrigen());
                    columnasLocales.addAll(segunda.columnasOrigen());
                    if (esClaveUnica(tabla, List.copyOf(columnasLocales))) {
                        System.out.println("  " + primera.tablaDestino() + " <-> "
                            + segunda.tablaDestino() + " (M:N) mediante " + tabla.nombre()
                            + " (par unico " + formatearColumnas(
                                List.copyOf(columnasLocales)) + ")");
                    }
                }
            }
        }
    }

    private static boolean esClaveUnica(Tabla tabla, List<String> buscadas) {
        for (Columna columna : tabla.columnas()) {
            List<String> nombre = List.of(columna.nombre());
            if (sonMismasColumnas(nombre, buscadas)
                    && columna.restricciones().stream().anyMatch(restriccion ->
                        restriccion instanceof ClavePrimaria || restriccion instanceof Unica)) {
                return true;
            }
        }
        for (RestriccionTabla restriccion : tabla.restricciones()) {
            if (restriccion instanceof ClaveCompuesta clave
                    && sonMismasColumnas(clave.columnas(), buscadas)) {
                return true;
            }
            if (restriccion instanceof UnicidadCompuesta unica
                    && sonMismasColumnas(unica.columnas(), buscadas)) {
                return true;
            }
        }
        return false;
    }

    private static boolean sonMismasColumnas(List<String> primeras, List<String> segundas) {
        return primeras.size() == segundas.size()
            && new HashSet<>(primeras).equals(new HashSet<>(segundas));
    }

    private static void imprimirAdvertencias(List<Diagnostico> advertencias) {
        if (advertencias.isEmpty()) {
            return;
        }
        System.out.println("Advertencias (no invalidan el esquema):");
        for (Diagnostico advertencia : advertencias) {
            System.out.println("  " + advertencia);
        }
    }

    private static void imprimirMarca(Set<Integer> lineasConError, int linea) {
        if (lineasConError.contains(linea)) {
            System.out.print("  [ERROR]");
        }
    }

    /** Ejecuta los casos validos e invalidos al llamar ejecutar.cmd sin argumentos. */
    private static int ejecutarPruebas() {
        List<CasoPrueba> casos = List.of(
            new CasoPrueba("base sin tablas", """
                base Vacia {
                }
                """, 1),
            new CasoPrueba("tabla sin columnas", """
                base Prueba {
                    tabla Persona {
                    }
                }
                """, 1),
            new CasoPrueba("clave y referencia compuestas", """
                base Compuesta {
                    tabla OrdenLinea {
                        orden_id: entero obligatorio;
                        linea: entero obligatorio;
                        descripcion: texto;
                        clave (orden_id, linea);
                    }
                    tabla Revision {
                        id: entero clave;
                        orden_id: entero obligatorio;
                        linea: entero obligatorio;
                        foranea (orden_id, linea) referencia OrdenLinea (linea, orden_id);
                    }
                }
                """, 0, 1, 0),
            new CasoPrueba("referencia compuesta a clave unica", """
                base UnicaCompuesta {
                    tabla Region {
                        id: entero clave;
                        pais: texto obligatorio;
                        codigo: entero obligatorio;
                        unico (pais, codigo);
                    }
                    tabla Sucursal {
                        id: entero clave;
                        pais_region: texto obligatorio;
                        codigo_region: entero obligatorio;
                        foranea (pais_region, codigo_region)
                            referencia Region (pais, codigo);
                    }
                }
                """, 0, 1, 0),
            new CasoPrueba("referencia compuesta a columnas no unicas", """
                base CompuestaInvalida {
                    tabla Padre {
                        id: entero clave;
                        codigo: entero;
                        version: entero;
                    }
                    tabla Hijo {
                        id: entero clave;
                        codigo_padre: entero;
                        version_padre: entero;
                        foranea (codigo_padre, version_padre)
                            referencia Padre (codigo, version);
                    }
                }
                """, 1),
            new CasoPrueba("tipos incompatibles en referencia compuesta", """
                base TiposCompuestos {
                    tabla Padre {
                        id_a: entero;
                        id_b: texto;
                        clave (id_a, id_b);
                    }
                    tabla Hijo {
                        id: entero clave;
                        padre_a: entero;
                        padre_b: entero;
                        foranea (padre_a, padre_b) referencia Padre (id_a, id_b);
                    }
                }
                """, 1, 0, 0),
            new CasoPrueba("ciclo entre tablas se advierte sin invalidar", """
                base Ciclo {
                    tabla A {
                        id: entero clave;
                        b_id: entero referencia B.id;
                    }
                    tabla B {
                        id: entero clave;
                        a_id: entero referencia A.id;
                    }
                }
                """, 0, 2, 1),
            new CasoPrueba("autorreferencia se advierte sin invalidar", """
                base Jerarquia {
                    tabla Empleado {
                        id: entero clave;
                        supervisor_id: entero referencia Empleado.id;
                    }
                }
                """, 0, 1, 1),
            new CasoPrueba("referencia a una tabla declarada despues", """
                base Tienda {
                    tabla Venta {
                        id: entero clave;
                        cliente_id: entero referencia Cliente.id;
                    }
                    tabla Cliente {
                        id: entero clave;
                        nombre: texto obligatorio;
                    }
                }
                """, 0),
            new CasoPrueba("tipo de columna desconocido", """
                base Prueba {
                    tabla Persona {
                        id: dinero clave;
                    }
                }
                """, 1),
            new CasoPrueba("tabla duplicada", """
                base Prueba {
                    tabla Persona { id: entero clave; }
                    tabla Persona { id: entero clave; }
                }
                """, 1),
            new CasoPrueba("columna duplicada", """
                base Prueba {
                    tabla Persona {
                        id: entero clave;
                        id: texto;
                    }
                }
                """, 1),
            new CasoPrueba("tabla referenciada inexistente", """
                base Prueba {
                    tabla Venta {
                        id: entero clave;
                        cliente_id: entero referencia Cliente.id;
                    }
                }
                """, 1),
            new CasoPrueba("columna referenciada inexistente", """
                base Prueba {
                    tabla Cliente { id: entero clave; }
                    tabla Venta {
                        id: entero clave;
                        cliente_id: entero referencia Cliente.codigo;
                    }
                }
                """, 1),
            new CasoPrueba("clave foranea con tipo incompatible", """
                base Prueba {
                    tabla Cliente { id: entero clave; }
                    tabla Venta {
                        id: entero clave;
                        cliente_id: texto referencia Cliente.id;
                    }
                }
                """, 1),
            new CasoPrueba("referencia a columna que no es clave", """
                base Prueba {
                    tabla Cliente {
                        id: entero clave;
                        nombre: texto;
                    }
                    tabla Venta {
                        id: entero clave;
                        cliente_nombre: texto referencia Cliente.nombre;
                    }
                }
                """, 1),
            new CasoPrueba("tabla sin clave primaria", """
                base Prueba {
                    tabla Persona { nombre: texto; }
                }
                """, 1),
            new CasoPrueba("continuar y reportar varios errores semanticos", """
                base TiendaConErrores {
                    tabla Cliente {
                        id: entero clave;
                        nombre: texto;
                        id: texto;
                        saldo: dinero;
                        codigo: entero clave;
                        pago_id: entero referencia Fantasma.id;
                        cliente_codigo: texto referencia Cliente.no_existe;
                        nombre_ref: texto referencia Cliente.nombre;
                        registro: texto referencia Cliente.id;
                    }
                    tabla Cliente { id: entero clave; }
                    tabla SinClave { nombre: texto; }
                }
                """, 9)
        );

        System.out.println("Ejecutando pruebas del analizador de bases de datos");
        int fallidas = 0;
        int pasadas = 0;
        for (CasoPrueba caso : casos) {
            Resultado resultado = analizar(caso.fuente());
            boolean erroresCorrectos = caso.erroresEsperados() == 0
                ? resultado.errores().isEmpty()
                : resultado.errores().size() >= caso.erroresEsperados();
            boolean relacionesCorrectas = caso.relacionesEsperadas() < 0
                || resultado.relaciones().size() == caso.relacionesEsperadas();
            boolean advertenciasCorrectas = caso.advertenciasEsperadas() < 0
                || resultado.advertencias().size() == caso.advertenciasEsperadas();
            boolean paso = erroresCorrectos && relacionesCorrectas && advertenciasCorrectas;
            if (paso) {
                pasadas++;
                if (caso.erroresEsperados() == 0) {
                    System.out.println("[PRUEBA PASO] Caso valido aceptado: " + caso.nombre());
                } else {
                    System.out.println("[PRUEBA PASO] Caso invalido rechazado: " + caso.nombre()
                        + " (" + resultado.errores().size() + " error(es))");
                    for (Diagnostico error : resultado.errores()) {
                        System.out.println("    " + error);
                    }
                }
            } else {
                fallidas++;
                System.out.println("[PRUEBA FALLO] " + caso.nombre());
                if (caso.erroresEsperados() == 0) {
                    System.out.println("    Se esperaba aceptar el esquema, pero se encontraron "
                        + resultado.errores().size() + " error(es).");
                } else {
                    System.out.println("    Se esperaban al menos " + caso.erroresEsperados()
                        + " errores y se encontraron " + resultado.errores().size() + ".");
                }
                imprimirErrores(resultado.errores());
            }
        }

        if (probarGeneradorSQL()) {
            pasadas++;
        } else {
            fallidas++;
        }

        int totalPruebas = casos.size() + 1;
        if (fallidas == 0) {
            System.out.println("Resultado: " + pasadas + "/" + totalPruebas
                + " pruebas pasaron. Los esquemas invalidos fueron rechazados.");
            return 0;
        }
        System.out.println("Resultado: " + fallidas + " prueba(s) fallaron.");
        return 1;
    }

    private static boolean probarGeneradorSQL() {
        String fuente = """
            base PruebaSQL {
                tabla Padre {
                    parte_a: entero;
                    parte_b: texto;
                    codigo: texto;
                    clave (parte_a, parte_b);
                    unico (codigo, parte_b);
                }
                tabla Hijo {
                    id: entero clave;
                    padre_a: entero obligatorio;
                    padre_b: texto obligatorio;
                    foranea (padre_a, padre_b) referencia Padre (parte_a, parte_b);
                }
            }
            """;
        Resultado resultado = analizar(fuente);
        if (!resultado.errores().isEmpty()) {
            System.out.println("[PRUEBA FALLO] Generacion de SQL: esquema de prueba invalido.");
            imprimirErrores(resultado.errores());
            return false;
        }

        String sql = GeneradorSQL.generar(resultado.esquema());
        List<String> fragmentosEsperados = List.of(
            "CREATE TABLE \"Padre\"",
            "\"parte_a\" INTEGER NOT NULL",
            "\"parte_b\" TEXT NOT NULL",
            "PRIMARY KEY (\"parte_a\", \"parte_b\")",
            "UNIQUE (\"codigo\", \"parte_b\")",
            "CREATE TABLE \"Hijo\"",
            "ADD CONSTRAINT \"fk_1\" FOREIGN KEY (\"padre_a\", \"padre_b\")",
            "REFERENCES \"Padre\" (\"parte_a\", \"parte_b\")",
            "BEGIN;",
            "COMMIT;"
        );
        for (String fragmento : fragmentosEsperados) {
            if (!sql.contains(fragmento)) {
                System.out.println("[PRUEBA FALLO] Generacion de SQL: falta "
                    + fragmento);
                return false;
            }
        }
        System.out.println("[PRUEBA PASO] Generacion SQL PostgreSQL: tipos, claves "
            + "y referencias compuestas.");
        return true;
    }

    private record CasoPrueba(String nombre, String fuente, int erroresEsperados,
            int relacionesEsperadas, int advertenciasEsperadas) {
        CasoPrueba(String nombre, String fuente, int erroresEsperados) {
            this(nombre, fuente, erroresEsperados, -1, -1);
        }
    }

    private record OpcionesEjecucion(Path archivo, Path archivoSvg, Path archivoSql) {
    }
}
