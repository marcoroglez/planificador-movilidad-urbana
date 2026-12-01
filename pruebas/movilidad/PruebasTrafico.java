package movilidad;

import java.io.IOException;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicLong;

/** Comprueba el tráfico mediante un reloj de prueba que se puede adelantar sin esperar. */
public final class PruebasTrafico {
    private static final long SEGUNDO = 1_000_000_000L;
    private static int aprobadas;

    /** O(1). Punto de entrada estático. */
    private PruebasTrafico() { }

    /** O(B + V + E) esperado para el número fijo de escenarios. B incluye los bytes del JSON. */
    public static void main(String[] args) throws IOException {
        aprobadas = 0;
        CargadorRed.Red cdmx = CargadorRed.cargar(Path.of("datos", "cdmx.json"));
        edicionYPasos(cdmx);
        relojAutomatico(cdmx);
        otraRed();
        numerosGrandes();
        System.out.println("Total de comprobaciones de tráfico: " + aprobadas);
    }

    /** O(V + E) esperado por copia de la red; contiene un número fijo de cambios. */
    private static void edicionYPasos(CargadorRed.Red cdmx) {
        SimulacionTrafico s = new SimulacionTrafico(cdmx);
        SimulacionTrafico.Vista inicial = s.vista();
        comprobar(inicial.paso() == 0 && inicial.version() == 0 && !inicial.automatico()
                && s.vista() == inicial, "arranca en pausa y reutiliza la vista entre lecturas");
        comprobar(inicial.red().grafo() != cdmx.grafo()
                && inicial.red().grafo().buscarVertice("BEL") != cdmx.grafo().buscarVertice("BEL")
                && lado(inicial, "T01").tiempoActualMin() == 4
                && lado(inicial, "A01").factorTrafico() == 1.5,
                "los pesos iniciales coinciden con el archivo y los vértices son independientes");

        SimulacionTrafico.Vista cerrada = s.modificar("T01", false, null);
        comprobar(cerrada.version() > inicial.version() && !lado(cerrada, "T01").abierta()
                && lado(inicial, "T01").abierta() && cdmx.grafo().buscarLado("T01").abierta(),
                "un cierre crea otra versión y conserva las redes anteriores");
        comprobar(s.modificar("T01", false, null) == cerrada, "repetir el mismo cierre conserva la versión");

        SimulacionTrafico.Vista paso = s.avanzar();
        comprobar(paso.paso() == 1 && !lado(paso, "T01").abierta() && lado(paso, "T01").tiempoActualMin() == 14
                && lado(paso, "P01").tiempoActualMin() == 12 && lado(paso, "T01").distanciaKm() == 1,
                "los vehículos cambian en el primer paso, la caminata conserva su tiempo y el cierre persiste");
        comprobar(lado(cerrada, "T01").tiempoActualMin() == 4, "la vista tomada antes del paso conserva su tiempo");

        SimulacionTrafico.Vista editada = s.modificar("T01", true, 2.0);
        comprobar(lado(editada, "T01").abierta() && lado(editada, "T01").tiempoActualMin() == 2
                && editada.version() == paso.version() + 1,
                "la reapertura y el nuevo tiempo se publican juntos");
        comprobar(lado(s.avanzar(), "T01").tiempoActualMin() == 7,
                "el tiempo escrito se usa como nueva base al avanzar");
        s.modificar("P01", null, 9.25);
        comprobar(lado(s.avanzar(), "P01").tiempoActualMin() == 9.25 && lado(s.vista(), "P01").factorTrafico() == 1,
                "una edición de caminata mantiene su tiempo al avanzar y su factor vale uno");
        SimulacionTrafico.Vista antes = s.vista();
        rechazar(() -> s.modificar("T01", false, Double.NaN));
        rechazar(() -> s.modificar("T01", false, -1.0));
        rechazar(() -> s.modificar("T01", true, Double.POSITIVE_INFINITY));
        rechazar(() -> s.modificar("NO-EXISTE", true, 5.0));
        rechazar(() -> s.modificar("P01", null, null));
        comprobar(s.vista() == antes && lado(s.vista(), "T01").abierta(),
                "las ediciones inválidas no cambian ni la versión ni el estado de apertura");

        SimulacionTrafico.Vista restaurada = s.restablecer();
        comprobar(restaurada.version() > antes.version() && restaurada.paso() == 0 && !restaurada.automatico()
                && lado(restaurada, "T01").tiempoActualMin() == 4 && !lado(restaurada, "A03").abierta()
                && lado(restaurada, "P01").tiempoActualMin() == 12 && s.restablecer() == restaurada,
                "restablecer recupera los cierres y tiempos originales y reinicia el paso");
        comprobar(lado(s.avanzar(), "T01").tiempoActualMin() == lado(paso, "T01").tiempoActualMin(),
                "repetir el primer paso produce exactamente los mismos tiempos");
    }

