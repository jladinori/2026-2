import java.util.ArrayList;
import java.util.List;

/** Traduce los esquemas validos del proyecto a DDL compatible con PostgreSQL. */
final class GeneradorSQL {
    private GeneradorSQL() {
    }

    static String generar(Esquema esquema) {
        StringBuilder sql = new StringBuilder();
        sql.append("-- Esquema generado por el analizador educativo.\n")
            .append("-- Dialecto: PostgreSQL. Revisar antes de ejecutar en produccion.\n\n")
            .append("BEGIN;\n\n");

        for (Tabla tabla : esquema.tablas()) {
            appendCrearTabla(sql, tabla);
        }

        int numeroRestriccion = 1;
        for (Tabla tabla : esquema.tablas()) {
            for (Columna columna : tabla.columnas()) {
                for (Restriccion restriccion : columna.restricciones()) {
                    if (restriccion instanceof Referencia referencia) {
                        appendClaveForanea(sql, tabla.nombre(),
                            List.of(columna.nombre()), referencia.tabla(),
                            List.of(referencia.columna()), numeroRestriccion++);
                    }
                }
            }
            for (RestriccionTabla restriccion : tabla.restricciones()) {
                if (restriccion instanceof ReferenciaCompuesta referencia) {
                    appendClaveForanea(sql, tabla.nombre(), referencia.columnasOrigen(),
                        referencia.tablaDestino(), referencia.columnasDestino(),
                        numeroRestriccion++);
                }
            }
        }

        sql.append("COMMIT;\n");
        return sql.toString();
    }

    private static void appendCrearTabla(StringBuilder sql, Tabla tabla) {
        List<String> definiciones = new ArrayList<>();
        for (Columna columna : tabla.columnas()) {
            StringBuilder definicion = new StringBuilder("    ")
                .append(identificador(columna.nombre())).append(' ')
                .append(tipoPostgres(columna.tipo()));
            boolean clavePrimaria = columna.restricciones().stream()
                .anyMatch(ClavePrimaria.class::isInstance);
            boolean parteClaveCompuesta = tabla.restricciones().stream()
                .filter(ClaveCompuesta.class::isInstance)
                .map(ClaveCompuesta.class::cast)
                .anyMatch(clave -> clave.columnas().contains(columna.nombre()));
            boolean obligatoria = clavePrimaria || parteClaveCompuesta
                || columna.restricciones().stream()
                    .anyMatch(Obligatoria.class::isInstance);
            if (obligatoria) {
                definicion.append(" NOT NULL");
            }
            if (columna.restricciones().stream().anyMatch(Unica.class::isInstance)) {
                definicion.append(" UNIQUE");
            }
            definiciones.add(definicion.toString());
        }

        List<String> columnasClave = new ArrayList<>();
        for (Columna columna : tabla.columnas()) {
            if (columna.restricciones().stream().anyMatch(ClavePrimaria.class::isInstance)) {
                columnasClave.add(columna.nombre());
            }
        }
        for (RestriccionTabla restriccion : tabla.restricciones()) {
            if (restriccion instanceof ClaveCompuesta clave) {
                columnasClave.addAll(clave.columnas());
            } else if (restriccion instanceof UnicidadCompuesta unica) {
                definiciones.add("    UNIQUE (" + listaIdentificadores(unica.columnas()) + ")");
            }
        }
        definiciones.add("    PRIMARY KEY (" + listaIdentificadores(columnasClave) + ")");

        sql.append("CREATE TABLE ").append(identificador(tabla.nombre())).append(" (\n")
            .append(String.join(",\n", definiciones)).append("\n);\n\n");
    }

    private static void appendClaveForanea(StringBuilder sql, String tablaOrigen,
            List<String> columnasOrigen, String tablaDestino,
            List<String> columnasDestino, int numeroRestriccion) {
        sql.append("ALTER TABLE ").append(identificador(tablaOrigen))
            .append("\n    ADD CONSTRAINT ")
            .append(identificador("fk_" + numeroRestriccion))
            .append(" FOREIGN KEY (").append(listaIdentificadores(columnasOrigen))
            .append(") REFERENCES ").append(identificador(tablaDestino))
            .append(" (").append(listaIdentificadores(columnasDestino))
            .append(");\n\n");
    }

    private static String tipoPostgres(String tipo) {
        return switch (tipo) {
            case "entero" -> "INTEGER";
            case "decimal" -> "NUMERIC";
            case "texto" -> "TEXT";
            case "booleano" -> "BOOLEAN";
            case "fecha" -> "DATE";
            default -> throw new IllegalArgumentException(
                "Tipo sin traduccion SQL: " + tipo);
        };
    }

    private static String listaIdentificadores(List<String> nombres) {
        return nombres.stream()
            .map(GeneradorSQL::identificador)
            .reduce((primero, segundo) -> primero + ", " + segundo)
            .orElseThrow(() -> new IllegalArgumentException(
                "No se puede generar una restriccion sin columnas."));
    }

    private static String identificador(String nombre) {
        return "\"" + nombre.replace("\"", "\"\"") + "\"";
    }
}
