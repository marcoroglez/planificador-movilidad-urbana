# Etapa 4 · La red dirigida en el navegador

Entre Bellas Artes e Hidalgo puedes caminar, abordar la línea Centro o ir en automóvil. Los tres tramos tienen los mismos extremos. La página dibuja una flecha para cada uno y usa el identificador del tramo elegido por Java para resaltar el viaje. Esta demostración permite defender por qué el grafo necesita un ID por conexión.

## Abrir la aplicación en VS Code

1. Abre la carpeta **PlanificadorMovilidadUrbana** y elige **Terminal → Nueva terminal**.
2. Escribe `.\ejecutar.cmd -Web`. El lanzador compila Java, lee el archivo de CDMX y muestra una dirección. Ábrela en tu navegador. Por defecto es `http://127.0.0.1:8080/`. El número 8080 es el *puerto* en el que Java recibe las consultas. La dirección `127.0.0.1` apunta a tu propia máquina.
3. Mantén esa terminal abierta mientras usas la página. Para terminar, vuelve a la terminal y pulsa **Ctrl+C**.

Para usar la segunda red, detén el servidor y ejecuta `.\ejecutar.cmd -Web -Red .\datos\red-minima.json`. Para que Windows elija un puerto libre, agrega `-Puerto 0` y abre la dirección que imprima. Cada arranque carga la red del archivo seleccionado.

## Demostración para la exposición

| En el navegador | Qué enseñar |
| --- | --- |
| Elige Bellas Artes (`BEL`) como origen, Hidalgo (`HID`) como destino, **Público** y **Menor distancia**. Pulsa **Calcular ruta**. | La caminata P01 queda resaltada. Mide 0.90 km y tarda 12 minutos. La punta de su flecha apunta a Hidalgo. |
| Cambia a **Menor tiempo** y vuelve a calcular. | La flecha seleccionada cambia a T01, línea Centro. Mide 1 km y tarda 4 minutos. La tabla permite comparar estados expandidos y conexiones evaluadas por Dijkstra y A*. |
| Usa **Auto** para ir de Revolución (`REV`) a Hidalgo. | A03 está cerrada. El itinerario informa que no hay ruta y el grafo queda sin un tramo resaltado. |
| Abre **Conectividad** y explora desde Bellas Artes. | BFS y DFS muestran su orden de visita. Zócalo y AIS son inalcanzables desde BEL. Solo AIS carece de conexiones abiertas en ambos sentidos. |

El buscador admite IDs y fragmentos del nombre. Puedes elegir un resultado o pulsar directamente un nodo y asignarlo como origen o destino. En **Planificador**, las marcas A y B identifican los extremos y una línea discontinua representa un cierre. Para la exposición guarda dos capturas del primer viaje con la flecha P01 y la flecha T01, cada una junto a su itinerario.

## Cómo llega una consulta hasta la flecha

**HTTP** es el protocolo de petición y respuesta entre el navegador y el servidor. Al pulsar **Calcular ruta**, la página envía una petición `GET` a `/api/ruta` con origen, destino, criterio, perfil y algoritmo. Java consulta el grafo en memoria y entrega JSON con los IDs ordenados de los tramos, los totales y los contadores. Por ejemplo, para el viaje más rápido de BEL a HID la lista de tramos contiene `T01`. El navegador busca ese ID entre las flechas y colorea la correspondiente.