    /** O(V + E) esperado para un número fijo de operaciones, incluso al saltar 50 000 intervalos. */
    private static void relojAutomatico(CargadorRed.Red red) {
        AtomicLong reloj = new AtomicLong();
        SimulacionTrafico s = new SimulacionTrafico(red, reloj::get);
        reloj.addAndGet(30 * SEGUNDO);
        comprobar(s.vista().paso() == 0, "el tiempo transcurrido en pausa no avanza la simulación");
        SimulacionTrafico.Vista alIniciar = s.automatico(true);
        reloj.addAndGet(10 * SEGUNDO - 1);
        comprobar(s.automatico(true) == alIniciar && s.vista().paso() == 0,
                "activar otra vez no retrasa el vencimiento del intervalo");
        reloj.incrementAndGet();
        comprobar(s.vista().paso() == 1 && lado(s.vista(), "T01").tiempoActualMin() == 14,
                "a los diez segundos se aplica el mismo paso que con el botón manual");
        reloj.addAndGet(500_000 * SEGUNDO + 5 * SEGUNDO);
        comprobar(s.vista().paso() == 50_001, "una lectura recupera en bloque todos los intervalos transcurridos");
        reloj.addAndGet(5 * SEGUNDO);
        comprobar(s.vista().paso() == 50_002, "el resto del intervalo se conserva entre lecturas");
        SimulacionTrafico.Vista pausa = s.automatico(false);
        reloj.addAndGet(50 * SEGUNDO);
        comprobar(s.vista() == pausa, "pausar congela la red aunque el reloj siga avanzando");
        s.automatico(true);
        reloj.addAndGet(9 * SEGUNDO);
        comprobar(s.avanzar().paso() == 50_003, "el botón manual también funciona en automático");
        reloj.addAndGet(SEGUNDO);
        comprobar(s.vista().paso() == 50_004, "el paso manual deja intacto el próximo intervalo automático");
        SimulacionTrafico.Vista restaurada = s.restablecer();
        reloj.addAndGet(20 * SEGUNDO);
        comprobar(!restaurada.automatico() && restaurada.paso() == 0 && s.vista() == restaurada,
                "restablecer en automático deja el reloj pausado");
    }

    /** O(B + V + E) esperado para el JSON y su grafo. */
    private static void otraRed() throws IOException {
        CargadorRed.Red red = CargadorRed.cargar(Path.of("datos", "red-minima.json"));
        SimulacionTrafico s = new SimulacionTrafico(red);
        SimulacionTrafico.Vista paso = s.avanzar();
        comprobar(paso.red().grafo().vertices().size() == 2 && lado(paso, "P100").tiempoActualMin() == 6
                && paso.red().grafo().salidas("NOR").isEmpty(), "la segunda red conserva sus IDs y su sentido");
        s.modificar("P100", false, 0.0);
        comprobar(!lado(s.vista(), "P100").abierta() && lado(s.vista(), "P100").tiempoActualMin() == 0,
                "se admite tiempo cero y cierre en una red intercambiada");
    }

    /** O(1) para la red fija con una arista de peso extremo. */
    private static void numerosGrandes() {
        Grafo g = new Grafo();
        Vertice a = new Vertice("A", "A", 0, 0);
        g.agregarVertice(a);
        g.agregarLado(new Lado("EXT", a, a, Modo.AUTOMOVIL, null, 1, Double.MAX_VALUE, 0, 1, true));
        SimulacionTrafico s = new SimulacionTrafico(new CargadorRed.Red("Extremos", g));
        s.avanzar();
        comprobar(lado(s.avanzar(), "EXT").tiempoActualMin() == Double.MAX_VALUE,
                "la congestión evita que un tiempo finito extremo se convierta en infinito");
    }

    /** O(1) esperado con los IDs cortos de prueba. */
    private static Lado lado(SimulacionTrafico.Vista vista, String id) {
        return vista.red().grafo().buscarLado(id);
    }

    /** Costo de la modificación más O(1) para comprobar su error. */
    private static void rechazar(Runnable accion) {
        try {
            accion.run();
        } catch (IllegalArgumentException esperada) {
            return;
        }
        throw new AssertionError("Se aceptó una edición inválida.");
    }

    /** O(1) por caso con mensajes acotados. */
    private static void comprobar(boolean condicion, String caso) {
        if (!condicion) throw new AssertionError(caso);
        aprobadas++;
        System.out.println("OK  " + caso);
    }
}
