# Referencia del código y sus métodos

## Seguir una consulta de principio a fin

En la web, elige Bellas Artes como origen e Hidalgo como destino, con el perfil público y el criterio tiempo. El navegador envía ambos IDs a `ServidorWeb`. El servidor toma una versión de la red y pide a `ConsultasWeb` que calcule el viaje. `PlanificadorRutas` devuelve los tramos elegidos, sus pesos y cuántos estados examinó. `RutasAlternativas` busca hasta dos caminos distintos. El navegador recibe sus IDs y `grafo.js` resalta las flechas correspondientes. Así se distingue el servicio de transporte T01 de la caminata P01 entre los mismos puntos.

JSON es un archivo de texto con campos y listas. Jackson interpreta ese texto. Nuestro código decide si el contenido forma un grafo válido y escribe los algoritmos que lo recorren. Del ejercicio 4.1 se retomaron la etiqueta y los grados del vértice, los extremos del lado y la comprobación de pertenencia al grafo. [Origen de los componentes](01-modelo-y-carga.md)

## Cómo leer las cotas

La notación O describe cómo crece el trabajo al aumentar la entrada. O(1) indica una cantidad acotada de operaciones. O(K) indica un recorrido proporcional a K elementos. La tabla especifica memoria adicional cuando la estructura temporal o la salida son relevantes. El coste incluye las copias de listas que sí hace el código. Las operaciones de mapas y conjuntos se dan en tiempo esperado, con identificadores, números y precisión decimal acotados, salvo indicación expresa.

| Símbolo | Qué cuenta |
| --- | --- |
| V, E y d | Ubicaciones de la red, conexiones dirigidas y número de salidas de un punto. Para describir un recorrido, d indica el máximo de salidas que se copiaron de una sola vez. |
| Va y Ea | Vértices alcanzados y salidas inspeccionadas desde ellos. Una salida cerrada también se inspecciona antes de descartarla. |
| K, M y L | Tramos de un itinerario, elementos de una lista de resultados y longitud de un texto. |
| B, C y Q | Bytes de un documento o respuesta, caracteres impresos y caracteres de una consulta. |
| S y T | Estados (ubicación, última línea) y salidas inspeccionadas en el algoritmo de transbordos. |
| P | Prefijos de caminos simples examinados en la búsqueda de alternativas. Un prefijo es el comienzo de un posible camino. |

## Carga y representación de la red

### Vertice.java

Representa una ubicación. El grado de entrada cuenta conexiones que llegan y el de salida, conexiones que parten. Incluyen los tramos cerrados. Para conocer el aislamiento se examina cuáles siguen abiertos.

| Método | Operación y complejidad |
| --- | --- |
| `Vertice` | Comprueba ID, nombre y coordenadas. Tiempo O(longitud del ID + longitud del nombre). |
| `obtEtiqueta`, `nombre`, `latitud`, `longitud` | Consultan uno de los datos guardados. O(1) por llamada. |
| `obtGradoInt`, `obtGradoExt` | Leen contadores ya calculados. O(1). |
| `registrarEnGrafo`, `incGradoInt`, `incGradoExt` | El grafo asegura que el objeto le pertenezca y actualiza un contador por extremo al insertar un lado. O(1) cada operación. |

### Lado.java y Modo.java

Un lado conserva la dirección, el modo y los pesos de un tramo. Dos servicios entre los mismos puntos tienen IDs distintos. El enumerado `Modo` define PIE, TRANSPORTE y AUTOMOVIL.

| Método | Operación y complejidad |
| --- | --- |
| `Lado` | Valida extremos, modo, línea, estado numérico de los pesos y factor de tráfico. O(longitud del ID + longitud de la línea + 1). |
| `id`, `obtVInicial`, `obtVTerminal`, `modo`, `linea`, `abierta` | Leen identidad, extremos, servicio o apertura en O(1). |
| `distanciaKm`, `tiempoBaseMin`, `costo`, `factorTrafico`, `tiempoActualMin` | Leen pesos en O(1). El último multiplica los minutos base por el factor de tráfico. |

### Grafo.java

Indexa vértices y lados por ID. Su lista de adyacencia guarda las conexiones salientes de cada vértice en orden de inserción. Memoria total O(V + E).

