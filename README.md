# ZombiCity

Mod para **Minecraft 1.20.1 (Forge 47.x)**. Un RPG de zombis por oleadas dentro de una torre gigante.

## Paso 1: La Grieta (hecho)

### Ítems
| Ítem | Cómo se consigue |
|---|---|
| **Corazón de Zombi** | Lo suelta un zombi, husk, ahogado o aldeano zombi cuando lo mata un jugador: 1 %, +1 % por cada nivel de Botín (4 % con Botín III). No sale dentro de La Grieta. |
| **Diamante Rojo** | 8 diamantes alrededor de 1 Corazón de Zombi en la mesa de crafteo. |
| **Códice de la Grieta** | 1 libro + 1 Corazón de Zombi (sin forma). Un libro viejo que explica el portal solo con dibujos y con el idioma de la mesa de encantamientos. En la mano se ve en 3D y **se abre solo al seleccionarlo**; con click derecho lo lees (flechas o ← → para pasar las hojas). |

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
- **Una torre gótica de 100 pisos** (8 bloques de alto cada uno; la cima está en y=864), con escaleras en espiral y 5 estilos que cambian según la altura:
  1–9 ladrillo del Nether · 10–24 piedra negra · 25–49 pizarra profunda · 50–74 sangre · 75–100 obsidiana.
  - Por dentro: columnas góticas (zócalo con escalones, fuste en cruz con cadenas, capitel abierto y faroles de almas colgando),
    bóveda con nervios, candelabro central, pilastras en el muro, **cabezas de zombi y de esqueleto colgando de cadenas**, telarañas, velas,
    huesos tirados y **charcos de sangre** en el piso. Poca luz: da miedo pero se ve.
  - Por fuera: contrafuertes con remates, ventanas en arco con un "ojo" que brilla en la punta, **chorreones de sangre**
    debajo de las ventanas, cornisas cada 5 pisos con enredaderas carmesí colgando y una azotea con **espinas que arden con fuego de almas**.
- La barra de acción muestra en qué piso estás.

### Cómo salir
Solo hay dos formas: **morir** o encontrar una **puerta de salida roja** (1×2) en el centro de los pisos **10, 25, 50, 75 y 100**.
La puerta te lleva a tu cama o, si no tienes, al spawn del mundo, con **10 segundos de resistencia al fuego**
(para que no te quemes si apareces junto a la lava del portal).
Dentro de La Grieta los jugadores en supervivencia no pueden romper ni poner bloques, las explosiones no rompen la torre,
las camas explotan y no se puede escapar por portales del Nether ni del End. (Los jugadores en creativo sí pueden.)
Todo esto se puede desactivar en `config/zombicity-common.toml`.

## Paso 2: la subida, zombis nuevos y tiendas (hecho)

### Cómo se sube (en equipo)
- Cada jugador sube **su propia torre**, solo o con los que invite a su equipo (ver *Equipos*, v0.13).
- Cada escalera está tapada por un **Sello de la Grieta** (membrana roja).
- Los zombis de un piso **aparecen cuando el equipo llega** a ese piso, nunca antes, y son
  **los del piso más un 70 % por cada compañero** (hasta 24 con un jugador y 48 con el equipo completo).
- Cuando matan a todos (barra roja de arriba) el sello se abre para el equipo.
- Cuando alguien sube, los que se quedaron abajo aparecen arriba. **No se puede volver a bajar.**
- Si alguien muere o sale, el equipo sigue; si vuelve a entrar, aparece en el piso del equipo.
- Cuando no queda nadie dentro, la subida se reinicia pero lo desbloqueado se queda:
  en los pisos ya superados salen **1 a 3 zombis por jugador**.
- Los zombis son más fuertes cuanto más alto: **+5 % de vida y +3 % de daño por piso**, +1 de armadura cada 8 pisos
  y cada vez los empujas menos. La **dificultad del mundo** también cuenta: en fácil tienen 80 % de vida, en difícil 130 %.
- **Zombis potenciados:** por piso, **uno por jugador** (dos desde el piso 40, tres desde el 80) (de cualquier tipo, al azar) sale con
  **1 a 3 efectos al azar**: resistencia, resistencia al fuego, regeneración, velocidad, fuerza, salto o absorción.
  La probabilidad sube con la altura (30 % en el piso 1, segura desde el piso 35).

### Zombis
| Pisos | Qué sale |
|---|---|
| 1–5 | Zombi, husk y aldeano zombi |
| 6+ | + **Zombi Nevado**: deja nieve donde pisa; se derrite en 5 s y te frena un 50 % mientras estás encima |
| 7+ | + **Zombi Corredor**: mucho más rápido (0.34 contra 0.23 del normal), pero pega la mitad (1.5) y tiene menos vida (14) |
| 10+ | + **Zombi con Martillo**: pega 7 (como una espada de diamante), con sonido de yunque y polvo |
| 12+ | + **Zombi Bruto** (tanque): 20 % más grande, 50 de vida, armadura natural 12 (con el mismo golpe pierde ~40 % menos vida), casi no lo empujan y pega 6 con empujón, pero es lento (0.17). Pisa fuerte |
| 15+ | + **Zombi Nigromante**: se para, levanta los brazos (con orbes de energía en las manos) y marca el piso con **círculos mágicos en 3D**; 1.5 s después **salen zombis del piso** (2 por hechizo, 3 desde el piso 40, máximo 4 vivos, un hechizo cada 10–13 s). Mientras salen no se mueven ni se les puede pegar. Si matas al nigromante, **sus invocados se deshacen** |
| 18+ | + **Zombi Momia**: lenta (0.2) y dura (28 de vida, armadura 3). Su golpe te **debilita**. Cuando te ve levanta los brazos sobre un círculo de arena y **suelta 3 murciélagos malditos** (4 desde el piso 40, máximo 6 vivos, cada 8–11 s) que te persiguen, te muerden y dan vueltas antes de volver. Los murciélagos duran 15 s y **se deshacen si matas a la momia** |
| 50+ / 75+ | Cada vez menos zombis comunes: más brutos, martillos, nigromantes y momias |

En La Grieta los zombis **solo sueltan Pedazos de Grieta**, la moneda de las tiendas, y siempre:
**1** el zombi normal (y husk, aldeano zombi…), **1** el corredor, **2** el nevado, **2** el del martillo, **3** el bruto, **3** el nigromante y **3** la momia.
Los zombis invocados por el nigromante no sueltan nada (ni experiencia), pero hay que matarlos para despejar el piso.
Los murciélagos de la momia tampoco sueltan nada y no hace falta matarlos para despejar.

