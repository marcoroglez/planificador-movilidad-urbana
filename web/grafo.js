// El navegador dibuja los datos y el itinerario que calculó Java.
const NS = "http://www.w3.org/2000/svg";
const colores = { base: "#a9afa6", flecha: "#69756c", ruta: "#00796b", cierre: "#a66b5c", destino: "#c75238" };
const vistas = new WeakMap();
let folio = 0;

function crear(tipo, atributos = {}, texto) {
    const elemento = document.createElementNS(NS, tipo);
    for (const [clave, valor] of Object.entries(atributos)) elemento.setAttribute(clave, valor);
    if (texto !== undefined) elemento.textContent = texto;
    return elemento;
}

// Proyección local con el norte arriba. Los puntos superpuestos se abren en abanico.
function posiciones(vertices, ancho, alto) {
    const margenX = Math.min(60, ancho * 0.13);
    const margenY = Math.min(56, alto * 0.15);
    let oeste = Infinity, este = -Infinity, sur = Infinity, norte = -Infinity;
    for (const v of vertices) {
        oeste = Math.min(oeste, v.longitud);
        este = Math.max(este, v.longitud);
        sur = Math.min(sur, v.latitud);
        norte = Math.max(norte, v.latitud);
    }
    const coseno = Math.max(0.001, Math.cos((sur + norte) * Math.PI / 360));
    const dx = (este - oeste) * coseno;
    const dy = norte - sur;
    const escala = Math.min((ancho - 2 * margenX) / (dx || 0.000001),
        (alto - 2 * margenY) / (dy || 0.000001));
    const puntos = new Map();
    const coincidentes = new Map();
    for (const v of vertices) {
        const x = ancho / 2 + (v.longitud - (oeste + este) / 2) * coseno * escala;
        const y = alto / 2 - (v.latitud - (sur + norte) / 2) * escala;
        const punto = { x, y, vertice: v };
        puntos.set(v.id, punto);
        const celda = Math.round(x / 22) + "," + Math.round(y / 22);
        if (!coincidentes.has(celda)) coincidentes.set(celda, []);
        coincidentes.get(celda).push(punto);
    }
    for (const grupo of coincidentes.values()) {
        if (grupo.length < 2) continue;
        const radio = Math.max(18, Math.min(margenX, margenY) - 10) * Math.min(1, grupo.length / 5);
        grupo.forEach((p, i) => {
            const angulo = i * 2 * Math.PI / grupo.length;
            p.x += Math.max(18, radio) * Math.cos(angulo);
            p.y += Math.max(18, radio) * Math.sin(angulo);
        });
    }
    return puntos;
}

const mitad = (a, b) => ({ x: (a.x + b.x) / 2, y: (a.y + b.y) / 2 });
const xy = p => p.x + "," + p.y;

// Busca el menor desvío que separe el haz de flechas de las paradas intermedias.
function desvioDelPar(a, b, puntos, cantidad) {
    const dx = b.x - a.x, dy = b.y - a.y, largo = Math.hypot(dx, dy);
    if (!largo) return 0;
    const obstaculos = [];
    for (const p of puntos.values()) {
        if (p === a || p === b) continue;
        const t = ((p.x - a.x) * dx + (p.y - a.y) * dy) / (largo * largo);
        if (t > 0 && t < 1) {
            obstaculos.push({t, distancia: ((p.y - a.y) * dx - (p.x - a.x) * dy) / largo});
        }
    }
    for (const curva of [0, 48, -48, 90, -90]) {
        const libre = obstaculos.every(({t, distancia}) => {
            const factor = 2 * t * (1 - t);
            return Math.abs(distancia - factor * curva) > 13 + factor * (cantidad - 1) * 12;
        });
        if (libre) return a.vertice.id < b.vertice.id ? curva : -curva;
    }
    return 0;
}

// Dos segmentos Bézier tangentes crean una sola flecha en el interior del tramo.
// Los servicios del mismo par comparten una familia de curvas, aun en sentidos opuestos.
function trazar(a, b, indice, cantidad, alto, desvio) {
    if (a === b) {
        const signo = a.y < alto / 2 ? 1 : -1;
        const radio = 22 + 8 * indice;
        const cima = { x: a.x, y: a.y + signo * radio * 1.8 };
        return { medio: cima, d: `M ${a.x - 5},${a.y} C ${a.x - radio * 2},${cima.y} ${a.x - radio},${cima.y} ${xy(cima)} S ${a.x + radio * 2},${cima.y} ${a.x + 5},${a.y}` };
    }
    const dx = b.x - a.x, dy = b.y - a.y;
    const largo = Math.hypot(dx, dy) || 1;
    const sentido = a.vertice.id < b.vertice.id ? 1 : -1;
    const separacion = ((indice - (cantidad - 1) / 2) * 24 + desvio) * sentido;
    const control = { x: (a.x + b.x) / 2 - dy / largo * separacion,
        y: (a.y + b.y) / 2 + dx / largo * separacion };
    const primero = mitad(a, control), segundo = mitad(control, b), medio = mitad(primero, segundo);
    return { medio, d: `M ${xy(a)} Q ${xy(primero)} ${xy(medio)} Q ${xy(segundo)} ${xy(b)}` };
}

