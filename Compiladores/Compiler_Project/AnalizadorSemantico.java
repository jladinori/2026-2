import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Registra primero las declaraciones y despues valida claves y referencias.
 * La separacion en dos pasadas permite referencias a tablas posteriores.
 */
final class AnalizadorSemantico {
    private final Esquema esquema;
    private final List<Diagnostico> errores = new ArrayList<>();
    private final Map<String, Tabla> tablasPorNombre = new HashMap<>();
    private final Map<Tabla, Map<String, Columna>> columnasPorTabla = new HashMap<>();

    AnalizadorSemantico(Esquema esquema) {
        this.esquema = esquema;
    }

    Resultado analizar() {
        if (esquema.tablas().isEmpty()) {
            informar(esquema.ubicacion(), "La base '" + esquema.nombre()
                + "' debe contener al menos una tabla.");
        }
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
        if (tabla.columnas().isEmpty()) {
            informar(tabla.ubicacion(), "La tabla '" + tabla.nombre()
                + "' debe contener al menos una columna.");
            return;
        }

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

        if (!tieneClavePrimaria(columnaDestino)
                && !tieneRestriccion(columnaDestino, Unica.class)) {
            informar(referencia.ubicacion(), "La columna referenciada '"
                + referencia.tabla() + "." + referencia.columna()
                + "' debe ser clave primaria o unica.");
        }

        TipoDato tipoOrigen = TipoDato.desde(columnaOrigen.tipo());
        TipoDato tipoDestino = TipoDato.desde(columnaDestino.tipo());
        if (tipoOrigen != null && tipoDestino != null && tipoOrigen != tipoDestino) {
            informar(referencia.ubicacion(), "La columna '" + tablaOrigen.nombre() + "."
                + columnaOrigen.nombre() + "' es de tipo " + tipoOrigen.nombre()
                + ", pero referencia a tipo " + tipoDestino.nombre() + ".");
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