Efectos 3D de los zombis: orbes en las manos del nigromante y la momia mientras conjuran, círculos mágicos en el piso
(morados del nigromante, de arena de la momia) y tres esquirlas de hielo que flotan alrededor del zombi nevado.
Los pedazos **parpadean** en el piso (cada vez más rápido) y **se borran a los 10 segundos**: ¡agárralos rápido!

### Tiendas
Cada 5 pisos, al despejarlo, aparece un **Explorador** con una tienda. Van rotando:
5 armas · 10 comida · 15 equipamiento · **20 runas** · 25 pociones · 30 armas…
Cada tienda tiene **4 niveles** según el piso (I: 5–25 · II: 30–50 · III: 55–75 · IV: 80–100), así que cada tipo aparece 4 veces y cada vez vende cosas mejores.
- La primera vez que superas ese piso, la tienda está **abierta**.
- Si ya lo habías superado, está **cerrada**: se abre pagando **10 diamantes** o **1 diamante rojo**.
- Se compra con **Pedazos de Grieta**: click en el objeto. El precio sale en el tooltip, y lo que no te alcanza se ve en rojo.
- En creativo, **agachado + click** al explorador cambia el tipo de tienda (para probar).

#### Tienda de Runas: runas de un solo uso (click derecho)
Los zombis **potenciados** (con efectos) brillan en morado a través de las paredes.
| Runa | Qué hace | Precio |
|---|---|---|
| Curación | Vida llena al instante (no se gasta si ya la tienes llena) | 23 |
| Regeneración | Regeneración II, 15 s | 23 |
| Absorción | 6 corazones dorados, 2 min | 30 |
| Velocidad | Velocidad II, 45 s | 15 |
| Bola de Fuego I / II / III | 6 de daño / 10 de daño / 3 bolas en abanico de 10. Queman | 30 / 60 / 105 |
| Hielo I / II / III | 4 de daño / 7 / 3 proyectiles de 7. **Congelan 2 s** (el zombi no se mueve ni ataca) | 30 / 60 / 105 |
| Destino | 90 %: espada o pieza de armadura de **netherita encantada al máximo**. 10 %: **mueres** | 150 |

Los hechizos tienen **modelos 3D**: la bola de fuego es un núcleo ardiente con capas que giran y estela;
el hielo es un cristal que gira con esquirlas alrededor. Atraviesan a los jugadores (no hay fuego amigo) y no rompen bloques.

#### Las demás tiendas (precios base en Pedazos de Grieta: **en el juego cuestan 50 % más**)
| Tienda | I (pisos 5–25) | II (30–50) | III (55–75) | IV (80–100) |
|---|---|---|---|---|
| Armas | espada de hierro 12, arco 10, espada Filo I 22 | espada de diamante 45, Filo II 70, Golpeo III 75 | diamante Filo IV + Aspecto Ígneo 110, arco Poder V 110 | **netherita** Filo V… 160, arco Poder V + Infinidad 150 |
| Comida | pan, carne, papas 6–10, manzana de oro 25 | 16 filetes 12, 2 manzanas de oro 40 | manzana de oro encantada 160 | 64 filetes 25, manzana encantada 140 |
| Equipamiento | armadura de hierro 14–30 | armadura de diamante 40–75 | diamante Protección IV 75–120, tótem 150 | **netherita** Protección IV + Reparación 110–170, tótem 130 |
| Pociones | curación 12, fuerza 25, tortuga 30 | versiones fuertes / arrojadizas 20–45 | ← | ← |

Los precios están calculados con lo que ganas subiendo **solo**: unos **35 pedazos al piso 5, 113 al 10, 244 al 15,
428 al 20** y después ~200 cada 5 pisos (**~3630 en total** hasta el piso 100, más lo que dé la inteligencia).
Desde la v0.8 todo cuesta **50 % más** (con keepInventory no se pierde nada al morir, así que comprar tiene que doler):
alcanza para **una cosa buena por tienda**, no para todo.

### Nivel de personaje (en el Explorador, siempre aparte de la tienda)
A la derecha de la tienda de cualquier Explorador (abierta o cerrada) hay 4 mejoras permanentes.
**Son permanentes:** no se pierden al morir (las veces que sea), ni al salir del mundo o cambiar de dimensión.
Cada nivel cuesta un poco más que el anterior.
| Mejora | Por nivel | Máximo | Precio (primer → último) | Total |
|---|---|---|---|---|
| ❤ Salud | +½ corazón | 40 niveles (+20 corazones) | 5 → 51 | 1120 |
| ⚔ Fuerza | +5 % de daño | 30 (+150 %) | 7 → 79 | 1290 |
| ➶ Velocidad | +5 % de velocidad | 30 (**x2.5**) | 6 → 58 | 951 |
| 👁 Inteligencia | +5 % de soltar un pedazo extra | 10 (50 %) | 18 → 126 | 720 |

Comprar todo cuesta ~4080, más de lo que da una subida completa: hay que repartir (o subir otra vez).
Las "gemas" de la inteligencia son los **Pedazos de Grieta**.

### Rayos
En el vacío caen rayos de decoración (no queman ni hacen daño).

> Si ya habías entrado a La Grieta con una versión anterior, borra la carpeta
> `dimensions/zombicity` de tu mundo para que la torre se vuelva a generar con el diseño nuevo.

### Keep inventory
Con ZombiCity la regla **keepInventory está siempre activada**: al morir no pierdes tu inventario ni tu experiencia.
Si alguien la apaga con `/gamerule`, se vuelve a prender sola. Se puede desactivar en `config/zombicity-common.toml`
(`keepInventory = false`).

### Idiomas
Español (México, España, Argentina, Chile, Ecuador, Uruguay, Venezuela y andaluz) e inglés.

## Paso 3: espadas de La Grieta (v0.8)

Cinco espadas que **solo se consiguen con los Exploradores** de la torre. No están en los catálogos: cada explorador,
al llegar, tira los dados y a veces trae **una** espada en el hueco del centro de la fila de abajo (marco dorado).
Se vende **una sola vez** (si la compra un jugador, desaparece para los demás) y en el chat avisa: *"El explorador trae algo especial"*.