| Método | Operación y complejidad |
| --- | --- |
| `Grafo` | Inicializa índices vacíos. O(1). |
| `agregarVertice`, `agregarLado` | Comprueban duplicados. El segundo verifica extremos, registra la salida y actualiza ambos grados. O(1) esperado amortizado con IDs acotados. |
| `buscarVertice`, `buscarLado` | Buscan por ID exacto usando un mapa. O(1) esperado para IDs acotados, hasta O(L) al procesar una clave nueva. |
| `vertices`, `lados`, `salidas` | Devuelven copias de solo lectura. Tiempo y espacio O(V), O(E) y O(d), respectivamente, con IDs acotados. |

### CargadorRed.java

Jackson lee el árbol de campos. El cargador crea primero todos los vértices, después conecta sus extremos y devuelve el nombre y el grafo en el registro `Red`.

| Método | Operación y complejidad |
| --- | --- |
| `CargadorRed`, `Red` | Constructor privado de la clase de utilidades y registro con nombre y grafo. O(1). |
| `cargar` | Lee B bytes, valida V puntos y E tramos y construye sus índices. Tiempo esperado y espacio O(B + V + E). |
| `leerLado`, `extremo` | Interpretan los campos de una arista y resuelven cada extremo por ID. O(1) esperado con campos acotados. Para textos largos se añade su longitud. |
| `arreglo`, `texto`, `numero` | Validan el tipo JSON. Obtener el arreglo o un número acotado cuesta O(1). Verificar que un texto contiene caracteres visibles cuesta hasta O(L). |

## Recorridos y caminos

### ExploradorRed.java

BFS usa una cola para visitar por niveles. DFS usa una pila para profundizar por una rama y retroceder. Ambos siguen tramos abiertos en su dirección y pueden partir del mismo origen. [Ejemplos de sus órdenes de visita](02-busqueda-y-recorridos.md)

| Método | Operación y complejidad |
| --- | --- |
| `ExploradorRed`, `origenPorId` | Guardan la referencia y validan el inicio por ID. O(1) esperado con IDs acotados. |
| `normalizar`, `buscar` | Normalizar tildes, espacios y mayúsculas cuesta O(L) para el texto en español. Buscar acepta ID completo o parte del nombre. Si N suma los caracteres de IDs y nombres, el tiempo de búsqueda de subcadenas está acotado por O(Q + N·Q) para una consulta válida. Espacio O(V + L + Q). |
| `bfs` | Encola cada ubicación al descubrirla. Tiempo O(Va + Ea) y espacio O(Va + d). |
| `dfs` | Apila sucesores en orden inverso y marca al sacar. Tiempo y espacio O(Va + Ea), pues varios lados pueden dejar pendiente un mismo destino. |
| `inalcanzablesDesde`, `inalcanzablesTras` | El primero ejecuta BFS y toma su complemento. Tiempo O(V + Ea) y espacio O(V + d). El segundo reutiliza una lista de alcanzables. Tiempo y espacio O(V). |
| `aisladas`, `fueraDe` | El primero marca extremos de todo tramo abierto y busca los vértices sin marcas, con tiempo y espacio O(V + E). El segundo lista el complemento de un conjunto en el orden del archivo, con tiempo y espacio O(V). |

### PlanificadorRutas.java

Dijkstra prioriza el peso ya acumulado. A* suma una estimación del peso pendiente hasta la meta. El motor guarda el lado exacto con el que mejoró cada llegada. Así puede reconstruir un viaje incluso entre servicios paralelos. [Ejemplos de rutas y explicación de la estimación](03-rutas-y-transbordos.md)

