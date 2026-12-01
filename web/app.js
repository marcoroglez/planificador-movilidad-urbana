import { dibujarGrafo } from "./grafo.js";
import { crearPanelTrafico } from "./dinamica.js";

const porId = id => document.getElementById(id);
const origen = porId("origen"), destino = porId("destino"), criterio = porId("criterio");
const algoritmo = porId("algoritmo"), detalles = porId("detalles"), estado = porId("estado");
const numero = new Intl.NumberFormat("es-MX", { maximumFractionDigits: 2 });
const tiempoMedido = new Intl.NumberFormat("es-MX", { maximumFractionDigits: 3 });
let red, puntos, tramos, respuesta, elegido = 0;
let vista = "rutas", foco = null, zoom = 1, revision = 0, revisionBusqueda = 0;
let ultimoAlgoritmo = "COMPARAR";
let consultaActiva = false, opcionRuta = 0;
const actualizarTrafico = crearPanelTrafico(sincronizarVersion);

function elemento(tipo, clase, texto) {
    const nodo = document.createElement(tipo);
    if (clase) nodo.className = clase;
    if (texto !== undefined) nodo.textContent = texto;
    return nodo;
}

function boton(texto, accion) {
    const nodo = elemento("button", "", texto);
    nodo.type = "button";
    nodo.addEventListener("click", accion);
    return nodo;
}

function mensaje(texto, error = false) {
    estado.textContent = texto;
    estado.classList.toggle("error", error);
}

async function consultar(recurso, parametros = {}) {
    const direccion = new URL("/api/" + recurso, location.origin);
    direccion.search = new URLSearchParams(parametros);
    const peticion = await fetch(direccion);
    const datos = await peticion.json();
    if (!peticion.ok) throw new Error(datos.error || "No se pudo consultar la red.");
    return datos;
}

function perfil() {
    return porId("consulta").elements.perfil.value;
}

function ajustarOpciones() {
    const admiteCambios = perfil() === "PUBLICO";
    criterio.querySelector('[value="TRANSBORDOS"]').disabled = !admiteCambios;
    if (!admiteCambios && criterio.value === "TRANSBORDOS") criterio.value = "TIEMPO";
    const porCambios = criterio.value === "TRANSBORDOS";
    if (porCambios && !algoritmo.disabled) ultimoAlgoritmo = algoritmo.value;
    if (porCambios) algoritmo.value = "DIJKSTRA";
    else if (algoritmo.disabled) algoritmo.value = ultimoAlgoritmo;
    algoritmo.disabled = porCambios;
}

function pintar() {
    if (!red) return;
    const principal = vista === "rutas" ? respuesta?.resultados[elegido] : null;
    const seleccion = opcionRuta > 0 ? principal?.alternativas[opcionRuta - 1] : principal;
    dibujarGrafo(porId("grafo"), red, {
        origen: origen.value, destino: vista === "rutas" ? destino.value : null,
        tramos: seleccion?.tramos || [], foco, zoom, alElegir: mostrarFicha
    });
    porId("alejar").disabled = zoom <= 1;
    porId("acercar").disabled = zoom >= 2.5;
}

function cerrarFicha() {
    foco = null;
    porId("ficha").hidden = true;
    porId("ficha").replaceChildren();
}

function mostrarFicha(id) {
    const v = puntos.get(id);
    if (!v) return;
    foco = id;
    const ficha = porId("ficha");
    ficha.replaceChildren(elemento("strong", "", v.nombre + " · " + id));
    function asignar(control) {
        control.value = id;
        cerrarFicha();
        calcular();
    }
    ficha.append(boton("Usar como origen", () => asignar(origen)));
    if (vista === "rutas") ficha.append(boton("Usar como destino", () => asignar(destino)));
    const cerrar = boton("Cerrar", () => { cerrarFicha(); pintar(); });
    ficha.append(cerrar);
    ficha.hidden = false;
    pintar();
}

function tarjeta(titulo, subtitulo) {
    const seccion = elemento("section", "panel resultado");
    seccion.append(elemento("h2", "", titulo));
    if (subtitulo) seccion.append(elemento("p", "meta", subtitulo));
    return seccion;
}

