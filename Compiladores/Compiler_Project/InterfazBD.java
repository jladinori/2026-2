import java.awt.BorderLayout;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.event.ListSelectionEvent;

/** Ventana para guardar, analizar y abrir diagramas de esquemas .schema. */
public final class InterfazBD extends JFrame {
    private static final String PLANTILLA = """
        base MiBase {
            tabla Ejemplo {
                id: entero clave;
            }
        }
        """;

    private final Path carpetaProyecto = Path.of("").toAbsolutePath();
    private final Path carpetaEsquemas = carpetaProyecto.resolve("esquemas");
    private final Path carpetaDiagramas = carpetaProyecto.resolve("diagramas");
    private final Path carpetaSql = carpetaProyecto.resolve("sql");
    private final DefaultListModel<EntradaEsquema> modeloEsquemas =
        new DefaultListModel<>();
    private final JList<EntradaEsquema> listaEsquemas = new JList<>(modeloEsquemas);
    private final JTextField nombreEsquema = new JTextField();
    private final JTextArea editor = new JTextArea(24, 80);
    private final JTextArea resultados = new JTextArea(9, 80);
    private final JLabel estado = new JLabel("Selecciona un esquema o pega uno nuevo.");
    private boolean actualizandoLista;

    private InterfazBD() throws IOException {
        super("Analizador de esquemas de bases de datos");
        Files.createDirectories(carpetaEsquemas);
        Files.createDirectories(carpetaDiagramas);
        Files.createDirectories(carpetaSql);
        construirVentana();
        actualizarLista(null);
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                InterfazBD ventana = new InterfazBD();
                ventana.setVisible(true);
            } catch (IOException error) {
                JOptionPane.showMessageDialog(null,
                    "No se pudo iniciar la interfaz: " + error.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
            }
        });
    }

    private void construirVentana() {
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(850, 600));
        setSize(1180, 800);
        setLocationByPlatform(true);

        JLabel encabezado = new JLabel(
            "Elige un esquema a la izquierda o pega uno en el editor y guárdalo.");
        encabezado.setBorder(javax.swing.BorderFactory.createEmptyBorder(10, 10, 8, 10));
        add(encabezado, BorderLayout.NORTH);

        add(crearCatalogo(), BorderLayout.WEST);
        add(crearAreaTrabajo(), BorderLayout.CENTER);
        add(crearBarraAcciones(), BorderLayout.SOUTH);

        listaEsquemas.addListSelectionListener(this::seleccionarEsquema);
    }

    private JPanel crearCatalogo() {
        JPanel panel = new JPanel(new BorderLayout(6, 6));
        panel.setBorder(javax.swing.BorderFactory.createTitledBorder("Esquemas"));
        panel.setPreferredSize(new Dimension(240, 0));
        listaEsquemas.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        panel.add(new JScrollPane(listaEsquemas), BorderLayout.CENTER);
        return panel;
    }

    private JSplitPane crearAreaTrabajo() {
        JPanel panelEditor = new JPanel(new BorderLayout(6, 6));
        JPanel filaNombre = new JPanel(new BorderLayout(6, 6));
        filaNombre.add(new JLabel("Nombre:"), BorderLayout.WEST);
        filaNombre.add(nombreEsquema, BorderLayout.CENTER);
        panelEditor.add(filaNombre, BorderLayout.NORTH);
        editor.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 14));
        editor.setTabSize(4);
        panelEditor.add(new JScrollPane(editor), BorderLayout.CENTER);

        resultados.setEditable(false);
        resultados.setLineWrap(true);
        resultados.setWrapStyleWord(true);
        resultados.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        JPanel panelResultado = new JPanel(new BorderLayout());
        panelResultado.setBorder(javax.swing.BorderFactory.createTitledBorder("Análisis"));
        panelResultado.add(new JScrollPane(resultados), BorderLayout.CENTER);

        JSplitPane separador = new JSplitPane(
            JSplitPane.VERTICAL_SPLIT, panelEditor, panelResultado);
        separador.setResizeWeight(0.72);
        separador.setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 8, 0, 8));
        return separador;
    }

    private JPanel crearBarraAcciones() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        JPanel botones = new JPanel(new GridLayout(1, 4, 6, 0));
        JButton nuevo = new JButton("Nuevo");
        JButton guardar = new JButton("Guardar en mis esquemas");
        JButton analizar = new JButton("Analizar y abrir diagrama");
        JButton exportarSql = new JButton("Exportar a SQL");
        nuevo.addActionListener(evento -> nuevoEsquema());
        guardar.addActionListener(evento -> guardarEsquema());
        analizar.addActionListener(evento -> analizarYMostrarDiagrama());
        exportarSql.addActionListener(evento -> exportarSql());
        botones.add(nuevo);
        botones.add(guardar);
        botones.add(analizar);
        botones.add(exportarSql);
        panel.setBorder(javax.swing.BorderFactory.createEmptyBorder(8, 10, 10, 10));
        panel.add(estado, BorderLayout.NORTH);
        panel.add(botones, BorderLayout.CENTER);
        return panel;
    }

    private void seleccionarEsquema(ListSelectionEvent evento) {
        if (evento.getValueIsAdjusting() || actualizandoLista) {
            return;
        }
        EntradaEsquema seleccion = listaEsquemas.getSelectedValue();
        if (seleccion == null) {
            return;
        }
        try {
            editor.setText(Files.readString(seleccion.ruta(), StandardCharsets.UTF_8));
            editor.setCaretPosition(0);
            nombreEsquema.setText(nombreSinExtension(seleccion.ruta()));
            estado.setText("Seleccionado: " + seleccion.ruta().toAbsolutePath());
            analizarYMostrarDiagrama();
        } catch (IOException error) {
            mostrarError("No se pudo leer el esquema: " + error.getMessage());
        }
    }

    private void nuevoEsquema() {
        actualizandoLista = true;
        listaEsquemas.clearSelection();
        actualizandoLista = false;
        nombreEsquema.setText("");
        editor.setText(PLANTILLA);
        resultados.setText("");
        estado.setText("Pega o escribe el esquema; luego guárdalo en mis esquemas.");
        editor.requestFocusInWindow();
    }

    private void guardarEsquema() {
        String nombre = nombreEsquema.getText().trim();
        if (!nombre.matches("[A-Za-z0-9_-]+")) {
            mostrarError("Usa un nombre sencillo: letras, numeros, guion o guion bajo.");
            return;
        }

        Path ruta = carpetaEsquemas.resolve(nombre + ".schema");
        if (Files.exists(ruta)) {
            int respuesta = JOptionPane.showConfirmDialog(this,
                "Ya existe " + ruta.getFileName() + ". ¿Quieres reemplazarlo?",
                "Confirmar reemplazo", JOptionPane.YES_NO_OPTION);
            if (respuesta != JOptionPane.YES_OPTION) {
                return;
            }
        }

        try {
            Files.writeString(ruta, editor.getText(), StandardCharsets.UTF_8);
            actualizarLista(ruta);
            estado.setText("Guardado: " + ruta.toAbsolutePath());
            analizarYMostrarDiagrama();
        } catch (IOException error) {
            mostrarError("No se pudo guardar el esquema: " + error.getMessage());
        }
    }

    private void actualizarLista(Path rutaSeleccionada) throws IOException {
        actualizandoLista = true;
        try {
            modeloEsquemas.clear();
            List<EntradaEsquema> entradas = new ArrayList<>();
            agregarArchivos(entradas, carpetaProyecto, "ejemplo");
            agregarArchivos(entradas, carpetaEsquemas, "mis esquemas");
            entradas.sort(Comparator.comparing(EntradaEsquema::nombreVisible,
                String.CASE_INSENSITIVE_ORDER));
            for (EntradaEsquema entrada : entradas) {
                modeloEsquemas.addElement(entrada);
                if (rutaSeleccionada != null
                        && entrada.ruta().toAbsolutePath().normalize()
                            .equals(rutaSeleccionada.toAbsolutePath().normalize())) {
                    listaEsquemas.setSelectedValue(entrada, true);
                }
            }
        } finally {
            actualizandoLista = false;
        }
    }

    private void agregarArchivos(List<EntradaEsquema> entradas, Path carpeta,
            String categoria) throws IOException {
        if (!Files.isDirectory(carpeta)) {
            return;
        }
        try (Stream<Path> archivos = Files.list(carpeta)) {
            archivos.filter(Files::isRegularFile)
                .filter(ruta -> ruta.getFileName().toString().endsWith(".schema"))
                .forEach(ruta -> entradas.add(new EntradaEsquema(
                    ruta.getFileName() + "  [" + categoria + "]", ruta)));
        }
    }

    private void analizarYMostrarDiagrama() {
        Resultado resultado = AnalizadorBD.analizar(editor.getText());
        resultados.setText(textoResultado(resultado));
        resultados.setCaretPosition(0);

        if (resultado.esquema() == null) {
            estado.setText("No se pudo dibujar: hay un error de sintaxis.");
            return;
        }

        String nombre = nombreEsquema.getText().trim();
        if (!nombre.matches("[A-Za-z0-9_-]+")) {
            nombre = nombreSeguro(resultado.esquema().nombre());
        }
        Path svg = carpetaDiagramas.resolve(nombre + ".svg");
        try {
            GeneradorDiagrama.generar(resultado, svg);
            if (!Desktop.isDesktopSupported()
                    || !Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                throw new IOException("Este equipo no tiene un navegador asociado para abrir SVG.");
            }
            Desktop.getDesktop().browse(svg.toUri());
            estado.setText((resultado.errores().isEmpty()
                ? "Esquema válido. " : "Esquema con errores; revisa el recuadro rojo. ")
                + "Diagrama: " + svg.toAbsolutePath());
        } catch (IOException | UnsupportedOperationException error) {
            estado.setText("No se pudo abrir el diagrama.");
            resultados.append("\nNo se pudo generar o abrir el SVG: " + error.getMessage());
        }
    }

    private void exportarSql() {
        Resultado resultado = AnalizadorBD.analizar(editor.getText());
        resultados.setText(textoResultado(resultado));
        resultados.setCaretPosition(0);
        if (resultado.esquema() == null) {
            estado.setText("No se genero SQL: corrige primero los errores de sintaxis.");
            return;
        }
        if (!resultado.errores().isEmpty()) {
            estado.setText("No se genero SQL: corrige los errores semanticos primero.");
            return;
        }

        String nombre = nombreEsquema.getText().trim();
        if (!nombre.matches("[A-Za-z0-9_-]+")) {
            nombre = nombreSeguro(resultado.esquema().nombre());
        }
        Path archivoSql = carpetaSql.resolve(nombre + ".sql");
        try {
            Files.writeString(archivoSql, GeneradorSQL.generar(resultado.esquema()),
                StandardCharsets.UTF_8);
            estado.setText("SQL PostgreSQL generado: " + archivoSql.toAbsolutePath());
            JOptionPane.showMessageDialog(this,
                "Se guardo el archivo SQL en:\n" + archivoSql.toAbsolutePath()
                    + "\n\nRevisa el script antes de ejecutarlo en PostgreSQL.",
                "SQL generado", JOptionPane.INFORMATION_MESSAGE);
        } catch (IOException error) {
            mostrarError("No se pudo guardar el archivo SQL: " + error.getMessage());
        }
    }

    private String textoResultado(Resultado resultado) {
        StringBuilder texto = new StringBuilder();
        if (resultado.esquema() == null) {
            texto.append("No se pudo construir el esquema.\n");
        } else {
            texto.append(resultado.errores().isEmpty()
                ? "Base valida: " : "Base invalida: ")
                .append(resultado.esquema().nombre()).append('\n');
        }
        for (Diagnostico error : resultado.errores()) {
            texto.append("ERROR ").append(error).append('\n');
        }
        for (Diagnostico advertencia : resultado.advertencias()) {
            texto.append("ADVERTENCIA ").append(advertencia).append('\n');
        }
        if (resultado.errores().isEmpty() && resultado.advertencias().isEmpty()) {
            texto.append("No se encontraron errores ni advertencias.\n");
        }
        return texto.toString();
    }

    private String nombreSeguro(String nombre) {
        String seguro = nombre.replaceAll("[^A-Za-z0-9_-]", "_");
        return seguro.isEmpty() ? "esquema" : seguro;
    }

    private String nombreSinExtension(Path ruta) {
        String nombre = ruta.getFileName().toString();
        return nombre.substring(0, nombre.length() - ".schema".length());
    }

    private void mostrarError(String mensaje) {
        JOptionPane.showMessageDialog(this, mensaje, "No se pudo completar",
            JOptionPane.ERROR_MESSAGE);
    }

    private record EntradaEsquema(String nombreVisible, Path ruta) {
        @Override
        public String toString() {
            return nombreVisible;
        }
    }
}