| Método | Operación y complejidad |
| --- | --- |
| `PlanificadorRutas`, `punto`, `Criterio.peso`, `Perfil.admite` | Guardan el grafo, resuelven un ID, escogen km o minutos y comprueban un modo de transporte. O(1) esperado por llamada. |
| `calcular` | Usa una cola de prioridad, mejora pesos y descarta entradas que quedaron obsoletas. Tiempo O((V + E) log(2 + E)), espacio O(V + E). En A* se incluye además una preparación lineal. |
| `heuristica`, `kmDirectos` | El primero ajusta una escala y verifica que cada estimación respete el peso de cada lado. Recurre a cero si la estimación no resulta válida. Tiempo y espacio O(V + E). El segundo calcula un arco entre coordenadas mediante Haversine en O(1). |
| `reconstruir`, `Resultado.deTramos` | El primero sigue los predecesores y da vuelta al orden. El segundo suma km, minutos y pesos en MXN. Tiempo y espacio O(K) para entregar el resultado. |
| `Resultado`, `Resultado.sinRuta`, `totalFinito` | El constructor protege la lista recibida con un coste máximo de O(K). Crear un resultado vacío y comprobar que un total cabe en un número finito cuestan O(1) con precisión acotada. |
| `Entrada`, `Algoritmo` | La cola guarda un registro con punto, peso, prioridad y orden de llegada, con construcción y accesores O(1). El enumerado identifica DIJKSTRA y ASTAR. |

### RutasTransbordos.java

El estado recuerda la última línea aunque se camine. La primera subida suma cero y cambiar a otra línea suma uno. Para elegir el siguiente estado se comparan primero los cambios y, en caso de empate, los minutos.

| Método | Operación y complejidad |
| --- | --- |
| `RutasTransbordos`, `Estado`, `Paso`, `Resultado` | Guardan el grafo, el par (punto, línea), una llegada con predecesor o el resultado con cambios. Construcción y acceso O(1). |
| `calcular` | Dijkstra por estados. Distintas llegadas al mismo punto pueden conservar líneas distintas. Tiempo O((S + T) log(2 + T)) y espacio O(S + T). |
| `avanzar`, `reconstruir` | Actualizar línea y minutos al recorrer un lado cuesta O(1). Recuperar el itinerario desde la llegada cuesta O(K) en tiempo y espacio. |

### RutasAlternativas.java

Explora caminos sin repetir ubicaciones y conserva los dos mejores distintos del recomendado. El orden de los IDs de las conexiones distingue servicios paralelos. La pila permite continuar por la siguiente salida después de retroceder. [Pruebas con dos alternativas](05-rutas-dinamicas.md)

| Método | Operación y complejidad |
| --- | --- |
| `RutasAlternativas`, `Peso`, `Marco`, `Opcion` | Guardan referencias, el peso de un prefijo, la posición del recorrido o una opción completa. Crear uno de estos objetos cuesta O(1) una vez preparada la lista asociada. |
| `Peso.sumar`, `Peso.compareTo` | Actualizan cambios y peso o comparan dos opciones en O(1) con textos y precisión acotados. |
| `lleganAlDestino`, `marco` | El primero recorre las conexiones al revés para identificar qué puntos llevan a la meta. Tiempo y espacio O(V + E). El segundo prepara un iterador copiando d salidas, en O(d) de tiempo y espacio. |
| `calcular` | Usa DFS con descarte de ramas imposibles o más caras que la segunda mejor opción. Tiempo acotado por O((P + 1)·(V + E)), espacio O(V + E). En grafos densos P puede crecer factorialmente. |
| `mismaSecuencia`, `guardar` | Comparar IDs en orden cuesta hasta O(K) y ocupa O(1) extra. Registrar una candidata copia hasta K tramos en O(K) de tiempo y espacio. |

## Simulación, terminal y servidor

### SimulacionTrafico.java

Cada cambio publica juntos los pesos y el estado de apertura de la red. Las consultas que ya comenzaron terminan con su propia versión. El reloj automático mide intervalos de diez segundos.

| Método | Operación y complejidad |
| --- | --- |
| `SimulacionTrafico` (dos constructores) | Guarda los datos de partida y publica una primera copia en pausa. El segundo recibe un reloj sustituible para las pruebas. Tiempo y espacio O(V + E). |
| `Vista`, `TiempoManual`, `factorFinito` | Capturan estado o minutos editados, o limitan el factor para mantener finito el tiempo final. O(1). |
| `vista`, `actualizarReloj`, `automatico` | Leer la versión, consultar el reloj o alternar el modo cuesta O(1) si no venció un paso. Cuando vencen varios intervalos, construyen una vez la última versión por O(V + E). |
| `avanzar`, `publicarPaso`, `construirRed` | Avanzan el contador, publican la versión y copian los vértices y lados con sus nuevos pesos. Tiempo y espacio O(V + E). |
| `modificar`, `restablecer` | Aplican apertura o minutos efectivos a un tramo, o recuperan los datos de partida. O(V + E) al producir otra red, O(1) para devolver la actual cuando no hay cambios ni actualización pendiente. |