function lineasDeNombre(nombre) {
    const palabras = nombre.trim().split(/\s+/);
    const lineas = [""];
    for (const palabra of palabras) {
        const i = lineas.length - 1;
        if (lineas[i] && (lineas[i] + " " + palabra).length > 18) lineas.push(palabra);
        else lineas[i] = lineas[i] ? lineas[i] + " " + palabra : palabra;
    }
    const recortar = s => s.length > 21 ? s.slice(0, 20) + "…" : s;
    return lineas.slice(0, 2).map((s, i) => recortar(i === 1 && lineas.length > 2 ? s + "…" : s));
}

function cruza(a, b) {
    return a.x < b.x + b.w && a.x + a.w > b.x && a.y < b.y + b.h && a.y + a.h > b.y;
}

// Prueba cuatro posiciones; prefiere las que caben y dejan libres nodos, etiquetas y flechas.
function etiqueta(grupo, punto, ancho, alto, ocupados, flechas) {
    const nombres = lineasDeNombre(punto.vertice.nombre);
    const id = punto.vertice.id;
    const corto = id.length > 18 ? id.slice(0, 17) + "…" : id;
    const w = Math.max(corto.length * 6, ...nombres.map(s => s.length * 7.5));
    const h = nombres.length * 15 + 13;
    const x = punto.x, y = punto.y;
    const lugares = [
        { x: x - w / 2, y: y - h - 16, centro: true },
        { x: x + 17, y: y - h / 2 },
        { x: x - w / 2, y: y + 16, centro: true },
        { x: x - w - 17, y: y - h / 2 }
    ];
    let mejor, menor = Infinity;
    for (const lugar of lugares) {
        const caja = { ...lugar, w, h };
        const fuera = Math.max(0, 4 - caja.x) + Math.max(0, caja.x + w + 4 - ancho)
            + Math.max(0, 4 - caja.y) + Math.max(0, caja.y + h + 4 - alto);
        const costo = fuera * 100 + ocupados.filter(otra => cruza(otra, caja)).length * 20
            + flechas.filter(f => cruza(f, caja)).length * 4;
        if (costo < menor) { mejor = caja; menor = costo; }
    }
    ocupados.push(mejor);
    const tx = mejor.centro ? mejor.x + w / 2 : mejor.x;
    const texto = crear("text", { x: tx, y: mejor.y + 11, "text-anchor": mejor.centro ? "middle" : "start",
        "font-family": "DM Sans, sans-serif", "font-size": 13, "font-weight": 650,
        fill: "#233b35", stroke: "#f7f8f2", "stroke-width": 3.4, "stroke-linejoin": "round",
        "paint-order": "stroke fill" });
    nombres.forEach((s, i) => texto.append(crear("tspan", { x: tx, dy: i ? 15 : 0 }, s)));
    texto.append(crear("tspan", { x: tx, dy: 13, fill: "#53665e", "font-size": 9.7,
        "letter-spacing": "1", "font-family": "ui-monospace, monospace" }, corto));
    grupo.append(texto);
}

