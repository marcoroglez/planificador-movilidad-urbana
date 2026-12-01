package movilidad;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

/** Ejemplos reproducibles de búsqueda, recorridos dirigidos y aislamiento. */
public final class PruebasEtapa2 {
    private static int aprobadas;

    /** O(1). La suite se ejecuta mediante main. */
    private PruebasEtapa2() { }

    /** O(B + V + E) esperado para B bytes y textos acotados, con un número fijo de casos. */
    public static void main(String[] args) throws IOException {
        aprobadas = 0;
        Grafo cdmx = CargadorRed.cargar(Path.of("datos", "cdmx.json")).grafo();
        Grafo minima = CargadorRed.cargar(Path.of("datos", "red-minima.json")).grafo();
        ejemplosCdmx(new ExploradorRed(cdmx));
        sentidoUnico(new ExploradorRed(minima));
        casosPequenos();
        System.out.println("Total de comprobaciones de la etapa 2: " + aprobadas);
    }

    /** O(V + E) esperado con IDs y nombres acotados; el número de consultas es fijo. */
    private static void ejemplosCdmx(ExploradorRed red) {
        esperar("buscar por parte del nombre admite mayúsculas y acentos omitidos",
                red.buscar("  VOLUCIOn  "), "REV");
        esperar("un nombre ausente produce una lista vacía", red.buscar("Observatorio"));
        esperar("BFS desde Bellas Artes visita a Hidalgo y Balderas antes de Revolución",
                red.bfs("BEL"), "BEL", "HID", "BAL", "REV");
        esperar("DFS profundiza por Hidalgo hasta Revolución antes de visitar Balderas",
                red.dfs("BEL"), "BEL", "HID", "REV", "BAL");
        esperar("desde Bellas Artes son inalcanzables Zócalo y la parada aislada",
                red.inalcanzablesDesde("BEL"), "ZOC", "AIS");
        esperar("la parada aislada es la única sin entradas ni salidas abiertas",
                red.aisladas(), "AIS");
        esperar("al cambiar el origen a Zócalo solo queda fuera la parada aislada",
                red.inalcanzablesDesde("ZOC"), "AIS");
        esperar("la salida cerrada de Revolución impide avanzar desde ahí",
                red.bfs("REV"), "REV");
        esperar("un recorrido desde un punto aislado incluye su origen",
                red.dfs("AIS"), "AIS");

        rechazar("consulta nula", () -> red.buscar(null));
        rechazar("consulta formada por espacios", () -> red.buscar("   "));
        rechazar("origen desconocido en BFS", () -> red.bfs("XX"));
        rechazar("origen desconocido en DFS", () -> red.dfs("XX"));
        rechazar("origen desconocido al consultar accesibilidad", () -> red.inalcanzablesDesde("XX"));
    }

    /** O(1) para la muestra fija de dos puntos y una conexión. */
    private static void sentidoUnico(ExploradorRed red) {
        esperar("SUR alcanza todos los destinos de la red mínima", red.inalcanzablesDesde("SUR"));
        esperar("NOR tiene entrada, pero desde NOR es imposible regresar a SUR",
                red.inalcanzablesDesde("NOR"), "SUR");
        esperar("ambos extremos de un tramo abierto cuentan como conectados", red.aisladas());
    }

    /** O(1) para este grafo fijo que incluye un lazo y una conexión cerrada. */
    private static void casosPequenos() {
        Grafo grafo = new Grafo();
        Vertice mirador = punto(grafo, "MIR", "Mirador del lago");
        Vertice lago = punto(grafo, "LAGO", "Lago central");
        Vertice muelle = punto(grafo, "FIN", "Muelle");
        Vertice cima = punto(grafo, "ALTO", "Cima");
        Vertice cerrado = punto(grafo, "CER", "Paso cerrado");
        Vertice plaza = punto(grafo, "PLZ", "Plaza circular");

        tramo(grafo, "1", mirador, lago, true);
        tramo(grafo, "2", mirador, muelle, true);
        tramo(grafo, "3", lago, muelle, true);
        tramo(grafo, "4", lago, cima, true);
        tramo(grafo, "5", mirador, cerrado, false);
        tramo(grafo, "6", plaza, plaza, true);
        ExploradorRed red = new ExploradorRed(grafo);

        esperar("la unión de ID y nombres conserva el orden y evita coincidencias duplicadas",
                red.buscar("lago"), "MIR", "LAGO");
        esperar("buscar por ID exacto admite minúsculas y espacios exteriores",
                red.buscar("  fin  "), "FIN");
        esperar("un fragmento que solo coincide con parte de un ID queda fuera", red.buscar("FI"));
        esperar("DFS sigue la salida de Lago a Muelle antes de explorar Cima",
                red.dfs("MIR"), "MIR", "LAGO", "FIN", "ALTO");
        esperar("un punto unido únicamente por un tramo cerrado queda aislado",
                red.aisladas(), "CER");
        esperar("un lazo abierto cuenta como conexión y se visita una sola vez", red.bfs("PLZ"), "PLZ");
        esperar("DFS también finaliza al encontrar el lazo", red.dfs("PLZ"), "PLZ");
    }

    /** O(1) esperado con los identificadores y nombres breves de la muestra. */
    private static Vertice punto(Grafo grafo, String id, String nombre) {
        Vertice vertice = new Vertice(id, nombre, 0, 0);
        grafo.agregarVertice(vertice);
        return vertice;
    }

    /** O(1) amortizado esperado para los datos de prueba. */
    private static void tramo(Grafo grafo, String id, Vertice origen, Vertice destino, boolean abierto) {
        grafo.agregarLado(new Lado(id, origen, destino, Modo.PIE, null, 1, 10, 0, 1, abierto));
    }

    /** O(K) con IDs breves: compara las K etiquetas y también verifica su orden. */
    private static void esperar(String descripcion, List<Vertice> resultado, String... esperados) {
        List<String> obtenidos = resultado.stream().map(Vertice::obtEtiqueta).toList();
        List<String> referencia = List.of(esperados);
        if (!obtenidos.equals(referencia)) {
            throw new AssertionError(descripcion + ". Se esperaba " + referencia + " y se obtuvo " + obtenidos);
        }
        aprobadas++;
        System.out.println("OK  " + descripcion);
    }

    /** Costo de la consulta rechazada más O(1) para registrar su resultado. */
    private static void rechazar(String descripcion, Runnable consulta) {
        try {
            consulta.run();
        } catch (IllegalArgumentException esperada) {
            aprobadas++;
            System.out.println("OK  se rechaza " + descripcion);
            return;
        }
        throw new AssertionError("Debió rechazarse " + descripcion);
    }
}