function metrica(valor, unidad, etiqueta) {
    const caja = elemento("div", "metrica");
    caja.append(elemento("strong", "", numero.format(valor) + (unidad ? " " + unidad : "")),
        elemento("span", "", etiqueta));
    return caja;
}

function imprimirRuta() {
    const principal = respuesta.resultados[elegido];
    const opciones = [principal, ...(principal.alternativas || [])];
    const r = opciones[opcionRuta];
    const seccion = tarjeta(opcionRuta ? "Itinerario alternativo " + opcionRuta : "Itinerario recomendado",
        puntos.get(origen.value).nombre + " → " + puntos.get(destino.value).nombre);
    if (!principal.encontrada) {
        seccion.append(elemento("p", "nota", "Sin ruta con las conexiones abiertas de este perfil."));
    } else {
        const metricas = elemento("div", "metricas");
        metricas.append(metrica(r.distanciaKm, "km", "Distancia"), metrica(r.tiempoMin, "min", "Tiempo"),
            metrica(r.costo, "MXN", "Costo"));
        if (r.transbordos !== null) metricas.append(metrica(r.transbordos, "", "Transbordos"));
        seccion.append(metricas);
        const lista = elemento("ol", "tramos");
        for (const id of r.tramos) {
            const t = tramos.get(id);
            const fila = elemento("li");
            const desc = elemento("div", "", puntos.get(t.origen).nombre + " → " + puntos.get(t.destino).nombre);
            const modo = t.linea ? "Línea " + t.linea : t.modo === "PIE" ? "A pie" : "Automóvil";
            desc.append(elemento("small", "", modo + " · " + numero.format(t.distanciaKm) + " km · " + numero.format(t.tiempoMin) + " min"));
            fila.append(elemento("span", "codigo-tramo", id), desc);
            lista.append(fila);
        }
        if (r.tramos.length) seccion.append(lista);
        else seccion.append(elemento("p", "nota", "Ya estás en el destino. El viaje tiene cero tramos."));
        if (opciones.length > 1) {
            const selector = elemento("div", "opciones-itinerario");
            selector.append(elemento("h3", "", "Opciones del viaje"));
            opciones.forEach((ruta, indice) => {
                const b = boton("", () => {
                    opcionRuta = indice;
                    imprimirRuta();
                    pintar();
                    detalles.querySelector('.opciones-itinerario [aria-pressed="true"]')?.focus({preventScroll:true});
                });
                b.dataset.opcionRuta = indice;
                b.setAttribute("aria-pressed", String(indice === opcionRuta));
                b.append(elemento("strong", "", indice ? "Alternativa " + indice : "Recomendada"),
                    elemento("span", "", numero.format(ruta.tiempoMin) + " min · " + numero.format(ruta.distanciaKm) + " km"
                        + (criterio.value === "TRANSBORDOS" ? " · " + ruta.transbordos + " cambios" : "")));
                selector.append(b);
            });
            seccion.append(selector);
        } else if (r.tramos.length) {
            seccion.append(elemento("p", "nota", "Este perfil tiene un solo itinerario sin repetir ubicaciones."));
        }
    }

    const varios = respuesta.resultados.length > 1;
    const medicion = tarjeta(varios ? "Comparación de algoritmos" : "Desempeño del algoritmo");
    const tabla = elemento("table", "tabla");
    const cab = tabla.createTHead().insertRow();
    for (const titulo of ["Algoritmo", "Estados", "Tramos", "Tiempo (ms)"]) {
        const th = elemento("th", "", titulo);
        th.scope = "col";
        cab.append(th);
    }
    const cuerpo = tabla.createTBody();
    const nombreAlg = a => a === "ASTAR" ? "A*" : "Dijkstra";
    for (const dato of respuesta.resultados) {
        const fila = cuerpo.insertRow();
        for (const texto of [nombreAlg(dato.algoritmo), dato.expandidos, dato.evaluadas, tiempoMedido.format(dato.tiempoMs)]) {
            fila.insertCell().textContent = texto;
        }
    }
    medicion.append(tabla);
    if (varios) {
        const resumen = !respuesta.coinciden ? "Los resultados difieren." : principal.encontrada
            ? "Ambos coinciden en el peso óptimo." : "Ambos coinciden en que no hay ruta.";
        medicion.append(elemento("p", "comparacion-estado", resumen));
        const selector = elemento("div", "selector-alg");
        selector.append(elemento("span", "", "Mostrar itinerario"));
        respuesta.resultados.forEach((dato, indice) => {
            const b = boton(nombreAlg(dato.algoritmo), () => {
                elegido = indice;
                opcionRuta = 0;
                imprimirRuta();
                pintar();
                detalles.querySelector('.selector-alg [aria-pressed="true"]')?.focus({preventScroll:true});
            });
            b.setAttribute("aria-pressed", String(indice === elegido));
            selector.append(b);
        });
        medicion.append(selector);
    }
    detalles.replaceChildren(seccion, medicion);
}

