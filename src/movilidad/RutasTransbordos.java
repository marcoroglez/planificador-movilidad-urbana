package movilidad;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

/** Dijkstra para viajes a pie y en transporte público. Primero minimiza cambios de línea y después minutos. */
public final class RutasTransbordos {
    /** O(1). Los totales y tramos corresponden al mismo viaje que el número de transbordos. */
    public record Resultado(PlanificadorRutas.Resultado ruta, int transbordos) { }

    /** O(1) con IDs de línea acotados. null indica que aún no se ha utilizado transporte. */
    private record Estado(Vertice punto, String ultimaLinea) { }

    /** O(1) para construirlo. Conserva el paso anterior y la conexión exacta usada para llegar. */
    private record Paso(Estado estado, int cambios, BigDecimal minutos, long orden, Paso anterior, Lado tramo) { }

    private static final Comparator<Paso> POR_COSTO = Comparator.comparingInt(Paso::cambios)
            .thenComparing(Paso::minutos);
    private final Grafo grafo;

    /** O(1) en tiempo y espacio. */
    public RutasTransbordos(Grafo grafo) {
        if (grafo == null) {
            throw new IllegalArgumentException("Se necesita un grafo para planificar transbordos.");
        }
        this.grafo = grafo;
    }

    /**
     * S es el número de estados alcanzados (punto, última línea) y T las salidas inspeccionadas
     * en esos estados, también las cerradas. Con claves y aritmética de tamaño acotado,
     * tiempo esperado O((S + T) log(2 + T)) y espacio O(S + T). Un punto puede aparecer
     * en varios estados y una entrada de cola anterior puede quedar obsoleta.
     */
    public Resultado calcular(String origen, String destino) {
        Vertice inicio = grafo.buscarVertice(origen);
        Vertice fin = grafo.buscarVertice(destino);
        if (inicio == null || fin == null) {
            throw new IllegalArgumentException("Se necesita un origen y un destino existentes: "
                    + origen + " y " + destino);
        }
        Map<Estado, Paso> mejores = new HashMap<>();
        PriorityQueue<Paso> pendientes = new PriorityQueue<>(POR_COSTO.thenComparingLong(Paso::orden));
        Paso partida = new Paso(new Estado(inicio, null), 0, BigDecimal.ZERO, 0, null, null);
        mejores.put(partida.estado(), partida);
        pendientes.add(partida);
        long orden = 0;
        int expandidos = 0;
        int evaluadas = 0;
        while (!pendientes.isEmpty()) {
            Paso actual = pendientes.remove();
            if (mejores.get(actual.estado()) != actual) {
                continue;
            }
            expandidos++;
            if (actual.estado().punto() == fin) {
                return new Resultado(PlanificadorRutas.Resultado.deTramos(
                        reconstruir(actual), expandidos, evaluadas), actual.cambios());
            }
            for (Lado tramo : grafo.salidas(actual.estado().punto().obtEtiqueta())) {
                evaluadas++;
                if (!tramo.abierta() || !PlanificadorRutas.Perfil.PUBLICO.admite(tramo.modo())) {
                    continue;
                }
                Paso siguiente = avanzar(actual, tramo, ++orden);
                Paso conocido = mejores.get(siguiente.estado());
                if (conocido == null || POR_COSTO.compare(siguiente, conocido) < 0) {
                    mejores.put(siguiente.estado(), siguiente);
                    pendientes.add(siguiente);
                }
            }
        }
        return new Resultado(PlanificadorRutas.Resultado.sinRuta(expandidos, evaluadas), 0);
    }

    /** O(1) para nombres de línea y precisión acotados. Caminar conserva la última línea abordada. */
    private static Paso avanzar(Paso actual, Lado tramo, long orden) {
        String linea = actual.estado().ultimaLinea();
        int cambios = actual.cambios();
        if (tramo.modo() == Modo.TRANSPORTE) {
            if (linea != null && !linea.equals(tramo.linea())) {
                cambios++;
            }
            linea = tramo.linea();
        }
        Estado estado = new Estado(tramo.obtVTerminal(), linea);
        BigDecimal minutos = actual.minutos().add(BigDecimal.valueOf(tramo.tiempoActualMin()));
        return new Paso(estado, cambios, minutos, orden, actual, tramo);
    }

    /** O(P) en tiempo y espacio para los P tramos del itinerario elegido. */
    private static List<Lado> reconstruir(Paso llegada) {
        List<Lado> tramos = new ArrayList<>();
        for (Paso paso = llegada; paso.anterior() != null; paso = paso.anterior()) {
            tramos.add(paso.tramo());
        }
        Collections.reverse(tramos);
        return tramos;
    }
}
