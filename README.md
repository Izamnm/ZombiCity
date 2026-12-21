# ZombiCity

Mod para **Minecraft 1.20.1 (Forge 47.x)**. Un RPG de zombis por oleadas dentro de una torre gigante.

## Paso 1: La Grieta (hecho)

### Ítems
| Ítem | Cómo se consigue |
|---|---|
| **Corazón de Zombi** | Lo suelta un zombi, husk, ahogado o aldeano zombi cuando lo mata un jugador (1 %). |
| **Diamante Rojo** | 8 diamantes alrededor de 1 Corazón de Zombi en la mesa de crafteo. |

### Portal de entrada (en el piso, como el del End)
```
capa de arriba:        capa de abajo:
  . O O O .
  O L L L O              N N N
  O L L L O              N N N
  O L L L O              N N N
  . O O O .
```
`O` = obsidiana (12 bloques, las esquinas dan igual), `L` = lava (fuente), `N` = netherrack debajo de la lava.
Tira un **Diamante Rojo** a la lava: cae un rayo y la lava se convierte en el portal. Métete y entras a La Grieta.

### La Grieta
- Dimensión vacía, roja como el Nether, con una luna de sangre que da vueltas en el cielo (una vuelta cada 2 minutos).
- Una isla flotante de netherrack con plantas secas y rocas que flotan alrededor.
- **Una torre de 100 pisos** (8 bloques de alto cada uno; la cima está en y=864), con escaleras en espiral y 5 estilos que cambian según la altura:
  1–9 ladrillo del Nether · 10–24 piedra negra · 25–49 pizarra profunda · 50–74 sangre · 75–100 obsidiana.
- La barra de acción muestra en qué piso estás.

### Cómo salir
Solo hay dos formas: **morir** o encontrar una **puerta de salida roja** (1×2) en el centro de los pisos **10, 25, 50, 75 y 100**.
La puerta te lleva a tu cama o, si no tienes, al spawn del mundo.
Dentro de La Grieta los jugadores en supervivencia no pueden romper ni poner bloques, las explosiones no rompen la torre,
las camas explotan y no se puede escapar por portales del Nether ni del End. (Los jugadores en creativo sí pueden.)
Todo esto se puede desactivar en `config/zombicity-common.toml`.

## Paso 2: la subida, zombis nuevos y tiendas (hecho)

### Cómo se sube (en equipo)
- Todos los jugadores que están en La Grieta suben **juntos, como un equipo**.
- Cada escalera está tapada por un **Sello de la Grieta** (membrana roja).
- Los zombis de un piso **aparecen cuando el equipo llega** a ese piso, nunca antes, y son
  **los del piso × número de jugadores** (piso 1: 4 con uno, 8 con dos…).
- Cuando matan a todos (barra roja de arriba) el sello se abre para el equipo.
- Cuando alguien sube, los que se quedaron abajo aparecen arriba. **No se puede volver a bajar.**
- Si alguien muere o sale, el equipo sigue; si vuelve a entrar, aparece en el piso del equipo.
- Cuando no queda nadie dentro, la subida se reinicia pero lo desbloqueado se queda:
  en los pisos ya superados salen **1 a 3 zombis por jugador**.
- Los zombis son más fuertes cuanto más alto (+4 % de vida y +2 % de daño por piso).
- **Zombis potenciados:** por piso, como máximo **uno por jugador** (de cualquier tipo, al azar) sale con
  **1 a 3 efectos al azar**: resistencia, resistencia al fuego, regeneración, velocidad, fuerza, salto o absorción.
  La probabilidad sube con la altura (25 % en el piso 1, segura desde el piso 50).

