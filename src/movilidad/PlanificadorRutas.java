package movilidad;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

/** Caminos dirigidos de peso mínimo sobre las conexiones abiertas del perfil elegido. */
public final class PlanificadorRutas {
    public enum Criterio {
        DISTANCIA, TIEMPO;

        /** O(1). Las unidades del peso son km o minutos según la consulta. */
        double peso(Lado lado) {
            return this == DISTANCIA ? lado.distanciaKm() : lado.tiempoActualMin();
        }
    }

    public enum Algoritmo { DIJKSTRA, ASTAR }

    public enum Perfil {
        PIE, PUBLICO, AUTOMOVIL;

        /** O(1). El transporte público puede combinarse con caminatas. */
        public boolean admite(Modo modo) {
            return switch (this) {
                case PIE -> modo == Modo.PIE;
                case PUBLICO -> modo == Modo.PIE || modo == Modo.TRANSPORTE;
                case AUTOMOVIL -> modo == Modo.AUTOMOVIL;
            };
        }
    }

    /** Los contadores se refieren a la búsqueda, sin la preparación de la heurística. */
    public record Resultado(boolean encontrada, List<Lado> tramos, double distanciaKm,
                            double tiempoMin, double costo, int expandidos, int evaluadas) {
        /** O(K) para proteger los K tramos devueltos. Accesores O(1). */
        public Resultado { tramos = List.copyOf(tramos); }

        /** O(K) con precisión acotada. Suma los pesos de cada conexión seleccionada. */
        static Resultado deTramos(List<Lado> tramos, int expandidos, int evaluadas) {
            BigDecimal km = BigDecimal.ZERO;
            BigDecimal minutos = BigDecimal.ZERO;
            BigDecimal costo = BigDecimal.ZERO;
            for (Lado lado : tramos) {
                km = km.add(BigDecimal.valueOf(lado.distanciaKm()));
                minutos = minutos.add(BigDecimal.valueOf(lado.tiempoActualMin()));
                costo = costo.add(BigDecimal.valueOf(lado.costo()));
            }
            return new Resultado(true, tramos, totalFinito(km), totalFinito(minutos), totalFinito(costo),
                    expandidos, evaluadas);
        }

        /** O(1). Los contadores conservan el trabajo realizado antes de agotar la cola. */
        static Resultado sinRuta(int expandidos, int evaluadas) {
            return new Resultado(false, List.of(), 0, 0, 0, expandidos, evaluadas);
        }
    }

    /** Una propuesta de llegada. Crear o consultar sus campos cuesta O(1). */
    private record Entrada(Vertice punto, BigDecimal acumulado, BigDecimal prioridad, long orden) { }

    private final Grafo grafo;

    /** O(1). El mismo planificador admite consultas con varios criterios y perfiles. */
    public PlanificadorRutas(Grafo grafo) {
        if (grafo == null) throw new IllegalArgumentException("Se necesita un grafo.");
        this.grafo = grafo;
    }

    /**
     * O((V + E) log(2 + E)) esperado y O(V + E) de espacio, con IDs acotados y
     * operaciones sobre pesos de precisión acotada. Se permiten entradas obsoletas
     * en la cola. A* añade O(V + E) para preparar y verificar sus estimaciones.
     */
    public Resultado calcular(String origen, String destino, Criterio criterio, Algoritmo algoritmo, Perfil perfil) {
        Vertice inicio = punto(origen);
        Vertice meta = punto(destino);
        if (criterio == null || algoritmo == null || perfil == null) {
            throw new IllegalArgumentException("Se requieren criterio, algoritmo y perfil.");
        }
        Map<Vertice, BigDecimal> estimaciones = algoritmo == Algoritmo.ASTAR && inicio != meta
                ? heuristica(meta, criterio, perfil) : Map.of();
        Map<Vertice, BigDecimal> mejores = new HashMap<>();
        Map<Vertice, Lado> anterior = new HashMap<>();
        PriorityQueue<Entrada> cola = new PriorityQueue<>(
                Comparator.comparing(Entrada::prioridad).thenComparingLong(Entrada::orden));
        long orden = 0;
        int expandidos = 0;
        int evaluadas = 0;
        mejores.put(inicio, BigDecimal.ZERO);
        cola.add(new Entrada(inicio, BigDecimal.ZERO, estimaciones.getOrDefault(inicio, BigDecimal.ZERO), orden++));
        while (!cola.isEmpty()) {
            Entrada actual = cola.remove();
            if (actual.acumulado().compareTo(mejores.get(actual.punto())) != 0) continue;
            expandidos++;
            if (actual.punto() == meta) {
                return reconstruir(inicio, meta, anterior, expandidos, evaluadas);
            }
            for (Lado lado : grafo.salidas(actual.punto().obtEtiqueta())) {
                evaluadas++;
                if (!lado.abierta() || !perfil.admite(lado.modo())) continue;
                Vertice siguiente = lado.obtVTerminal();
                BigDecimal nuevo = actual.acumulado().add(BigDecimal.valueOf(criterio.peso(lado)));
                BigDecimal mejor = mejores.get(siguiente);
                if (mejor != null && nuevo.compareTo(mejor) >= 0) continue;
                mejores.put(siguiente, nuevo);
                anterior.put(siguiente, lado);
                BigDecimal prioridad = nuevo.add(estimaciones.getOrDefault(siguiente, BigDecimal.ZERO));
                cola.add(new Entrada(siguiente, nuevo, prioridad, orden++));
            }
        }
        return Resultado.sinRuta(expandidos, evaluadas);
    }