function imprimirConectividad(datos) {
    const secciones = [
        ["Alcanzables por niveles · BFS", "Orden de visita desde " + origen.value, datos.bfs],
        ["Alcanzables en profundidad · DFS", "Orden de visita desde " + origen.value, datos.dfs],
        ["Inalcanzables desde " + origen.value, "Destinos fuera del recorrido dirigido.", datos.inalcanzables],
        ["Ubicaciones aisladas", "Sin entradas ni salidas abiertas en toda la red.", datos.aisladas]
    ];
    detalles.replaceChildren();
    for (const [titulo, explicacion, ids] of secciones) {
        const seccion = tarjeta(titulo, explicacion);
        const lista = elemento("ol", "lista-puntos");
        ids.forEach((id, i) => {
            const li = elemento("li");
            const posicion = ids === datos.bfs || ids === datos.dfs ? (i + 1) + ". " : "";
            li.append(boton(posicion + id + " · " + puntos.get(id).nombre, () => mostrarFicha(id)));
            lista.append(li);
        });
        seccion.append(ids.length ? lista : elemento("p", "nota", "Ninguna."));
        detalles.append(seccion);
    }
}

function invalidar() {
    revision++;
    respuesta = null;
    elegido = 0;
    opcionRuta = 0;
    detalles.replaceChildren();
    pintar();
}

async function calcular(porCambio = false) {
    if (!red?.vertices.length) return;
    consultaActiva = true;
    ajustarOpciones();
    const algoritmoPrevio = porCambio ? elegido : 0;
    invalidar();
    const actual = revision;
    mensaje("Consultando la red…");
    try {
        if (vista === "rutas") {
            const datos = await consultar("ruta", {origen: origen.value, destino: destino.value,
                perfil: perfil(), criterio: criterio.value, algoritmo: algoritmo.value});
            if (actual !== revision) return;
            if (await versionDiferente(datos.version)) return;
            if (actual !== revision) return;
            respuesta = datos;
            elegido = Math.min(algoritmoPrevio, datos.resultados.length - 1);
            imprimirRuta();
        } else {
            const datos = await consultar("conectividad", {origen: origen.value});
            if (actual !== revision) return;
            if (await versionDiferente(datos.version)) return;
            if (actual !== revision) return;
            imprimirConectividad(datos);
        }
        pintar();
        mensaje(porCambio ? "Consulta actualizada con la versión " + red.version + " de la red." : "");
    } catch (error) {
        if (actual === revision) mensaje(error.message, true);
    }
}

// El itinerario y los tiempos de sus flechas deben describir la misma red.
async function versionDiferente(version) {
    if (version === red.version) return false;
    if (version > red.version) await sincronizarVersion(version);
    else await calcular(true);
    return true;
}

function usarRed(nueva) {
    red = nueva;
    puntos = new Map(red.vertices.map(v => [v.id, v]));
    tramos = new Map(red.aristas.map(t => [t.id, t]));
    actualizarTrafico(red);
}

async function sincronizarVersion(version) {
    if (!red || version <= red.version) return;
    const nueva = await consultar("red");
    if (nueva.version <= red.version) return;
    usarRed(nueva);
    if (consultaActiva) await calcular(true);
    else pintar();
}