### Main.java y SalidaRutas.java

La terminal carga la misma red y llama a los mismos motores que usa la web. `Main` dirige las órdenes y `SalidaRutas` presenta los itinerarios.

| Método | Operación y complejidad |
| --- | --- |
| `Main`, `Main.main`, `Main.ejecutar` | El constructor privado cuesta O(1). La entrada atiende errores. Ejecutar cuesta lo que sumen interpretar argumentos, cargar O(B + V + E), las consultas elegidas y escribir C caracteres. |
| `valor`, `imprimirPuntos`, `imprimirRed` | Validar una opción cuesta O(L), reunir los nombres que se imprimirán cuesta O(C) en tiempo y espacio y recorrer toda la red para imprimirla requiere O(V + E + C) de tiempo. |
| `SalidaRutas`, `opcion` | Constructor privado O(1). Normalizar el texto de una opción cuesta O(L) en tiempo y espacio. |
| `mostrar`, `SalidaRutas.ejecutar` | El primero elige perfil, criterio y uno o dos motores. El segundo cronometra un cálculo. Al costo de cada ruta se suma imprimirla. |
| `imprimir`, `comparar` | Mostrar K tramos y sus métricas cuesta O(K + C). Comparar el peso óptimo o la ausencia de ruta cuesta O(1). |

### ServidorWeb.java

Escucha peticiones locales. Entrega HTML, JavaScript y CSS, o responde a una consulta mediante JSON. Una petición GET lee información. Una POST solicita una modificación.

| Método | Operación y complejidad |
| --- | --- |
| `ServidorWeb`, `main`, `iniciar` | Constructor privado O(1). El arranque completo carga B bytes y crea la simulación en O(B + V + E). Con una red ya cargada, iniciar necesita O(V + E). |
| `atender`, `esLocal`, `estado` | El despachador suma el trabajo de preparar la versión, validar la entrada, realizar la operación y servir la respuesta. Comprobar cabeceras locales acotadas y preparar los cuatro datos del reloj cuesta O(1). |
| `modificar`, `parametros` | El primero valida un cuerpo de B bytes y llama a la operación de tráfico, O(B) más esa operación. El segundo decodifica Q caracteres de parámetros en O(Q) de tiempo y espacio esperado. |
| `enviarJson`, `enviar` | Serializar una respuesta de B bytes cuesta O(B) en tiempo y espacio. Escribir un arreglo ya formado cuesta O(B) en tiempo. |

### ConsultasWeb.java

Adapta objetos Java al formato de cada respuesta y conserva una misma versión del grafo durante la petición.

| Método | Operación y complejidad |
| --- | --- |
| `ConsultasWeb`, `Punto`, `Arista`, `Itinerario`, `Alternativa`, `RespuestaRuta` | El constructor enlaza los motores. Los registros agrupan valores o referencias a listas ya creadas. Construcción y acceso O(1). |
| `red`, `buscar`, `ids` | Preparar toda la red cuesta O(V + E) en tiempo y espacio. Buscar añade O(M) al algoritmo de texto para devolver IDs. Extraer los M IDs cuesta O(M). |
| `conectividad` | Reúne BFS, DFS, inalcanzables y aisladas. Sin origen devuelve las aisladas. Tiempo y espacio O(V + E). |
| `ruta` | Calcula una o dos recomendaciones y busca alternativas por cada itinerario principal distinto. Se suman el costo de los motores y el recorrido de los tramos devueltos. El cronómetro de la web mide solo el cálculo principal. |
| `opcion`, `alternativa`, `itinerario` | Normalizar una opción cuesta O(L). Preparar los totales e IDs de una alternativa o los IDs de la principal cuesta O(K) en tiempo y espacio por viaje. |
| `contarCambios`, `coinciden` | Contar cambios públicos en K tramos cuesta O(K) en tiempo y O(1) extra. Comparar los dos pesos con tolerancia numérica cuesta O(1). |

