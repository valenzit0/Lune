## Lune v2.4.2

### Novedades
* **Widgets rediseñados (Motor V2):**
  * Nuevos estilos de fondo: Desenfocado, Sólido (con colores independientes para tema claro/oscuro y contraste automático), Dinámico, Cristal translúcido con opacidad ajustable y **Shaders AGSL fluidos** (modo estático por canción o animado en bucle).
  * Carátulas físicas coleccionables: Cuadrada, Circular, Vinilo, **Funda + Vinilo** y **Estuche CD**.
  * Diseño adaptativo ampliado hasta **4×3 y 4×4**, con mini-cola interactiva de los próximos 3 temas tocables.
  * Barra de progreso en vivo (Línea fina u Onda animada) y visualización de **letras sincronizadas (`.lrc`)** directamente en el widget.
  * Etiquetas superiores configurables (salida de audio activa y calidad/formato del archivo).
  * Accesos rápidos laterales personalizables (Favorito, Aleatorio, Repetir o Ecualizador) y estilos de botón Play/Pausa sincronizados con el reproductor o personalizados.
  * Modo **"Sin reproducción" inteligente** con accesos directos a Reanudar, Aleatorio y Favoritos.
* **Nuevo editor de widgets con vista previa 1:1 en vivo:**
  * Renderiza en tiempo real los mismos fondos, shaders, carátulas y barras de progreso del escritorio.
  * Permite probar los tamaños **4×2**, **4×4**, **2×2**, el estado **Sin música** y el modo **Día / Noche** antes de salir de la app.

### Mejoras
* **Motor del widget unificado:** `LuneWidgetProvider` centraliza todo el renderizado y usa actualizaciones parciales (`partiallyUpdateAppWidget`) para el progreso y las letras, evitando parpadeos y reinicios del fondo animado.
* **Bordes y esquinas dinámicas:** soporte para radio de esquinas configurable (8 dp a 32 dp) y borde cristalino opcional.

### Correcciones
* **Efecto de Dinámica (`DynamicsEffect`) corregido:** se reescribió sobre la API nativa `DynamicsProcessing` de Android (compresor multibanda de 3 bandas + limitador estéreo enlazado). Ahora los presets **Light**, **Medium**, **Strong** y **Night** se aplican correctamente en ambos canales sin distorsión ni errores silenciosos.
* Correcciones generales de estabilidad en el servicio de reproducción y acciones rápidas desde el widget.