package movilidad;

/** Conexión dirigida. Dos servicios entre los mismos extremos conservan IDs propios. */
public final class Lado {
    private final String id;
    private final Vertice vInicial;
    private final Vertice vTerminal;
    private final Modo modo;
    private final String linea;
    private final double distanciaKm;
    private final double tiempoBaseMin;
    private final double costo;
    private final double factorTrafico;
    private final boolean abierta;

    /** O(|id| + |linea|) en tiempo para validar textos. Los pesos se comprueban en O(1). */
    public Lado(String id, Vertice origen, Vertice destino, Modo modo, String linea,
                double distanciaKm, double tiempoBaseMin, double costo,
                double factorTrafico, boolean abierta) {
        if (id == null || id.isBlank() || origen == null || destino == null || modo == null) {
            throw new IllegalArgumentException("La conexión necesita ID, origen, destino y modo.");
        }
        if (modo == Modo.TRANSPORTE && (linea == null || linea.isBlank())) {
            throw new IllegalArgumentException("El transporte necesita una línea: " + id);
        }
        if (modo != Modo.TRANSPORTE && linea != null) {
            throw new IllegalArgumentException("El modo " + modo + " requiere línea nula: " + id);
        }
        if (!Double.isFinite(distanciaKm) || distanciaKm < 0
                || !Double.isFinite(tiempoBaseMin) || tiempoBaseMin < 0
                || !Double.isFinite(costo) || costo < 0) {
            throw new IllegalArgumentException("Distancia, tiempo y costo deben ser finitos y no negativos: " + id);
        }
        if (!Double.isFinite(factorTrafico) || factorTrafico < 1
                || (modo == Modo.PIE && factorTrafico != 1)
                || !Double.isFinite(tiempoBaseMin * factorTrafico)) {
            throw new IllegalArgumentException("Factor de tráfico incompatible con el modo o el tiempo: " + id);
        }
        this.id = id;
        this.vInicial = origen;
        this.vTerminal = destino;
        this.modo = modo;
        this.linea = linea;
        this.distanciaKm = distanciaKm;
        this.tiempoBaseMin = tiempoBaseMin;
        this.costo = costo;
        this.factorTrafico = factorTrafico;
        this.abierta = abierta;
    }

    /** O(1). */
    public String id() { return id; }

    /** O(1). */
    public Vertice obtVInicial() { return vInicial; }

    /** O(1). */
    public Vertice obtVTerminal() { return vTerminal; }

    /** O(1). */
    public Modo modo() { return modo; }

    /** O(1). Devuelve null para tramos a pie o en automóvil. */
    public String linea() { return linea; }

    /** O(1). */
    public double distanciaKm() { return distanciaKm; }

    /** O(1). */
    public double tiempoBaseMin() { return tiempoBaseMin; }

    /** O(1). */
    public double costo() { return costo; }

    /** O(1). */
    public double factorTrafico() { return factorTrafico; }

    /** O(1). */
    public boolean abierta() { return abierta; }

    /** O(1). El tráfico multiplica el tiempo base de la conexión. */
    public double tiempoActualMin() { return tiempoBaseMin * factorTrafico; }
}