| Espada | Daño | Poder | Precio |
|---|---|---|---|
| **Colmillo Oxidado** (café) | 7 | La primera: solo pega más fuerte que el hierro | 90 |
| **Espada Vampírica** (rosa) | 7 | Al golpear arranca un **orbe de vida** (3D) que vuela hacia ti: le roba 2 corazones y te cura 3. Espera de 6 s | 480 |
| **Filo de Obsidiana Ígnea** (mango de blaze) | 8 | Quema al golpear. Click derecho: **onda de llamas** en media luna (3D) que avanza 15 bloques, se abre y quema a cada monstruo que toca (8 de daño). Cada 4 s | 520 |
| **Espada de Rubí** (roja) | 9 | **3 golpes seguidos** (sin dejar pasar 3 s) encierran al enemigo en un **cristal de rubí** (3D) y lo congelan 3 s. Si le pegas al cristal **explota**: esquirlas y anillos de rubí, 12 de daño al encerrado y daño a los monstruos de alrededor | 800 |
| **Espada del Wither** (negra) | 9 | Marchita al golpear. Click derecho: invoca **2 withers aliados** chiquitos por 20 s que te siguen y le disparan calaveras a los monstruos (no explotan, no rompen bloques, no tienen barra de jefe, no sueltan estrella y no te lastiman). Cada 60 s | 1100 |

Los poderes **nunca lastiman a jugadores**, ni al explorador, ni a los withers aliados.

**¿Cuándo sale una espada?**
- Probabilidad base según el nivel de la tienda: 22 % (I), 30 % (II), 38 % (III), 46 % (IV). La tienda de **armas** la duplica.
- **Dificultad:** en difícil salen 25 % menos y cuestan 25 % más; en fácil salen 20 % más y cuestan 15 % menos.
- **Suerte** (poción de suerte, atributo Suerte del mejor jugador del equipo): cada punto suma 20 % de probabilidad y hace más probables las raras.
- Qué espada sale según el nivel: I casi siempre el Colmillo (nunca rubí ni wither); II vampírica e ígnea (y a veces la Katana Carmesí); III y IV rubí, wither, Filo del Vacío y Hoja Soberana.

## Paso 4: jefes, final y Nueva partida+ (v0.9)

> **Si ya tenías un mundo con La Grieta:** la torre ahora es más alta. Borra la carpeta
> `saves/<tu mundo>/dimensions/zombicity` (con el juego cerrado) para que se vuelva a generar. Tu inventario y tus niveles no se pierden.

### Torre más alta y azotea
- Cada piso mide ahora **10 bloques** (antes 8): techos más altos, candelabros y bóvedas.
- El **piso 100 es la azotea, al aire libre**: parapeto con almenas, torreones con fuego de almas,
  4 obeliscos, braseros y un círculo ritual con una estrella de sangre en el piso. Ahí se pelea contra el jefe final.

### Jefes (cada 25 pisos)
Cada jefe tiene **barra de jefe propia** (marco gótico con su emblema, relleno de su color, estela blanca del daño
recién hecho y marca en la mitad), **música de batalla** propia (el jefe final tiene la suya, más épica), **risa malvada** y una **fase 2** al bajar de la mitad de vida
(se transforma 3 s, ríe y se vuelve más rápido y agresivo). Su vida sube con los jugadores del equipo y con la dificultad.

| Piso | Jefe | Cómo pelea |
|---|---|---|
| 25 | **El Faraón Inmortal** | Murciélagos, tormenta de arena (te jala y ciega), maldiciones en el piso. En fase 2 y al 25 % se mete a un **sarcófago** invulnerable, se cura y suelta momias |
| 50 | **El Archinigromante** | Lo protegen **4 Cristales de Almas** (rayos morados): mientras vivan, recibe 85 % menos de daño. Invoca zombis, lluvia de runas, roba vida y se teletransporta. En fase 2 vuelve a poner cristales |
| 75 | **El Coloso Fundido** | Gigante con martillo y grietas de lava. **Ondas de choque** en el piso (¡salta para esquivarlas!), salto aplastante, lanza rocas y embiste |
| 100 | **La Sombra Sonriente** (la skin que mandaste) | **Tiene los poderes de todos**: onda de llamas, robo de vida, prisión de rubí, calaveras de wither, murciélagos, zombis, ondas de choque, nova de hielo y teletransporte. Su poder especial: **lanza bloques 3D de lava, piedra, lunas y soles** que orbitan sobre ella y caen donde marca un círculo: la lava deja un charco que quema, la piedra empuja, la luna te hace levitar y el sol explota. En fase 2 oscurece la pantalla y hace **lluvia de bloques** |

**Botín** (sin exagerar): Pedazos de Grieta, diamantes rojos y una **Esencia de Jefe**. La Sombra además suelta:
- **Filo de la Sombra** (la espada morada que mandaste; solo se consigue así). Daño 11, marchita al golpear.
  Click derecho: **2 necrófagos de sombra** (3 en nivel III) con la skin del jefe. Su toque **mata al instante** a los monstruos comunes,
  pero cada uno solo mata **3** y dura **12 s**. A los jefes y cristales solo les quitan 15. Espera de 45 s.
- **Corona de La Grieta**: casco que nunca se rompe, con visión nocturna y resistencia al fuego.

### Final y Nueva partida+
Al vencer a la Sombra: **¡VICTORIA!**, fuegos artificiales y la Grieta **se corrompe**: empieza la **Nueva partida+**.
La torre vuelve al piso 1 y en cada vuelta (Grieta Corrupta 1, 2, 3...) los zombis y jefes tienen **+50 % de vida y +25 % de daño**,
pero **sueltan el doble (o el triple...) de pedazos** y los jefes, el doble de botín.

### Forja de espadas (I → II → III)
Agáchate y haz click derecho a cualquier **Explorador** con una espada de La Grieta en la mano:
- **II**: la mitad de su precio en pedazos. **III**: tres cuartos de su precio + **1 Esencia de Jefe**.
- Cada nivel: **+1.5 de daño**, el poder recarga **15 % más rápido** y se vuelve más fuerte
  (la ígnea lanza 3 ondas en III, la vampírica cura más, el wither invoca uno más, el rubí necesita un golpe menos, el Filo de la Sombra da 3 necrófagos).

### Eventos de piso (15 % desde el piso 6)
| Evento | Qué pasa |
|---|---|
| **Oscuridad** | Casi no ves nada. Pedazos ×1.5 |
| **Luna de Sangre** | Zombis más rápidos y fuertes. Pedazos ×2 |
| **¡Horda!** | El doble de zombis |
| **Piso del Tesoro** | La mitad de zombis (con casco de oro), pedazos ×3 |