## Interfaz en el navegador

Las cotas siguientes describen el trabajo del JavaScript y los elementos que crea. El tiempo de red y el cálculo en Java se suman cuando se hace una petición. Para el dibujo, D representa O(V² + V·E + E) con nombres e IDs acotados. Las operaciones de navegador se expresan por elementos procesados, sin incluir el coste interno de maquetación. [Guía de la interfaz](04-interfaz-web.md)

### app.js

| Función | Operación y complejidad |
| --- | --- |
| `porId`, `elemento`, `boton`, `mensaje`, `tarjeta`, `metrica`, `nombreAlg` | Buscan o crean un número fijo de controles, mensajes y etiquetas. O(1) con textos acotados. El manejador del botón se ejecuta al pulsarlo. |
| `perfil`, `ajustarOpciones`, `cerrarFicha`, `ocultarBusqueda` | Leen el perfil, ajustan campos o cierran paneles de tamaño fijo. O(1). |
| `consultar` | Forma una dirección con Q caracteres y decodifica una respuesta de B bytes. Tiempo y espacio O(Q + B) en el cliente. |
| `pintar`, `mostrarFicha`, `asignar` | El primero envía la selección a `dibujarGrafo`. El segundo selecciona un punto y repinta, con costo D. Su función interna asigna el origen o destino y llama a `calcular`. |
| `imprimirRuta`, `imprimirConectividad` | El primero crea una fila por tramo elegido y unos controles fijos, O(1 + K). El segundo presenta hasta cuatro listas de estaciones, O(V + 1). |
| `invalidar`, `calcular` | Invalidar incrementa la revisión, retira el resultado anterior y repinta. Calcular añade la petición, presenta ruta o conectividad y repinta. Para una versión estable cuestan D más las filas, la respuesta y la consulta al servidor. Retirar nodos previos también puede depender del tamaño del panel anterior. |
| `usarRed`, `sincronizarVersion`, `versionDiferente` | Indexar una red y actualizar el editor cuesta O(V + E). Comparar dos versiones cuesta O(1). Si difieren se puede descargar la red, dibujar y repetir la consulta. Cada actualización concurrente puede requerir otro intento. |
| `cambiarVista`, `iniciar` | Cambiar entre rutas y conectividad cuesta O(1) más la consulta elegida. Arrancar prepara índices y opciones en O(V + E), carga el archivo por HTTP e inicia la primera consulta. |
| Eventos del formulario y de búsqueda | Escribir una consulta añade una búsqueda Java y hasta O(M) botones. Intercambiar extremos desencadena otra consulta. El zoom, el cambio de alternativa y el cierre de una ficha pueden volver a dibujar por D. |

### grafo.js

| Función | Operación y complejidad |
| --- | --- |
| `crear`, `mitad`, `xy`, `trazar`, `cruza` | Crean un elemento SVG o calculan una coordenada, una curva o un solapamiento. O(1) con los atributos fijos usados por la aplicación y textos acotados. |
| `posiciones`, `desvioDelPar` | Proyectar todas las ubicaciones y separar coincidencias cuesta O(V) en tiempo y espacio. Encontrar una curva para un par prueba un número fijo de desvíos frente a las demás ubicaciones, también O(V). |
| `lineasDeNombre`, `recortar`, `etiqueta` | Dividir un nombre de L caracteres cuesta O(L). Recortar a un máximo fijo cuesta O(1). Situar la etiqueta examina nodos, otras etiquetas y flechas en O(L + V + E). |
| `pintar`, `dibujarGrafo` | Agrupan E conexiones, dibujan flechas y prueban posiciones para los V rótulos. Tiempo D y espacio O(V + E). Un cambio de tamaño puede volver a ejecutar el dibujo. |

### dinamica.js

| Función | Operación y complejidad |
| --- | --- |
| `crearPanelTrafico`, `porId`, `mostrarTramo` | Preparan eventos y el reloj de consulta, localizan un control o muestran el tramo por su ID. O(1) con etiquetas acotadas. |
| `actualizar` | La primera llamada llena los nombres y el selector de tramos en O(V + E). Más adelante reconstruye el índice de conexiones en O(E). |
| `enviar`, `comprobarVersion` | Enviar una edición actualiza los controles, llama a Java y sincroniza si cambió la versión. Su coste local incluye O(E) para refrescar los controles, más la sincronización. Comprobar una versión sin cambios procesa una respuesta de tamaño constante. |

