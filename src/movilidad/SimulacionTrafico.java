package movilidad;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.LongSupplier;

/**
 * Publica una red completa por cambio. Una consulta conserva la red recibida aunque
 * otra petición avance el tráfico. Las cotas suponen IDs y nombres de longitud acotada.
 */
public final class SimulacionTrafico {
    public static final int INTERVALO_SEGUNDOS = 10;
    private static final long INTERVALO_NANOS = INTERVALO_SEGUNDOS * 1_000_000_000L;
    private static final double[] FACTORES = {1, 3.5, 1.4, 1.9, 1.2};

    /** O(1). La simulación nunca vuelve a modificar el grafo de una vista publicada. */
    public record Vista(CargadorRed.Red red, long version, long paso, boolean automatico) { }

    /** O(1). El tiempo escrito se aplica inmediatamente; el siguiente paso inicia un nuevo ciclo. */
    private record TiempoManual(double minutos, long pasoDeEdicion) { }

    private final String nombre;
    private final List<Vertice> vertices;
    private final List<Lado> lados;
    private final Set<String> aperturasInvertidas = new HashSet<>();
    private final Map<String, TiempoManual> tiempos = new HashMap<>();
    private final LongSupplier relojNanos;
    private long ultimoIntervalo;
    private Vista actual;

    /** O(V + E) en tiempo esperado y espacio. Conserva los datos de partida y publica la red en pausa. */
    public SimulacionTrafico(CargadorRed.Red red) {
        this(red, System::nanoTime);
    }

    /** O(V + E). Un reloj inyectable permite probar los diez segundos sin hacer esperar al usuario. */
    SimulacionTrafico(CargadorRed.Red red, LongSupplier relojNanos) {
        this.relojNanos = relojNanos;
        nombre = red.nombre();
        vertices = red.grafo().vertices();
        lados = red.grafo().lados();
        actual = new Vista(construirRed(0), 0, 0, false);
    }

    /** O(1) sin cambios. Si vencieron intervalos, materializa su último estado en O(V + E). */
    public synchronized Vista vista() {
        actualizarReloj(relojNanos.getAsLong());
        return actual;
    }

    /** O(V + E). Suma un paso manual y conserva la programación de los pasos automáticos. */
    public synchronized Vista avanzar() {
        vista();
        return publicarPaso(Math.addExact(actual.paso(), 1));
    }

    /** O(1), salvo O(V + E) si había un intervalo vencido. Reanudar empieza un intervalo completo. */
    public synchronized Vista automatico(boolean activo) {
        long ahora = relojNanos.getAsLong();
        actualizarReloj(ahora);
        if (actual.automatico() != activo) {
            ultimoIntervalo = ahora;
            actual = new Vista(actual.red(), actual.version() + 1, actual.paso(), activo);
        }
        return actual;
    }

    /**
     * O(V + E) en tiempo esperado y espacio al cambiar el tramo. Valida ambos campos antes de
     * escribirlos. El tiempo manual pasa a ser la base del tramo y se expresa en minutos actuales.
     */
    public synchronized Vista modificar(String id, Boolean abierta, Double tiempoMin) {
        if (actual.red().grafo().buscarLado(id) == null) {
            throw new IllegalArgumentException("Conexión desconocida: " + id);
        }
        if (abierta == null && tiempoMin == null) {
            throw new IllegalArgumentException("Indica el estado o el tiempo del tramo.");
        }
        if (tiempoMin != null && (!Double.isFinite(tiempoMin) || tiempoMin < 0)) {
            throw new IllegalArgumentException("El tiempo debe ser un número finito mayor o igual que cero.");
        }
        vista();
        Lado tramo = actual.red().grafo().buscarLado(id);
        boolean cambiaApertura = abierta != null && abierta != tramo.abierta();
        boolean cambiaTiempo = tiempoMin != null && tiempoMin != tramo.tiempoActualMin();
        if (!cambiaApertura && !cambiaTiempo) return actual;
        if (cambiaApertura) {
            if (!aperturasInvertidas.remove(id)) aperturasInvertidas.add(id);
        }
        if (cambiaTiempo) tiempos.put(id, new TiempoManual(tiempoMin, actual.paso()));
        return publicarPaso(actual.paso());
    }

    /** O(V + E) al restaurar. Recupera los valores del archivo y deja la simulación pausada. */
    public synchronized Vista restablecer() {
        if (actual.paso() == 0 && !actual.automatico() && aperturasInvertidas.isEmpty() && tiempos.isEmpty()) {
            return actual;
        }
        tiempos.clear();
        aperturasInvertidas.clear();
        actual = new Vista(construirRed(0), actual.version() + 1, 0, false);
        return actual;
    }

    /** O(1) o una sola reconstrucción O(V + E), incluso si pasaron miles de intervalos. */
    private void actualizarReloj(long ahora) {
        if (!actual.automatico()) return;
        long vencidos = (ahora - ultimoIntervalo) / INTERVALO_NANOS;
        if (vencidos > 0) {
            publicarPaso(Math.addExact(actual.paso(), vencidos));
            ultimoIntervalo += vencidos * INTERVALO_NANOS;
        }
    }

    /** O(V + E). Todos los pesos, estados y contadores del lote se publican juntos. */
    private Vista publicarPaso(long paso) {
        actual = new Vista(construirRed(paso), actual.version() + 1, paso, actual.automatico());
        return actual;
    }

    /** O(V + E) en tiempo esperado y espacio. Al copiar vértices se mantienen independientes sus grados. */
    private CargadorRed.Red construirRed(long paso) {
        Grafo copia = new Grafo();
        for (Vertice v : vertices) {
            copia.agregarVertice(new Vertice(v.obtEtiqueta(), v.nombre(), v.latitud(), v.longitud()));
        }
        for (int i = 0; i < lados.size(); i++) {
            Lado lado = lados.get(i);
            TiempoManual ajuste = tiempos.get(lado.id());
            double base = ajuste == null ? lado.tiempoBaseMin() : ajuste.minutos();
            double factor = ajuste == null ? lado.factorTrafico() : 1;
            long edad = paso - (ajuste == null ? 0 : ajuste.pasoDeEdicion());
            if (lado.modo() != Modo.PIE && edad > 0) {
                int fase = (int) (((edad - 1) % FACTORES.length + i) % FACTORES.length);
                factor = factorFinito(base, factor, FACTORES[fase]);
            }
            boolean abierta = aperturasInvertidas.contains(lado.id()) != lado.abierta();
            copia.agregarLado(new Lado(lado.id(), copia.buscarVertice(lado.obtVInicial().obtEtiqueta()),
                    copia.buscarVertice(lado.obtVTerminal().obtEtiqueta()), lado.modo(), lado.linea(),
                    lado.distanciaKm(), base, lado.costo(), factor, abierta));
        }
        return new CargadorRed.Red(nombre, copia);
    }

    /** O(1). Limita la congestión al mayor factor representable con un tiempo final finito. */
    private static double factorFinito(double base, double factorInicial, double multiplicador) {
        double factor = Math.min(Double.MAX_VALUE, factorInicial * multiplicador);
        if (!Double.isFinite(base * factor)) {
            factor = Double.MAX_VALUE / base;
            if (!Double.isFinite(base * factor)) factor = Math.nextDown(factor);
        }
        return factor;
    }
}