function cambiarVista(nueva) {
    const esRuta = nueva === "rutas";
    vista = nueva;
    porId("nav-rutas").setAttribute("aria-pressed", String(esRuta));
    porId("nav-red").setAttribute("aria-pressed", String(!esRuta));
    porId("titulo").textContent = esRuta ? "Planificador de rutas" : "Conectividad de la red";
    porId("titulo-consulta").textContent = esRuta ? "Configurar viaje" : "Explorar desde un punto";
    for (const id of ["opciones-ruta", "campo-destino", "intercambiar"]) porId(id).hidden = !esRuta;
    destino.required = esRuta;
    porId("ayuda-conectividad").hidden = esRuta;
    porId("calcular").firstElementChild.textContent = esRuta ? "Calcular ruta" : "Explorar conexiones";
    cerrarFicha();
    if (red?.vertices.length) calcular();
}

const resultadosBusqueda = porId("coincidencias");
function ocultarBusqueda() {
    revisionBusqueda++;
    resultadosBusqueda.hidden = true;
}
porId("buscar").addEventListener("input", async evento => {
    ocultarBusqueda();
    const texto = evento.target.value.trim();
    if (!texto || !red) return;
    const actual = revisionBusqueda;
    try {
        const {ids} = await consultar("buscar", {q: texto});
        if (actual !== revisionBusqueda) return;
        resultadosBusqueda.replaceChildren();
        for (const id of ids) {
            resultadosBusqueda.append(boton(puntos.get(id).nombre + " · " + id, () => {
                ocultarBusqueda();
                mostrarFicha(id);
                porId("ficha").querySelector("button").focus({preventScroll:true});
            }));
        }
        if (!ids.length) resultadosBusqueda.append(elemento("p", "", "Sin coincidencias."));
        resultadosBusqueda.hidden = false;
    } catch (error) {
        if (actual === revisionBusqueda) mensaje(error.message, true);
    }
});
document.addEventListener("click", e => { if (!e.target.closest(".buscador")) ocultarBusqueda(); });
document.addEventListener("keydown", e => {
    if (e.key === "Escape") { ocultarBusqueda(); cerrarFicha(); pintar(); }
});
porId("consulta").addEventListener("submit", e => { e.preventDefault(); calcular(); });
porId("consulta").addEventListener("change", () => {
    consultaActiva = false;
    ajustarOpciones();
    cerrarFicha();
    invalidar();
    mensaje(vista === "rutas" ? "Pulsa Calcular ruta para ver el nuevo viaje." : "Pulsa Explorar conexiones para ver el recorrido.");
});
porId("intercambiar").addEventListener("click", () => {
    const anterior = origen.value;
    origen.value = destino.value;
    destino.value = anterior;
    cerrarFicha();
    calcular();
});
porId("nav-rutas").addEventListener("click", () => cambiarVista("rutas"));
porId("nav-red").addEventListener("click", () => cambiarVista("red"));
porId("acercar").addEventListener("click", () => { zoom = Math.min(2.5, zoom + 0.5); pintar(); });
porId("alejar").addEventListener("click", () => { zoom = Math.max(1, zoom - 0.5); pintar(); });
porId("centrar").addEventListener("click", () => { zoom = 1; pintar(); });

async function iniciar() {
    try {
        usarRed(await consultar("red"));
        porId("nombre-red").textContent = red.nombre;
        porId("conteos").textContent = red.vertices.length + " ubicaciones · " + red.aristas.length + " conexiones dirigidas";
        for (const v of red.vertices) {
            for (const control of [origen, destino]) control.add(new Option(v.nombre + " · " + v.id, v.id));
        }
        const primero = red.aristas.find(t => t.abierta && t.modo !== "AUTOMOVIL" && t.origen !== t.destino);
        origen.value = primero?.origen ?? red.vertices[0]?.id ?? "";
        destino.value = primero?.destino ?? red.vertices[1]?.id ?? origen.value;
        if (red.vertices.length) await calcular();
        else {
            pintar();
            porId("calcular").disabled = true;
            mensaje("El archivo cargado contiene una red vacía.");
        }
    } catch (error) { mensaje("No se pudo abrir la red. " + error.message, true); }
}
iniciar();