### Zombis nuevos
| Zombi | Desde | Qué hace | Pedazos |
|---|---|---|---|
| **Zombi Ladrón** (sombrero de bruja) | piso 9 | Te roba 5 pedazos al pegarte y **huye**. Si lo matas te los devuelve | 1 + lo robado |
| **Zombi Explosivo** (verde tóxico) | piso 14 | Se hincha, parpadea y **explota** cerca de ti (no rompe bloques) | 2 |
| **Zombi Escudero** (la skin vieja del tanque) | piso 20 | Escudo: **bloquea los golpes de frente**. Atácalo por la espalda o con magia | 2 |

El **Zombi Bruto (tanque)** ahora usa la skin nueva del uniforme azul #10.

### Morir en La Grieta
- Pierdes **la mitad de tus Pedazos de Grieta** (lo demás se queda, keepInventory sigue).
- Queda tu **alma** 3 minutos (si caíste al vacío o moriste fuera de la torre, aparece en el piso de tu equipo):
  - si un **compañero** la toca, **vuelves a la torre con ellos y recuperas los pedazos**;
  - si la tocas **tú** (al volver a entrar), recuperas tus pedazos.

### Los Pedazos de Grieta ahora son puntos
Ya no ocupan espacio: al pasar sobre un pedazo tirado **desaparece y se suma a tu contador** (como la experiencia),
aunque tengas el inventario lleno. El contador está junto a la barra rápida (siempre en La Grieta, y afuera si tienes alguno)
y al recoger sale un **"+N"** dorado. Los puntos se guardan aunque mueras o salgas del mundo.
Si tenías pedazos en el inventario de antes (o te los das con /give), se convierten solos en puntos.

### Más
- **Música y sonidos de ambiente** propios en La Grieta.
- **Logros** (pestaña ZombiCity): entrar, primera espada, pisos 25/50/75, cada jefe, victoria, Nueva partida+, forja III y rescatar a un compañero.

## Equipos, lava viva y pisos tranquilos (v0.13)

### Cada equipo tiene su torre
- **Solo**: cada jugador tiene **su propia torre**, con su progreso, sus atajos y su Grieta Corrupta.
- **En equipo** (hasta 4): los invitados suben la torre del **líder**. La torre de cada invitado se queda como la dejó.
- **Botón en el inventario** (el de las dos personitas, junto a stats y habilidades): se ve quién sube contigo y los demás jugadores del mundo, con un botón **Invitar**. Al invitado le llega un aviso en el chat y un punto amarillo en su botón; la invitación dura 2 minutos.
- **Sin spoilers**: hasta que un jugador entra por primera vez a La Grieta, el botón, la pantalla y los mensajes solo dicen "Equipo". No mencionan La Grieta, ni la torre, ni los pisos, ni quién está dentro. Al entrar ya sale todo. Los botones de stats y de la rama de habilidades tampoco aparecen hasta entonces, y la tecla V no dice nada. Los logros del mod solo se anuncian en el chat a quienes ya entraron, y en Controles la tecla se llama "Acción especial".
- También con comandos: `/equipo invitar|aceptar|rechazar|salir|expulsar`.
- Cualquiera del equipo puede invitar, pero solo el líder puede expulsar. Si el líder sale, el equipo se deshace y cada quien vuelve a su torre. No se puede cambiar de equipo a media pelea.
- **Lo que ayudas a despejar también cuenta en tu torre**, si era el siguiente piso que te tocaba. Los jefes solo cuentan si peleaste contra ellos.
- Todas las torres están en la misma dimensión, separadas 1024 bloques, y solo se cargan las que tienen gente dentro. Cada torre recorrida ocupa unos 9 MB en disco.
- La primera vez que alguien entra, su torre se crea en segundo plano: espera unos segundos dentro del portal y nadie más lo nota (antes se congelaba todo el servidor unos 4 s). Si se aleja del portal, no entra. Al encender el portal ya se va preparando la de quienes están al lado. Salir, volver a entrar y cambiar de equipo estando dentro tampoco congelan el servidor.
- Si el portal está justo donde reapareces, ya no te vuelve a tragar: como en el del Nether, hay que salir del bloque para cruzar otra vez.
- Medido en un servidor dedicado con dos clientes: una torre con 2 jugadores y 45 zombis, ~10 ms por tick; dos torres peleando a la vez (54 zombis), ~12 ms. Siempre a 20 TPS (el límite es 50 ms).
- Los mundos de antes conservan su torre y su progreso. Si la subieron varios, cada uno empieza su torre con lo que ya habían desbloqueado.
- Para volver a **una sola torre para todo el servidor**: `equipos.torrePorEquipo = false` en `zombicity-server.toml`.

### Botín en equipo
- **Pedazos**: los que recoge uno le pagan a **todo el equipo**. Cada quien gana lo mismo que si subiera solo (con 4 salen 48 zombis en vez de 24, y cada uno cobra lo de 24).
- **Jefes**: cada jugador en pie recibe **su propio botín completo** a sus pies (esencia, diamantes rojos, pedazos y, con la Sombra, su espada y su corona). Nadie puede recoger el de otro.
- **Ladrón**: lo que robó vuelve a su dueño aunque el zombi se esfume.

### Espadas legendarias con 1, 2, 3 o 4 jugadores
Cada jugador tiene **su propia tirada** en cada explorador y ve **su** espada, no la de los demás. Tu suerte es la misma solo que acompañado, y que un compañero compre la suya no te quita la tuya. Se compra una por jugador y explorador.

En dificultad normal, sin suerte extra, en una tienda que no es de armas (en la de armas la probabilidad de cada uno es el doble):

| Pisos | Cada jugador | Alguien del equipo: 2 | 3 | 4 |
|---|---|---|---|---|
| 5-25 | 22 % | 39 % | 53 % | 63 % |
| 30-50 | 30 % | 51 % | 66 % | 76 % |
| 55-75 | 38 % | 62 % | 76 % | 85 % |
| 80-100 | 46 % | 71 % | 84 % | 91 % |

### La lava viva
- Las piedras se **agrietan si te quedas parado** y se hunden; vuelven a salir a los 3 segundos. El centro y las plataformas de las runas son firmes.
- Con cada runa **el camino cambia de forma**. Con la primera empiezan los **géiseres**; con la segunda, un **brazo de fuego** gira alrededor del centro (dos desde el piso 60).
- **Brasas doradas** en algunas piedras: písalas para ganar pedazos para todo el equipo.
- Caer no mata de golpe: la lava te quita vida una vez (de 4 a 14 según el piso) y te **escupe a la orilla**. La resistencia al fuego no sirve para cruzar nadando, ni los cubos para apagarla.
- Con 3 o 4 jugadores son 4 runas.

### Pisos tranquilos
Después de cada piso con evento, objetivo o minijefe vienen al menos **2 pisos normales** ("mata a todos" y ya). También son siempre normales los pisos con tienda y el piso anterior a un jefe. Se cambia con `pisos.calmFloors`.

