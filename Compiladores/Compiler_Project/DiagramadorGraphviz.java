import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Genera un diagrama SVG del esquema mediante el ejecutable Graphviz dot. */
final class DiagramadorGraphviz {
    private DiagramadorGraphviz() {
    }

    static void generar(Resultado resultado, Path archivoSvg) throws IOException {
        Path archivoDot = Files.createTempFile("esquema-bd-", ".dot");
        try {
            Files.writeString(archivoDot, crearDot(resultado), StandardCharsets.UTF_8);
            ejecutarGraphviz(archivoDot, archivoSvg);
        } finally {
            Files.deleteIfExists(archivoDot);
        }
    }

    private static String crearDot(Resultado resultado) {
        Esquema esquema = resultado.esquema();
        Map<Ubicacion, List<Diagnostico>> diagnosticosPorUbicacion = new HashMap<>();
        for (Diagnostico error : resultado.errores()) {
            diagnosticosPorUbicacion.computeIfAbsent(error.ubicacion(),
                ubicacion -> new ArrayList<>()).add(error);
        }

        StringBuilder dot = new StringBuilder();
        dot.append("digraph Esquema {\n")
            .append("  graph [rankdir=LR, labelloc=t, label=\"")
            .append(escapar(esquema.nombre())).append("\", fontsize=20, ")
            .append("fontname=\"Arial\", nodesep=0.55, ranksep=0.9];\n")
            .append("  node [shape=plain, fontname=\"Arial\"];\n")
            .append("  edge [fontname=\"Arial\", fontsize=10, color=\"#526579\", ")
            .append("fontcolor=\"#263746\", arrowsize=0.8];\n");

        Map<String, String> idsPorTabla = new LinkedHashMap<>();
        Map<Tabla, String> idPorDeclaracion = new HashMap<>();
        Map<String, Integer> cantidadNombres = new HashMap<>();
        for (int i = 0; i < esquema.tablas().size(); i++) {
            Tabla tabla = esquema.tablas().get(i);
            String id = "tabla_" + i;
            idPorDeclaracion.put(tabla, id);
            int numero = cantidadNombres.merge(tabla.nombre(), 1, Integer::sum);
            idsPorTabla.putIfAbsent(tabla.nombre(), id);
            String nombreVisible = numero == 1
                ? tabla.nombre() : tabla.nombre() + " (duplicada " + numero + ")";
            boolean tablaInvalida = diagnosticosPorUbicacion
                .containsKey(tabla.ubicacion());
            appendTabla(dot, id, nombreVisible, tabla, tablaInvalida,
                diagnosticosPorUbicacion);
        }

        for (Tabla tabla : esquema.tablas()) {
            String idOrigen = idPorDeclaracion.get(tabla);
            for (Columna columna : tabla.columnas()) {
                for (Restriccion restriccion : columna.restricciones()) {
                    if (restriccion instanceof Referencia referencia) {
                        boolean invalida = diagnosticosPorUbicacion
                            .containsKey(referencia.ubicacion());
                        appendArista(dot, idOrigen, idsPorTabla.get(referencia.tabla()),
                            referencia.tabla(), List.of(columna.nombre()),
                            List.of(referencia.columna()), relacion(resultado, referencia.ubicacion()),
                            diagnosticosPorUbicacion.getOrDefault(
                                referencia.ubicacion(), List.of()), referencia.ubicacion());
                    }
                }
            }
            for (RestriccionTabla restriccion : tabla.restricciones()) {
                if (restriccion instanceof ReferenciaCompuesta referencia) {
                    appendArista(dot, idOrigen, idsPorTabla.get(referencia.tablaDestino()),
                        referencia.tablaDestino(), referencia.columnasOrigen(),
                        referencia.columnasDestino(), relacion(resultado, referencia.ubicacion()),
                        diagnosticosPorUbicacion.getOrDefault(
                            referencia.ubicacion(), List.of()), referencia.ubicacion());
                }
            }
        }

        appendRelacionesMuchosAMuchos(dot, esquema, resultado.relaciones(), idsPorTabla);
        appendErrores(dot, resultado.errores());
        dot.append("}\n");
        return dot.toString();
    }

