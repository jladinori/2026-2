import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Analizador pequeno de esquemas relacionales.
 *
 * Uso:
 *   java AnalizadorBD.java tienda.schema
 *   java AnalizadorBD.java
 *
 * Sin dependencias externas: lexer, parser, AST y analisis semantico
 * estan juntos para que sea facil seguir el flujo del compilador.
 */
public class AnalizadorBD {
    private static final Set<String> PALABRAS_RESERVADAS = Set.of(
        "base", "tabla", "clave", "obligatorio", "unico", "referencia",
        "entero", "decimal", "texto", "booleano", "fecha"
    );

    private AnalizadorBD() {
    }

    public static void main(String[] args) {
        if (args.length == 0) {
            System.exit(ejecutarPruebas());
        }
        if (args.length != 1) {
            System.err.println("Uso: ejecutar.cmd [archivo.schema]");
            System.exit(2);
        }

        Path archivo = Path.of(args[0]);
        if (!Files.isRegularFile(archivo)) {
            System.err.println("No existe el archivo: " + archivo);
            System.exit(2);
        }

        try {
            String fuente = Files.readString(archivo);
            Resultado resultado = analizar(fuente);
            if (resultado.esquema() == null) {
                System.out.println("No se pudo construir el AST por un error de entrada.");
                imprimirErrores(resultado.errores());
                System.exit(1);
            }

            if (resultado.errores().isEmpty()) {
                System.out.println("Base valida: " + resultado.esquema().nombre());
            } else {
                System.out.println("Base invalida: " + resultado.esquema().nombre());
                System.out.println("El AST se muestra con marcas [ERROR] en las lineas afectadas.");
            }

            imprimirArbol(resultado.esquema(), resultado.errores());
            System.out.println("Tablas: " + resultado.esquema().tablas().size());
            System.out.println("Columnas: " + contarColumnas(resultado.esquema()));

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

    private static Resultado analizar(String fuente) {
        try {
            Esquema esquema = new Parser(fuente).analizar();
            return new AnalizadorSemantico(esquema).analizar();
        } catch (ErrorDeEntrada error) {
            return new Resultado(null, List.of(error.diagnostico()));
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

    /**
     * Imprime el AST como esquema relacional: tablas, columnas y referencias.
     * Las ubicaciones del AST permiten marcar las lineas asociadas a errores.
     */
    private static void imprimirArbol(Esquema esquema, List<Diagnostico> errores) {
        Set<Integer> lineasConError = new HashSet<>();
        for (Diagnostico error : errores) {
            lineasConError.add(error.ubicacion().linea());
        }

        System.out.println("AST / esquema relacional:");
        System.out.println("Base " + esquema.nombre()
            + " (linea " + esquema.ubicacion().linea() + ")");

        List<String> relaciones = new ArrayList<>();
        for (Tabla tabla : esquema.tablas()) {
            imprimirMarca(lineasConError, tabla.ubicacion().linea());
            System.out.println("  Tabla " + tabla.nombre()
                + " (linea " + tabla.ubicacion().linea() + ")");

            for (Columna columna : tabla.columnas()) {
                StringBuilder descripcion = new StringBuilder("    ")
                    .append(columna.nombre()).append(": ").append(columna.tipo());

                for (Restriccion restriccion : columna.restricciones()) {
                    if (restriccion instanceof ClavePrimaria) {
                        descripcion.append(" [CLAVE PRIMARIA]");
                    } else if (restriccion instanceof Obligatoria) {
                        descripcion.append(" [OBLIGATORIO]");
                    } else if (restriccion instanceof Unica) {
                        descripcion.append(" [UNICO]");
                    } else if (restriccion instanceof Referencia referencia) {
                        descripcion.append(" [FK -> ")
                            .append(referencia.tabla()).append('.')
                            .append(referencia.columna()).append(']');
                        relaciones.add(tabla.nombre() + "." + columna.nombre()
                            + " -> " + referencia.tabla() + "." + referencia.columna());
                    }
                }

                if (lineasConError.contains(columna.ubicacion().linea())) {
                    descripcion.append(" [ERROR]");
                }
                descripcion.append(" (linea ").append(columna.ubicacion().linea()).append(')');
                System.out.println(descripcion);
            }
        }

        if (!relaciones.isEmpty()) {
            System.out.println("Relaciones (clave foranea -> clave destino):");
            for (String relacion : relaciones) {
                System.out.println("  " + relacion);
            }
        }
    }

    private static void imprimirMarca(Set<Integer> lineasConError, int linea) {
        if (lineasConError.contains(linea)) {
            System.out.print("  [ERROR]");
        }
    }

    /**
     * Pruebas integradas: se ejecutan al llamar ejecutar.cmd sin argumentos.
     * Cubren un caso valido y reglas relacionales invalidas.
     */
    private static int ejecutarPruebas() {
        List<CasoPrueba> casos = List.of(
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
            boolean paso = caso.erroresEsperados() == 0
                ? resultado.errores().isEmpty()
                : resultado.errores().size() >= caso.erroresEsperados();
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

        if (fallidas == 0) {
            System.out.println("Resultado: " + pasadas + "/" + casos.size()
                + " pruebas pasaron. Los esquemas invalidos fueron rechazados.");
            return 0;
        }
        System.out.println("Resultado: " + fallidas + " prueba(s) fallaron.");
        return 1;
    }

    private record CasoPrueba(String nombre, String fuente, int erroresEsperados) {
    }

    /*
     * AST: cada registro representa una parte del esquema.
     * Es el equivalente conceptual a class_c, attr y method del laboratorio:
     * contiene los datos que el analizador semantico necesita consultar.
     */
    private record Ubicacion(int linea, int columna) {
        @Override
        public String toString() {
            return linea + ":" + columna;
        }
    }

    private record Diagnostico(Ubicacion ubicacion, String mensaje) {
        @Override
        public String toString() {
            return "linea " + ubicacion + ": " + mensaje;
        }
    }

    private record Esquema(String nombre, List<Tabla> tablas, Ubicacion ubicacion) {
        private Esquema {
            tablas = List.copyOf(tablas);
        }
    }

    private record Tabla(String nombre, List<Columna> columnas, Ubicacion ubicacion) {
        private Tabla {
            columnas = List.copyOf(columnas);
        }
    }

    private record Columna(String nombre, String tipo, List<Restriccion> restricciones,
            Ubicacion ubicacion) {
        private Columna {
            restricciones = List.copyOf(restricciones);
        }
    }

    private interface Restriccion {
        Ubicacion ubicacion();
    }

    private record ClavePrimaria(Ubicacion ubicacion) implements Restriccion {
    }

    private record Obligatoria(Ubicacion ubicacion) implements Restriccion {
    }

    private record Unica(Ubicacion ubicacion) implements Restriccion {
    }

    private record Referencia(String tabla, String columna,
            Ubicacion ubicacion) implements Restriccion {
    }

    /*
     * Estos son los tipos que acepta el lenguaje. Igual que TreeConstants
     * en el laboratorio, centralizan los nombres validos para compararlos.
     */
    private enum TipoDato {
        ENTERO("entero"),
        DECIMAL("decimal"),
        TEXTO("texto"),
        BOOLEANO("booleano"),
        FECHA("fecha");

        private final String nombre;

        TipoDato(String nombre) {
            this.nombre = nombre;
        }

        private static TipoDato desde(String nombre) {
            for (TipoDato tipo : values()) {
                if (tipo.nombre.equals(nombre)) {
                    return tipo;
                }
            }
            return null;
        }
    }

    private record Resultado(Esquema esquema, List<Diagnostico> errores) {
        private Resultado {
            errores = List.copyOf(errores);
        }
    }

    private record Token(TipoToken tipo, String texto, Ubicacion ubicacion) {
    }

    private enum TipoToken {
        PALABRA, LLAVE_IZQUIERDA, LLAVE_DERECHA, DOS_PUNTOS, PUNTO_Y_COMA, PUNTO, FIN
    }

    private static final class ErrorDeEntrada extends RuntimeException {
        private final Diagnostico diagnostico;

        private ErrorDeEntrada(Ubicacion ubicacion, String mensaje) {
            super(mensaje);
            diagnostico = new Diagnostico(ubicacion, mensaje);
        }

        private Diagnostico diagnostico() {
            return diagnostico;
        }
    }

    /**
     * Lexer: transforma caracteres del archivo en tokens, como hizo el lexer
     * del laboratorio antes de que el parser construyera el AST.
     */
    private static final class Lexer {
        private final String fuente;
        private final List<Token> tokens = new ArrayList<>();
        private int indice;
        private int linea = 1;
        private int columna = 1;

        private Lexer(String fuente) {
            this.fuente = fuente;
        }

        private List<Token> tokenizar() {
            while (!terminado()) {
                char actual = mirar();
                if (Character.isWhitespace(actual)) {
                    avanzar();
                } else if (actual == '/' && mirarSiguiente() == '/') {
                    saltarComentario();
                } else if (Character.isLetter(actual) || actual == '_') {
                    leerPalabra();
                } else {
                    leerPuntuacion();
                }
            }
            tokens.add(new Token(TipoToken.FIN, "", ubicacionActual()));
            return tokens;
        }

        private void leerPalabra() {
            Ubicacion inicio = ubicacionActual();
            int comienzo = indice;
            while (!terminado()
                    && (Character.isLetterOrDigit(mirar()) || mirar() == '_')) {
                avanzar();
            }
            tokens.add(new Token(TipoToken.PALABRA,
                fuente.substring(comienzo, indice), inicio));
        }

        private void leerPuntuacion() {
            Ubicacion ubicacion = ubicacionActual();
            char actual = avanzar();
            TipoToken tipo = switch (actual) {
                case '{' -> TipoToken.LLAVE_IZQUIERDA;
                case '}' -> TipoToken.LLAVE_DERECHA;
                case ':' -> TipoToken.DOS_PUNTOS;
                case ';' -> TipoToken.PUNTO_Y_COMA;
                case '.' -> TipoToken.PUNTO;
                default -> throw new ErrorDeEntrada(ubicacion,
                    "caracter no reconocido '" + actual + "'");
            };
            tokens.add(new Token(tipo, String.valueOf(actual), ubicacion));
        }

        private void saltarComentario() {
            while (!terminado() && mirar() != '\n') {
                avanzar();
            }
        }

        private char mirar() {
            return fuente.charAt(indice);
        }

        private char mirarSiguiente() {
            return indice + 1 < fuente.length() ? fuente.charAt(indice + 1) : '\0';
        }

        private char avanzar() {
            char actual = fuente.charAt(indice++);
            if (actual == '\n') {
                linea++;
                columna = 1;
            } else {
                columna++;
            }
            return actual;
        }

        private boolean terminado() {
            return indice >= fuente.length();
        }

        private Ubicacion ubicacionActual() {
            return new Ubicacion(linea, columna);
        }
    }

    /**
     * Parser descendente: comprueba la estructura y construye los nodos AST.
     */
    private static final class Parser {
        private final List<Token> tokens;
        private int actual;

        private Parser(String fuente) {
            tokens = new Lexer(fuente).tokenizar();
        }

        private Esquema analizar() {
            Token inicio = consumirPalabra("base", "El archivo debe comenzar con 'base'.");
            String nombre = consumirIdentificador("Falta el nombre de la base de datos.").texto();
            consumir(TipoToken.LLAVE_IZQUIERDA, "Se esperaba '{' despues del nombre de la base.");

            List<Tabla> tablas = new ArrayList<>();
            while (!comprobar(TipoToken.LLAVE_DERECHA) && !comprobar(TipoToken.FIN)) {
                tablas.add(analizarTabla());
            }

            consumir(TipoToken.LLAVE_DERECHA, "Falta '}' al final de la base.");
            consumir(TipoToken.FIN, "Hay contenido despues del cierre de la base.");
            return new Esquema(nombre, tablas, inicio.ubicacion());
        }

        private Tabla analizarTabla() {
            Token inicio = consumirPalabra("tabla", "Se esperaba la declaracion de una tabla.");
            String nombre = consumirIdentificador("Falta el nombre de la tabla.").texto();
            consumir(TipoToken.LLAVE_IZQUIERDA, "Se esperaba '{' despues del nombre de la tabla.");

            List<Columna> columnas = new ArrayList<>();
            while (!comprobar(TipoToken.LLAVE_DERECHA) && !comprobar(TipoToken.FIN)) {
                columnas.add(analizarColumna());
            }

            consumir(TipoToken.LLAVE_DERECHA, "Falta '}' al final de la tabla.");
            return new Tabla(nombre, columnas, inicio.ubicacion());
        }

        private Columna analizarColumna() {
            Token nombre = consumirIdentificador("Falta el nombre de la columna.");
            consumir(TipoToken.DOS_PUNTOS, "Se esperaba ':' despues del nombre de la columna.");
            Token tipo = consumir(TipoToken.PALABRA, "Falta el tipo de la columna.");
            List<Restriccion> restricciones = new ArrayList<>();

            while (!comprobar(TipoToken.PUNTO_Y_COMA) && !comprobar(TipoToken.FIN)) {
                Token palabra = consumir(TipoToken.PALABRA,
                    "Se esperaba una restriccion o ';' despues del tipo.");
                switch (palabra.texto()) {
                    case "clave" -> restricciones.add(new ClavePrimaria(palabra.ubicacion()));
                    case "obligatorio" -> restricciones.add(new Obligatoria(palabra.ubicacion()));
                    case "unico" -> restricciones.add(new Unica(palabra.ubicacion()));
                    case "referencia" -> {
                        Token tabla = consumirIdentificador("Falta la tabla de referencia.");
                        consumir(TipoToken.PUNTO, "Se esperaba '.' entre tabla y columna referenciadas.");
                        Token columna = consumirIdentificador("Falta la columna referenciada.");
                        restricciones.add(new Referencia(
                            tabla.texto(), columna.texto(), palabra.ubicacion()));
                    }
                    default -> throw error(palabra,
                        "Restriccion desconocida '" + palabra.texto() + "'.");
                }
            }

            consumir(TipoToken.PUNTO_Y_COMA, "Falta ';' al final de la columna.");
            return new Columna(nombre.texto(), tipo.texto(), restricciones, nombre.ubicacion());
        }

        private Token consumirIdentificador(String mensaje) {
            Token token = consumir(TipoToken.PALABRA, mensaje);
            if (PALABRAS_RESERVADAS.contains(token.texto())) {
                throw error(token, "La palabra '" + token.texto()
                    + "' esta reservada y no puede usarse como nombre.");
            }
            return token;
        }

        private Token consumirPalabra(String palabra, String mensaje) {
            if (comprobar(TipoToken.PALABRA) && mirar().texto().equals(palabra)) {
                return avanzar();
            }
            throw error(mirar(), mensaje);
        }

        private Token consumir(TipoToken tipo, String mensaje) {
            if (comprobar(tipo)) {
                return avanzar();
            }
            throw error(mirar(), mensaje);
        }

        private boolean comprobar(TipoToken tipo) {
            return mirar().tipo() == tipo;
        }

        private Token avanzar() {
            if (!comprobar(TipoToken.FIN)) {
                actual++;
            }
            return anterior();
        }

        private Token mirar() {
            return tokens.get(actual);
        }

        private Token anterior() {
            return tokens.get(actual - 1);
        }

        private ErrorDeEntrada error(Token token, String mensaje) {
            return new ErrorDeEntrada(token.ubicacion(), mensaje);
        }
    }

    /**
     * Analisis semantico: primero registra todas las tablas, luego comprueba
     * columnas y referencias. Esto permite referenciar tablas declaradas despues.
     */
    private static final class AnalizadorSemantico {
        private final Esquema esquema;
        private final List<Diagnostico> errores = new ArrayList<>();
        private final Map<String, Tabla> tablasPorNombre = new HashMap<>();
        private final Map<Tabla, Map<String, Columna>> columnasPorTabla = new HashMap<>();

        private AnalizadorSemantico(Esquema esquema) {
            this.esquema = esquema;
        }

        private Resultado analizar() {
            registrarTablas();
            registrarColumnas();
            comprobarTablas();
            return new Resultado(esquema, errores);
        }

        private void registrarTablas() {
            for (Tabla tabla : esquema.tablas()) {
                Tabla anterior = tablasPorNombre.putIfAbsent(tabla.nombre(), tabla);
                if (anterior != null) {
                    informar(tabla.ubicacion(),
                        "La tabla '" + tabla.nombre() + "' esta declarada mas de una vez.");
                }
            }
        }

        private void registrarColumnas() {
            for (Tabla tabla : esquema.tablas()) {
                Map<String, Columna> columnas = new HashMap<>();
                for (Columna columna : tabla.columnas()) {
                    Columna anterior = columnas.putIfAbsent(columna.nombre(), columna);
                    if (anterior != null) {
                        informar(columna.ubicacion(), "La columna '" + columna.nombre()
                            + "' esta repetida en la tabla '" + tabla.nombre() + "'.");
                    }
                }
                columnasPorTabla.put(tabla, columnas);
            }
        }

        private void comprobarTablas() {
            for (Tabla tabla : esquema.tablas()) {
                comprobarTabla(tabla);
            }
        }

        private void comprobarTabla(Tabla tabla) {
            int cantidadClavesPrimarias = 0;
            for (Columna columna : tabla.columnas()) {
                if (tieneClavePrimaria(columna)) {
                    cantidadClavesPrimarias++;
                }
                comprobarColumna(tabla, columna);
            }

            if (cantidadClavesPrimarias == 0) {
                informar(tabla.ubicacion(),
                    "La tabla '" + tabla.nombre() + "' no tiene clave primaria.");
            } else if (cantidadClavesPrimarias > 1) {
                informar(tabla.ubicacion(),
                    "La tabla '" + tabla.nombre()
                        + "' tiene mas de una columna marcada como clave primaria."
                        + " Este proyecto admite una clave primaria de una sola columna.");
            }
        }

        private void comprobarColumna(Tabla tabla, Columna columna) {
            if (TipoDato.desde(columna.tipo()) == null) {
                informar(columna.ubicacion(), "El tipo '" + columna.tipo()
                    + "' de la columna '" + columna.nombre() + "' no esta soportado.");
            }

            Set<Class<?>> restriccionesVistas = new HashSet<>();
            for (Restriccion restriccion : columna.restricciones()) {
                if (!(restriccion instanceof Referencia)
                        && !restriccionesVistas.add(restriccion.getClass())) {
                    informar(restriccion.ubicacion(), "La restriccion '"
                        + nombreRestriccion(restriccion) + "' esta repetida en la columna '"
                        + columna.nombre() + "'.");
                }
                if (restriccion instanceof Referencia referencia) {
                    comprobarReferencia(tabla, columna, referencia);
                }
            }
        }

        private void comprobarReferencia(Tabla tablaOrigen, Columna columnaOrigen,
                Referencia referencia) {
            Tabla tablaDestino = tablasPorNombre.get(referencia.tabla());
            if (tablaDestino == null) {
                informar(referencia.ubicacion(), "La referencia apunta a una tabla inexistente: '"
                    + referencia.tabla() + "'.");
                return;
            }

            Map<String, Columna> columnasDestino = columnasPorTabla.get(tablaDestino);
            Columna columnaDestino = columnasDestino.get(referencia.columna());
            if (columnaDestino == null) {
                informar(referencia.ubicacion(), "La columna '" + referencia.columna()
                    + "' no existe en la tabla referenciada '" + referencia.tabla() + "'.");
                return;
            }

            if (!tieneClavePrimaria(columnaDestino) && !tieneRestriccion(columnaDestino, Unica.class)) {
                informar(referencia.ubicacion(), "La columna referenciada '"
                    + referencia.tabla() + "." + referencia.columna()
                    + "' debe ser clave primaria o unica.");
            }

            TipoDato tipoOrigen = TipoDato.desde(columnaOrigen.tipo());
            TipoDato tipoDestino = TipoDato.desde(columnaDestino.tipo());
            if (tipoOrigen != null && tipoDestino != null && tipoOrigen != tipoDestino) {
                informar(referencia.ubicacion(), "La columna '" + tablaOrigen.nombre() + "."
                    + columnaOrigen.nombre() + "' es de tipo " + tipoOrigen.nombre
                    + ", pero referencia a tipo " + tipoDestino.nombre + ".");
            }
        }

        private boolean tieneClavePrimaria(Columna columna) {
            return tieneRestriccion(columna, ClavePrimaria.class);
        }

        private boolean tieneRestriccion(Columna columna, Class<?> tipoRestriccion) {
            for (Restriccion restriccion : columna.restricciones()) {
                if (tipoRestriccion.isInstance(restriccion)) {
                    return true;
                }
            }
            return false;
        }

        private String nombreRestriccion(Restriccion restriccion) {
            if (restriccion instanceof ClavePrimaria) return "clave";
            if (restriccion instanceof Obligatoria) return "obligatorio";
            return "unico";
        }

        private void informar(Ubicacion ubicacion, String mensaje) {
            errores.add(new Diagnostico(ubicacion, mensaje));
        }
    }
}
