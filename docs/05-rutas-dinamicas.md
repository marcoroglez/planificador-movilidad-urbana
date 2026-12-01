# Etapa 5 · Rutas dinámicas y alternativas

Un autobús tarda cuatro minutos de Bellas Artes a Hidalgo y la caminata entre esos puntos tarda doce. ¿Qué debería mostrar el planificador si se cierra el autobús durante la consulta? En esta etapa puedes provocar ese cambio, ver el desvío y reabrir el servicio para recuperar el viaje original. La misma consulta también se recalcula cuando cambia el tráfico.

## Reproduce el desvío en VS Code

1. Abre la carpeta **PlanificadorMovilidadUrbana**. En **Terminal → Nueva terminal**, ejecuta `.\ejecutar.cmd -Web` y abre la dirección que imprima Java. El servidor empieza con el tráfico en pausa y los valores del JSON. Si ya hay un servidor abierto, puedes utilizar su página o iniciar otra instancia con `-Puerto 0`.
2. En **Planificador**, elige **Bellas Artes** como origen, **Hidalgo** como destino, perfil **Público** y **Menor tiempo**. Pulsa **Calcular ruta**. El resultado inicial es T01, línea Centro, con 4 min. P01 aparece como alternativa a pie, con 12 min.
3. Abre **Editar tramos**, selecciona T01 y pulsa **Cerrar tramo**. Sin pulsar de nuevo **Calcular ruta**, observa que P01 se convierte en la recomendada y T01 pasa a dibujarse con línea discontinua. Si también cierras P01, el viaje queda sin ruta y desaparece la flecha resaltada.
4. Selecciona T01 y pulsa **Reabrir tramo**. Reabre también P01 si lo cerraste. La recomendación vuelve a T01. Mantén T01 seleccionado, escribe **18** en **Tiempo actual (min)** y pulsa **Aplicar minutos**. P01 vuelve a ganar con 12 min. Los 18 min se aplican inmediatamente a T01.
5. Pulsa **Restablecer simulación** y después **Avanzar un paso**. En el primer paso de la red CDMX, T01 pasa de 4 a 14 min y P01 conserva sus 12 min. Es un ejemplo repetible para explicar por qué cambia la ruta sin cerrar calles.
6. Pulsa **Iniciar automático** y observa el siguiente paso después de diez segundos. **Pausar automático** mantiene el último paso observado. Para volver a los tiempos y aperturas del archivo, usa **Restablecer simulación**. Cuando termines, **Ctrl+C** en la terminal detiene el servidor.

**Paso** cuenta intervalos de tráfico. **Versión** identifica el estado publicado. Cerrar un tramo cambia la versión aunque el paso siga igual. Todas las pestañas de la misma instancia comparten los cambios en memoria. Reiniciar el servidor vuelve a leer el archivo original.

## Ver dos alternativas en un mismo viaje

Restablece la simulación y calcula **Zócalo → Balderas**, perfil **Público**, por **Menor tiempo**. En **Opciones del viaje**, pulsa cada itinerario para ver sus tramos y la flecha correspondiente.

| Opción | IDs de los tramos en orden | Minutos |
| --- | --- | ---: |
| Recomendada | T03 → T05 | 12.5 |
| Alternativa 1 | T03 → T01 → T04 | 16 |
| Alternativa 2 | P03 → T05 | 22.5 |

Cambiar de opción cambia la vista del itinerario. Dijkstra y A* se siguen comparando por la ruta óptima. Tras un cambio en la red, el planificador vuelve a mostrar la recomendación de la versión nueva. Una consulta en **Conectividad** también se actualiza. Un formulario que acabas de editar espera a que confirmes el viaje.

## Del botón al grafo

| Archivo | Función |
| --- | --- |
| `web/index.html`, `estilos.css` y `dinamica.js` | Muestran los controles, envían las ediciones mediante HTTP y consultan la versión aproximadamente una vez por segundo mientras la página está visible. |
| `src/movilidad/ServidorWeb.java` | Mantiene una simulación por instancia. `GET /api/estado` lee la versión. `POST /api/tramo` recibe una edición y `POST /api/simulacion` cambia el reloj, avanza o restablece. Jackson interpreta el JSON. |
| `SimulacionTrafico.java` | Conserva los valores originales, las ediciones y un reloj que mide tiempo transcurrido. Cuando se consulta tras uno o varios intervalos, calcula el último paso vencido y publica un grafo completo. Una consulta iniciada en la versión anterior conserva sus datos hasta terminar. |
| `ConsultasWeb.java` y `RutasAlternativas.java` | La primera clase pide la recomendación y las alternativas sobre la misma versión. La segunda enumera itinerarios permitidos sin repetir vértices y conserva hasta dos distintos de la recomendación. |
| `web/app.js` y `grafo.js` | La página recupera el grafo de la versión nueva y recalcula la consulta activa. Antes de dibujar comprueba que coincidan la versión de la ruta y la de la red. Los IDs de la opción elegida determinan qué flechas resalta. |