    private static void appendTabla(StringBuilder dot, String id, String nombre,
            Tabla tabla, boolean tablaInvalida,
            Map<Ubicacion, List<Diagnostico>> diagnosticosPorUbicacion) {
        dot.append("  ").append(id).append(" [label=<\n")
            .append("    <TABLE BORDER=\"1\" CELLBORDER=\"0\" CELLSPACING=\"0\" ")
            .append("CELLPADDING=\"6\" COLOR=\"")
            .append(tablaInvalida ? "#c0392b" : "#526579").append("\">\n")
            .append("      <TR><TD BGCOLOR=\"")
            .append(tablaInvalida ? "#f8d7da" : "#dceaf7")
            .append("\" ALIGN=\"LEFT\"><B>")
            .append(escaparHtml(nombre)).append("</B></TD></TR>\n");
        appendDiagnosticosCelda(dot,
            diagnosticosPorUbicacion.getOrDefault(tabla.ubicacion(), List.of()));

        if (tabla.columnas().isEmpty()) {
            dot.append("      <TR><TD ALIGN=\"LEFT\"><I>(sin columnas)</I></TD></TR>\n");
        }
        for (Columna columna : tabla.columnas()) {
            List<String> marcas = new ArrayList<>();
            boolean pk = columna.restricciones().stream()
                .anyMatch(ClavePrimaria.class::isInstance);
            boolean obligatoria = pk || columna.restricciones().stream()
                .anyMatch(Obligatoria.class::isInstance);
            if (pk) {
                marcas.add("PK");
            }
            boolean pkCompuesta = tabla.restricciones().stream()
                .filter(ClaveCompuesta.class::isInstance)
                .map(ClaveCompuesta.class::cast)
                .anyMatch(clave -> clave.columnas().contains(columna.nombre()));
            if (pkCompuesta) {
                marcas.add("parte de PK compuesta");
                obligatoria = true;
            }
            if (columna.restricciones().stream().anyMatch(Unica.class::isInstance)) {
                marcas.add("UNIQUE");
            }
            boolean fk = columna.restricciones().stream()
                .anyMatch(Referencia.class::isInstance);
            if (fk) {
                marcas.add("FK");
            }
            marcas.add(obligatoria ? "NOT NULL" : "NULL");

            List<Diagnostico> erroresColumna = diagnosticosPorUbicacion
                .getOrDefault(columna.ubicacion(), List.of());
            boolean columnaInvalida = !erroresColumna.isEmpty();
            dot.append("      <TR><TD ALIGN=\"LEFT\"")
                .append(columnaInvalida ? " BGCOLOR=\"#fdecea\"" : "")
                .append(">")
                .append(escaparHtml(columna.nombre() + ": " + columna.tipo()));
            if (!marcas.isEmpty()) {
                dot.append(" <FONT COLOR=\"#566573\">[")
                    .append(escaparHtml(String.join(", ", marcas)))
                    .append("]</FONT>");
            }
            if (columnaInvalida) {
                dot.append("<BR/><FONT COLOR=\"#c0392b\">");
                appendTextoDiagnosticos(dot, erroresColumna);
                dot.append("</FONT>");
            }
            dot.append("</TD></TR>\n");
        }

        for (RestriccionTabla restriccion : tabla.restricciones()) {
            String texto = null;
            if (restriccion instanceof ClaveCompuesta clave) {
                texto = "PK (" + String.join(", ", clave.columnas()) + ")";
            } else if (restriccion instanceof UnicidadCompuesta unica) {
                texto = "UNIQUE (" + String.join(", ", unica.columnas()) + ")";
            }
            if (texto != null) {
                List<Diagnostico> erroresRestriccion = diagnosticosPorUbicacion
                    .getOrDefault(restriccion.ubicacion(), List.of());
                dot.append("      <TR><TD ALIGN=\"LEFT\"")
                    .append(erroresRestriccion.isEmpty() ? "" : " BGCOLOR=\"#fdecea\"")
                    .append("><FONT COLOR=\"")
                    .append(erroresRestriccion.isEmpty() ? "#566573" : "#c0392b")
                    .append("\">")
                    .append(escaparHtml(texto)).append("</FONT></TD></TR>\n");
                if (!erroresRestriccion.isEmpty()) {
                    dot.append("      <TR><TD ALIGN=\"LEFT\"><FONT COLOR=\"#c0392b\">");
                    appendTextoDiagnosticos(dot, erroresRestriccion);
                    dot.append("</FONT></TD></TR>\n");
                }
            }
        }
        dot.append("    </TABLE>>];\n");
    }

