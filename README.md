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

## Compilar
Necesitas Java 17.
```
./gradlew build        # el mod queda en build/libs/zombicity-<versión>.jar
./gradlew runClient    # abre Minecraft con el mod para probar
```
