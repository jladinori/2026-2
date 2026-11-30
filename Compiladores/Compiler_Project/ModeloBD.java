import java.util.List;

record Ubicacion(int linea, int columna) {
    @Override
    public String toString() {
        return linea + ":" + columna;
    }
}

record Diagnostico(Ubicacion ubicacion, String mensaje) {
    @Override
    public String toString() {
        return "linea " + ubicacion + ": " + mensaje;
    }
}

record Esquema(String nombre, List<Tabla> tablas, Ubicacion ubicacion) {
    Esquema {
        tablas = List.copyOf(tablas);
    }
}

record Tabla(String nombre, List<Columna> columnas, Ubicacion ubicacion) {
    Tabla {
        columnas = List.copyOf(columnas);
    }
}

record Columna(String nombre, String tipo, List<Restriccion> restricciones,
        Ubicacion ubicacion) {
    Columna {
        restricciones = List.copyOf(restricciones);
    }
}

interface Restriccion {
    Ubicacion ubicacion();
}

record ClavePrimaria(Ubicacion ubicacion) implements Restriccion {
}

record Obligatoria(Ubicacion ubicacion) implements Restriccion {
}

record Unica(Ubicacion ubicacion) implements Restriccion {
}

record Referencia(String tabla, String columna, Ubicacion ubicacion)
        implements Restriccion {
}

/** Tipos de columna admitidos por el lenguaje del proyecto. */
enum TipoDato {
    ENTERO("entero"),
    DECIMAL("decimal"),
    TEXTO("texto"),
    BOOLEANO("booleano"),
    FECHA("fecha");

    private final String nombre;

    TipoDato(String nombre) {
        this.nombre = nombre;
    }

    String nombre() {
        return nombre;
    }

    static TipoDato desde(String nombre) {
        for (TipoDato tipo : values()) {
            if (tipo.nombre.equals(nombre)) {
                return tipo;
            }
        }
        return null;
    }
}

record Resultado(Esquema esquema, List<Diagnostico> errores) {
    Resultado {
        errores = List.copyOf(errores);
    }
}
