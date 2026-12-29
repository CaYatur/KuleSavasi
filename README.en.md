# Kule Savaşı (Tower War)

[Türkçe](README.md) | **English**

A Minecraft mod for groups of friends. Teams spend hours building towers without seeing each other, then the wall in the middle comes down and the battle starts. It works with 2 to 8 teams and as many rounds as you like.

![The two teams' towers with the empty strip between them](docs/resimler/en/genel.jpg)

<sub>The pictures are the game's own screenshots from 0.10.2, only made smaller. They come from an automated test match: a program laid out the towers, one real game window played, and the other players you see are test players.</sub>

- **Building:** everyone is in creative mode, in their own area only. The enemy area is never even sent to your computer.
- **Battle:** swords, bows, TNT, 11 guns, a trap system with 80 parts, clones and a siege cannon.
- **Long fights:** running out of health doesn't kill you right away. You go down, get revived, get captured, get rescued.
- **Another round:** the towers stay as they are, so you repair them and fight again.

| You need | Version |
| --- | --- |
| Minecraft | Java Edition 26.3 |
| NeoForge | 26.3.0.119 |
| Java | 25 (for the server) |
| The mod | 0.10.3, the same on the server and for every player |

Menus and messages are in English or Turkish, following your game's language. Command words are Turkish in both, but nearly everything can be done from the menu.

## Contents

- [Installation](#installation)
- [Your first match](#your-first-match)
- [How a match goes](#how-a-match-goes)
- [Arena and area rules](#arena-and-area-rules)
- [Base blocks](#base-blocks)
- [Health, going down and respawning](#health-going-down-and-respawning)
- [Guns](#guns)
- [Grenades and TNT](#grenades-and-tnt)
- [Traps](#traps)
- [Points and the war workshop](#points-and-the-war-workshop)
- [Objectives on the map](#objectives-on-the-map)
- [Clones, roles and truces](#clones-roles-and-truces)
- [The round-end show](#the-round-end-show)
- [Image frames](#image-frames)
- [Votes, bans and fair play](#votes-bans-and-fair-play)
- [Backups, archive and spectators](#backups-archive-and-spectators)
- [Keys](#keys)
- [Commands and settings](#commands-and-settings)
- [Building from source and documents](#building-from-source-and-documents)
- [Licence](#licence)

## Installation

The mod file is on the [Releases](https://github.com/CaYatur/KuleSavasi/releases) page (`KuleSavasi-*.jar`).

### Players

1. Download the 26.3.0.119 installer from [NeoForge](https://neoforged.net), open it and choose **Install client**.
2. Start the game once with the NeoForge profile, then close it.
3. Put the mod file in `.minecraft/mods`.

### Server

1. Install Java 25 (`java -version` should say 25).
2. Open the NeoForge installer in an empty folder and choose **Install server**.
3. Set the memory limit in `user_jvm_args.txt`, for example `-Xmx6G`.
4. Run `run.bat` (or `run.sh`) once. Read the agreement in `eula.txt` and, if you accept it, set `eula=true`.
5. Put the mod file in the `mods` folder and start the server again.
6. Type `op PlayerName` in the server window. You need operator rights to build arenas and run matches.
7. A new server only lets whitelisted players in. Type `whitelist add PlayerName` for each friend.

## Your first match

Everything is in the menu on the **K** key. The matching command is shown next to each step.

1. Everyone joins a team: `/kule takim katil kirmizi` (red) or `mavi` (blue)
2. An operator builds the arena: `/kule arena kur 2 orta` (2 teams, medium size)
3. The operator starts the match: `/kule basla`
4. Build your tower. **Put everything you'll need in chests**, because your building inventory doesn't come with you into battle.
5. If you like, move your spawn (`/kule dogus`) and your starter chest (`/kule sandik`) to where you are standing.
6. Once everyone is ready (`/kule hazir`), there is a 10 second countdown, the wall comes down and the battle starts.
7. When one team is left, start a new round (`/kule yeniraunt`) or close the match (`/kule kapat`). Closing it sends everyone back to where they were, with their own items.

To try it alone, use `/kule basla tek` in step 3. In a normal match, friends who arrive while you are still building can join their team then.

![The K menu of an operator during the battle](docs/resimler/en/menu.jpg)

*The K menu of an operator during the battle*

## How a match goes

| Phase | What happens |
| --- | --- |
| Lobby | Teams are chosen, the arena is built |
| Building | Creative mode, everyone in their own area. The enemy is hidden |
| Countdown | 10 seconds once all teams are ready. You can still back out |
| Opening | The middle wall comes down and guns are handed out |
| Battle | Goes on until one team is left |
| Round end | The show, the awards and the summary |
| Repairs | The wall returns and the towers stay as they are. Fix them, make them stronger, get ready again |

| ![Building: in your own area, in creative mode](docs/resimler/en/yapim.jpg) | ![Opening: the middle wall starts to come down](docs/resimler/en/duvar.jpg) |
| --- | --- |
| Building: in your own area, in creative mode | Opening: the middle wall starts to come down |

During repairs your guns, attachments and the battle gear in your chests are stored, and they come back when the battle opens. At the start of a round you only get what you are missing. The number of rounds is unlimited unless you set one.

## Arena and area rules

The arena is built in its own dimension and doesn't touch your normal world.

| Teams | Layout | Small | Medium | Large |
| --- | --- | --- | --- | --- |
| 2-4 | Areas facing each other with a strip between | 35 x 51 | 51 x 83 | 83 x 147 |
| 5-6 | Six square cells | 32 x 32 | 48 x 48 | 64 x 64 |
| 7-8 | Nine square cells, the middle one is neutral | 32 x 32 | 48 x 48 | 64 x 64 |

For your own size, use `/kule arena kur 2 ozel 60 100`. There are eight team colours, and missing teams are created for you when you build an arena for 3 to 8.

| Where | Allowed | Not allowed |
| --- | --- | --- |
| Your own area | Everything | |
| Enemy area, in battle | Using chests, doors and levers, picking up liquids with an empty bucket, throwing TNT in from outside | Placing, breaking, using items on blocks |
| The 3 blocks in front of an enemy area | Walking through | Placing, digging |
| Middle strip | In battle, everyone can place and break | Touching it while building |
| Walls and floor | | Breaking them. You also can't build higher than the outer wall |

In battle, blocks of the enemy tower that are closed on all sides are sent to you as stone, so cheats that look through walls can't find hidden rooms. If you fall out of the arena you return to your base without losing a life.

## Base blocks

They are in the **Kule Savaşı** creative tab. Place one of each wherever you like in your tower. Any you leave out are placed for you when the battle starts.

| Block | What it does |
| --- | --- |
| Armour bench | Repairs armour over time, 10 minutes for a fully worn piece |
| Dungeon marker | Where your captives are held |
| Banner stand | Holds your team's banner |
| Tower generator | Powers your traps |
| Ammo rack | Makes one clip per player every 5 minutes, up to 3 waiting |
| War workshop | Where you spend points |

<details>
<summary><b>What is in the starter chest?</b></summary>

Per player: 2 sets of team armour, a diamond sword, axe and pickaxe, a shield, 3 bows, 192 spectral arrows, 192 golden apples, 64 steaks, 128 TNT, flint and steel, a water bucket and a book. The list can be changed in the settings file.

</details>

## Health, going down and respawning

**Respawns:** each team shares a pool. It starts at the size of the largest team times 2. A dead player uses one to come back. A team with no respawns and nobody standing is out.

**Going down:** when you run out of health you stay on the ground for 30 seconds (180 in a trap). Meanwhile:

- A **teammate** who stands next to you for 5 seconds revives you.
- An **enemy** who stands next to you for 5 seconds finishes you. If they sneak while doing it, they pick you up and can carry you to their dungeon.
- If you don't want to wait, use `/kule vazgec`: you die and respawn at once if there is a respawn left.

You can go down once per life. The second time you die directly.

**Captives:** a captive stays in the dungeon for 300 seconds, then dies. A teammate can break in and free them in 5 seconds.

![A captive in the dungeon. The team builds the cell, the mod only provides the dungeon marker](docs/resimler/en/zindan.jpg)

*A captive in the dungeon. The team builds the cell, the mod only provides the dungeon marker*

**Dog tags:** dead players drop one. If a teammate brings it home within 120 seconds, the owner comes back for free.

**Banners:** taking an enemy banner and bringing it to your base earns your team 2 respawns and 15 points.

**Earning respawns:** every kill gives 1, or 2 if your team is behind. Killing the same player again within 2 minutes gives none.

**Last stand:** the last player of a team with no respawns gets speed and resistance for 60 seconds, once.

**Stuck:** if a trap holds you in enemy ground for 2 minutes, you can spend a respawn and leave with `/kule vazgec`.

## Guns

Everyone starts the battle with an **NT-9**, one gun they picked while building, and 2 clips. Pick yours on the My gun page of the **K** menu. The others come from the workshop.

![The My gun page](docs/resimler/en/silah-secimi.jpg)

*The My gun page*

| Gun | Type | Clip | Rounds a minute | Damage near / far | Range | Fire modes | How to get it |
| --- | --- | --- | --- | --- | --- | --- | --- |
| **NT-9** | Pistol | 15+1 | 420 | 14 / 9 | 64 | Single | Given to everyone |
| **Baron .50** | Heavy pistol | 7+1 | 220 | 34 / 22 | 84 | Single | 25 points |
| **HM-9** | Submachine gun | 30+1 | 750 | 13 / 7.4 | 76 | Auto, burst of 3, single | Pick it, or 35 points |
| **VX-45** | Submachine gun | 25+1 | 1100 | 9.5 / 5.2 | 68 | Auto, burst of 2 | 45 points |
| **TK-4** | Rifle | 30+1 | 660 | 19 / 13 | 128 | Auto, single | Pick it |
| **KZ-47** | Heavy rifle | 30+1 | 560 | 21 / 15 | 132 | Auto, single | Pick it, or 50 points |
| **PG-12** | Shotgun | 6 | 75 | 72 / 18, 8 pellets | 48 | Single | Pick it |
| **DM-14** | Marksman rifle | 14+1 | 280 | 38 / 32 | 168 | Single | Pick it, or 55 points |
| **KX-338** | Sniper rifle | 5+1 | 46 | 68 / 82 | 220 | Single | Pick it, one per team |
| **LT-60** | Machine gun | 75 | 720 | 17 / 12 | 136 | Auto | 75 points |
| **RK-7** | Rocket launcher | 1 rocket | 20 | 100 | 140 | Single | 100 points, comes with 2 rockets |

Damage is what a body shot takes off the shield. Near means up to 12 blocks, far means beyond 32. In the game, hover over a gun or press **Z** for the full table.

| ![Firing the TK-4. Shield on the left, ammo on the right](docs/resimler/en/ates.jpg) | ![Aiming with the holographic sight](docs/resimler/en/nisan.jpg) |
| --- | --- |
| Firing the TK-4. Shield on the left, ammo on the right | Aiming with the holographic sight |

| ![Changing the magazine](docs/resimler/en/doldurma.jpg) | ![KX-338 with the 8x scope, on top of the enemy tower](docs/resimler/en/durbun.jpg) |
| --- | --- |
| Changing the magazine | KX-338 with the 8x scope, on top of the enemy tower |

**Bullet shield:** everyone has a shield of 125. Bullets wear it down first and only then hurt you. Arrows and swords ignore it.

- It starts refilling after 6 seconds without a hit and is full 9 seconds later.
- A broken shield comes back after 12 seconds.
- An armour plate gives 50 shield at once.
- Headshots do 1.45 times the damage, arms and legs 0.85 times.

**Special move (V):** once every 25 seconds per gun.

| Gun | What it does |
| --- | --- |
| NT-9 | Dashes 5 blocks forward |
| HM-9, VX-45, TK-4, KZ-47, LT-60 | Fires about 1.5 times faster for 3 seconds |
| PG-12 | Throws you 4 blocks back |
| KX-338, DM-14 | Your next hit marks the target for 10 seconds |

**Attachments (Z):** free, and you can swap them at any time.

![The Z screen: attachments and the gun's numbers](docs/resimler/en/eklentiler.jpg)

*The Z screen: attachments and the gun's numbers*

| Slot | Choices |
| --- | --- |
| Sight | Iron, red dot, holographic, 2x, 4x, 8x. Pistols only take the first two, submachine guns and the shotgun go up to 2x |
| Muzzle | Suppressor (less sound and flash) or compensator (less recoil) |
| Magazine | Extended (40 percent more rounds, slightly slower reload) or quick (faster reload) |
| Underbarrel | Foregrip or red laser |

**Ammo:** one kind of clip fits every gun. Clips come from the rack, from kills (1), the Objective Bunker, supply crates (2) and the workshop.

**Practice:** the target dummy shows where you hit and for how much. The Infinite Ammo item in the creative tab only works outside a match.

## Grenades and TNT

| Grenade | What it does |
| --- | --- |
| Frag grenade | Bounces, explodes, breaks blocks. Hurts everyone within 7.5 blocks |
| Smoke grenade | A cloud with a 14 block radius for 23 seconds. You can't see in or out |
| Flashbang | Whites out the screen of anyone within 18 blocks who is looking at it |
| Molotov | Starts a fire about 3 blocks around where it lands |

| TNT | What it does |
| --- | --- |
| Push TNT | Throws players and other TNT within 11 blocks, breaks nothing |
| Smoke TNT | The same cloud as the smoke grenade |
| Fire TNT | Burns an area of about 7 blocks for 14 seconds |
| Big TNT | A wide blast that breaks weak blocks |
| Tower Breacher TNT | Blows a 3 x 3 hole in a wall, strong blocks included |

All of them can be lit with flint and steel, fire, redstone or a dispenser. They push each other, so TNT cannons work.

![The cloud of two smoke TNTs in the middle strip](docs/resimler/en/sis.jpg)

*The cloud of two smoke TNTs in the middle strip*

The **siege cannon** goes in your own area. One player loads it (20 seconds) and another fires it where they look. It takes siege shells, TNT, smoke TNT and fire TNT.

## Traps

You design the traps yourself. A **trap core** takes a trigger and effects: the floor drops when someone runs, a cage closes when a chest is opened, the second person through gets launched into the air.

| ![An enemy who stepped on a cage trap](docs/resimler/en/tuzak.jpg) | ![The settings page of a trap core](docs/resimler/en/tuzak-menusu.jpg) |
| --- | --- |
| An enemy who stepped on a cage trap | The settings page of a trap core |

- 20 triggers, 40 effects, 12 links and 8 covers. Cores connect to each other and to redstone.
- A cover makes the core look like a wall, a floor, a chest or a door.
- Each core works 3 times per round with 20 seconds in between.
- They all run on your generator. If the enemy sabotages it, your traps go quiet for 3 minutes.

**[Every part and how to set it up: the Traps page](docs/TRAPS.en.md)**

## Points and the war workshop

Points belong to the team and are earned in battle. A team that is behind gets 1.5 times as many.

| For | Points |
| --- | --- |
| Killing an enemy | 10 |
| Downing someone with a trap | 8 |
| A revive or a returned dog tag | 5 |
| Freeing a captive | 10 |
| Opening a supply crate | 10 |
| Sabotaging a generator | 8 |
| Bringing home an enemy banner | 15 |
| Capturing the bunker or the watchtower | 15 |
| Holding a captured place | 2 every 30 seconds |
| Time | 1 every 2 minutes |

Up to 30 points carry over to the next round. You can also get points with `/kule puan iste` if a rival agrees.

![The ammo page of the war workshop](docs/resimler/en/atolye.jpg)

*The ammo page of the war workshop*

<details>
<summary><b>Everything in the workshop, with prices</b></summary>

**Ammo**

| Item | Points | | Item | Points |
| --- | --- | --- | --- | --- |
| Clip | 3 | | RK-7 rocket | 18 |
| 16 arrows | 2 | | 8 TNT | 4 |
| 8 marking arrows | 4 | | Push TNT | 5 |
| 8 slowing arrows | 4 | | Smoke TNT | 5 |
| Frag grenade | 8 | | Fire TNT | 6 |
| Smoke grenade | 6 | | Big TNT | 12 |
| Flashbang | 6 | | Tower Breacher TNT | 150 |
| Molotov | 8 | | | |

**Support**

| Item | Points | What it does |
| --- | --- | --- |
| 8 golden apples | 6 | Restore health |
| 2 armour plates | 6 | 50 shield each |
| Pop-up cover | 5 | A 3 x 2 cover on the middle strip for 60 seconds |
| Iron armour set | 8 | Four spare pieces |
| Shield refill | 4 | Your shield is full at once |
| Repair kit | 10 | Rebuilds a 10 x 10 x 10 area to how it was when the battle started |
| Quick revive kit | 8 | Your next revive takes 2 seconds |
| Armour fix | 10 | Repairs what you wear up to half |
| Target dummy | 10 | Shows the damage you do |

**Tactics**

| Item | Points | What it does |
| --- | --- | --- |
| Clone | 8 | One more clone device |
| Extra trap core | 4 | Can be set up during battle |
| One trap charge | 6 | One more use for your emptiest core |
| Fake footsteps | 5 | Enemies hear steps behind them for 10 seconds |
| Generator spare | 12 | A broken generator restarts at once, one time |
| Fake supply crate | 10 | Throws whoever opens it and marks them for 10 seconds |
| Enemy positions | 15 | You see enemies through walls for 10 seconds |
| Baron .50, HM-9, VX-45, KZ-47, DM-14 | 25, 35, 45, 50, 55 | Guns |

**Big**

| Item | Points | What it does |
| --- | --- | --- |
| LT-60 | 75 | Machine gun |
| RK-7 | 100 | Rocket launcher with 2 rockets. Once per round |
| Siege cannon | 60 | Once per round |
| Siege shell | 10 | Stronger than TNT |
| Grapple gun | 40 | Climbs 12 blocks, 3 uses. A sword cuts the rope. Once per round |
| Tower protection | 70 | Your tower ignores explosions for 60 seconds. Once per round |
| Extra life | 80 | One respawn, when you are below half. Once per round |

**Upgrade paths:** a team picks one path per round and improves it in two steps.

| Path | Step 1 | Step 2 |
| --- | --- | --- |
| Castle | Generator repair in 10 seconds | Repair kit works twice as fast |
| Attack | Clips cost 2 | Siege cannon loads twice as fast |
| Endurance | Armour bench works twice as fast | Reviving takes 3 seconds |

</details>

## Objectives on the map

- **Objective Bunker (north):** hold it alone for 30 seconds to earn 2 respawns, 15 points and a clip for each teammate.
- **Watchtower (south):** hold it for 60 seconds to earn 15 points. Enemy positions show for 5 seconds right away, then every 5 minutes.
- **Supply crate:** lands on the strip every 20 minutes, announced beforehand. It takes 10 seconds to open and holds 2 clips, a push TNT and 10 points.

The bunker and the watchtower are open from the start of the battle. With two teams inside the timer stops, and an enemy alone inside pushes your progress back.

## Clones, roles and truces

**Clones:** everyone gets a clone device at the start of the battle. The clone looks like you and can't hurt anyone on its own.

- A short right-click sends the clone where you look. Holding it opens the order menu: wander, pretend to attack, come back, remove.
- **Shift + right-click** lets you see and move through the clone, and left-click gives a light hit up close. Your own body is defenceless meanwhile.
- What your clones see is drawn on your team's scout map (`/kule harita`).
- A clone lasts 210 seconds, and you can have 2 out at once.

**Roles:** one player per role on a team, and playing without one is fine.

| Role | What it gives |
| --- | --- |
| Rescuer | Reviving and freeing captives takes 3 seconds |
| Engineer | A trap charge every 2 minutes, generator repair in 10 seconds |
| Archer | 16 arrows every 5 minutes |

**Truces:** offer a 5 minute truce to one team or to everyone. It starts if the other side accepts, and it can be extended.

## The round-end show

After the last death the sirens go off, a bomb falls on the arena (18 seconds) and the winners take the stage (30 seconds).

| ![The bomb scene](docs/resimler/en/bomba.jpg) | ![The winners' stage and the awards](docs/resimler/en/sahne.jpg) |
| --- | --- |
| The bomb scene | The winners' stage and the awards |

- On stage, keys **1-6** make you dance: Halay, Zeybek, Horon (Turkish folk dances), Tower Stack, Victory, Pose. If you press nothing, you clap.
- The music of the most valuable player (MVP) plays. On the My music page of the **K** menu, pick one of six built-in tunes or up to 45 seconds of your own MP3, OGG or WAV file.
- Awards such as most kills, life saver, trap master and saboteur are shown.
- The show is skipped if everyone holds the jump key.

None of this changes the map. The destruction is only on the screen, and your towers and chests stay the same.

## Image frames

You can hang pictures in your tower. An **Image Frame** can be anything from 1 x 1 to 32 x 32 blocks. Right-click it and paste a link or choose a file from your computer. PNG, JPG and GIF work, up to 2 MB. WebP doesn't.

## Votes, bans and fair play

**Votes:** pausing the battle, allowing or banning an item, going back to a backup and letting someone watch all need the other teams to agree. If a player loses connection in battle, a pause vote opens by itself.

**Bans:** at the start, teleporting, elytra, totems, maces, wind charges, enchanted apples, ender chests, potions, diamond and netherite armour, unbreakable blocks and extreme explosions are off. Banned items are removed when the battle starts, even if they are hidden in a chest, in a shulker box or on the ground. [All groups](docs/COMMANDS-AND-SETTINGS.en.md#ban-groups)

**Commands:** operators in a match follow the area rules too. Commands like `/fill`, `/clone` and `/setblock` only touch your own area, can't read the enemy area, and are closed in battle. While a match is running, only the server console can go beyond that.

**WorldEdit:** optional, tested with version 7.4. If your selection reaches outside your area, only the allowed part changes. Other building mods that write blocks in their own way are not checked.

## Backups, archive and spectators

- **Backups:** taken every 10 minutes while building, and the last 100 are kept. The Backups page of the K menu can restore the whole arena or just one team's area.
- **Archive:** the start and end of every round are saved and never deleted. After a match you can walk through old arenas in a separate world.
- **Resume:** a match that was ended by mistake can go on from the archive with its points, respawns and round.
- **Spectators:** someone who isn't in the match uses `/kule izle`. If all teams accept, they see the middle strip only.

The files are in the `kulesavasi-yedek` folder of the server.

## Keys

| Key | What it does |
| --- | --- |
| **K** | Menu |
| **Left click** | Fire. Hold it with automatic guns |
| **Right click** (hold) | Aim |
| **R** | Reload |
| **V** | The gun's special move |
| **B** | Fire mode: single, burst, auto |
| **Z** | Attachment screen |
| **Y** | Look at your gun |
| **H** | Hide or show the war panel |

You can change them all in Minecraft's key settings, and set a second key for aiming.

## Commands and settings

The ones you'll need most:

| Command | What it does |
| --- | --- |
| `/kule` | Menu |
| `/kule takim katil <team>` | Join a team |
| `/kule hazir` | Ready |
| `/kule canlan` | Respawn |
| `/kule evet` · `/kule hayir` | Vote yes · no |
| `/kule arena kur <2-8> orta` | Build a medium arena (operator) |
| `/kule basla` · `/kule yeniraunt` · `/kule kapat` | Start · new round · close the match (operator) |
| `/kule ayar <name> [value]` | Show or change a setting (operator) |

The numbers on this page are the defaults. Times, respawns, points, arena sizes and whole systems can be changed or switched off in the settings.

**[All commands, ban groups and 107 settings](docs/COMMANDS-AND-SETTINGS.en.md)**

## Building from source and documents

Run `./gradlew build` with JDK 25. The mod file ends up in `build/libs`.

| Document | What is in it |
| --- | --- |
| [Traps](docs/TRAPS.en.md) | All 80 parts, setup and rules |
| [Commands and settings](docs/COMMANDS-AND-SETTINGS.en.md) | Every command, ban group and setting |
| [State of the code](docs/DURUM.md) | Code layout, tests, lessons learned (Turkish) |
| [Design](docs/PLAN.md) | The original design plan (Turkish) |
| [0.10.3 notes](docs/SURUM-0.10.3.md) | What changed in the latest version (Turkish) |

## Licence

Copyright (c) 2026 ÇAĞAN TURGUT (CaYatur) — CaYaDev, https://cayadev.com

All rights reserved. You may download it from here, use it in your own game and on your own server, and share videos and pictures of you playing. Uploading it elsewhere, redistributing or selling it, using its files in other work or publishing a modified version needs written permission. Full text: [LICENSE](LICENSE)
