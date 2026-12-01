package movilidad;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import movilidad.PlanificadorRutas.Algoritmo;
import movilidad.PlanificadorRutas.Criterio;
import movilidad.PlanificadorRutas.Perfil;
import movilidad.PlanificadorRutas.Resultado;

/** Adapta los resultados del grafo al JSON que consume la página. */
final class ConsultasWeb {
    // Estos registros sólo transportan los valores. Sus constructores y accesores son O(1).
    private record Punto(String id, String nombre, double latitud, double longitud) { }
    private record Arista(String id, String origen, String destino, Modo modo, String linea,
                          double distanciaKm, double tiempoMin, double costo, boolean abierta) { }
    private record Itinerario(Algoritmo algoritmo, boolean encontrada, List<String> tramos,
                              Double distanciaKm, Double tiempoMin, Double costo, int expandidos,
                              int evaluadas, Integer transbordos, double tiempoMs,
                              List<Alternativa> alternativas) { }
    private record Alternativa(List<String> tramos, double distanciaKm, double tiempoMin,
                               double costo, Integer transbordos) { }
    private record RespuestaRuta(long version, List<Itinerario> resultados, Boolean coinciden) { }

    private final SimulacionTrafico.Vista vista;
    private final ExploradorRed explorador;
    private final PlanificadorRutas planificador;
    private final RutasTransbordos transbordos;
    private final RutasAlternativas alternativas;

    /** O(1). Toda una consulta, con sus alternativas y comparación, usa una sola versión. */
    ConsultasWeb(SimulacionTrafico.Vista vista) {
        this.vista = vista;
        Grafo grafo = vista.red().grafo();
        explorador = new ExploradorRed(grafo);
        planificador = new PlanificadorRutas(grafo);
        transbordos = new RutasTransbordos(grafo);
        alternativas = new RutasAlternativas(grafo);
    }

    /** O(V + E) en tiempo y espacio, para los V puntos y E conexiones. */
    Object red() {
        CargadorRed.Red red = vista.red();
        List<Punto> puntos = red.grafo().vertices().stream()
                .map(v -> new Punto(v.obtEtiqueta(), v.nombre(), v.latitud(), v.longitud())).toList();
        List<Arista> aristas = red.grafo().lados().stream()
                .map(l -> new Arista(l.id(), l.obtVInicial().obtEtiqueta(), l.obtVTerminal().obtEtiqueta(),
                        l.modo(), l.linea(), l.distanciaKm(), l.tiempoActualMin(), l.costo(), l.abierta())).toList();
        return Map.of("nombre", red.nombre(), "vertices", puntos, "aristas", aristas,
                "version", vista.version(), "paso", vista.paso(), "automatico", vista.automatico());
    }

    /** Costo de la búsqueda por texto, más O(M) para las M coincidencias. */
    Object buscar(String consulta) {
        return Map.of("ids", ids(explorador.buscar(consulta)), "version", vista.version());
    }

    /** O(V + E) esperado en tiempo y espacio para BFS, DFS y el análisis global. */
    Object conectividad(String origen) {
        if (origen == null) return Map.of("aisladas", ids(explorador.aisladas()), "version", vista.version());
        List<Vertice> porNiveles = explorador.bfs(origen);
        return Map.of("bfs", ids(porNiveles), "dfs", ids(explorador.dfs(origen)),
                "inalcanzables", ids(explorador.inalcanzablesTras(porNiveles)),
                "aisladas", ids(explorador.aisladas()), "version", vista.version());
    }

    /** O(M) en tiempo y espacio para los M vértices del resultado. */
    private static List<String> ids(List<Vertice> puntos) {
        return puntos.stream().map(Vertice::obtEtiqueta).toList();
    }

