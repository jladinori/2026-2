import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Registra primero las declaraciones y despues valida claves y referencias.
 * La separacion en pasadas permite referencias a tablas posteriores.
 */
final class AnalizadorSemantico {
    private final Esquema esquema;
    private final List<Diagnostico> errores = new ArrayList<>();
    private final List<Diagnostico> advertencias = new ArrayList<>();
    private final List<RelacionBD> relaciones = new ArrayList<>();
    private final Map<String, Tabla> tablasPorNombre = new LinkedHashMap<>();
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
        comprobarCiclos();
        return new Resultado(esquema, errores, advertencias, relaciones);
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

        for (RestriccionTabla restriccion : tabla.restricciones()) {
            if (restriccion instanceof ClaveCompuesta clave) {
                cantidadClavesPrimarias++;
                validarColumnasDeclaradas(tabla, clave.columnas(), clave.ubicacion(),
                    "La clave primaria compuesta", 2);
            } else if (restriccion instanceof UnicidadCompuesta unica) {
                validarColumnasDeclaradas(tabla, unica.columnas(), unica.ubicacion(),
                    "La restriccion unica compuesta", 2);
            } else if (restriccion instanceof ReferenciaCompuesta referencia) {
                comprobarReferenciaCompuesta(tabla, referencia);
            }
        }

        if (cantidadClavesPrimarias == 0) {
            informar(tabla.ubicacion(),
                "La tabla '" + tabla.nombre() + "' no tiene clave primaria.");
        } else if (cantidadClavesPrimarias > 1) {
            informar(tabla.ubicacion(),
                "La tabla '" + tabla.nombre()
                    + "' declara mas de una clave primaria. Debe declarar una clave simple"
                    + " o una clave compuesta.");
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

        boolean valida = true;
        if (!esClaveUnica(tablaDestino, List.of(referencia.columna()))) {
            informar(referencia.ubicacion(), "La columna referenciada '"
                + referencia.tabla() + "." + referencia.columna()
                + "' debe ser clave primaria o unica.");
            valida = false;
        }

        TipoDato tipoOrigen = TipoDato.desde(columnaOrigen.tipo());
        TipoDato tipoDestino = TipoDato.desde(columnaDestino.tipo());
        if (tipoOrigen == null || tipoDestino == null) {
            valida = false;
        } else if (tipoOrigen != tipoDestino) {
            informar(referencia.ubicacion(), "La columna '" + tablaOrigen.nombre() + "."
                + columnaOrigen.nombre() + "' es de tipo " + tipoOrigen.nombre()
                + ", pero referencia a tipo " + tipoDestino.nombre() + ".");
            valida = false;
        }

        if (valida) {
            List<String> columnasOrigen = List.of(columnaOrigen.nombre());
            List<String> columnasDestinoReferencia = List.of(columnaDestino.nombre());
            relaciones.add(new RelacionBD(tablaOrigen.nombre(), columnasOrigen,
                tablaDestino.nombre(), columnasDestinoReferencia,
                esClaveUnica(tablaOrigen, columnasOrigen),
                columnasObligatorias(tablaOrigen, columnasOrigen),
                referencia.ubicacion()));
        }
    }

