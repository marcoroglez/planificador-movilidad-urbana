// El servidor es dueño del reloj. Cada pestaña consulta su versión, incluso en pausa,
// para enterarse de una reapertura o una edición realizada en otra pestaña.
export function crearPanelTrafico(alCambiarVersion) {
    const porId = id => document.getElementById(id);
    const panel = porId("simulacion"), editor = porId("editor-tramos");
    const selector = porId("tramo-editar"), tiempo = porId("minutos-tramo");
    const automatico = porId("automatico-trafico"), avanzar = porId("avanzar-trafico");
    const cerrar = porId("abrir-cerrar"), aviso = porId("aviso-trafico");
    let red, tramos = new Map(), enviando = false, consultando = false, tiempoEditado = false;

    function mostrarTramo() {
        const t = tramos.get(selector.value);
        porId("estado-tramo").textContent = t ? (t.abierta ? "Tramo abierto" : "Tramo cerrado") : "Sin conexiones";
        cerrar.textContent = t?.abierta ? "Cerrar tramo" : "Reabrir tramo";
        if (!tiempoEditado) tiempo.value = t ? t.tiempoMin : "";
        for (const b of [cerrar, selector, tiempo, porId("aplicar-minutos")]) b.disabled = !t || enviando;
    }

    function actualizar(nueva) {
        if (nueva.version === undefined) return;
        const primera = !red;
        red = nueva;
        panel.hidden = false;
        tramos = new Map(red.aristas.map(t => [t.id, t]));
        if (primera) {
            const nombres = new Map(red.vertices.map(v => [v.id, v.nombre]));
            for (const t of red.aristas) {
                selector.add(new Option(t.id + " · " + nombres.get(t.origen) + " → " + nombres.get(t.destino), t.id));
            }
        }
        porId("paso-trafico").textContent = "Paso " + red.paso + " · Versión " + red.version;
        porId("modo-trafico").textContent = red.automatico ? "Automático · cada 10 s" : "En pausa";
        porId("modo-trafico").classList.toggle("en-marcha", red.automatico);
        automatico.textContent = red.automatico ? "Pausar automático" : "Iniciar automático";
        automatico.setAttribute("aria-pressed", String(red.automatico));
        for (const b of [automatico, avanzar, porId("reiniciar-trafico")]) b.disabled = enviando;
        mostrarTramo();
    }

    async function enviar(recurso, datos) {
        if (!red || enviando) return;
        enviando = true;
        actualizar(red);
        aviso.textContent = "";
        try {
            const http = await fetch("/api/" + recurso, {
                method:"POST", headers:{"Content-Type":"application/json"}, body:JSON.stringify(datos)
            });
            const estado = await http.json();
            if (!http.ok) throw new Error(estado.error || "No se pudo aplicar el cambio.");
            if (datos.tiempoMin !== undefined || datos.accion === "restablecer") tiempoEditado = false;
            await alCambiarVersion(estado.version);
        } catch (error) {
            aviso.textContent = error.message;
        } finally {
            enviando = false;
            actualizar(red);
        }
    }

    async function comprobarVersion() {
        if (!red || enviando || consultando || document.hidden) return;
        consultando = true;
        try {
            const http = await fetch("/api/estado");
            if (!http.ok) throw new Error();
            const estado = await http.json();
            await alCambiarVersion(estado.version);
            if (aviso.dataset.desconectado) {
                aviso.textContent = "";
                delete aviso.dataset.desconectado;
            }
        } catch {
            aviso.textContent = "No se pudo actualizar el tráfico. Comprueba que el servidor siga en ejecución.";
            aviso.dataset.desconectado = "1";
        } finally { consultando = false; }
    }

    porId("editar-tramos").addEventListener("click", () => {
        editor.hidden = !editor.hidden;
        porId("editar-tramos").setAttribute("aria-expanded", String(!editor.hidden));
    });
    selector.addEventListener("change", () => { tiempoEditado = false; mostrarTramo(); });
    tiempo.addEventListener("input", () => { tiempoEditado = true; });
    avanzar.addEventListener("click", () => enviar("simulacion", {accion:"avanzar"}));
    automatico.addEventListener("click", () => enviar("simulacion", {accion:red.automatico ? "pausar" : "automatico"}));
    porId("reiniciar-trafico").addEventListener("click", () => enviar("simulacion", {accion:"restablecer"}));
    cerrar.addEventListener("click", () => enviar("tramo", {id:selector.value, abierta:!tramos.get(selector.value).abierta}));
    porId("ajustar-minutos").addEventListener("submit", e => {
        e.preventDefault();
        if (Number.isFinite(tiempo.valueAsNumber)) enviar("tramo", {id:selector.value, tiempoMin:tiempo.valueAsNumber});
    });
    window.setInterval(comprobarVersion, 1000);
    document.addEventListener("visibilitychange", comprobarVersion);
    return actualizar;
}
