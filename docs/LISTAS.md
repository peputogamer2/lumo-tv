# Listas recomendadas para Lumo TV

Listas públicas y gratuitas (fuentes abiertas: iptv-org, Free-TV y Pluto TV) probadas al 18-12-2026.
Copia la URL y pégala en **Lista M3U** dentro de la app.

## Recomendadas

| Nombre | URL | Contenido | Notas |
|---|---|---|---|
| iptv-org Chile | `https://iptv-org.github.io/iptv/countries/cl.m3u` | 221 canales chilenos | Liviana y estable (46 KB) |
| iptv-org Español | `https://iptv-org.github.io/iptv/languages/spa.m3u` | 2472 canales en español | 3/5 streams probados OK |
| Free-TV/IPTV | `https://raw.githubusercontent.com/Free-TV/IPTV/master/playlist.m3u8` | ~2190 canales internacionales | 4/5 streams probados OK |

## Pluto TV (canales FAST oficiales, gratuitos)

| Nombre | URL | Canales |
|---|---|---|
| Pluto TV ES | `https://raw.githubusercontent.com/JMigue85/IPTV-SV/refs/heads/main/PlutoTV.ES.m3u` | 129 |
| Pluto TV MX | `https://raw.githubusercontent.com/JMigue85/IPTV-SV/refs/heads/main/PlutoTV.MX.m3u` | 183 |

## Pesada (mejor evitar en TV)

- iptv-org global: `https://iptv-org.github.io/iptv/index.m3u` (11553 canales, ~2,5 MB).

## Cómo cargarlas

1. **Lumo TV -> Lista M3U** -> nombre (ej. `iptv-org Chile`) -> pegar la URL.
2. Si es incómodo escribir con el control, en el teclado de pantalla aparece `http://IP_DEL_TV:8787`:
   ábrelo desde el celular en la misma Wi-Fi, pega la URL, **Enviar a la TV** y luego **Cargar**.
3. Espera **Cargando lista...** y entra a **TV en vivo -> Chile** (o la categoría que quieras) -> OK.
4. En **Ajustes** puedes activar/desactivar listas, actualizarlas (**Actualizar lista**) o agregar un EPG XMLTV.

## A tener en cuenta

- Los canales gratuitos se caen o geobloquean a ratos.
- Las URLs de GitHub son fijas: la lista se actualiza sola cuando el repositorio la actualiza.
- Para canales premium de pago (deportes, PPV) se usa **Xtream Codes** (servidor + usuario + clave).
