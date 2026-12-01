import java.util.ArrayList;
import java.util.List;

record Token(TipoToken tipo, String texto, Ubicacion ubicacion) {
}

enum TipoToken {
    PALABRA, LLAVE_IZQUIERDA, LLAVE_DERECHA, PARENTESIS_IZQUIERDO,
    PARENTESIS_DERECHO, COMA, DOS_PUNTOS, PUNTO_Y_COMA, PUNTO, FIN
}

final class ErrorDeEntrada extends RuntimeException {
    private final Diagnostico diagnostico;

    ErrorDeEntrada(Ubicacion ubicacion, String mensaje) {
        super(mensaje);
        diagnostico = new Diagnostico(ubicacion, mensaje);
    }

    Diagnostico diagnostico() {
        return diagnostico;
    }
}

/** Convierte los caracteres de entrada en tokens para el parser. */
final class Lexer {
    private final String fuente;
    private final List<Token> tokens = new ArrayList<>();
    private int indice;
    private int linea = 1;
    private int columna = 1;

    Lexer(String fuente) {
        this.fuente = fuente;
    }

    List<Token> tokenizar() {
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
            case '(' -> TipoToken.PARENTESIS_IZQUIERDO;
            case ')' -> TipoToken.PARENTESIS_DERECHO;
            case ',' -> TipoToken.COMA;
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
