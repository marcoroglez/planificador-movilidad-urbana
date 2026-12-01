package movilidad;

import java.math.BigDecimal;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import movilidad.PlanificadorRutas.Criterio;
import movilidad.PlanificadorRutas.Perfil;

/** Busca hasta dos viajes simples distintos del seleccionado, sobre una sola versión de la red. */
public final class RutasAlternativas {
    private final Grafo grafo;

    /** O(1). El llamador proporciona el mismo grafo que usó para la ruta principal. */
    public RutasAlternativas(Grafo grafo) {
        if (grafo == null) throw new IllegalArgumentException("Se necesita un grafo.");
        this.grafo = grafo;
    }

    /** Crear el peso o consultar sus campos cuesta O(1) con precisión y etiquetas acotadas. */
    private record Peso(int cambios, BigDecimal total, String ultimaLinea) implements Comparable<Peso> {
        /** O(1) con precisión acotada. Un empate conserva el orden de exploración. */
        public int compareTo(Peso otro) {
            int porCambios = Integer.compare(cambios, otro.cambios);
            return porCambios != 0 ? porCambios : total.compareTo(otro.total);
        }

        /** O(1) con nombres y precisión acotados. Una caminata conserva la línea anterior. */
        Peso sumar(Lado lado, Criterio medida, boolean contarCambios) {
            String linea = ultimaLinea;
            int nuevosCambios = cambios;
            if (contarCambios && lado.modo() == Modo.TRANSPORTE) {
                if (linea != null && !linea.equals(lado.linea())) nuevosCambios++;
                linea = lado.linea();
            }
            return new Peso(nuevosCambios, total.add(BigDecimal.valueOf(medida.peso(lado))), linea);
        }
    }

    /** O(1) para crear o acceder a los campos. La pila recuerda por qué salida continuar. */
    private record Marco(Vertice punto, Iterator<Lado> salidas, Peso peso) { }
    /** O(1) para agrupar una copia de la secuencia ya construida y su peso. */
    private record Opcion(List<Lado> tramos, Peso peso) { }

    /**
     * DFS de caminos simples con poda. Cada tramo se examina en orden de inserción. Los pesos
     * solo aumentan o permanecen iguales: una rama que ya empata o supera la segunda opción
     * completa no podrá desplazarla. Una conexión paralela cuenta como un tramo distinto.
     *
     * Sean P los prefijos simples examinados y V y E los tamaños del grafo. En el peor caso
     * O(V + E + P·(V + E)) tiempo esperado: se inspeccionan salidas y se copian caminos de hasta
     * V puntos. P puede crecer factorialmente en un grafo completo y con los servicios paralelos.
     * Espacio O(V + E): las copias de salidas de la pila pertenecen a puntos distintos y solo
     * se conservan dos opciones completas. Se supone precisión acotada y mapas de acceso esperado O(1).
     */
    public List<List<Lado>> calcular(String origen, String destino, String criterio,
                                     Perfil perfil, List<Lado> principal) {
        Vertice inicio = grafo.buscarVertice(origen);
        Vertice meta = grafo.buscarVertice(destino);
        if (inicio == null || meta == null || perfil == null || principal == null || criterio == null) {
            throw new IllegalArgumentException("Las alternativas necesitan extremos, criterio, perfil y ruta principal.");
        }
        boolean contarCambios = criterio.equals("TRANSBORDOS");
        Criterio medida = contarCambios ? Criterio.TIEMPO : Criterio.valueOf(criterio);
        if (contarCambios && perfil != Perfil.PUBLICO) {
            throw new IllegalArgumentException("Los transbordos corresponden al perfil público.");
        }
        // Una principal vacía representa un viaje de cero tramos o una consulta sin ruta.
        if (inicio == meta || principal.isEmpty()) return List.of();

        Set<Vertice> llegan = lleganAlDestino(meta, perfil);
        if (!llegan.contains(inicio)) return List.of();
        ArrayList<Lado> camino = new ArrayList<>();
        Set<Vertice> enCamino = new HashSet<>();
        ArrayDeque<Marco> pila = new ArrayDeque<>();
        List<Opcion> mejores = new ArrayList<>(2);
        enCamino.add(inicio);
        pila.push(marco(inicio, new Peso(0, BigDecimal.ZERO, null)));
        while (!pila.isEmpty()) {
            Marco actual = pila.peek();
            if (!actual.salidas().hasNext()) {
                pila.pop();
                enCamino.remove(actual.punto());
                if (!camino.isEmpty()) camino.remove(camino.size() - 1);
                continue;
            }
            Lado lado = actual.salidas().next();
            Vertice siguiente = lado.obtVTerminal();
            if (!lado.abierta() || !perfil.admite(lado.modo()) || enCamino.contains(siguiente)
                    || !llegan.contains(siguiente)) continue;
            Peso peso = actual.peso().sumar(lado, medida, contarCambios);
            if (mejores.size() == 2 && peso.compareTo(mejores.get(1).peso()) >= 0) continue;
            camino.add(lado);
            if (siguiente == meta) {
                if (!mismaSecuencia(camino, principal)) guardar(mejores, camino, peso);
                camino.remove(camino.size() - 1);
            } else {
                enCamino.add(siguiente);
                pila.push(marco(siguiente, peso));
            }
        }
        return mejores.stream().map(Opcion::tramos).toList();
    }

    /** O(d) para copiar las d salidas del punto. */
    private Marco marco(Vertice punto, Peso peso) {
        return new Marco(punto, grafo.salidas(punto.obtEtiqueta()).iterator(), peso);
    }

    /** O(V + E) esperado en tiempo y espacio. Recorre al revés solo tramos permitidos. */
    private Set<Vertice> lleganAlDestino(Vertice meta, Perfil perfil) {
        Map<Vertice, List<Vertice>> entradas = new HashMap<>();
        for (Lado tramo : grafo.lados()) {
            if (tramo.abierta() && perfil.admite(tramo.modo())) {
                entradas.computeIfAbsent(tramo.obtVTerminal(), punto -> new ArrayList<>()).add(tramo.obtVInicial());
            }
        }
        Set<Vertice> llegan = new HashSet<>();
        ArrayDeque<Vertice> pendientes = new ArrayDeque<>();
        llegan.add(meta);
        pendientes.add(meta);
        while (!pendientes.isEmpty()) {
            for (Vertice anterior : entradas.getOrDefault(pendientes.remove(), List.of())) {
                if (llegan.add(anterior)) pendientes.add(anterior);
            }
        }
        return llegan;
    }

    /** O(K) con IDs acotados para comparar dos itinerarios de K tramos por sus IDs. */
    private static boolean mismaSecuencia(List<Lado> a, List<Lado> b) {
        if (a.size() != b.size()) return false;
        for (int i = 0; i < a.size(); i++) {
            if (!a.get(i).id().equals(b.get(i).id())) return false;
        }
        return true;
    }

    /** O(K) en tiempo y espacio para copiar K tramos. La lista mantiene dos opciones ordenadas. */
    private static void guardar(List<Opcion> mejores, List<Lado> camino, Peso peso) {
        int posicion = 0;
        while (posicion < mejores.size() && peso.compareTo(mejores.get(posicion).peso()) >= 0) posicion++;
        if (mejores.size() == 2) mejores.remove(1); // El llamador ya descartó los pesos peores o iguales.
        mejores.add(posicion, new Opcion(List.copyOf(camino), peso));
    }
}