## Pisos con objetivo, minijefes, configuración y accesibilidad (v0.12)

### Pisos con objetivo
Desde el piso 3, cada piso normal tiene un 35 % de traer un objetivo distinto a "mata a todos". En la barra de arriba se ve el objetivo y cuánto falta. Al cumplirlo, los zombis que queden se esfuman y cada jugador cobra pedazos extra.

| Objetivo | Qué hay que hacer | Pedazos extra |
|---|---|---|
| **Sobrevive** | Aguanta 60 s mientras los zombis no paran de llegar | 4 + piso/2 |
| **Protege al Guardián del Sello** | Un guardián azul queda en el centro 45 s. Algunos zombis van solo por él (le hacen la mitad de daño y se cura si lo dejan en paz). Si muere, el piso pasa a "mata a todos" con una oleada extra | 4 + piso/2 |
| **Caza élites** | 3 zombis élite (dorados, el doble de vida, con nombre). Mátalos y el piso queda despejado | 4 + piso/2 |
| **Cruza la lava** (desde el piso 8) | El centro del piso se llena de lava con piedras para cruzar. Párate 1 s sobre cada una de las 3 runas. El camino cambia mientras cruzas (ver *La lava viva*, v0.13) | ×1.5 |

La lava se queda dentro del piso: tiene un borde de piedra negra y todos los bloques se guardan y se restauran al terminar, al morir o al reiniciar el servidor.

### Minijefes (pisos 10, 20, 30... menos los de jefe)
Un zombi gigante con su propia barra, su skin, ojos que brillan y un ataque propio. Da el doble de pedazos que un objetivo, más 25 al morir.

| Minijefe | Pisos | Ataque |
|---|---|---|
| **Verdugo** (rojo) | 10, 60 | Salta y aplasta: te lanza al aire si estás cerca |
| **Acechadora** (morada) | 20, 70 | Una línea de sombras y después se lanza hacia ti, con oscuridad |
| **Pirómano** (naranja) | 30, 80 | Círculos de fuego alrededor de cada jugador |
| **Gélido** (celeste) | 40, 90 | 3 anillos de escarcha que se abren: lentitud y congelación |

Con menos de la mitad de vida se enoja y ataca más seguido.

### La Grieta Corrupta cambia las reglas
Cada nivel de corrupción suma una regla (se anuncian al entrar al piso 1):
1. **Los zombis explotan al morir**: queda un círculo morado; sal de ahí en 1 s.
2. **Sin regeneración natural**: el hambre nunca pasa de 8.5 muslos; cúrate con pociones y runas.
3. **Los jefes empiezan en su fase 2.**
4. **Zombis potenciados de dos en dos.**
5. **Zombis más rápidos** (+15 % por cada nivel desde el 5).

La vida de los zombis en la Corrupta ahora crece un poco más por nivel (×1.5, ×2.25, ×3.5, ×5.25...). Así, con los atributos al doble, el nivel 2 no resulta más fácil que el 1.

### Rango S y S+: bonus pequeño
Con S o S+ al terminar un piso cobras un 10 % o un 20 % extra de pedazos (de lo que suelta una oleada de ese piso). Se puede quitar en la configuración.

### Balance revisado (simulación de las pruebas automáticas)
"Golpes" = golpes de un jugador con fuerza al máximo y la mejor espada que se puede tener en ese piso. Los niveles 1, 2 y 3 son de la Corrupta, con los atributos al doble después del primero.

| Piso | Corrupción | Zombi normal | Bruto | Zombis 1 jugador / 4 jugadores |
|---|---|---|---|---|
| 1 | 0 | 3 golpes | 12 | 5 / 15 |
| 50 | 0 | 2 | 9 | 24 / 48 |
| 100 | 0 | 3 | 10 | 24 / 48 |
| 100 | 1 | 4 | 15 | 24 / 48 |
| 100 | 2 | 3 | 9 | 24 / 48 |
| 100 | 3 | 5 | 14 | 24 / 48 |

Con 4 jugadores hay más zombis (hasta 48) y cada uno tiene ×2 de vida. Por jugador hay casi lo mismo que jugando solo, así que no se vuelve demasiado fácil.

### Archivo de configuración
Todos los números importantes se pueden cambiar sin tocar el código:
- **De cada mundo / servidor** (lo cambia el dueño): `saves/<mundo>/serverconfig/zombicity-server.toml` (en un servidor, `world/serverconfig/zombicity-server.toml`). Ahí están:
  - vida y daño de los zombis por piso, tamaño de las oleadas, escala por jugador, potenciados;
  - una torre por equipo o una para todos, tamaño del equipo, botín repartido;
  - probabilidad de eventos y objetivos, pisos tranquilos, segundos de "sobrevive" y "protege", minijefes sí/no y su vida;
  - vida y daño extra de la Corrupta, sus reglas sí/no;
  - precios (multiplicador), pedazos (multiplicador), cuántos zombis hacen falta para el corazón seguro;
  - umbrales de los rangos y el bonus de S/S+.

  Para que todos tus mundos nuevos usen tus números, copia ese archivo a `defaultconfigs/`.
- **De cada jugador**: `config/zombicity-client.toml`, o en el juego: *Mods → La Grieta → Config*. Son las opciones de accesibilidad.
- `config/zombicity-common.toml`: las de siempre (proteger la Grieta, mostrar el piso, keepInventory).

### Accesibilidad (Mods → La Grieta → Config)
- **Menos destellos**: sin destellos del cielo por los rayos, y el brillo de la S/S+ y el destello del Corte Dimensional ya no parpadean.
- **Oscuridad suave**: el evento de oscuridad, la Sombra y la Acechadora ya no hacen "latir" la pantalla. En su lugar hay una niebla quieta a 12 bloques.
- **Menos partículas**: el servidor te manda solo un cuarto de las partículas del mod, y las motas de la Corrupta casi desaparecen. También ayuda en PCs lentas.

### Rendimiento
- El Juicio del Sol del Faraón dibujaba ~100 círculos por anillo. Ahora cada anillo es **un solo anillo 3D** con su hueco seguro.
- La erupción del Coloso usa la mitad de círculos y los anillos del Gélido son uno por anillo.
- Ninguna llamada manda más de 80 partículas a la vez, y solo a los jugadores que están a menos de 64 bloques.

