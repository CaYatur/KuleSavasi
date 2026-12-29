# Traps

[Türkçe](TUZAKLAR.md) | **English** | [Back to the README](../README.en.md)

Traps don't come ready-made, you build them. Every trap is a **trap core** that you fill with one trigger and up to three effects and, if you like, up to three links and a cover. There are 80 parts: 20 triggers, 40 effects, 12 links and 8 covers.

## How to set one up

1. While building, take a trap core from the **Kule Savaşı** creative tab and place it in your own area.
2. Right-click the core and pick the parts. Parts with a number (a time or a distance) are adjusted on the same screen.
3. Some parts need a marked spot. Use the **trap linker**: click the core first, then click a block (the trigger's block) or sneak-click one (the effect point).
4. The **Test** button puts a dummy where you stand, runs the trap on it and then undoes everything.

## Rules

- A core fires **3 times** per round with **20 seconds** between two uses. A trap charge from the workshop or the engineer role gives one use back.
- The second time the same trap catches the same player its effect is halved, the third time it does nothing.
- A team can have up to 256 cores.
- In a repair round, **Renew all** rebuilds and refills every trap from the start of the battle.
- Traps run on the **tower generator**. If an enemy sabotages it, they go quiet for 180 seconds. The saboteur has to pass a three-stage minigame: press Space while the needle is in the green zone. The owner repairs it in 20 seconds, and a sabotaged generator can't be sabotaged again for 600 seconds.
- The linker connects cores to each other: 6 blocks away, or 16 with the wireless link, up to 4 cores each.
- The **trap remote** sends one of 9 channels to cores within 32 blocks. Sneak and right-click to change the channel.
- Extra cores can be bought from the workshop during battle and must be set up within 90 seconds of placing them.

Most of these numbers can be changed in the [settings](COMMANDS-AND-SETTINGS.en.md#settings). In the tables below, "Range" is the lowest and highest value, with the starting value in brackets.

## Triggers

What sets the core off? Each core takes one trigger.

| Part | What it does | Range |
| --- | --- | --- |
| **Hidden pressure** | When stepped on | - |
| **Laser wire** | When the line to the marked point is crossed, up to 16 blocks | - |
| **Proximity** | When someone comes this close | 1-6 blocks (3) |
| **Jump** | When someone jumps nearby | 1-4 blocks (2) |
| **Standing still** | When someone stands still nearby for this long | 1-10 s (3) |
| **Climbing** | When the marked ladder or vine is climbed | - |
| **Running** | When someone sprints nearby, sneaking is safe | 2-10 blocks (5) |
| **Gunshot** | When a shot is fired nearby | 4-24 blocks (12) |
| **Sword swing** | When a weapon is swung nearby | 2-10 blocks (5) |
| **Gaze** | When someone looks at it for this long | 1-5 s (1) |
| **Chest opened** | When the marked chest is opened | - |
| **Item taken** | When something is taken from the marked chest | - |
| **Door opened** | When the marked door is opened | - |
| **Switch used** | When the marked lever or button is used | - |
| **Crowd** | When this many enemies are within 5 blocks | 2-4 (2) |
| **Second passer** | Lets the first pass, fires on the second within 30 seconds | - |
| **Returning player** | When the same player passes again in the other direction | - |
| **Low health** | When a nearby enemy has this many hearts or fewer | 1-9 hearts (5) |
| **Banner carrier** | When an enemy carrying a banner passes | - |
| **Remote control** | When the remote sends this channel, 32 blocks | 1-9 (1) |

## Effects: movement

A core takes up to three effects.

| Part | What it does | Range |
| --- | --- | --- |
| **Snare** | Holds in place | 1-3 s (3) |
| **Web** | Slows heavily | 1-3 s (3) |
| **Sticky floor** | Slow walking in a 5 x 5 area | 1-12 s (6) |
| **Ice floor** | A 5 x 5 floor turns slippery | 2-20 s (10) |
| **Conveyor** | Drags towards the chosen direction | 1-15 s (8) |
| **Pitfall** | A 3 x 3 floor vanishes, then returns | 1-10 s (5) |
| **Launcher** | Throws up this many blocks | 2-10 blocks (6) |
| **Shove** | Pushes this many blocks in the chosen direction | 2-10 blocks (5) |
| **Puller** | Pulls in everyone within 6 blocks | 1-4 s (2) |
| **Levitation** | Lifts into the air | 1-6 s (3) |
| **Closing wall** | Seals the marked opening | 3-20 s (20) |
| **Pushing wall** | Advances in the chosen direction, pushing players | 1-5 blocks (3) |
| **Crushing ceiling** | Comes down this far from the marked spot, 4 hearts | 2-6 blocks (4) |
| **One-way door** | The marked door opens from one side only | 3-20 s (20) |
| **Cage** | Encloses the player | 3-20 s (20) |

## Effects: damage

| Part | What it does | Range |
| --- | --- | --- |
| **Arrow volley** | Shoots this many arrows | 1-8 (8) |
| **Spikes** | Deals damage in hearts | 1-3 hearts (3) |
| **Fire** | A 3 x 3 area burns | 1-10 s (5) |
| **Flamethrower** | Flames 5 blocks in the chosen direction | 1-5 s (3) |
| **Lava** | One lava block, then it drains | 3-20 s (20) |
| **Falling anvil** | An anvil falls from above, 4 hearts | - |
| **Shock** | Damage in hearts, double in water | 1-3 hearts (2) |
| **Poison gas** | Poison in a 4 block area | 1-10 s (6) |
| **Freeze** | Freezing damage and slowness | 1-8 s (5) |
| **Charge slot** | Fires the explosive inside. Click the core with an explosive to load it | - |

## Effects: trickery

| Part | What it does | Range |
| --- | --- | --- |
| **Fog** | Blocks the view | 1-15 s (10) |
| **Darkness** | The screen darkens | 1-10 s (6) |
| **Flash** | White screen | 1-3 s (2) |
| **Shake** | The screen shakes | 1-6 s (4) |
| **Reversed controls** | Movement keys are reversed | 1-3 s (3) |
| **Item lock** | Held items cannot be used | 1-3 s (2) |
| **Hotbar shuffle** | Hotbar items change places | - |
| **Deafness** | Sounds are muted | 2-12 s (8) |
| **Marking** | Your team sees where the player is, without a name | 2-10 s (5) |
| **Fake footsteps** | Heard from the marked point | - |
| **Fake gunshot** | Heard from the marked point | - |
| **Fake explosion** | Sound and smoke, no damage | - |
| **Ghost player** | A figure appears at the marked spot | 2-10 s (5) |
| **Fake exit** | A door to nowhere appears at the marked spot | 3-20 s (15) |
| **Whisper** | Only the victim hears it | - |

## Links

Tie cores to each other and to redstone, or change the timing. A core takes up to three.

| Part | What it does | Range |
| --- | --- | --- |
| **Redstone input** | Fires when powered by redstone | - |
| **Redstone output** | Gives redstone power for this long | 1-30 s (1) |
| **Delay** | Effects and links start this much later | 0.5-30 s (1) |
| **Counter** | Fires on every nth trigger | 2-10 (3) |
| **Sequence** | Fires linked cores one at a time in order | - |
| **Random pick** | Picks one of the linked cores | - |
| **And** | Own trigger and a linked core must both fire within 10 seconds | - |
| **Or** | Either its own trigger or a linked core fires it | - |
| **Not** | Does not fire if a linked core fired in the last 10 seconds. With redstone input: fires when power is lost | - |
| **Memory** | Toggle: fires once, then skips once. Redstone output stays on | - |
| **Repeat** | Repeats the effects this many times, 2 seconds apart | 1-3 (1) |
| **Wireless link** | Links reach 16 blocks instead of 6 | - |

## Covers

What the core looks like from outside.

| Part | What it does |
| --- | --- |
| **Block look** | Looks like the chosen block. Click the core with that block |
| **False wall** | Looks like a wall, can be walked through |
| **False floor** | Looks like a floor, whoever steps on it falls |
| **False chest** | Looks like a chest |
| **False door** | Looks like a door, does not open |
| **False lever** | Looks like a lever |
| **False torch** | Looks like a torch |
| **Invisible** | Looks like empty air |
