package movilidad;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Grafo dirigido con listas de adyacencia. Almacena O(V + E) referencias.
 * V cuenta ubicaciones y E cuenta conexiones, incluidos servicios paralelos.
 * Para los índices por ID se indica el tiempo promedio con buena dispersión.
 * L es la longitud máxima de los IDs utilizados por una llamada.
 */
public final class Grafo {
    private final Map<String, Vertice> verticesPorId = new LinkedHashMap<>();
    private final Map<String, Lado> ladosPorId = new LinkedHashMap<>();
    private final Map<Vertice, List<Lado>> salidasPorVertice = new LinkedHashMap<>();

    /** O(1). Crea una red vacía. */
    public Grafo() { }

    /** O(1) amortizado esperado para IDs acotados, u O(L) incluyendo el texto. */
    public synchronized void agregarVertice(Vertice vertice) {
        if (vertice == null) {
            throw new IllegalArgumentException("La ubicación es obligatoria.");
        }
        String id = vertice.obtEtiqueta();
        if (verticesPorId.containsKey(id)) {
            throw new IllegalArgumentException("ID de ubicación repetido: " + id);
        }
        vertice.registrarEnGrafo();
        verticesPorId.put(id, vertice);
        salidasPorVertice.put(vertice, new ArrayList<>());
    }

    /** O(1) amortizado esperado para IDs acotados, u O(L) incluyendo el texto. */
    public synchronized void agregarLado(Lado lado) {
        if (lado == null) {
            throw new IllegalArgumentException("La conexión es obligatoria.");
        }
        if (ladosPorId.containsKey(lado.id())) {
            throw new IllegalArgumentException("ID de conexión repetido: " + lado.id());
        }
        Vertice origen = lado.obtVInicial();
        Vertice destino = lado.obtVTerminal();
        if (verticesPorId.get(origen.obtEtiqueta()) != origen
                || verticesPorId.get(destino.obtEtiqueta()) != destino) {
            throw new IllegalArgumentException("Los extremos deben pertenecer a este grafo: " + lado.id());
        }
        ladosPorId.put(lado.id(), lado);
        salidasPorVertice.get(origen).add(lado);
        origen.incGradoExt();
        destino.incGradoInt();
    }

    /** O(1) esperado para IDs acotados, u O(L) con el texto. Un ID ausente devuelve null. */
    public synchronized Vertice buscarVertice(String id) { return verticesPorId.get(id); }

    /** O(1) esperado para IDs acotados, u O(L) con el texto. Un ID ausente devuelve null. */
    public synchronized Lado buscarLado(String id) { return ladosPorId.get(id); }

    /** O(V) en tiempo y espacio. Copia inmutable en orden de inserción. */
    public synchronized List<Vertice> vertices() { return List.copyOf(verticesPorId.values()); }

    /** O(E) en tiempo y espacio. Copia inmutable en orden de inserción. */
    public synchronized List<Lado> lados() { return List.copyOf(ladosPorId.values()); }

    /** O(L + d) esperado en tiempo y O(d) en espacio para copiar las d salidas en orden de inserción. */
    public synchronized List<Lado> salidas(String id) {
        Vertice vertice = verticesPorId.get(id);
        if (vertice == null) {
            throw new IllegalArgumentException("Ubicación desconocida: " + id);
        }
        return List.copyOf(salidasPorVertice.get(vertice));
    }
}