### JEI (opcional)
Si tienes **Just Enough Items** instalado aparecen:
- **Forja de la Grieta**: cada espada de I→II y II→III, con su precio en pedazos y la esencia de jefe.
- **Portal a La Grieta**: el ritual paso a paso.
- Información de los objetos que no salen de una receta: corazón, cerebro, pedazos, esencia, runas, pociones y espadas.

Sin JEI el mod funciona igual. (Se compila contra la API oficial de JEI para 1.20.1, copiada en `libs/jei-api` con su licencia MIT. No va dentro del jar.)

### Servidor dedicado y comando de administrador
El mod se probó en un **servidor Forge 47.3.0 dedicado de verdad**, con el jar, y un cliente conectado (capturas `srv_*`).

Para probar o grabar en un servidor hay un comando para operadores (nivel 2):

```
/lagrieta piso <1-100>        lleva al equipo a ese piso
/lagrieta objetivo <tipo>     survive, escort, elites, lava, miniboss, kill_all o azar
/lagrieta corrupcion <0-20>   nivel de Grieta Corrupta
/lagrieta estado              piso, corrupción, objetivo, jugadores y zombis
```

## Combos, lore y la Grieta Corrupta morada (v0.11)

El mod ahora se llama **La Grieta** en Minecraft (lista de mods, pestaña creativa, controles y logros).

### Combos y rangos por piso
- Cada golpe a un monstruo de La Grieta (espada, runas, habilidades, tus sombras y mascotas) suma al **combo** si no pasan más de 3 s desde el anterior. Si te pegan, el combo baja a la mitad.
- Puntos = daño hecho × multiplicador del combo (+10 % por golpe seguido, hasta ×3 con 20).
- Al despejar el piso, tus puntos contra el "par" (la vida de todo lo que salió en el piso, repartida entre los jugadores) dan el rango: **S+** (2.1), **S** (1.6), **A** (1.2), **B** (0.9), **C** (0.6) o **D**.
- Se ve en la esquina superior izquierda (rango en vivo, combo, barrita de tiempo y puntos) y al terminar el piso sale el rango final en grande. Solo es estético. Aparece hasta que entras por primera vez a La Grieta.

### Una runa por piso
- En la torre solo puedes **elegir (cambiar) la runa equipada una vez por piso**. Usarla con **V** es igual que antes (con su espera). Al subir de piso o salir de la torre se puede volver a elegir. En la pantalla de la rama el botón dice "Elegida" mientras tanto.

### Jefes con skins nuevas y ataques únicos
- El **Faraón**, el **Archinigromante** y el **Coloso** usan las skins nuevas (con partes que brillan: ojos y oro, ojos rojos, grietas de lava).
- Faraón: **Juicio del Sol**, anillos dorados que salen de él uno tras otro, cada uno con un hueco para pasar (5 en la fase 2).
- Archinigromante: **Cadenas de almas**, te amarra y te jala hacia él durante 2 s; si al final sigues a menos de 7 bloques, las almas explotan (9 de daño + Wither II).
- Coloso: **Erupción**, golpea el piso y se abren grietas de lava en estrella que avanzan hacia afuera (6 líneas; 8 en la fase 2) y queman.

### Grieta Corrupta morada
- Con corrupción 1 o más: el cielo, la luna, las estrellas y la niebla se vuelven morados, flotan motas moradas y chispas de portal, y los monstruos y jefes de la subida llevan un aura morada.
- Al llegar a cada piso su decoración cambia: ladrillos rojos → purpur, vidrio rojo → morado, luces → luces perladas, verrugas → amatista, magma → obsidiana llorona, velas rojas → moradas...

### Mejoras al doble
- Al completar la **Grieta Corrupta** (vencer a la Sombra con corrupción 1 o más), las mejoras del personaje pueden subir **al doble** (vida 80, fuerza 60, velocidad 60, inteligencia 20), pero solo cuando ya tienes **todas al máximo normal**. Si te falta alguna, el panel te lo recuerda.
- Después del nivel 30 la velocidad sube solo +1 % por nivel (x2.8 en el 60) para que se pueda jugar; el puño sigue subiendo con la fuerza (12.8 de daño con fuerza 60).

### Corazón de zombi seguro
- Las probabilidades no cambian (1 % + 1 % por nivel de Saqueo), pero en el mundo normal cada zombi que matas suma 1: **el zombi 100 suelta el corazón seguro** (y el contador vuelve a 0 cada vez que sale un corazón).
- Al matar un zombi aparece un contador chiquito en rojo (por ejemplo "37/100") en la esquina inferior derecha, que se desvanece a los 3 s.

### Lore
- Al empezar un mundo sale en el chat: *"Algo se siente extraño..."* y *"El mundo se comienza a fracturar"*.
- **Cerebro de zombi** (verde): sale con las mismas probabilidades que el corazón.
- **Crónica de la Grieta** = libro + cerebro de zombi. Como el códice, en la mano se ve en 3D y se abre solo; con clic derecho se lee la historia de cómo los zombis llegaron al mundo y por qué hay que subir la torre.

### Efectos de los poderes
- La **Barrera** ahora es una burbuja azul transparente. Desde adentro (tu propia burbuja, el Dominio del Monarca, las columnas de luz) los efectos casi desaparecen para no tapar la vista; los demás los ven completos.
- Los picos de tierra salen desde 2.5 bloques (antes salía uno pegado a la cara) y el humo del Sigilo y las partículas de las runas salen más abajo.

### Bugs y balance
- El Paso Sombrío ya no te deja en portales (la salida de la azotea, atajos), lava ni fuego.
- Los zombis de la subida ya no se convierten (ahogado, aldeano...): antes el piso los daba por muertos.
- La barra de espera de la runa (V) se veía mal: los tiempos del HUD perdían precisión y daban saltos. Ya baja suave.
- Vida de los zombis: +4.5 % por piso (antes 5 %). Mejorar runas cuesta 25 % menos. Runa de Barrera: 50 pedazos.

## Rama de habilidades, runas y espadas nuevas (v0.10)

### Rama de habilidades (runas legendarias, tecla **V**)
Al entrar por primera vez a La Grieta tus runas legendarias **despiertan**. En el inventario hay un botón nuevo (runa morada)
que abre la **Rama de habilidades**: aprendes y mejoras con Pedazos de Grieta, cada runa se desbloquea al llegar a cierto piso,
puedes mejorarlas **todas** (nivel 1 → 10) pero solo tener **una equipada**, y la usas con **V** (se cambia en Controles).
Cambiar de runa equipada deja 5 s de espera. Los poderes nunca lastiman a jugadores ni a tus sombras.