function pintar(svg, red, opciones, prefijo) {
    const ancho = Math.max(290, svg.clientWidth || 640);
    const alto = Math.max(230, svg.clientHeight || 360);
    const idConFoco = svg.contains(document.activeElement) ? document.activeElement.dataset.nodo : null;
    svg.setAttribute("viewBox", `0 0 ${ancho} ${alto}`);
    svg.setAttribute("role", "group");
    svg.setAttribute("aria-label", "Grafo dirigido de " + red.nombre);
    const defs = crear("defs");
    for (const tipo of ["flecha", "ruta", "cierre"]) {
        const id = prefijo + "-" + tipo;
        const marcador = crear("marker", { id, viewBox: "0 0 12 12", refX: 6, refY: 6,
            markerWidth: tipo === "ruta" ? 14 : 11, markerHeight: tipo === "ruta" ? 14 : 11,
            markerUnits: "userSpaceOnUse", orient: "auto" });
        marcador.append(crear("path", { d: "M1 1 L11 6 L1 11 L3.5 6 Z", fill: colores[tipo] }));
        defs.append(marcador);
    }
    svg.replaceChildren(defs);
    if (!red.vertices.length) {
        svg.append(crear("text", { x: ancho / 2, y: alto / 2, "text-anchor": "middle", fill: "#52655d" },
            "La red no tiene ubicaciones."));
        return;
    }
    const puntos = posiciones(red.vertices, ancho, alto);
    const zoom = opciones.zoom || 1;
    if (zoom > 1) {
        const centro = puntos.get(opciones.foco) || { x: ancho / 2, y: alto / 2 };
        const w = ancho / zoom, h = alto / zoom;
        const x = Math.max(0, Math.min(ancho - w, centro.x - w / 2));
        const y = Math.max(0, Math.min(alto - h, centro.y - h / 2));
        svg.setAttribute("viewBox", [x, y, w, h].join(" "));
    }
    const ocupados = Array.from(puntos.values(), p => ({ x: p.x - 13, y: p.y - 13, w: 26, h: 26 }));
    const flechas = [];
    const pares = new Map();
    for (const arista of red.aristas) {
        const clave = JSON.stringify([arista.origen, arista.destino].sort());
        if (!pares.has(clave)) pares.set(clave, []);
        pares.get(clave).push(arista);
    }
    const seleccion = new Set(opciones.tramos || []);
    const base = crear("g"), ruta = crear("g");
    svg.append(base, ruta);
    for (const grupo of pares.values()) {
        const primero = grupo[0];
        const desvio = desvioDelPar(puntos.get(primero.origen), puntos.get(primero.destino), puntos, grupo.length);
        grupo.forEach((arista, i) => {
            const a = puntos.get(arista.origen), b = puntos.get(arista.destino);
            const { d, medio } = trazar(a, b, i, grupo.length, alto, desvio);
            flechas.push({ x: medio.x - 7, y: medio.y - 7, w: 14, h: 14 });
            for (const extremo of [a, b]) {
                const cerca = mitad(extremo, medio);
                flechas.push({x: cerca.x - 3, y: cerca.y - 3, w: 6, h: 6});
            }
            const activa = seleccion.has(arista.id);
            const tipo = activa ? "ruta" : arista.abierta ? "flecha" : "cierre";
            const contenedor = crear("g", { "data-tramo": arista.id,
                class: "tramo" + (activa ? " en-ruta" : "") + (!arista.abierta ? " cerrado" : "") });
            contenedor.append(crear("title", {}, `${arista.id} · ${a.vertice.nombre} → ${b.vertice.nombre} · ${arista.linea || arista.modo} · ${arista.tiempoMin} min${arista.abierta ? "" : " · cerrada"}`));
            const camino = crear("path", { d, fill: "none", stroke: colores[tipo === "flecha" ? "base" : tipo],
                "stroke-width": activa ? 4.8 : 2.2, "stroke-linecap": "round",
                "marker-mid": `url(#${prefijo}-${tipo})` });
            if (!arista.abierta) camino.setAttribute("stroke-dasharray", "5 5");
            contenedor.append(camino);
            (activa ? ruta : base).append(contenedor);
        });
    }
    for (const p of puntos.values()) {
        const v = p.vertice, inicio = v.id === opciones.origen, fin = v.id === opciones.destino;
        const color = fin && !inicio ? colores.destino : inicio ? colores.ruta : "#4d665a";
        const boton = crear("g", { "data-nodo": v.id, role: "button", tabindex: 0,
            "aria-label": v.nombre + " (" + v.id + ")" + (inicio ? ", origen" : "") + (fin ? ", destino" : ""),
            style: "cursor:pointer" });
        boton.append(crear("title", {}, v.nombre + " · " + v.id), crear("circle", {
            cx: p.x, cy: p.y, r: 17, fill: "transparent" }));
        if (v.id === opciones.foco) boton.append(crear("circle", { cx: p.x, cy: p.y,
            r: 16, fill: "none", stroke: "#31483f", "stroke-dasharray": "2.5 3", "stroke-width": 1.4 }));
        boton.append(crear("circle", { cx: p.x, cy: p.y, r: inicio || fin ? 10 : 6,
            fill: inicio || fin ? color : "#fafbf5", stroke: inicio || fin ? "#fff" : color,
            "stroke-width": inicio || fin ? 2.3 : 2.6 }));
        if (inicio || fin) boton.append(crear("text", { x: p.x, y: p.y + 3.4, "text-anchor": "middle",
            "font-family": "system-ui, sans-serif", "font-weight": 750, "font-size": inicio && fin ? 7.5 : 10, fill: "#fff"
        }, inicio && fin ? "A/B" : inicio ? "A" : "B"));
        etiqueta(boton, p, ancho, alto, ocupados, flechas);
        boton.addEventListener("click", () => opciones.alElegir?.(v.id));
        boton.addEventListener("keydown", e => {
            if (e.key === "Enter" || e.key === " ") { e.preventDefault(); opciones.alElegir?.(v.id); }
        });
        svg.append(boton);
        if (v.id === idConFoco) boton.focus({ preventScroll: true });
    }
}

/** Redibuja tras una consulta o un cambio de tamaño. No calcula itinerarios. */
export function dibujarGrafo(svg, red, opciones = {}) {
    let vista = vistas.get(svg);
    if (!vista) {
        vista = { prefijo: "red-movilidad-" + ++folio };
        vistas.set(svg, vista);
        if (typeof ResizeObserver !== "undefined") {
            const observador = new ResizeObserver(() => pintar(svg, vista.red, vista.opciones, vista.prefijo));
            observador.observe(svg);
        }
    }
    vista.red = red;
    vista.opciones = opciones;
    pintar(svg, red, opciones, vista.prefijo);
}
