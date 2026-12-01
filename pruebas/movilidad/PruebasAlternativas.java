package movilidad;

import java.nio.file.Path;
import java.util.List;
import movilidad.PlanificadorRutas.Algoritmo;
import movilidad.PlanificadorRutas.Criterio;
import movilidad.PlanificadorRutas.Perfil;

/** Contrasta las alternativas con itinerarios cuyas sumas se pueden comprobar a mano. */
public final class PruebasAlternativas {
    private static int aprobadas;

    /** O(1). */
    private PruebasAlternativas() { }

    /** Costo de cargar el ejemplo y ejecutar un número fijo de consultas. */
    public static void main(String[] args) throws Exception {
        aprobadas = 0;
        casosCdmx(CargadorRed.cargar(Path.of("datos", "cdmx.json")).grafo());
        casosParalelos();
        casosActualizados();
        System.out.println("Total de comprobaciones de alternativas: " + aprobadas);
    }

    /** Un número fijo de consultas sobre la red de CDMX. */
    private static void casosCdmx(Grafo grafo) {
        RutasAlternativas alternativas = new RutasAlternativas(grafo);
        PlanificadorRutas plan = new PlanificadorRutas(grafo);
        List<Lado> rapido = plan.calcular("ZOC", "BAL", Criterio.TIEMPO, Algoritmo.ASTAR, Perfil.PUBLICO).tramos();
        esperar("las dos alternativas por tiempo tardan 16 y 22.5 minutos",
                alternativas.calcular("ZOC", "BAL", "TIEMPO", Perfil.PUBLICO, rapido),
                List.of(List.of("T03", "T01", "T04"), List.of("P03", "T05")));
        List<Lado> corto = plan.calcular("ZOC", "BAL", Criterio.DISTANCIA, Algoritmo.DIJKSTRA, Perfil.PUBLICO).tramos();
        esperar("por distancia las dos alternativas miden 2.7 y 3.4 km",
                alternativas.calcular("ZOC", "BAL", "DISTANCIA", Perfil.PUBLICO, corto),
                List.of(List.of("T03", "T05"), List.of("P03", "P01", "T04")));
        List<Lado> pocosCambios = new RutasTransbordos(grafo).calcular("ZOC", "BAL").ruta().tramos();
        esperar("una alternativa sin cambios queda antes que la más rápida con un cambio",
                alternativas.calcular("ZOC", "BAL", "TRANSBORDOS", Perfil.PUBLICO, pocosCambios),
                List.of(List.of("P03", "P01", "T04"), List.of("T03", "T05")));
        esperar("paralelos públicos conservan ID propio, automóvil queda fuera",
                alternativas.calcular("BEL", "HID", "TIEMPO", Perfil.PUBLICO, List.of(grafo.buscarLado("T01"))),
                List.of(List.of("P01")));
        esperar("sin alternativa de automóvil retorna una lista vacía",
                alternativas.calcular("BEL", "HID", "TIEMPO", Perfil.AUTOMOVIL, List.of(grafo.buscarLado("A01"))),
                List.of());
        esperar("origen igual a destino no ofrece ciclos",
                alternativas.calcular("BEL", "BEL", "DISTANCIA", Perfil.PUBLICO, List.of()), List.of());
        esperar("destino aislado no tiene alternativas",
                alternativas.calcular("BEL", "AIS", "TIEMPO", Perfil.PUBLICO, List.of()), List.of());
    }

    /** O(1) para esta red fija. Incluye empates, ciclos con peso cero y tramos paralelos. */
    private static void casosParalelos() {
        Grafo grafo = new Grafo();
        Vertice s = punto(grafo, "S"), m = punto(grafo, "M"), t = punto(grafo, "T");
        Lado directa = pie(grafo, "principal", s, t, 0, true);
        pie(grafo, "larga", s, t, 40, true);
        pie(grafo, "media", s, t, 20, true);
        Lado igual = pie(grafo, "empate", s, t, 0, true);
        pie(grafo, "primera", s, m, 1, true);
        pie(grafo, "vuelta", m, s, 0, true);
        pie(grafo, "lazo", m, m, 0, true);
        pie(grafo, "segunda", m, t, 1, true);
        pie(grafo, "igualPesoPosterior", s, t, 2, true);
        pie(grafo, "cerrada", s, t, 0, false);
        RutasAlternativas alternativas = new RutasAlternativas(grafo);
        esperar("desplaza opciones caras, evita ciclos de peso cero y desempata por orden del archivo",
                alternativas.calcular("S", "T", "DISTANCIA", Perfil.PIE, List.of(directa)),
                List.of(List.of("empate"), List.of("primera", "segunda")));
        esperar("si cambia la principal en un empate se excluye esa secuencia exacta",
                alternativas.calcular("S", "T", "DISTANCIA", Perfil.PIE, List.of(igual)),
                List.of(List.of("principal"), List.of("primera", "segunda")));
    }

    /** O(1) para los dos estados fijos. Cada consulta recibe las mismas aristas que su principal. */
    private static void casosActualizados() {
        Grafo original = dosServicios(true, 1);
        Grafo cerrado = dosServicios(false, 1);
        Grafo lento = dosServicios(true, 8);
        esperar("la caminata aparece como alternativa en la primera versión",
                alternativasDeTiempo(original), List.of(List.of("calle")));
        esperar("tras cerrar el servicio ya no se incluye como alternativa",
                alternativasDeTiempo(cerrado), List.of());
        esperar("tras aumentar el tiempo del servicio la caminata pasa a ser principal",
                alternativasDeTiempo(lento), List.of(List.of("bus")));
    }

    /** Costo de Dijkstra más la enumeración de alternativas. */
    private static List<List<Lado>> alternativasDeTiempo(Grafo grafo) {
        List<Lado> principal = new PlanificadorRutas(grafo).calcular("A", "B", Criterio.TIEMPO,
                Algoritmo.DIJKSTRA, Perfil.PUBLICO).tramos();
        return new RutasAlternativas(grafo).calcular("A", "B", "TIEMPO", Perfil.PUBLICO, principal);
    }

    /** O(1). Crea dos conexiones con extremos iguales y propiedades independientes. */
    private static Grafo dosServicios(boolean abierta, double factor) {
        Grafo grafo = new Grafo();
        Vertice a = punto(grafo, "A"), b = punto(grafo, "B");
        grafo.agregarLado(new Lado("bus", a, b, Modo.TRANSPORTE, "Verde", 1, 1, 3, factor, abierta));
        pie(grafo, "calle", a, b, 5, true);
        return grafo;
    }

    /** O(1) esperado con IDs acotados. */
    private static Vertice punto(Grafo grafo, String id) {
        Vertice punto = new Vertice(id, id, 0, 0);
        grafo.agregarVertice(punto);
        return punto;
    }

    /** O(1) esperado con IDs acotados. */
    private static Lado pie(Grafo grafo, String id, Vertice a, Vertice b, double peso, boolean abierta) {
        Lado lado = new Lado(id, a, b, Modo.PIE, null, peso, peso, 0, 1, abierta);
        grafo.agregarLado(lado);
        return lado;
    }

    /** O(K) para K tramos en las alternativas de la muestra. También comprueba el orden. */
    private static void esperar(String caso, List<List<Lado>> opciones, List<List<String>> esperadas) {
        List<List<String>> ids = opciones.stream()
                .map(ruta -> ruta.stream().map(Lado::id).toList()).toList();
        if (!ids.equals(esperadas)) throw new AssertionError(caso + ": se obtuvo " + ids);
        aprobadas++;
        System.out.println("OK  " + caso);
    }
}
