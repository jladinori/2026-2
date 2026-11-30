import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Punto de entrada, salida por consola y pruebas integradas del proyecto. */
public class AnalizadorBD {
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
            Resultado resultado = analizar(Files.readString(archivo));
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

    /** Muestra el AST relacional y marca las lineas asociadas a errores. */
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
                boolean clavePrimaria = false;
                boolean obligatoria = false;

                for (Restriccion restriccion : columna.restricciones()) {
                    if (restriccion instanceof ClavePrimaria) {
                        clavePrimaria = true;
                        descripcion.append(" [CLAVE PRIMARIA]");
                    } else if (restriccion instanceof Obligatoria) {
                        obligatoria = true;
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

                if (clavePrimaria || obligatoria) {
                    descripcion.append(" [OBLIGATORIO]");
                } else {
                    descripcion.append(" [OPCIONAL]");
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

    /** Ejecuta los casos validos e invalidos al llamar ejecutar.cmd sin argumentos. */
    private static int ejecutarPruebas() {
        List<CasoPrueba> casos = List.of(
            new CasoPrueba("base sin tablas", """
                base Vacia {
                }
                """, 1),
            new CasoPrueba("tabla sin columnas", """
                base Prueba {
                    tabla Persona {
                    }
                }
                """, 1),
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
}