| Runa | Piso | Aprender | Qué hace | Nivel 5 | Nivel 10 | Espera (nv 1 → 10) |
|---|---|---|---|---|---|---|
| **Paso de Sombra** | 0 | 40 | Te teletransporta hacia donde miras (no atraviesa paredes) | Velocidad II al llegar | Corta a todos en el camino y al llegar (tajo 3D) | 6 s → 3.3 s |
| **Lluvia de Dagas** | 5 | 80 | Abanico de dagas de sombra (3D) que hacen sangrar | Atraviesan 1 enemigo | Atraviesan a todos y marchitan | 8 s → 5.3 s |
| **Sigilo** | 10 | 100 | Invisible; los monstruos te pierden; el primer golpe hace daño extra y rompe el sigilo | + Velocidad | Golpe sorpresa ×3 | 30 s → 21 s |
| **Sed de Sangre** | 15 | 120 | Lentitud III y Debilidad II a todos alrededor | Brillan | Marchitan | 20 s → 12.8 s |
| **Mutilación** | 20 | 150 | Giras cortando a todo lo cercano 2 veces | 3 giros | 4 giros, el último doble y empuja | 12 s → 7.5 s |
| **Autoridad del Gobernante** | 25 | 200 | Levantas a los enemigos de enfrente y los azotas contra el piso | Todos a tu alrededor | Los jalas primero y ×1.5 de daño | 18 s → 11.7 s |
| **Intercambio de Sombras** | 35 | 220 | 1ª vez marca el lugar; 2ª vez regresas ahí | Te cura | Explota al regresar | 30 s → 19.2 s |
| **Rugido del Dragón** | 50 | 260 | Rugido: daño, empuje y aturde (onda 3D) | Prende fuego | ×1.5 de daño y más alcance | 25 s → 16 s |
| **¡Levántate!** | 60 | 300 | Invocas 2 soldados de sombra aliados (3D, brillan) | 3 soldados | + un caballero de sombra con netherita | 45 s → 31.5 s |
| **Dominio del Monarca** | 75 | 400 | Cúpula de sombras (3D): tu equipo gana Fuerza y Resistencia, los enemigos se debilitan y frenan | Fuerza II | Regeneras y los enemigos reciben daño cada segundo | 90 s → 63 s |

### Runas nuevas (tienda arcana)
| Runa | Precio | Qué hace |
|---|---|---|
| **Runa del Rayo** | 50 | Rayos sobre hasta 5 enemigos a 14 bloques: 12 de daño y lentitud (no se gasta si no hay nadie) |
| **Runa de Picos de Tierra** | 45 | Una línea de picos de piedra (3D) sale hacia donde miras: 9 de daño y los lanza |
| **Runa del Vórtice** | 65 | Un remolino (3D) 4 s donde miras: jala a todos, los daña y al final implota |
| **Runa de la Barrera** | 40 | Esfera (3D) 8 s: Resistencia IV, empuja a los monstruos y rompe sus flechas y proyectiles |
| **Runa del Meteoro** | 85 | Un meteoro de magma (3D) cae del cielo donde miras: 20 de daño en área, fuego y ondas |

### Espadas nuevas (y todas las legendarias con mucha durabilidad)
| Espada | Daño | Usos | Poder | Precio |
|---|---|---|---|---|
| **Katana Carmesí** (mango rojo) | 8 (rápida) | 6000 | Click derecho: **Tajo Carmesí**, media luna roja (3D) que vuela recta y atraviesa a todos. Remata: +50 % de daño a enemigos con menos de media vida. Nv III: 3 tajos grandes que hacen sangrar. Cada 2.5 s | 650 |
| **Filo del Vacío** (azul violeta) | 11 | 9000 | Cada golpe frena. Click derecho: **Corte Dimensional**, una X gigante (3D) que corta todo lo de enfrente, lo deja flotando y deja una grieta 2 s que frena. Nv III: más alcance. Cada 5 s | 1000 |
| **Hoja Soberana** (gema dorada) | 10 | 8000 | Cada enemigo que matas te da Absorción. Click derecho: **6 espadas espectrales** (3D) giran a tu alrededor y salen a perseguir enemigos. Nv III: 9 espadas. Cada 6 s | 1300 |

Usos de las demás: Colmillo 2500, Vampírica 5000, Ígnea 5000, Rubí 6500, Wither 7000, Filo de la Sombra 12000 (la de netherita tiene 2031).

### Otros cambios
- **Puño con Fuerza al máximo = espada de netherita:** con la mano vacía, la Fuerza sube tu puño hasta 8 de daño y velocidad 1.6. Con espada, la Fuerza multiplica el daño de la espada (×2.5 al máximo).
- **Saqueo (Looting)** aumenta el corazón de zombi: 1 % + 1 % por nivel (4 % con Saqueo III).
- La tienda arcana ahora acomoda sus 17 runas en dos filas de 9.

## Pociones de La Grieta (v0.9.2)
Se usan **al instante con click derecho** (sin animación de beber). Se apilan de a 16.

| Poción | Efecto | Precio base* |
|---|---|---|
| **Vida Menor** | Cura 3 corazones | 5 |
| **Vida** | Cura 6 corazones + regeneración 5 s | 10 |
| **Corazón Embotellado** | Cura toda la vida + 2 corazones dorados 60 s | 25 |
| **Fuerza** | Fuerza I por 60 s | 18 |
| **Furia** | Fuerza II por 45 s | 35 |
| **Agilidad** | Velocidad y salto por 90 s | 8 |
| **Agilidad Mayor** | Velocidad II, salto II y prisa por 60 s | 18 |
| **Fortuna de la Grieta** | **+50 % de Pedazos de Grieta** en lo que mates y +1 de suerte (mejores espadas en la tienda) por 2 min | 20 |
| **Fortuna Mayor** | +100 % de pedazos y +2 de suerte por 2 min | 40 |
| **Misteriosa** | Un efecto al azar: 80 % bueno (fuerza II, velocidad II, fortuna, invulnerabilidad, resistencia...), 20 % malo (lentitud, ceguera, levitación...) | 10 |
| **Invulnerabilidad** | **Nada te hace daño por 4 s**. Espera de 60 s para la siguiente | 45 |

\* En el juego cuestan 50 % más. Las de vida no se gastan si ya tienes la vida llena.

**Límite de compra:** cada explorador vende pocas por jugador (por ejemplo 3 de vida menor, 1 de invulnerabilidad).
El número verde en la esquina del objeto dice cuántas te quedan; con el siguiente explorador (cada 5 pisos) se renueva.

