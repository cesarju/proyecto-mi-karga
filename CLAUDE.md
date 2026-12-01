# Reglas de UI/UX (obligatorias)
- Material Design 3. Colores, tipografía y formas SOLO desde el tema.
- Nada de colores, tamaños de texto ni dimensiones hardcodeados.
- Espaciado en múltiplos de 8dp (4dp para ajustes finos).
- Áreas táctiles mínimo 48x48dp.
- Todo ícono/imagen con contentDescription (o null si es decorativo).
- Textos en strings.xml, nunca en el código.
- Cada pantalla con datos debe manejar: cargando, vacío, error (con reintentar) y contenido.
- Soportar modo claro y oscuro.
- No cambiar la lógica de negocio ni las llamadas a API/BD al tocar la UI.

# Verificación
- Después de cada cambio: ./gradlew assembleDebug y ./gradlew lint
- No digas que terminaste si no compila.
