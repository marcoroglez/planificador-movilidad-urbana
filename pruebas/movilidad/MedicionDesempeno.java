package movilidad;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import movilidad.PlanificadorRutas.Algoritmo;
import movilidad.PlanificadorRutas.Criterio;
import movilidad.PlanificadorRutas.Perfil;
import movilidad.PlanificadorRutas.Resultado;

/** Experimento repetible con dos vistas de la misma red y el motor que utiliza la web. */
public final class MedicionDesempeno {
    private static final int CALENTAMIENTO = 300;
    private static final int MUESTRAS = 201; // Cantidad impar para tener un valor central.

    private record Viaje(String origen, String destino, Criterio criterio, Perfil perfil) { }
    private record Muestra(Resultado resultado, long nanos) { }

    public static void main(String[] args) throws Exception {
        List<Viaje> viajes = List.of(
                new Viaje("BEL", "HID", Criterio.TIEMPO, Perfil.PUBLICO),
                new Viaje("ZOC", "BAL", Criterio.TIEMPO, Perfil.PUBLICO),
                new Viaje("ZOC", "REV", Criterio.DISTANCIA, Perfil.PUBLICO),
                new Viaje("ZOC", "HID", Criterio.TIEMPO, Perfil.AUTOMOVIL),
                new Viaje("ZOC", "HID", Criterio.DISTANCIA, Perfil.PIE),
                new Viaje("BEL", "AIS", Criterio.TIEMPO, Perfil.PUBLICO));
        CargadorRed.Red red = CargadorRed.cargar(Path.of(args[0]));
        SimulacionTrafico simulacion = new SimulacionTrafico(red);
        System.out.printf("Red: %s | archivo: %s | %d ubicaciones, %d conexiones dirigidas%n",
                red.nombre(), Path.of(args[0]).getFileName(), red.grafo().vertices().size(), red.grafo().lados().size());
        System.out.printf("Java %s | %s %s | calentamiento: %d | muestras por algoritmo y caso: %d%n",
                System.getProperty("java.version"), System.getProperty("os.name"),
                System.getProperty("os.arch"), CALENTAMIENTO, MUESTRAS);
        System.out.println("Tiempo de cálculo en microsegundos (µs); la duración del viaje se expresa en minutos.");
        System.out.println("Paso | viaje | perfil | criterio | óptimo | algoritmo | expandidos | tramos evaluados | mediana (µs)");
        for (var vista : List.of(simulacion.vista(), simulacion.avanzar())) {
            PlanificadorRutas motor = new PlanificadorRutas(vista.red().grafo());
            for (Viaje viaje : viajes) {
                comparar(motor, viaje, vista.paso());
            }
        }
        System.out.printf("Verificados: %d casos en dos pasos. Coinciden en el óptimo o en la ausencia de ruta.%n",
                2 * viajes.size());
    }

    /** Alterna el primer algoritmo en cada par y comprueba la concordancia fuera del intervalo medido. */
    private static void comparar(PlanificadorRutas motor, Viaje viaje, long paso) {
        long[] tiemposDijkstra = new long[MUESTRAS];
        long[] tiemposAstar = new long[MUESTRAS];
        for (int i = -CALENTAMIENTO; i < MUESTRAS; i++) {
            boolean primeroDijkstra = i % 2 == 0;
            Muestra primera = ejecutar(motor, viaje, primeroDijkstra ? Algoritmo.DIJKSTRA : Algoritmo.ASTAR);
            Muestra segunda = ejecutar(motor, viaje, primeroDijkstra ? Algoritmo.ASTAR : Algoritmo.DIJKSTRA);
            Muestra dijkstra = primeroDijkstra ? primera : segunda;
            Muestra astar = primeroDijkstra ? segunda : primera;
            Resultado d = dijkstra.resultado();
            Resultado a = astar.resultado();
            if (d.encontrada() != a.encontrada() || Double.compare(peso(d, viaje), peso(a, viaje)) != 0) {
                throw new IllegalStateException("Los algoritmos discrepan en el paso " + paso + ": " + viaje);
            }
            if (i >= 0) {
                tiemposDijkstra[i] = dijkstra.nanos();
                tiemposAstar[i] = astar.nanos();
            }
            if (i == MUESTRAS - 1) {
                imprimir(paso, viaje, "Dijkstra", d, tiemposDijkstra);
                imprimir(paso, viaje, "A*", a, tiemposAstar);
            }
        }
    }

    private static Muestra ejecutar(PlanificadorRutas motor, Viaje viaje, Algoritmo algoritmo) {
        long inicio = System.nanoTime();
        Resultado resultado = motor.calcular(viaje.origen(), viaje.destino(), viaje.criterio(), algoritmo, viaje.perfil());
        return new Muestra(resultado, System.nanoTime() - inicio);
    }

    private static double peso(Resultado resultado, Viaje viaje) {
        return viaje.criterio() == Criterio.TIEMPO ? resultado.tiempoMin() : resultado.distanciaKm();
    }

    private static void imprimir(long paso, Viaje viaje, String algoritmo, Resultado resultado, long[] tiempos) {
        Arrays.sort(tiempos);
        double medianaUs = tiempos[tiempos.length / 2] / 1000.0;
        String unidad = viaje.criterio() == Criterio.TIEMPO ? "min" : "km";
        String optimo = resultado.encontrada()
                ? String.format(Locale.ROOT, "%.2f %s", peso(resultado, viaje), unidad) : "sin ruta";
        System.out.printf(Locale.ROOT, "%d | %s→%s | %s | %s | %s | %s | %d | %d | %.3f%n",
                paso, viaje.origen(), viaje.destino(), viaje.perfil(), viaje.criterio(), optimo,
                algoritmo, resultado.expandidos(), resultado.evaluadas(), medianaUs);
    }
}