    private static void appendArista(StringBuilder dot, String idOrigen, String idDestino,
            String nombreDestino, List<String> columnasOrigen, List<String> columnasDestino,
            RelacionBD relacion, List<Diagnostico> diagnosticos, Ubicacion ubicacion) {
        boolean invalida = !diagnosticos.isEmpty();
        if (idDestino == null) {
            idDestino = "faltante_" + ubicacion.linea() + "_" + ubicacion.columna();
            dot.append("  ").append(idDestino).append(" [shape=box, style=\"dashed\", ")
                .append("color=\"#c0392b\", fontcolor=\"#c0392b\", label=\"")
                .append(escapar(nombreDestino)).append("\\n(no existe)\"];\n");
        }

        String cardinalidad = relacion == null ? "FK" : relacion.origenUnico() ? "1:1" : "1:N";
        String nulabilidad = relacion == null || !relacion.origenObligatorio()
            ? " opcional" : " obligatoria";
        String etiqueta = cardinalidad + "  " + String.join(", ", columnasOrigen)
            + " -> " + String.join(", ", columnasDestino) + nulabilidad;
        if (invalida) {
            etiqueta += "\nERROR: " + juntarMensajes(diagnosticos);
        }
        dot.append("  ").append(idDestino).append(" -> ").append(idOrigen)
            .append(" [label=\"").append(escapar(etiqueta))
            .append("\", color=\"").append(invalida ? "#c0392b" : "#526579")
            .append("\", style=\"").append(invalida ? "dashed" : "solid")
            .append("\", tooltip=\"FK: ")
            .append(escapar(String.join(", ", columnasOrigen) + " referencia "
                + nombreDestino + "." + String.join(", ", columnasDestino)
                + (invalida ? ". Error: " + juntarMensajes(diagnosticos) : "")))
            .append("\"];\n");
    }

    private static void appendErrores(StringBuilder dot, List<Diagnostico> errores) {
        if (errores.isEmpty()) {
            return;
        }
        dot.append("  diagnosticos [shape=plain, label=<\n")
            .append("    <TABLE BORDER=\"1\" CELLBORDER=\"0\" CELLSPACING=\"0\" ")
            .append("CELLPADDING=\"6\" COLOR=\"#c0392b\">\n")
            .append("      <TR><TD BGCOLOR=\"#f8d7da\" ALIGN=\"LEFT\"><B>")
            .append("ERRORES DEL ESQUEMA</B></TD></TR>\n");
        for (Diagnostico error : errores) {
            dot.append("      <TR><TD ALIGN=\"LEFT\"><FONT COLOR=\"#922b21\">")
                .append("Linea ").append(error.ubicacion().linea()).append(":")
                .append(error.ubicacion().columna()).append(" - ")
                .append(escaparHtml(error.mensaje()))
                .append("</FONT></TD></TR>\n");
        }
        dot.append("    </TABLE>>];\n");
    }

    private static void appendDiagnosticosCelda(StringBuilder dot,
            List<Diagnostico> diagnosticos) {
        if (diagnosticos.isEmpty()) {
            return;
        }
        dot.append("      <TR><TD ALIGN=\"LEFT\" BGCOLOR=\"#fdecea\">")
            .append("<FONT COLOR=\"#c0392b\">");
        appendTextoDiagnosticos(dot, diagnosticos);
        dot.append("</FONT></TD></TR>\n");
    }

    private static void appendTextoDiagnosticos(StringBuilder dot,
            List<Diagnostico> diagnosticos) {
        for (int i = 0; i < diagnosticos.size(); i++) {
            if (i > 0) {
                dot.append("<BR/>");
            }
            dot.append("ERROR: ")
                .append(escaparHtml(diagnosticos.get(i).mensaje()));
        }
    }