El tráfico es determinista. Para transporte público y automóvil se aplica un ciclo de multiplicadores **1, 3.5, 1.4, 1.9 y 1.2** al factor inicial de cada tramo. El punto de entrada al ciclo depende de la posición de la arista en el archivo. Un tiempo manual distinto del vigente se convierte en su nueva base con factor 1 para ese paso. Las caminatas conservan sus minutos entre pasos. Los kilómetros, el costo y los cierres se conservan durante la simulación. Los valores de los próximos pasos se obtienen de la base, lo que evita que los multiplicadores se acumulen indefinidamente.

## Algoritmo de alternativas y complejidad

Primero se recorre la red en sentido inverso, desde el destino, para saber qué puntos pueden llegar hasta él. Después, un **DFS con pila** explora los caminos simples desde el origen. Descarta las conexiones cerradas, los modos no permitidos y los puntos ya presentes en el camino actual. Dos servicios con los mismos extremos siguen siendo opciones distintas si cambia el ID de un tramo. Cuando ya hay dos candidatos, se abandona cualquier rama cuyo peso parcial iguala o supera al segundo. Los pesos son no negativos, así que extender esa rama no puede mejorar su posición. En igualdad de peso se conserva el orden de exploración del archivo.

Por **distancia** se acumulan kilómetros y por **tiempo**, minutos actuales. Para **transbordos** se compara primero el número de cambios y después los minutos. Caminar conserva la última línea utilizada. La búsqueda puede dar cero, una o dos alternativas según el perfil y los caminos disponibles.

| Métodos | Tiempo y espacio relevantes |
| --- | --- |
| Constructor de `SimulacionTrafico`, `construirRed`, `publicarPaso`, `avanzar`, `modificar` y `restablecer` | Crear una versión con pesos distintos requiere O(V + E) en tiempo y espacio. Una edición sin efecto puede devolver la misma vista. |
| `vista`, `actualizarReloj`, `automatico` y `factorFinito` | Consultar el reloj, cambiar el modo o limitar un factor cuesta O(1) sin pasos vencidos. Publicar el último paso vencido cuesta O(V + E), incluso si han pasado muchos intervalos. |
| `lleganAlDestino`, `marco`, `mismaSecuencia`, `guardar` | Alcanzabilidad inversa en O(V + E). Preparar un marco copia sus d salidas en O(d). Comparar o guardar una secuencia de K tramos cuesta O(K). |
| `RutasAlternativas.calcular`, `Peso.sumar` y `Peso.compareTo` | Con P prefijos examinados, una cota conservadora del tiempo esperado es O((P + 1)·(V + E)). El espacio es O(V + E). Actualizar o comparar el peso cuesta O(1) con precisión y textos acotados. En una red densa P puede crecer factorialmente. Esta enumeración está pensada para redes pequeñas. |
| `ConsultasWeb.ruta`, `alternativa`, `itinerario` y `contarCambios` | Al costo de la búsqueda principal se añade la búsqueda de alternativas por recomendación distinta y O(K) para preparar cada itinerario. La tabla de algoritmos cronometra el cálculo de la ruta principal. |
| `dinamica.js` y `app.js` al refrescar | Leer una versión cuesta O(1) para la pestaña. Instalar la red actualizada requiere O(V + E) antes del nuevo cálculo y del dibujo. [Complejidad del grafo dibujado](04-interfaz-web.md) |

V cuenta ubicaciones y E, conexiones dirigidas. Las cotas suponen identificadores de longitud acotada y acceso esperado constante a los mapas. La simulación calcula el mejor viaje con las condiciones del paso actual. Un viaje que dure varios minutos puede recalcularse con condiciones distintas en el siguiente paso.

## Pruebas y evidencia

En la terminal del proyecto, ejecuta `.\ejecutar.cmd -Pruebas`. En Windows pasaron **155 de 155 comprobaciones**. A las 107 de las etapas anteriores se añadieron 48.

| Archivo de prueba | Pasaron | Qué comprueba |
| --- | ---: | --- |
| `PruebasTrafico.java` | 24 | Usa un reloj controlado para comprobar pausa, intervalos, edición, cierres y conservación de una vista anterior. |
| `PruebasAlternativas.java` | 12 | Compara IDs concretos, empates, ciclos, tramos paralelos y cambios de pesos. |
| `PruebasWebDinamica.java` | 12 | Verifica las respuestas del servidor a las peticiones que usa el navegador. |

Para tu exposición, captura el itinerario antes y después de cerrar T01. Deja visibles el paso, la versión y el ID resaltado para que se pueda seguir el cambio. El otro ejemplo para defender es ZOC → BAL con las dos alternativas y sus minutos. [Registro de ejecución](../evidencias/etapa-5.txt) · [Captura de la etapa](../evidencias/etapa-5.png)

Para la reflexión, explica por qué una conexión puede seguir abierta y dejar de ser la más rápida. Para el informe de desempeño, compara el tiempo de cálculo y los estados expandidos por Dijkstra y A* sobre la misma versión de la red. Para la presentación, reproduce el cierre de T01 y muestra en qué momento cambia la recomendación.
