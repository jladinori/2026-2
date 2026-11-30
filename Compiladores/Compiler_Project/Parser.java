import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Parser descendente que construye el AST a partir de los tokens. */
final class Parser {
    private static final Set<String> PALABRAS_RESERVADAS = Set.of(
        "base", "tabla", "clave", "obligatorio", "unico", "referencia",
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
