# Odd Blazes

**Beta.** Eight new blazes for Minecraft servers: four Burnts, and four suits of armor filled with fire. They work for
Java and Bedrock players on the same server.

| | | |
|---|---|---|
| ![Burnt](cards/burnt.png) | ![Soul Fire Burnt](cards/soul-fire-burnt.png) | ![Ashes](cards/ashes.png) |
| ![Brick Burnt](cards/brick-burnt.png) | ![Iron Knight](cards/iron-knight.png) | ![Soul Fire Knight](cards/soul-fire-knight.png) |
| ![Rusted Knight](cards/rusted-knight.png) | ![Gilded Knight](cards/gilded-knight.png) | ![The Big One](cards/the-big-one.png) |

## Who's who

**The Burnts** fight exactly like a normal blaze. When the fire climbs up their rods, they're about to shoot.

- **Burnt** is coal, **Soul Fire Burnt** burns blue, **Ashes** has nearly gone out, and **Brick Burnt** matches the walls.

**The Fire Knights** are empty armor with a fire inside, and no legs. They come in iron, soul fire, rusted and gilded.

- **Up close** (about 5 blocks) a sword of fire lights up in his hand. It hits hard and sets you alight.
- **From far away** he points at you, and a fireball grows past his fist for two seconds before it flies. Hit him hard while
  it's growing, or rush him early, and it fizzles out.
- He has 40 health and some armor (a normal blaze has 20 and none). Beat one and you get 2 or 3 extra blaze rods and double the experience.

Good to know:

- **They only appear when an operator types a command.** Nothing changes in your world until then.
- The big fireball breaks no blocks and starts no fires.
- They light up the ground around them, for players who have the look. No light blocks are placed in your world.

## Installing

Made for Paper 26.3 and Geyser 2.12.2. Download these from the
[releases page](https://github.com/nufegiyq/odd-blazes/releases) and put them in your server folder:

| File | Goes in |
|---|---|
| `OddBlazes.jar` | `plugins/` |
| `OddBlazesBedrock.jar` | `plugins/Geyser-Spigot/extensions/` |
| `oddblazes.mcpack` | `plugins/Geyser-Spigot/packs/` |

Restart the server. Java players are offered the look when they join, straight from the release. Anyone who says
no sees plain blazes, but the knights still fight like knights. If you don't have Bedrock players, you only need `OddBlazes.jar`.

You don't need to download `oddblazes-java.zip`. That's the file Java players get by themselves.

## Commands

For operators:

| Command | What it does |
|---|---|
| `/blazes` | Brings one, picked at random |
| `/blazes come ashes` | Brings that one: `burnt`, `soul`, `ashes`, `brick`, `knight_iron`, `knight_soul`, `knight_rusted` or `knight_gilded` |
| `/blazes crowd 10` | Brings that many, up to 30. You can add `burnts`, `knights` or a player's name |
| `/blazes show` | Lines up all eight, standing still, just to look at |
| `/blazes stay`, `/blazes walk` | Makes them stand still, or lets them go |
| `/blazes sword`, `/blazes fireball` | The knights show their moves, at nobody |
| `/blazes light` | The Burnts light up |
| `/blazes nether` | Takes you to a Nether fortress with all eight around you |
| `/blazes back` | Takes you home again |
| `/blazes remove` | Removes them all |
| `/blazes pack` | Reads the settings again and checks the Java download address |

There can be 40 at once.

## What's been tested, and what hasn't

This is version 0.1.8, a beta. Try it on a test server first, and keep backups.

- **Tested with pretend players:** all eight fighting, getting hurt and being beaten; the sword, the fireball and making it
  fizzle; the trip to the fortress and back; and that nothing is left behind. Thirty at once took about 6 of
  the 50 milliseconds a server has for each tick.
- **Tested in a real Java game:** how they look. The version before this one, with the same pictures and moves.
- **Not tested on a real Bedrock device:** any of them. How strongly the fire glows there is a guess.
- **Not tested:** knocking the big fireball back at a knight.

Something odd? Please open an issue.

## Building them yourself

Needs Python 3, Java 25, and a Paper server that has been started once with Geyser installed.

    bash build.sh /path/to/your/paper-server

| Folder or file | What it is |
|---|---|
| `plug/` | The Paper plugin: how they fight, and the moving pieces Java players see |
| `ext/` | A small Geyser extension, so Bedrock players see the blazes' own bodies |
| `models/` | The bodies: every box and the paint |
| `motion.py` | How they move, written once for both Java and Bedrock |
| `export.py`, `bedrock.py` | Turn the models into the Java and Bedrock packs |

If you change how they look, your `oddblazes-java.zip` will be different, so host your own and set `java-pack-url`.

## Lookalikes

If you think one of them looks like someone's work, please open an issue here. I'll credit the artist and
reach out to ask their permission.

## Credits

Designed by nufegiyq, built with Claude Code.

## License

Free to use, change and share under the [MIT License](LICENSE), artwork included. Not affiliated with Mojang,
Microsoft, PaperMC or GeyserMC, whose work they run on.