    private void comprobarReferenciaCompuesta(Tabla tablaOrigen,
            ReferenciaCompuesta referencia) {
        boolean valida = validarColumnasDeclaradas(tablaOrigen,
            referencia.columnasOrigen(), referencia.ubicacion(),
            "La clave foranea compuesta", 2);
        Tabla tablaDestino = tablasPorNombre.get(referencia.tablaDestino());
        if (tablaDestino == null) {
            informar(referencia.ubicacion(), "La referencia apunta a una tabla inexistente: '"
                + referencia.tablaDestino() + "'.");
            return;
        }

        if (referencia.columnasOrigen().size() != referencia.columnasDestino().size()) {
            informar(referencia.ubicacion(), "La clave foranea compuesta tiene "
                + referencia.columnasOrigen().size() + " columna(s) de origen y "
                + referencia.columnasDestino().size() + " columna(s) de destino.");
            valida = false;
        }
        valida &= validarColumnasDeclaradas(tablaDestino,
            referencia.columnasDestino(), referencia.ubicacion(),
            "Las columnas destino de la clave foranea compuesta", 2);

        if (referencia.columnasOrigen().size() != referencia.columnasDestino().size()) {
            valida = false;
        } else {
            if (!esClaveUnica(tablaDestino, referencia.columnasDestino())) {
                informar(referencia.ubicacion(), "Las columnas referenciadas "
                    + referencia.columnasDestino() + " de la tabla '"
                    + referencia.tablaDestino()
                    + "' deben formar una clave primaria o unica.");
                valida = false;
            }

            Map<String, Columna> columnasOrigen = columnasPorTabla.get(tablaOrigen);
            Map<String, Columna> columnasDestino = columnasPorTabla.get(tablaDestino);
            for (int i = 0; i < referencia.columnasOrigen().size(); i++) {
                Columna origen = columnasOrigen.get(referencia.columnasOrigen().get(i));
                Columna destino = columnasDestino.get(referencia.columnasDestino().get(i));
                if (origen == null || destino == null) {
                    valida = false;
                    continue;
                }
                TipoDato tipoOrigen = TipoDato.desde(origen.tipo());
                TipoDato tipoDestino = TipoDato.desde(destino.tipo());
                if (tipoOrigen == null || tipoDestino == null) {
                    valida = false;
                } else if (tipoOrigen != tipoDestino) {
                    informar(referencia.ubicacion(), "La columna '" + tablaOrigen.nombre()
                        + "." + origen.nombre() + "' es de tipo " + tipoOrigen.nombre()
                        + ", pero referencia a '" + tablaDestino.nombre() + "."
                        + destino.nombre() + "' de tipo " + tipoDestino.nombre() + ".");
                    valida = false;
                }
            }
        }

        if (valida) {
            relaciones.add(new RelacionBD(tablaOrigen.nombre(),
                referencia.columnasOrigen(), tablaDestino.nombre(),
                referencia.columnasDestino(),
                esClaveUnica(tablaOrigen, referencia.columnasOrigen()),
                columnasObligatorias(tablaOrigen, referencia.columnasOrigen()),
                referencia.ubicacion()));
        }
    }

    private boolean validarColumnasDeclaradas(Tabla tabla, List<String> nombres,
            Ubicacion ubicacion, String descripcion, int minimo) {
        boolean validas = true;
        if (nombres.size() < minimo) {
            informar(ubicacion, descripcion + " debe incluir al menos "
                + minimo + " columnas.");
            validas = false;
        }

        Set<String> vistas = new HashSet<>();
        Map<String, Columna> columnas = columnasPorTabla.get(tabla);
        for (String nombre : nombres) {
            if (!vistas.add(nombre)) {
                informar(ubicacion, "La columna '" + nombre + "' esta repetida en "
                    + descripcion.toLowerCase() + ".");
                validas = false;
            }
            if (!columnas.containsKey(nombre)) {
                informar(ubicacion, "La columna '" + nombre + "' no existe en la tabla '"
                    + tabla.nombre() + "'.");
                validas = false;
            }
        }
        return validas;
    }

    private boolean esClaveUnica(Tabla tabla, List<String> columnasBuscadas) {
        if (columnasBuscadas.size() == 1) {
            String nombre = columnasBuscadas.get(0);
            Columna columna = columnasPorTabla.get(tabla).get(nombre);
            if (columna != null
                    && (tieneClavePrimaria(columna)
                        || tieneRestriccion(columna, Unica.class))) {
                return true;
            }
        }

        for (RestriccionTabla restriccion : tabla.restricciones()) {
            if (restriccion instanceof ClaveCompuesta clave
                    && esConjuntoCompuestoValido(tabla, clave.columnas())
                    && sonMismasColumnas(clave.columnas(), columnasBuscadas)) {
                return true;
            }
            if (restriccion instanceof UnicidadCompuesta unica
                    && esConjuntoCompuestoValido(tabla, unica.columnas())
                    && sonMismasColumnas(unica.columnas(), columnasBuscadas)) {
                return true;
            }
        }
        return false;
    }

