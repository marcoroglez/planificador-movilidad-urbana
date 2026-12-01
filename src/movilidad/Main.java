package movilidad;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.StringJoiner;

/** Punto de entrada para cargar la red, buscar lugares, explorarla o planear un viaje. */
public final class Main {
    /** O(1). La aplicación se inicia con main. */
    private Main() { }

    /** Tiempo de cargar la red, más el de las consultas solicitadas y el texto impreso. */
    public static void main(String[] args) {
        try {
            ejecutar(args);
        } catch (IOException | IllegalArgumentException error) {
            System.err.println("Error: " + error.getMessage());
            System.exit(1);
        }
    }

    /**
     * Con un origen e IDs acotados: O(B + V + E + C) esperado para B bytes de entrada
     * y C caracteres de salida. Para una ruta se añade el costo del algoritmo elegido;
     * para buscar texto se añade el costo de buscar().
     */
    private static void ejecutar(String[] args) throws IOException {
        int indice = 0;
        Path archivo = Path.of("datos/cdmx.json");
        if (args.length > 0 && !args[0].startsWith("--")) {
            archivo = Path.of(args[indice++]);
        }
        String consulta = null;
        String origen = null;
        String destino = null;
        String criterio = null;
        String algoritmo = null;
        String perfil = null;
        boolean mostrarAisladas = false;
        while (indice < args.length) {
            String opcion = args[indice++];
            switch (opcion) {
                case "--buscar" -> consulta = valor(args, indice++, opcion);
                case "--origen" -> origen = valor(args, indice++, opcion);
                case "--destino" -> destino = valor(args, indice++, opcion);
                case "--criterio" -> criterio = valor(args, indice++, opcion);
                case "--algoritmo" -> algoritmo = valor(args, indice++, opcion);
                case "--perfil" -> perfil = valor(args, indice++, opcion);
                case "--aisladas" -> mostrarAisladas = true;
                default -> throw new IllegalArgumentException("Opción desconocida: " + opcion);
            }
        }
        if (destino != null && origen == null) {
            throw new IllegalArgumentException("Indica -Origen y -Destino para calcular una ruta.");
        }
        if (destino == null && (criterio != null || algoritmo != null || perfil != null)) {
            throw new IllegalArgumentException("Las opciones de ruta requieren -Origen y -Destino.");
        }

        CargadorRed.Red red = CargadorRed.cargar(archivo);
        Grafo grafo = red.grafo();
        System.out.println(red.nombre());
        System.out.printf("Puntos: %d | Conexiones dirigidas: %d%n",
                grafo.vertices().size(), grafo.lados().size());
        if (consulta == null && origen == null && !mostrarAisladas) {
            imprimirRed(grafo);
            return;
        }

        ExploradorRed explorador = new ExploradorRed(grafo);
        if (consulta != null) {
            imprimirPuntos("Coincidencias para «" + consulta + "»", explorador.buscar(consulta));
        }
        if (destino != null) {
            SalidaRutas.mostrar(grafo, origen, destino, criterio, algoritmo, perfil);
        } else if (origen != null) {
            List<Vertice> porNiveles = explorador.bfs(origen);
            imprimirPuntos("BFS desde " + origen + " (orden de visita)", porNiveles);
            imprimirPuntos("DFS desde " + origen + " (orden de visita)", explorador.dfs(origen));
            imprimirPuntos("Inalcanzables desde " + origen, explorador.inalcanzablesTras(porNiveles));
        }
        if (mostrarAisladas || (origen != null && destino == null)) {
            imprimirPuntos("Aisladas en toda la red", explorador.aisladas());
        }
    }

    /** O(L) en el peor caso para validar un argumento de longitud L. */
    private static String valor(String[] args, int indice, String opcion) {
        if (indice >= args.length || args[indice].isBlank() || args[indice].startsWith("--")) {
            throw new IllegalArgumentException("Falta el valor de " + opcion);
        }
        return args[indice];
    }

    /** Tiempo y espacio O(C), donde C es el número de caracteres que se muestran. */
    private static void imprimirPuntos(String titulo, List<Vertice> puntos) {
        StringJoiner nombres = new StringJoiner(", ");
        nombres.setEmptyValue("ninguna");
        for (Vertice punto : puntos) {
            nombres.add(punto.obtEtiqueta() + " (" + punto.nombre() + ")");
        }
        System.out.printf("%s: %s%n", titulo, nombres);
    }

    /** O(V + E) esperado para IDs acotados, más la escritura de la salida. */
    private static void imprimirRed(Grafo grafo) {
        for (Vertice punto : grafo.vertices()) {
            System.out.printf("%n%s (%s) | entradas: %d | salidas: %d%n",
                    punto.nombre(), punto.obtEtiqueta(), punto.obtGradoInt(), punto.obtGradoExt());
            for (Lado lado : grafo.salidas(punto.obtEtiqueta())) {
                String servicio = lado.linea() == null
                        ? lado.modo().name() : lado.modo().name() + " " + lado.linea();
                System.out.printf(Locale.ROOT,
                        "  %s -> %s | %s | %.2f km | %.2f min | %.2f MXN | %s%n",
                        lado.id(), lado.obtVTerminal().nombre(), servicio, lado.distanciaKm(),
                        lado.tiempoActualMin(), lado.costo(), lado.abierta() ? "abierta" : "cerrada");
            }
        }
    }
}
