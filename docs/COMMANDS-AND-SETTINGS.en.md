# Commands and settings

[Türkçe](KOMUTLAR-VE-AYARLAR.md) | **English** | [Back to the README](../README.en.md)

Almost all of this is also a button in the **K** menu, so you don't have to memorise commands. The command words themselves are Turkish in every language. The tables say what each one means.

- [Commands](#commands)
- [Ban groups](#ban-groups)
- [Settings](#settings)

## Commands

`·` separates choices, `<...>` is something you fill in, `[...]` is optional. Team colours: `kirmizi` (red), `mavi` (blue), `yesil` (green), `sari` (yellow), `mor` (purple), `turkuaz` (turquoise), `turuncu` (orange), `gri` (grey).

### Players

**General**

| Command | What it does |
| --- | --- |
| `/kule` | Opens the menu, same as **K** |
| `/kule yardim` | Command list |
| `/kule durum` | State of the match |
| `/kule sayfa <name>` | Opens one page of the menu |
| `/kule kayit` | Match log |
| `/kule ozet` | Round summary |
| `/kule arena git · don` | Go to the arena · come back |

**Team and getting ready**

| Command | What it does |
| --- | --- |
| `/kule takim liste · bilgi` | List teams · your own team |
| `/kule takim katil <team> · ayril` | Join a team · leave it |
| `/kule hazir [iptal]` | Ready · not ready |
| `/kule kontrol` | Checks your tower for banned items |
| `/kule dogus` | Moves your spawn to where you stand |
| `/kule sandik` | Moves your starter chest to where you stand |
| `/kule silah <type>` | Picks the gun you get in battle |
| `/kule rol rescuer · engineer · archer · yok` | Rescuer · engineer · archer · no role |

**Battle**

| Command | What it does |
| --- | --- |
| `/kule canlan` | Respawn, costs one respawn |
| `/kule vazgec` | Give up while down. Also gets you out after being stuck in enemy ground for a long time |
| `/kule birak` | Drops the captive, banner or dog tag you carry |
| `/kule atolye [raf · al · yol]` | War workshop |
| `/kule tuzak` | Your team's traps |
| `/kule klon [<no> git · dolas · saldir · don · kontrol · kaldir]` | Clone orders: go, wander, pretend to attack, come back, steer, remove |
| `/kule harita [-64..64]` | Map of what your clones have seen, optionally one floor |
| `/kule ateskes [team] · uzat · bitir` | Offer a truce · extend it · end it in 30 seconds |

**Votes**

| Command | What it does |
| --- | --- |
| `/kule evet · hayir` | Answer the open vote. `/kule oy evet` works too |
| `/kule durdur · devam [iptal]` | Vote to pause · ready to resume |
| `/kule cekil <team>` | Vote to count a team as withdrawn when all its players have left |
| `/kule puan iste <1-10000>` | Points for your team, if a rival agrees |
| `/kule sor izin · yasakla <item>` | Vote to allow · ban an item |
| `/kule sor el izin · yasakla` | The same for the item in your hand |

**Regions, watching, archive**

| Command | What it does |
| --- | --- |
| `/kule bolge liste · bilgi` | List regions · the one you stand in |
| `/kule bolge goster [seconds · sonsuz] · gizle` | Shows area borders · hides them |
| `/kule izle [birak]` | Watch a battle you are not in · stop |
| `/kule arsiv` | Saved rounds |
| `/kule arsiv gez <record> [team] · cik` | Walk through a saved round in its own world · leave |

### Organizers

**Running a match**

| Command | What it does |
| --- | --- |
| `/kule takim kur <name> <color> · sil <team>` | Create · delete a team |
| `/kule oyuncu ekle <player> <team> · cikar <player>` | Put a player in a team · take them out |
| `/kule arena kur <2-8> [kucuk · orta · buyuk]` | Build an arena: small, medium or large |
| `/kule arena kur <2-8> ozel <length> <width>` | Arena with your own area size, 9-256 blocks |
| `/kule basla [tek]` | Start building. `tek`: try it alone |
| `/kule yeniraunt` | New round with the same towers |
| `/kule bitir · kapat` | End the round · close the match and send everyone back |

**Rules and settings**

| Command | What it does |
| --- | --- |
| `/kule yasak <group> ac · kapat` | Allow · ban every item in a group |
| `/kule yasak esya <item> ac · kapat · grup` | Allow · ban one item, or let it follow its group again |
| `/kule sor kaldir <item>` | Remove an item decision made by vote |
| `/kule profil kaydet · yukle <name>` | Save · load a set of bans |
| `/kule ayar <name> [value]` | Show or change a setting |

**Backups, regions, show**

| Command | What it does |
| --- | --- |
| `/kule yedek al · liste` | Take · list backups |
| `/kule yedek yukle <name> [team]` | Restore a backup, optionally only one team's area |
| `/kule yedek dosya` | Copy the save files |
| `/kule arsiv devam <record>` | Resume a match that ended by mistake |
| `/kule bolge sec 1 · 2, then kur <name> <team>` | Make a region from two corners, without an arena |
| `/kule bolge devret <name> <team> · sil` | Give a region to another team · delete it |
| `/kule gosteri dene · oynat · gec` | Try · replay · skip the round-end show |

A few more subcommands exist only because the workshop, gun and trap screens use them behind the scenes. You never need to type those.

## Ban groups

Change them with `/kule yasak <group> ac` (allow) or `kapat` (ban), or on the Bans page of the K menu. During a match, single items can be changed by vote.

| Group | What it covers | At the start |
| --- | --- | --- |
| `teleport` | Teleporting: ender pearl, chorus fruit, portals | banned |
| `unbreakable` | Unbreakable blocks: bedrock, barrier, command blocks | banned |
| `op_explosion` | Extreme explosions: end crystal, bed and anchor blasts, wither | banned |
| `elytra_totem` | Elytra and totem of undying | banned |
| `mace` | Mace | banned |
| `wind_charge` | Wind charge | banned |
| `enchanted_apple` | Enchanted golden apple | banned |
| `ender_chest` | Ender chest | banned |
| `potions` | Potions | banned |
| `diamond_armor` | Diamond and netherite armour | banned |
| `strong_blocks` | Strong blocks: obsidian, netherite block, ancient debris | allowed |
| `tnt` | TNT and TNT minecart | allowed |

## Settings

An organizer can change them in three places: the Settings page of the **K** menu (the common ones), `/kule ayar <name> <value>`, or the `config/kulesavasi.toml` file on the server. `/kule ayar <name>` on its own shows the current value and the limits. Use `true` and `false` for on and off.

Times are in seconds: 3600 is an hour, 86400 is a day. Settings marked "each player's own setting" are read from the file on that player's computer.

<details>
<summary><b>Match</b> (<code>match</code>)</summary>

| Setting | What it does | Default | Min - max |
| --- | --- | --- | --- |
| `match.battle_countdown` | Countdown once everyone is ready, seconds | 10 | 3 - 3600 |
| `match.wall_fall` | Time the middle wall takes to come down, seconds | 5 | 2 - 600 |
| `match.friendly_fire` | Damage to teammates | off | on / off |

</details>

<details>
<summary><b>Arena</b> (<code>arena</code>)</summary>

| Setting | What it does | Default | Min - max |
| --- | --- | --- | --- |
| `arena.area_length` | Length of a team area away from the middle wall, blocks (medium size, 2-4 teams) | 51 | 9 - 256 |
| `arena.area_width` | Width of a team area along the middle wall, blocks (medium size, 2-4 teams) | 83 | 9 - 256 |
| `arena.strip_width` | Width of the empty middle strip | 31 | 4 - 64 |
| `arena.outer_wall_height` | Height of the outer wall, which is also the build limit | 64 | 8 - 255 |
| `arena.middle_wall_height` | Height of the middle wall | 96 | 8 - 255 |
| `arena.build_flight_ceiling` | Flight ceiling while building, must be lower than the middle wall | 90 | 8 - 254 |
| `arena.underground_depth` | How deep you can dig | 100 | 5 - 100 |
| `arena.buffer` | Buffer in front of an area where enemies can't place blocks | 3 | 0 - 16 |
| `arena.build_millis_per_tick` | Most time per tick spent on building the arena, milliseconds | 25 | 1 - 45 |

</details>

<details>
<summary><b>Respawning</b> (<code>respawn</code>)</summary>

| Setting | What it does | Default | Min - max |
| --- | --- | --- | --- |
| `respawn.pool_per_player` | Respawns per player. The team pool is the largest team times this. 0: single life | 2 | 0 - 1000 |
| `respawn.spawn_protection` | Protection after respawning, seconds | 5 | 0 - 86400 |
| `respawn.return_protection` | Protection after rejoining with an enemy nearby, seconds | 3 | 0 - 86400 |
| `respawn.auto_respawn_when_wiped` | When nobody is standing, time until one player respawns by itself, seconds | 60 | 1 - 86400 |
| `respawn.iron_set_if_no_armor` | Players with no armour left get an iron set when they respawn | on | on / off |

</details>

<details>
<summary><b>Building and display</b> (<code>build</code>)</summary>

| Setting | What it does | Default | Min - max |
| --- | --- | --- | --- |
| `build.hide_enemy_chunks` | While building, the enemy area is never sent to your computer | on | on / off |
| `build.custom_images` | Custom pictures can be uploaded to image frames | on | on / off |
| `build.show_war_hud` | War panel at the top left. Each player's own setting | on | on / off |
| `build.aim_sensitivity` | Mouse speed while aiming, percent. Each player's own setting | 100 | 20 - 1000 |
| `build.hide_closed_blocks` | In battle, fully enclosed blocks in the enemy area are sent as stone | on | on / off |
| `build.backup_interval` | Time between automatic backups while building, seconds | 600 | 30 - 86400 |
| `build.backup_keep` | Number of backups kept, the oldest is deleted. The archive doesn't count | 100 | 5 - 1000 |

</details>

<details>
<summary><b>Votes</b> (<code>vote</code>)</summary>

| Setting | What it does | Default | Min - max |
| --- | --- | --- | --- |
| `vote.vote_time` | How long a vote stays open, seconds | 60 | 10 - 3600 |
| `vote.ask_pause_on_disconnect` | A pause vote opens by itself when someone disconnects in battle | on | on / off |

</details>

<details>
<summary><b>Rounds</b> (<code>rounds</code>)</summary>

| Setting | What it does | Default | Min - max |
| --- | --- | --- | --- |
| `rounds.rounds` | Number of rounds. 0: until the organizer ends it | 0 | 0 - 1000 |
| `rounds.next_round_delay` | Time from the end of a round to repairs, seconds | 20 | 5 - 86400 |

</details>

<details>
<summary><b>Respawn rewards</b> (<code>reward</code>)</summary>

| Setting | What it does | Default | Min - max |
| --- | --- | --- | --- |
| `reward.kill` | Respawns earned per kill | 1 | 0 - 1000 |
| `reward.kill_behind` | Respawns per kill for a team that is behind | 2 | 0 - 1000 |
| `reward.repeat_kill` | No respawn if the same player dies again within this time, seconds | 120 | 0 - 86400 |
| `reward.objective` | Objective Bunker is on | on | on / off |
| `reward.idle_reward` | Respawns for capturing the bunker | 2 | 0 - 1000 |
| `reward.idle_hold` | Time to hold the bunker uncontested, seconds | 30 | 1 - 86400 |

</details>

<details>
<summary><b>Going down</b> (<code>downed</code>)</summary>

| Setting | What it does | Default | Min - max |
| --- | --- | --- | --- |
| `downed.enabled` | Players go down before they die | on | on / off |
| `downed.time` | Time on the ground after a fight, seconds | 30 | 1 - 86400 |
| `downed.trap_time` | Time on the ground after a trap, seconds | 180 | 1 - 86400 |
| `downed.revive` | Time to revive, seconds | 5 | 1 - 86400 |
| `downed.revive_hearts` | Hearts after a revive. Above 10 they are golden | 3 | 1 - 100 |
| `downed.finish` | Time for an enemy to finish or capture, seconds | 5 | 1 - 86400 |
| `downed.per_life` | Times you can go down per life | 1 | 0 - 1000 |
| `downed.fire_grace` | Fire and lava protection after getting up, seconds | 5 | 0 - 86400 |
| `downed.solo` | One-player teams go down too | off | on / off |

</details>

<details>
<summary><b>Captives</b> (<code>captives</code>)</summary>

| Setting | What it does | Default | Min - max |
| --- | --- | --- | --- |
| `captives.enabled` | Downed enemies can be captured | on | on / off |
| `captives.hold` | Time in the dungeon before the captive dies, seconds | 300 | 10 - 86400 |
| `captives.rescue` | Time to free a captive, seconds | 5 | 1 - 86400 |

</details>

<details>
<summary><b>Dog tags and banners</b> (<code>objects</code>)</summary>

| Setting | What it does | Default | Min - max |
| --- | --- | --- | --- |
| `objects.dog_tags` | Dead players drop a dog tag | on | on / off |
| `objects.dog_tag_time` | How long a dog tag stays, seconds | 120 | 10 - 86400 |
| `objects.banners` | Each tower has a banner | on | on / off |
| `objects.banner_reward` | Respawns for bringing home an enemy banner | 2 | 0 - 1000 |
| `objects.banner_take` | Time to take a banner, seconds | 5 | 0 - 86400 |
| `objects.banner_return` | Time until a dropped banner returns, seconds | 60 | 5 - 86400 |
| `objects.banner_away` | Time until a captured banner is back in place, seconds | 600 | 10 - 86400 |

</details>

<details>
<summary><b>Battle</b> (<code>fight</code>)</summary>

| Setting | What it does | Default | Min - max |
| --- | --- | --- | --- |
| `fight.last_stand` | The last player of a team out of respawns gets stronger once | on | on / off |
| `fight.last_stand_time` | How long the last stand lasts, seconds | 60 | 5 - 86400 |
| `fight.resume_countdown` | Countdown after a pause, seconds | 5 | 1 - 3600 |
| `fight.stuck_time` | After this long stuck in enemy ground you can spend a respawn to leave, seconds | 120 | 10 - 86400 |
| `fight.armor_bench_time` | Time the armour bench needs for one fully worn piece, seconds | 600 | 10 - 86400 |

</details>

<details>
<summary><b>Traps</b> (<code>traps</code>)</summary>

| Setting | What it does | Default | Min - max |
| --- | --- | --- | --- |
| `traps.charges` | Uses per core per round | 3 | 1 - 1000 |
| `traps.recharge` | Time between two uses, seconds | 20 | 1 - 86400 |
| `traps.max_cores` | Cores per team | 256 | 1 - 1024 |
| `traps.need_generator` | Parts need the generator | on | on / off |
| `traps.generator_break` | Time to break the generator, seconds | 8 | 1 - 86400 |
| `traps.generator_fix` | Time for the owner to repair it, seconds | 20 | 1 - 86400 |
| `traps.generator_down` | How long a broken generator stays off, seconds | 180 | 5 - 86400 |
| `traps.generator_safe` | Protection after being broken, seconds | 600 | 0 - 86400 |

</details>

<details>
<summary><b>Guns</b> (<code>guns</code>)</summary>

| Setting | What it does | Default | Min - max |
| --- | --- | --- | --- |
| `guns.guns` | Guns and the bullet shield | on | on / off |
| `guns.start_clips` | Clips per player at the start of a round | 2 | 0 - 256 |
| `guns.rack_every` | Time between clips from the ammo rack, seconds | 300 | 10 - 86400 |
| `guns.rack_max` | Most clips per player waiting in the rack | 3 | 1 - 256 |
| `guns.clips_per_kill` | Clips per kill | 1 | 0 - 64 |

</details>

<details>
<summary><b>Workshop and points</b> (<code>shop</code>)</summary>

| Setting | What it does | Default | Min - max |
| --- | --- | --- | --- |
| `shop.shop` | Workshop, points and supply crates | on | on / off |
| `shop.points_kill` | Points per kill | 10 | 0 - 10000 |
| `shop.points_trap` | Points for downing someone with a trap | 8 | 0 - 10000 |
| `shop.points_revive` | Points for a revive or a returned dog tag | 5 | 0 - 10000 |
| `shop.points_rescue` | Points for freeing a captive | 10 | 0 - 10000 |
| `shop.points_crate` | Points for a supply crate | 10 | 0 - 10000 |
| `shop.points_sabotage` | Points for sabotaging a generator | 8 | 0 - 10000 |
| `shop.points_banner` | Points for bringing home a banner | 15 | 0 - 10000 |
| `shop.points_capture` | Points for capturing the bunker or the watchtower | 15 | 0 - 10000 |
| `shop.points_hold` | Regular points for a point you hold | 2 | 0 - 10000 |
| `shop.points_hold_every` | Time between those points, seconds | 30 | 5 - 86400 |
| `shop.points_carry` | Most points carried into the next round | 30 | 0 - 1000000 |
| `shop.crate_every` | Time between supply crates, seconds | 1200 | 60 - 86400 |
| `shop.repair_time` | Time a repair kit needs to rebuild its area, seconds | 30 | 1 - 86400 |

</details>

<details>
<summary><b>Clones</b> (<code>clones</code>)</summary>

| Setting | What it does | Default | Min - max |
| --- | --- | --- | --- |
| `clones.clones` | Clone device and scout map | on | on / off |
| `clones.auto_time` | How long a clone lasts on its own, seconds | 210 | 10 - 86400 |
| `clones.control_time` | How long you can steer a clone, seconds | 150 | 10 - 86400 |
| `clones.wait` | Wait before the next clone, seconds | 120 | 0 - 86400 |
| `clones.max` | Clones out at once per player | 2 | 1 - 8 |
| `clones.leave_body` | The body of a player who leaves in battle stays, seconds. 0: off | 0 | 0 - 86400 |

</details>

<details>
<summary><b>Roles, watchtower, truces</b> (<code>extras</code>)</summary>

| Setting | What it does | Default | Min - max |
| --- | --- | --- | --- |
| `extras.roles` | Rescuer, engineer and archer roles | on | on / off |
| `extras.watch_point` | Watchtower | on | on / off |
| `extras.truces` | Truce votes | on | on / off |
| `extras.truce_time` | Length of a truce, seconds | 300 | 30 - 86400 |

</details>

<details>
<summary><b>Explosives</b> (<code>explosives</code>)</summary>

| Setting | What it does | Default | Min - max |
| --- | --- | --- | --- |
| `explosives.big_per_round` | Old limit on big TNT. No effect since 0.8.1 | 4 | 0 - 10000 |
| `explosives.fire_per_round` | Old limit on fire TNT. No effect since 0.8.1 | 8 | 0 - 10000 |
| `explosives.breacher` | Switch for the Tower Breacher TNT. No effect at the moment, it is always sold | on | on / off |
| `explosives.special_tnt_in_build` | Special TNT can be stored while building | off | on / off |
| `explosives.breach_tnt_price` | Workshop price of the Tower Breacher TNT | 150 | 1 - 1000000 |

</details>

<details>
<summary><b>Round-end show</b> (<code>show</code>)</summary>

| Setting | What it does | Default | Min - max |
| --- | --- | --- | --- |
| `show.enabled` | Round-end show | on | on / off |
| `show.bomb_seconds` | Bomb scene, seconds | 18 | 10 - 40 |
| `show.stage_seconds` | Winners' stage, seconds | 30 | 10 - 90 |
| `show.custom_music` | Players can upload their own music | on | on / off |
| `show.music_volume` | Stage music volume, percent. Each player's own setting | 80 | 0 - 100 |
| `show.mute_others` | Built-in music instead of other players' uploads. Each player's own setting | off | on / off |
| `show.soft_flash` | Softens the white flash of the explosion. Each player's own setting | off | on / off |

</details>

The starter chest can only be changed in the file: `kit.items` is a list of items and counts, with room for 27 stacks.