    private boolean esConjuntoCompuestoValido(Tabla tabla, List<String> columnas) {
        if (columnas.size() < 2 || new HashSet<>(columnas).size() != columnas.size()) {
            return false;
        }
        Map<String, Columna> declaradas = columnasPorTabla.get(tabla);
        for (String columna : columnas) {
            if (!declaradas.containsKey(columna)) {
                return false;
            }
        }
        return true;
    }

    private boolean columnasObligatorias(Tabla tabla, List<String> nombres) {
        Map<String, Columna> columnas = columnasPorTabla.get(tabla);
        for (String nombre : nombres) {
            Columna columna = columnas.get(nombre);
            if (columna == null
                    || (!tieneRestriccion(columna, Obligatoria.class)
                        && !tieneClavePrimaria(columna)
                        && !esParteClavePrimariaCompuesta(tabla, nombre))) {
                return false;
            }
        }
        return true;
    }

    private boolean esParteClavePrimariaCompuesta(Tabla tabla, String nombreColumna) {
        for (RestriccionTabla restriccion : tabla.restricciones()) {
            if (restriccion instanceof ClaveCompuesta clave
                    && clave.columnas().contains(nombreColumna)) {
                return true;
            }
        }
        return false;
    }

    private boolean sonMismasColumnas(List<String> primeras, List<String> segundas) {
        return primeras.size() == segundas.size()
            && new HashSet<>(primeras).equals(new HashSet<>(segundas));
    }

    private void comprobarCiclos() {
        Map<String, List<String>> grafo = new LinkedHashMap<>();
        for (String nombre : tablasPorNombre.keySet()) {
            grafo.put(nombre, new ArrayList<>());
        }
        for (RelacionBD relacion : relaciones) {
            List<String> destinos = grafo.get(relacion.tablaOrigen());
            if (destinos != null && grafo.containsKey(relacion.tablaDestino())) {
                destinos.add(relacion.tablaDestino());
            }
        }

        Map<String, Integer> indices = new HashMap<>();
        Map<String, Integer> bajos = new HashMap<>();
        Deque<String> pila = new ArrayDeque<>();
        Set<String> enPila = new HashSet<>();
        int[] siguienteIndice = {0};
        for (String tabla : grafo.keySet()) {
            if (!indices.containsKey(tabla)) {
                visitarCiclo(tabla, grafo, indices, bajos, pila, enPila, siguienteIndice);
            }
        }
    }

    private void visitarCiclo(String tabla, Map<String, List<String>> grafo,
            Map<String, Integer> indices, Map<String, Integer> bajos,
            Deque<String> pila, Set<String> enPila, int[] siguienteIndice) {
        int indice = siguienteIndice[0]++;
        indices.put(tabla, indice);
        bajos.put(tabla, indice);
        pila.push(tabla);
        enPila.add(tabla);

        for (String destino : grafo.get(tabla)) {
            if (!indices.containsKey(destino)) {
                visitarCiclo(destino, grafo, indices, bajos, pila, enPila, siguienteIndice);
                bajos.put(tabla, Math.min(bajos.get(tabla), bajos.get(destino)));
            } else if (enPila.contains(destino)) {
                bajos.put(tabla, Math.min(bajos.get(tabla), indices.get(destino)));
            }
        }

        if (!bajos.get(tabla).equals(indices.get(tabla))) {
            return;
        }

        List<String> componente = new ArrayList<>();
        String miembro;
        do {
            miembro = pila.pop();
            enPila.remove(miembro);
            componente.add(miembro);
        } while (!miembro.equals(tabla));

        boolean ciclo = componente.size() > 1
            || grafo.get(tabla).contains(tabla);
        if (!ciclo) {
            return;
        }

        componente.sort(String::compareTo);
        Tabla primera = tablasPorNombre.get(componente.get(0));
        if (componente.size() == 1) {
            advertir(primera.ubicacion(), "La tabla '" + primera.nombre()
                + "' tiene una referencia a si misma. Esto es permitido; el analizador"
                + " no revisa ciclos entre filas.");
        } else {
            advertir(primera.ubicacion(), "Hay un ciclo de referencias entre las tablas "
                + componente + ". Es permitido, pero puede afectar el orden de insercion"
                + " y borrado.");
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

    private void advertir(Ubicacion ubicacion, String mensaje) {
        advertencias.add(new Diagnostico(ubicacion, mensaje));
    }
}