    private static String juntarMensajes(List<Diagnostico> diagnosticos) {
        return diagnosticos.stream()
            .map(Diagnostico::mensaje)
            .reduce((primero, segundo) -> primero + "; " + segundo)
            .orElse("");
    }

    private static void appendRelacionesMuchosAMuchos(StringBuilder dot, Esquema esquema,
            List<RelacionBD> relaciones, Map<String, String> idsPorTabla) {
        int indice = 0;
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
                    Set<String> columnas = new java.util.LinkedHashSet<>(
                        primera.columnasOrigen());
                    columnas.addAll(segunda.columnasOrigen());
                    if (!esClaveUnica(tabla, List.copyOf(columnas))) {
                        continue;
                    }
                    String idPrimero = idsPorTabla.get(primera.tablaDestino());
                    String idSegundo = idsPorTabla.get(segunda.tablaDestino());
                    if (idPrimero == null || idSegundo == null) {
                        continue;
                    }
                    dot.append("  ").append(idPrimero).append(" -> ").append(idSegundo)
                        .append(" [dir=both, constraint=false, color=\"#2874a6\", ")
                        .append("style=\"dotted\", penwidth=2, label=\"M:N via ")
                        .append(escapar(tabla.nombre())).append("\", minlen=2, id=\"mn_")
                        .append(indice++).append("\"];\n");
                }
            }
        }
    }

    private static boolean esClaveUnica(Tabla tabla, List<String> buscadas) {
        for (Columna columna : tabla.columnas()) {
            if (buscadas.size() == 1 && columna.nombre().equals(buscadas.get(0))
                    && columna.restricciones().stream().anyMatch(restriccion ->
                        restriccion instanceof ClavePrimaria || restriccion instanceof Unica)) {
                return true;
            }
        }
        for (RestriccionTabla restriccion : tabla.restricciones()) {
            if (restriccion instanceof ClaveCompuesta clave
                    && mismosNombres(clave.columnas(), buscadas)) {
                return true;
            }
            if (restriccion instanceof UnicidadCompuesta unica
                    && mismosNombres(unica.columnas(), buscadas)) {
                return true;
            }
        }
        return false;
    }

    private static boolean mismosNombres(List<String> primeras, List<String> segundas) {
        return primeras.size() == segundas.size()
            && new HashSet<>(primeras).equals(new HashSet<>(segundas));
    }

    private static RelacionBD relacion(Resultado resultado, Ubicacion ubicacion) {
        for (RelacionBD relacion : resultado.relaciones()) {
            if (relacion.ubicacion().equals(ubicacion)) {
                return relacion;
            }
        }
        return null;
    }

    private static String escapar(String texto) {
        return texto.replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\r", "")
            .replace("\n", "\\n");
    }

    private static String escaparHtml(String texto) {
        return texto.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;");
    }

    private static void ejecutarGraphviz(Path archivoDot, Path archivoSvg)
            throws IOException {
        Path dot = Path.of("dot");
        Path dotWindows = Path.of("C:\\Program Files\\Graphviz\\bin\\dot.exe");
        if (!ejecutableDisponible("dot") && Files.isRegularFile(dotWindows)) {
            dot = dotWindows;
        }

        Process proceso;
        try {
            proceso = new ProcessBuilder(dot.toString(), "-Tsvg",
                archivoDot.toString(), "-o", archivoSvg.toString())
                .inheritIO()
                .start();
        } catch (IOException error) {
            throw new IOException("No se pudo ejecutar Graphviz (dot). Instala Graphviz "
                + "y agrega su carpeta bin al PATH. Detalle: " + error.getMessage(), error);
        }

        try {
            int codigo = proceso.waitFor();
            if (codigo != 0) {
                throw new IOException("Graphviz termino con codigo " + codigo + ".");
            }
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            throw new IOException("Se interrumpio la generacion del diagrama.", error);
        }
    }

    private static boolean ejecutableDisponible(String nombre) {
        try {
            Process proceso = new ProcessBuilder(nombre, "-V")
                .redirectErrorStream(true)
                .start();
            return proceso.waitFor() == 0;
        } catch (IOException error) {
            return false;
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            return false;
        }
    }
}
