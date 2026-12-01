import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Parser descendente que construye el AST a partir de los tokens. */
final class Parser {
    private static final Set<String> PALABRAS_RESERVADAS = Set.of(
        "base", "tabla", "clave", "obligatorio", "unico", "referencia", "foranea",
        "entero", "decimal", "texto", "booleano", "fecha"
    );

    private final List<Token> tokens;
    private int actual;

    Parser(String fuente) {
        tokens = new Lexer(fuente).tokenizar();
    }

    Esquema analizar() {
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
        List<RestriccionTabla> restricciones = new ArrayList<>();
        while (!comprobar(TipoToken.LLAVE_DERECHA) && !comprobar(TipoToken.FIN)) {
            if (esRestriccionTabla()) {
                restricciones.add(analizarRestriccionTabla());
            } else {
                columnas.add(analizarColumna());
            }
        }

        consumir(TipoToken.LLAVE_DERECHA, "Falta '}' al final de la tabla.");
        return new Tabla(nombre, columnas, restricciones, inicio.ubicacion());
    }

    private boolean esRestriccionTabla() {
        if (!comprobar(TipoToken.PALABRA)) {
            return false;
        }
        String palabra = mirar().texto();
        boolean esRestriccion = palabra.equals("clave")
            || palabra.equals("unico") || palabra.equals("foranea");
        return esRestriccion
            && tokens.get(actual + 1).tipo() == TipoToken.PARENTESIS_IZQUIERDO;
    }

    private RestriccionTabla analizarRestriccionTabla() {
        Token palabra = avanzar();
        List<String> columnas = consumirListaIdentificadores();
        if (palabra.texto().equals("clave")) {
            consumir(TipoToken.PUNTO_Y_COMA,
                "Falta ';' despues de la clave primaria compuesta.");
            return new ClaveCompuesta(columnas, palabra.ubicacion());
        }
        if (palabra.texto().equals("unico")) {
            consumir(TipoToken.PUNTO_Y_COMA,
                "Falta ';' despues de la restriccion unica compuesta.");
            return new UnicidadCompuesta(columnas, palabra.ubicacion());
        }

        consumirPalabra("referencia", "Se esperaba 'referencia' despues de 'foranea'.");
        Token tablaDestino = consumirIdentificador("Falta la tabla de referencia.");
        List<String> columnasDestino = consumirListaIdentificadores();
        consumir(TipoToken.PUNTO_Y_COMA,
            "Falta ';' despues de la referencia compuesta.");
        return new ReferenciaCompuesta(
            columnas, tablaDestino.texto(), columnasDestino, palabra.ubicacion());
    }

    private List<String> consumirListaIdentificadores() {
        consumir(TipoToken.PARENTESIS_IZQUIERDO, "Se esperaba '(' antes de las columnas.");
        List<String> columnas = new ArrayList<>();
        columnas.add(consumirIdentificador("Falta un nombre de columna.").texto());
        while (comprobar(TipoToken.COMA)) {
            avanzar();
            columnas.add(consumirIdentificador(
                "Falta un nombre de columna despues de ','.").texto());
        }
        consumir(TipoToken.PARENTESIS_DERECHO, "Se esperaba ')' despues de las columnas.");
        return columnas;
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