## Medir los algoritmos

`pruebas/movilidad/MedicionDesempeno.java` usa el motor de producción y cuenta las repeticiones de calentamiento por separado. Sea N el número de muestras que se guardan y W el número de repeticiones de calentamiento. [Condiciones del experimento y resultados](06-desempeno.md)

| Método | Operación y complejidad |
| --- | --- |
| `main`, `Viaje`, `Muestra` | La entrada carga la red en O(B + V + E), prepara dos versiones y llama a comparar por cada caso. Los registros guardan la consulta o una medición en O(1). |
| `comparar` | Alterna el orden de Dijkstra y A* y comprueba el óptimo en cada par. Costo de (W + N) pares de búsquedas más ordenar dos arreglos de N tiempos. Ocupa O(N) para guardar las mediciones, además de la memoria de los motores. |
| `ejecutar`, `peso` | El primero cronometra una llamada a calcular, con su misma complejidad. El segundo elige km o minutos del resultado en O(1). |
| `imprimir` | Ordena N tiempos y elige el central. La ordenación de los tiempos domina la lectura O(1) de la mediana. En el JDK utilizado, la ordenación de enteros largos requiere O(N log N) como cota de tiempo. |

## Archivos para ejecutar y defender el proyecto

| Archivo o grupo | Uso en VS Code |
| --- | --- |
| `datos/cdmx.json`, `datos/red-minima.json` | Red de demostración y ejemplo pequeño intercambiable. En la terminal se puede escribir `.\ejecutar.cmd -Web -Red datos/red-minima.json`. |
| `ejecutar.cmd`, `ejecutar.ps1`, `.vscode/settings.json` | El primero invoca el segundo. Su función `Buscar-Jdk` localiza un compilador Java 17 o superior. El script compila fuentes y ejecuta la opción elegida. La configuración indica al editor dónde encontrar fuentes, bibliotecas y clases compiladas. |
| `lib/jackson-core`, `jackson-databind`, `jackson-annotations` (JAR) | Core reconoce y produce tokens JSON. Databind crea el árbol de campos y convierte objetos de respuesta en JSON. Annotations incluye las anotaciones que usa Jackson. `lib/TERCEROS.txt` recoge las licencias. |
| Biblioteca estándar de Java | `HashMap` y `LinkedHashMap` dan índices, `ArrayDeque` implementa la cola o pila, `PriorityQueue` ordena llegadas y `BigDecimal` suma pesos decimales. `HttpServer` recibe peticiones. Las reglas del grafo, recorridos, planificación y cambios de tráfico están implementados en este proyecto. |
| `web/index.html`, `web/estilos.css`, `web/fuente.woff2`, `web/LICENCIA-DM-Sans.txt` | El HTML define controles y paneles. CSS adapta su presentación. La fuente local y su licencia acompañan el diseño. JavaScript se ejecuta en el navegador usando su API nativa para HTTP, controles y dibujo SVG. |
| `pruebas/movilidad/PruebasEtapa1.java` a `PruebasEtapa4.java` | Comprueban respectivamente carga/modelo, exploración, rutas y servidor web. Las otras tres suites, `PruebasTrafico.java`, `PruebasAlternativas.java` y `PruebasWebDinamica.java`, cubren el reloj, la selección de caminos y la edición por HTTP. |
| `README.md`, `docs`, `evidencias` | El README explica cómo iniciar el proyecto. Las guías por etapa enseñan los casos y sus decisiones. Los registros y las capturas permiten contrastar los resultados de cada demostración. |

En la terminal de VS Code abierta en la carpeta del proyecto, ejecuta `.\ejecutar.cmd -Pruebas` para repetir las **155 comprobaciones**. Con `.\ejecutar.cmd -Desempeno` se repite la medición. Para la exposición abre la web con `.\ejecutar.cmd -Web`, selecciona el viaje y localiza primero el ID en la lista y después su flecha en el grafo. [Registro de pruebas](../evidencias/etapa-5.txt) · [Resultados de desempeño](../evidencias/desempeno.txt)