    /** O(1) esperado con IDs de longitud acotada. */
    private Vertice punto(String id) {
        Vertice encontrado = grafo.buscarVertice(id);
        if (encontrado == null) throw new IllegalArgumentException("Ubicación desconocida: " + id);
        return encontrado;
    }

    /**
     * O(V + E) esperado en tiempo y espacio, incluidas las copias de Grafo.
     * Escala la distancia directa al destino usando el menor peso por km geográfico
     * que admite la red. Un mapa vacío equivale a h=0 para todos los puntos.
     */
    private Map<Vertice, BigDecimal> heuristica(Vertice meta, Criterio criterio, Perfil perfil) {
        List<Lado> lados = grafo.lados();
        double escala = Double.POSITIVE_INFINITY;
        for (Lado lado : lados) {
            if (!lado.abierta() || !perfil.admite(lado.modo())) continue;
            double km = kmDirectos(lado.obtVInicial(), lado.obtVTerminal());
            if (km > 0) escala = Math.min(escala, criterio.peso(lado) / km);
        }
        if (!Double.isFinite(escala) || escala == 0) return Map.of();
        if (criterio == Criterio.DISTANCIA) escala = Math.min(1, escala);
        escala = Math.nextDown(escala); // Redondeo conservador antes de multiplicar.

        Map<Vertice, BigDecimal> h = new HashMap<>();
        for (Vertice punto : grafo.vertices()) {
            double estimacion = kmDirectos(punto, meta) * escala;
            if (!Double.isFinite(estimacion)) return Map.of();
            h.put(punto, BigDecimal.valueOf(estimacion));
        }
        // Comprueba la consistencia con los valores efectivamente representados.
        // Al llegar al destino h=0 porque su distancia a sí mismo es cero.
        for (Lado lado : lados) {
            if (!lado.abierta() || !perfil.admite(lado.modo())) continue;
            BigDecimal inicial = h.get(lado.obtVInicial());
            BigDecimal terminal = h.get(lado.obtVTerminal());
            double peso = criterio.peso(lado);
            if (inicial.compareTo(BigDecimal.valueOf(peso).add(terminal)) > 0
                    || inicial.doubleValue() > peso + terminal.doubleValue()) return Map.of();
        }
        return h;
    }

    /** O(1). Distancia de arco en km entre dos coordenadas, mediante Haversine. */
    private static double kmDirectos(Vertice a, Vertice b) {
        double latA = Math.toRadians(a.latitud());
        double latB = Math.toRadians(b.latitud());
        double senoLat = Math.sin((latB - latA) / 2);
        double senoLon = Math.sin(Math.toRadians(b.longitud() - a.longitud()) / 2);
        double valor = senoLat * senoLat + Math.cos(latA) * Math.cos(latB) * senoLon * senoLon;
        return 2 * 6371.0 * Math.asin(Math.sqrt(Math.min(1, Math.max(0, valor))));
    }

    /** O(K) en tiempo esperado y espacio para una ruta de K conexiones. */
    private static Resultado reconstruir(Vertice inicio, Vertice meta, Map<Vertice, Lado> anterior,
                                         int expandidos, int evaluadas) {
        List<Lado> tramos = new ArrayList<>();
        for (Vertice punto = meta; punto != inicio; ) {
            Lado lado = anterior.get(punto);
            tramos.add(lado);
            punto = lado.obtVInicial();
        }
        Collections.reverse(tramos);
        return Resultado.deTramos(tramos, expandidos, evaluadas);
    }

    /** O(1) con precisión acotada. Evita presentar infinito como total del itinerario. */
    private static double totalFinito(BigDecimal suma) {
        double resultado = suma.doubleValue();
        if (!Double.isFinite(resultado)) {
            throw new IllegalArgumentException("Un total de la ruta excede el máximo numérico admitido.");
        }
        return resultado;
    }
}