    /** Una o dos búsquedas principales y una búsqueda de alternativas por itinerario principal distinto. */
    Object ruta(Map<String, String> parametros) {
        String origen = parametros.get("origen");
        String destino = parametros.get("destino");
        if (origen == null || destino == null || origen.isBlank() || destino.isBlank()) {
            throw new IllegalArgumentException("Indica el origen y el destino del viaje.");
        }
        Perfil perfil = switch (opcion(parametros, "perfil", "PUBLICO")) {
            case "PUBLICO" -> Perfil.PUBLICO;
            case "PIE" -> Perfil.PIE;
            case "AUTOMOVIL" -> Perfil.AUTOMOVIL;
            default -> throw new IllegalArgumentException("Perfil desconocido.");
        };
        String criterio = opcion(parametros, "criterio", "DISTANCIA");
        Criterio peso = switch (criterio) {
            case "DISTANCIA" -> Criterio.DISTANCIA;
            case "TIEMPO" -> Criterio.TIEMPO;
            case "TRANSBORDOS" -> null;
            default -> throw new IllegalArgumentException("Criterio de ruta desconocido.");
        };
        String modo = opcion(parametros, "algoritmo", peso == null ? "DIJKSTRA" : "COMPARAR");
        if (peso == null && (perfil != Perfil.PUBLICO || !modo.equals("DIJKSTRA"))) {
            throw new IllegalArgumentException("Los transbordos usan el perfil público y Dijkstra.");
        }
        List<Algoritmo> algoritmos = switch (modo) {
            case "DIJKSTRA" -> List.of(Algoritmo.DIJKSTRA);
            case "ASTAR", "A*" -> List.of(Algoritmo.ASTAR);
            case "COMPARAR" -> List.of(Algoritmo.DIJKSTRA, Algoritmo.ASTAR);
            default -> throw new IllegalArgumentException("Algoritmo desconocido.");
        };
        List<Itinerario> resultados = new ArrayList<>();
        Map<List<Lado>, List<Alternativa>> compartidas = new HashMap<>();
        for (Algoritmo algoritmo : algoritmos) {
            long inicio = System.nanoTime();
            Resultado ruta = peso == null ? transbordos.calcular(origen, destino).ruta()
                    : planificador.calcular(origen, destino, peso, algoritmo, perfil);
            long nanos = System.nanoTime() - inicio;
            List<Alternativa> opciones = List.of();
            if (!ruta.tramos().isEmpty()) {
                opciones = compartidas.computeIfAbsent(ruta.tramos(), principal ->
                        alternativas.calcular(origen, destino, criterio, perfil, principal).stream()
                                .map(tramos -> alternativa(tramos, perfil)).toList());
            }
            Integer cambios = perfil == Perfil.PUBLICO && ruta.encontrada() ? contarCambios(ruta.tramos()) : null;
            resultados.add(itinerario(algoritmo, ruta, cambios, nanos, opciones));
        }
        Boolean coinciden = resultados.size() == 2 ? coinciden(resultados.get(0), resultados.get(1), peso) : null;
        return new RespuestaRuta(vista.version(), resultados, coinciden);
    }

    /** O(L) para una opción de texto de longitud L. */
    private static String opcion(Map<String, String> datos, String clave, String predeterminada) {
        return datos.getOrDefault(clave, predeterminada).strip().toUpperCase(Locale.ROOT);
    }

    /** O(K) en tiempo y espacio para los totales y los IDs de K tramos de una alternativa. */
    private static Alternativa alternativa(List<Lado> tramos, Perfil perfil) {
        Resultado r = Resultado.deTramos(tramos, 0, 0);
        return new Alternativa(tramos.stream().map(Lado::id).toList(), r.distanciaKm(), r.tiempoMin(),
                r.costo(), perfil == Perfil.PUBLICO ? contarCambios(tramos) : null);
    }

    /** O(K) en tiempo con nombres de línea acotados y O(1) en espacio. */
    private static int contarCambios(List<Lado> tramos) {
        int cambios = 0;
        String ultima = null;
        for (Lado tramo : tramos) {
            if (tramo.modo() == Modo.TRANSPORTE) {
                if (ultima != null && !ultima.equals(tramo.linea())) cambios++;
                ultima = tramo.linea();
            }
        }
        return cambios;
    }

    /** O(K) en tiempo y espacio para copiar los identificadores de K tramos. */
    private static Itinerario itinerario(Algoritmo algoritmo, Resultado r, Integer cambios, long nanos,
                                        List<Alternativa> alternativas) {
        return new Itinerario(algoritmo, r.encontrada(), r.tramos().stream().map(Lado::id).toList(),
                r.encontrada() ? r.distanciaKm() : null, r.encontrada() ? r.tiempoMin() : null,
                r.encontrada() ? r.costo() : null, r.expandidos(), r.evaluadas(),
                r.encontrada() ? cambios : null, nanos / 1_000_000.0, alternativas);
    }

    /** O(1). Un empate puede corresponder a secuencias distintas de conexiones. */
    private static boolean coinciden(Itinerario a, Itinerario b, Criterio criterio) {
        if (a.encontrada() != b.encontrada()) return false;
        if (!a.encontrada()) return true;
        double primero = criterio == Criterio.DISTANCIA ? a.distanciaKm() : a.tiempoMin();
        double segundo = criterio == Criterio.DISTANCIA ? b.distanciaKm() : b.tiempoMin();
        return Math.abs(primero - segundo) <= 1e-9 * Math.max(1, Math.max(primero, segundo));
    }
}
