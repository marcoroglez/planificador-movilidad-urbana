package movilidad;

import java.text.Normalizer;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Consultas de una red dirigida. El orden de las estaciones y sus salidas es el del archivo.
 * V y E cuentan todos los puntos y tramos. Va y Ea cuentan los puntos alcanzados y
 * sus tramos salientes, incluidos los cerrados que se inspeccionan. Las cotas de los
 * recorridos suponen una red fija, IDs de longitud acotada y acceso promedio a los mapas.
 */
public final class ExploradorRed {
    private static final Pattern MARCAS = Pattern.compile("\\p{M}+");
    private final Grafo grafo;

    /** O(1) en tiempo y espacio. Conserva la referencia a la red. */
    public ExploradorRed(Grafo grafo) {
        if (grafo == null) {
            throw new IllegalArgumentException("Se necesita un grafo.");
        }
        this.grafo = grafo;
    }

    /**
     * Coincidencia del ID completo o de una parte del nombre, en orden del archivo.
     * Con S caracteres entre IDs y nombres y Q en la consulta, el peor caso de
     * búsqueda de subcadenas cuesta O(Q + S * Q). El espacio es O(V + L + Q),
     * con L igual a la longitud del texto más largo y nombres en español.
     */
    public List<Vertice> buscar(String consulta) {
        String clave = consulta == null ? "" : normalizar(consulta);
        if (clave.isEmpty()) {
            throw new IllegalArgumentException("Escribe un ID o parte del nombre de una ubicación.");
        }
        List<Vertice> coincidencias = new ArrayList<>();
        for (Vertice punto : grafo.vertices()) {
            if (normalizar(punto.obtEtiqueta()).equals(clave)
                    || normalizar(punto.nombre()).contains(clave)) {
                coincidencias.add(punto);
            }
        }
        return List.copyOf(coincidencias);
    }

    /** O(L) en tiempo y espacio para un texto en español de L caracteres. */
    private static String normalizar(String texto) {
        String descompuesto = Normalizer.normalize(texto, Normalizer.Form.NFD);
        return MARCAS.matcher(descompuesto).replaceAll("").strip().toLowerCase(Locale.ROOT);
    }

    /** O(1) esperado con IDs acotados; un ID nuevo de L caracteres puede requerir O(L). */
    private Vertice origenPorId(String id) {
        Vertice origen = grafo.buscarVertice(id);
        if (origen == null) {
            throw new IllegalArgumentException("Ubicación de origen desconocida: " + id);
        }
        return origen;
    }

    /**
     * BFS por niveles. O(Va + Ea) en tiempo esperado y O(Va + d) en espacio,
     * incluida la copia temporal de hasta d salidas de un solo punto.
     */
    public List<Vertice> bfs(String origen) {
        Vertice inicio = origenPorId(origen);
        Set<Vertice> visitados = new LinkedHashSet<>();
        ArrayDeque<Vertice> cola = new ArrayDeque<>();
        visitados.add(inicio);
        cola.addLast(inicio);
        while (!cola.isEmpty()) {
            Vertice actual = cola.removeFirst();
            for (Lado lado : grafo.salidas(actual.obtEtiqueta())) {
                Vertice destino = lado.obtVTerminal();
                if (lado.abierta() && visitados.add(destino)) {
                    cola.addLast(destino);
                }
            }
        }
        return List.copyOf(visitados);
    }

    /**
     * DFS en profundidad. O(Va + Ea) en tiempo esperado y espacio máximo:
     * un mismo destino puede estar pendiente en la pila por varios tramos.
     */
    public List<Vertice> dfs(String origen) {
        Set<Vertice> visitados = new LinkedHashSet<>();
        ArrayDeque<Vertice> pila = new ArrayDeque<>();
        pila.push(origenPorId(origen));
        while (!pila.isEmpty()) {
            Vertice actual = pila.pop();
            if (!visitados.add(actual)) {
                continue;
            }
            List<Lado> salidas = grafo.salidas(actual.obtEtiqueta());
            // La primera salida del archivo queda arriba y se explora primero.
            for (int i = salidas.size() - 1; i >= 0; i--) {
                Lado lado = salidas.get(i);
                Vertice destino = lado.obtVTerminal();
                if (lado.abierta() && !visitados.contains(destino)) {
                    pila.push(destino);
                }
            }
        }
        return List.copyOf(visitados);
    }

    /** O(V + Ea) en tiempo esperado y O(V + d) en espacio, con d salidas máximas inspeccionadas por punto. */
    public List<Vertice> inalcanzablesDesde(String origen) {
        return inalcanzablesTras(bfs(origen));
    }

    /** O(V) en tiempo esperado y espacio. Reutiliza el recorrido que ya se mostró en la terminal. */
    List<Vertice> inalcanzablesTras(List<Vertice> alcanzables) {
        return fueraDe(new HashSet<>(alcanzables));
    }

    /** O(V + E) en tiempo esperado y espacio máximo, incluida la copia de lados del grafo. */
    public List<Vertice> aisladas() {
        Set<Vertice> conConexionAbierta = new HashSet<>();
        for (Lado lado : grafo.lados()) {
            if (lado.abierta()) {
                conConexionAbierta.add(lado.obtVInicial());
                conConexionAbierta.add(lado.obtVTerminal());
            }
        }
        return fueraDe(conConexionAbierta);
    }

    /** O(V) en tiempo esperado y espacio. Conserva el orden de inserción del grafo. */
    private List<Vertice> fueraDe(Set<Vertice> puntos) {
        List<Vertice> resultado = new ArrayList<>();
        for (Vertice punto : grafo.vertices()) {
            if (!puntos.contains(punto)) {
                resultado.add(punto);
            }
        }
        return List.copyOf(resultado);
    }
}