| Archivo | Responsabilidad |
| --- | --- |
| `ejecutar.cmd` y `ejecutar.ps1` | Lanzan el modo web con el JDK detectado. El comando `-Pruebas` ejecuta las cuatro suites. |
| `src/movilidad/ServidorWeb.java` | Abre el puerto local, sirve los archivos permitidos y recibe las consultas. Usa el servidor HTTP del JDK y Jackson para escribir respuestas JSON. |
| `src/movilidad/ConsultasWeb.java` | Prepara la red, búsqueda, conectividad y rutas. Llama a `ExploradorRed`, `PlanificadorRutas` y `RutasTransbordos`. |
| `web/index.html` y `web/estilos.css` | Definen el formulario, las dos vistas, la leyenda y la disposición que se ajusta al ancho de pantalla. |
| `web/app.js` | Envía las peticiones, presenta el itinerario y la comparación, y entrega los IDs al dibujo. Descarta respuestas atrasadas si la consulta cambió. |
| `web/grafo.js` | Convierte coordenadas en posiciones de pantalla y dibuja nodos y flechas mediante SVG, el formato vectorial que interpreta el navegador. Separa con curvas los servicios paralelos. |
| `web/fuente.woff2` y `web/LICENCIA-DM-Sans.txt` | Contienen la tipografía local y su licencia. La página, el dibujo y los cálculos pueden usarse sin conexión a internet. |
| `pruebas/movilidad/PruebasEtapa4.java` | Inicia el servidor en un puerto libre y usa el cliente HTTP del JDK para comprobar sus respuestas con dos redes distintas. |

## Complejidad de las operaciones

**V** cuenta los puntos, **E** las conexiones, **K** los tramos del itinerario y **B** los bytes transferidos. Las cotas suponen IDs y nombres de longitud acotada.

| Operación | Tiempo y causa |
| --- | --- |
| `ServidorWeb.parametros`, `enviarJson`, `enviar` | Interpretar Q caracteres de consulta cuesta O(Q) esperado. Serializar o transferir una respuesta de B bytes cuesta O(B). `atender` añade el trabajo de la operación solicitada. |
| `ConsultasWeb.red`, `buscar`, `conectividad` | Preparar la red cuesta O(V + E). Buscar añade O(M) para devolver M coincidencias al costo de la búsqueda de la etapa 2. Obtener recorridos, inalcanzables y aisladas cuesta O(V + E) esperado. |
| `ruta`, `calcular`, `contarCambios`, `itinerario`, `coinciden` | Al costo de una o dos búsquedas se añade O(K) por itinerario para recuperar IDs y contar sus cambios. Comparar dos pesos cuesta O(1). [Algoritmos y cotas de la etapa 3](03-rutas-y-transbordos.md) |
| `app.js` al presentar resultados | Imprimir el itinerario cuesta O(K). Mostrar las listas de conectividad cuesta O(V) con un número fijo de listas. Cada actualización que repinta el dibujo añade su costo propio. |
| `grafo.js` al dibujar | Proyectar puntos y agrupar conexiones por pares cuesta O(V + E) esperado. Para colocar cada nombre, se prueban posiciones contra nodos, etiquetas anteriores y flechas. El dibujo completo cuesta O(V² + V·E + E) en el peor caso y ocupa O(V + E) espacio. |

## Pruebas y siguiente etapa

En una terminal de VS Code del proyecto ejecuta `.\ejecutar.cmd -Pruebas`. El registro conserva **107 comprobaciones aprobadas**: 19 del modelo y la carga, 24 de búsqueda y recorridos, 38 de rutas y 26 de la interfaz HTTP. Las últimas comprueban los datos publicados, dos rutas entre las mismas ubicaciones, cierres, destinos inalcanzables, conectividad y la carga de la red mínima. También verifican los archivos que utiliza el navegador y los mensajes para una consulta inválida. [Registro de la etapa 4](../evidencias/etapa-4.txt)

También se comprobó en Microsoft Edge la interacción con mouse y teclado, con todas las solicitudes externas bloqueadas. Se verificó que cambiar el criterio sustituya la flecha resaltada, que una ruta imposible borre el itinerario anterior y que la página conserve sus controles a 390 píxeles de ancho. Las capturas muestran la ruta Zócalo–Balderas calculada por tiempo. [Vista de escritorio](../evidencias/etapa-4-ruta.png) · [Vista móvil](../evidencias/etapa-4-movil.png)

La siguiente etapa añadirá controles para bloquear y reabrir tramos, simular cambios en el tráfico y recalcular la ruta activa y sus alternativas. Por ahora los cierres y los factores de tráfico se leen al arrancar.