### Zombis
| Pisos | Qué sale |
|---|---|
| 1–5 | Zombi, husk y aldeano zombi |
| 6+ | + **Zombi Nevado**: deja nieve donde pisa; se derrite en 5 s y te frena un 50 % mientras estás encima |
| 8+ | + **Zombi Corredor**: mucho más rápido (0.34 contra 0.23 del normal), pero pega la mitad (1.5) y tiene menos vida (14) |
| 11+ | + **Zombi con Martillo**: pega 7 (como una espada de diamante), con sonido de yunque y polvo |
| 13+ | + **Zombi Bruto** (tanque): 20 % más grande, 50 de vida, armadura natural 12 (con el mismo golpe pierde ~40 % menos vida), casi no lo empujan y pega 6 con empujón, pero es lento (0.17). Pisa fuerte |
| 16+ | + **Zombi Nigromante**: se para, levanta los brazos y marca el piso con círculos de fuego de almas; 1.5 s después **salen zombis del piso** (2 por hechizo, 3 desde el piso 40, máximo 4 vivos, un hechizo cada 10–13 s). Mientras salen no se mueven ni se les puede pegar. Si matas al nigromante, **sus invocados se deshacen** |

En La Grieta los zombis **solo sueltan Pedazos de Grieta**, la moneda de las tiendas, y siempre:
**1** el zombi normal (y husk, aldeano zombi…), **1** el corredor, **2** el nevado, **2** el del martillo, **3** el bruto y **3** el nigromante.
Los zombis invocados por el nigromante no sueltan nada (ni experiencia), pero hay que matarlos para despejar el piso.
Los pedazos **parpadean** en el piso (cada vez más rápido) y **se borran a los 10 segundos**: ¡agárralos rápido!

### Tiendas
Cada 5 pisos, al despejarlo, aparece un **Explorador** con una tienda. Van rotando:
5 armas · 10 comida · 15 equipamiento · **20 runas** · 25 pociones · 30 armas…
- La primera vez que superas ese piso, la tienda está **abierta**.
- Si ya lo habías superado, está **cerrada**: se abre pagando **10 diamantes** o **1 diamante rojo**.
- Se compra con **Pedazos de Grieta**: click en el objeto. El precio sale en el tooltip, y lo que no te alcanza se ve en rojo.
- En creativo, **agachado + click** al explorador cambia el tipo de tienda (para probar).

#### Tienda de Runas: pergaminos de un solo uso (click derecho)
| Pergamino | Qué hace | Precio |
|---|---|---|
| Curación | Vida llena al instante (no se gasta si ya la tienes llena) | 15 |
| Regeneración | Regeneración II, 15 s | 15 |
| Absorción | 6 corazones dorados, 2 min | 20 |
| Velocidad | Velocidad II, 45 s | 10 |
| Bola de Fuego I / II / III | 6 de daño / 10 de daño / 3 bolas en abanico de 10. Queman | 20 / 40 / 70 |
| Hielo I / II / III | 4 de daño / 7 / 3 proyectiles de 7. **Congelan 2 s** (el zombi no se mueve ni ataca) | 20 / 40 / 70 |
| Destino | 90 %: espada o pieza de armadura de **netherita encantada al máximo**. 10 %: **mueres** | 100 |

Los hechizos atraviesan a los jugadores (no hay fuego amigo) y no rompen bloques.
Las demás tiendas todavía no venden nada.

### Rayos
En el vacío caen rayos de decoración (no queman ni hacen daño).

> Si ya habías entrado a La Grieta con la versión anterior, borra la carpeta
> `dimensions/zombicity/la_grieta` de tu mundo para que la torre se vuelva a generar con los sellos.

## Pruebas automáticas
`./gradlew runGameTestServer` sube la torre con un jugador de prueba y revisa: zombis por piso, sellos,
no poder bajar, Pedazos de Grieta, explorador, pagos de la tienda, reinicio al morir, martillo, nieve,
zombis potenciados, corredor y bruto, la tienda de runas y todos los pergaminos, el nigromante (invoca solo, los invocados salen del piso y mueren con él)
y una partida en equipo con 3 jugadores.

## Compilar
Necesitas Java 17.
```
./gradlew build        # el mod queda en build/libs/zombicity-<versión>.jar
./gradlew runClient    # abre Minecraft con el mod para probar
```