| | Estante (todos) | Alquimista |
|---|---|---|
| Vida Menor | 3 | 5 |
| Vida | 2 | 3 |
| Fuerza / Agilidad | 1 / 1 | 2 / 2 |
| Corazón Embotellado, Furia, Agilidad Mayor, Fortuna (ambas), Invulnerabilidad | – | 1 c/u |
| Misteriosa, resistencia al fuego, visión nocturna | – | 2 c/u |

**Dónde se compran**
- **Todos los exploradores** (cada 5 pisos) traen un **estante con las 4 básicas** (vida menor, vida, fuerza, agilidad) en la fila de abajo.
- El **Alquimista** (pisos 25, 50, 75, 100) vende todas; las mayores desde el piso 50.

## Diamantes rojos en la Grieta Corrupta (v0.9.5)
Los jefes sueltan diamantes rojos (Faraón 1, Archinigromante 2, Coloso 3, Sombra 3). En la **Grieta Corrupta**
se multiplican igual que los pedazos: ×2 en NG+1, ×3 en NG+2, etc. (la Sombra: 3 → 6 → 9).

## Atajos y el Mercader (v0.9.4)
- **Si sales de La Grieta, al volver empiezas abajo** (en la isla). Si tu equipo sigue adentro, apareces con ellos.
- **Portales de atajo en la isla**, a la izquierda del camino de llegada: **piso 25 (dorado), 50 (morado) y 75 (naranja)**.
  Cada uno se enciende cuando el equipo vence al jefe de ese piso; el cartel de arriba dice si está abierto o qué jefe falta.
  Te deja en ese piso ya despejado, con la escalera abierta, y desde ahí se sigue subiendo normal.
  En la Grieta Corrupta (NG+) se apagan otra vez: hay que volver a ganárselos.
  Se construyen solos al entrar, así que también aparecen en mundos ya creados.
- **El Mercader (piso 99)**: al despejar el piso 99, justo antes del jefe final, aparece una tienda que vende
  **un poco de todo, al azar**, de lo mejor de las 5 tiendas: 3 armas, 2 comidas, 3 piezas de equipo, 3 runas y 3 pociones
  (cada Mercader trae un surtido distinto; las pociones siguen con su límite).

## Runa de los Lobos y stats (v0.9.3)
- **Runa de los Lobos** (tienda Rúnica): invoca **3 lobos fantasma** azules que pelean a tu lado 20 segundos
  (30 de vida y 6 de daño cada uno). No te atacan ni puedes lastimarlos por accidente, y lo que matan cuenta para tu Fortuna.
- **Panel de mejoras más claro**: cada mejora dice lo que da ahora → lo que dará en el siguiente nivel, con barra y nivel;
  al pasar el ratón explica qué hace. Los botones tienen los colores de la tienda.
- **Botón de stats en el inventario** (al lado del libro de recetas, el de las barritas de colores): abre tus mejoras y tus pedazos.
  Se suben con cualquier explorador.
- El nombre del explorador ya no se dibuja encima de su tienda.

### Tiendas
| Tienda | Pisos | Qué vende |
|---|---|---|
| **Armas** | 5, 30, 55, 80 | Espadas, hachas, arcos, ballestas, flechas y escudo (de hierro a netherita encantada) |
| **Comida** | 10, 35, 60, 85 | Comida, zanahorias y manzanas doradas; manzana encantada desde el piso 60 |
| **Equipo** | 15, 40, 65, 90 | Armaduras (hierro → diamante → netherita encantada); tótem desde el piso 65 |
| **Rúnica** | 20, 45, 70, 95 | Las 12 runas: vida, regeneración, absorción, velocidad, fuego I-III, hielo I-III, lobos y destino |
| **Alquimista** | 25, 50, 75, 100 | Todas las pociones de La Grieta (las mayores desde el piso 50) |
| **Mercader** | 99 | Un poco de todo, al azar, de lo mejor de las 5 tiendas |

Todas (menos el Alquimista) traen además el estante con las 4 pociones básicas, y a veces una espada especial de La Grieta.

## Pruebas automáticas
`./gradlew runGameTestServer` sube la torre con un jugador de prueba y revisa: zombis por piso, sellos,
no poder bajar, Pedazos de Grieta, explorador, pagos de la tienda, reinicio al morir, martillo, nieve,
zombis potenciados (y su brillo), corredor y bruto, los catálogos de las 5 tiendas en sus 4 niveles,
las mejoras de personaje (y que sobreviven a morir dos veces y a salir del mundo), keepInventory, la tienda de runas y todas las runas, que la decoración de la torre no tape escaleras
ni llegadas en ningún piso, la receta del códice, el nigromante (invoca solo, los invocados salen del piso y mueren con él)
una partida en equipo con 3 jugadores, las 5 espadas (onda de llamas, robo de vida con enfriamiento,
cristal y explosión de rubí, withers aliados que no lastiman al jugador y se van solos), el sorteo de espadas
de la tienda (tipo, nivel, dificultad y suerte, compra única), la dificultad nueva y la momia con sus murciélagos.
Desde v0.9 también: el Faraón en el piso 25 (barra, botín, piso despejado), la Sombra en la azotea al aire libre,
que un bloque celeste lastime al caer, el botín de la Sombra, la Nueva partida+ (zombis más fuertes y doble de pedazos),
la forja I→III, todas las pociones (y el estante de los exploradores), el límite de los necrófagos, el piso del tesoro, el ladrón, la penalización al morir y rescatar el alma.
Desde v0.12 también: los 5 objetivos de piso (sobrevive, guardián que muere, élites, lava que no se sale del piso, minijefe del piso 10), las reglas de la Corrupta,
la configuración (precios ×2, valores por defecto), el bonus de rango, las partículas reducidas, la oscuridad suave y una simulación de balance por piso, corrupción y número de jugadores.
Desde v0.13 también: dos torres a la vez, invitar y salir del equipo, el botín de jefe para 4 jugadores, las espadas con 1, 2, 3 y 4, la lava que cambia (siempre se puede llegar a todas las runas), los pisos tranquilos, los cubos y la entrada de la tienda pagada entre dos.

## Compilar
Necesitas Java 17.
```
./gradlew build        # el mod queda en build/libs/zombicity-<versión>.jar
./gradlew runClient    # abre Minecraft con el mod para probar
```

## Créditos de la música

- Música de los jefes: **"GameChanger OST" (boss fight), de Carameii** — [video original](https://youtu.be/K_9j1k3jH-Q). El jefe final
  usa la canción completa; los demás, una versión recortada y suavizada de la misma. Derechos del autor: es de uso gratuito **sin fines de
  lucro**, así que no se puede ganar dinero con el mod mientras la incluya (para eso hace falta su permiso).
