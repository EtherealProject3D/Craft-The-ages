# Beta 3.1 Build 1.25 · Two-player field guide

Try [farm permissions and freight](living-world.md#two-player-checks) alongside [shop partnerships](business.md) and [resident relationships](town-life.md).

For Build 1.25, have the host open [Working Taverns](working-taverns.md) to LAN. Only the host needs the save. Have both players put different blocks in the last slot of their [Creative hotbars](working-taverns.md#creative-hotbar). Hold **V**, click the last slot and release **V**. Place the blocks and check that both players see each other's work. During opening hours, [move a board and both chairs](working-taverns.md#move-tables-and-chairs), sit down and invite the other player to a game.

To check table service, pick a tavern with a water tap and stocked glass counter. Sit at the same table and have one player buy a **Round** of bread and water. Check the buyer's bill for two loaves and free water. Each guest should right-click the tabletop twice to pick up their own bread and glass. Check that each empty plate stays in place until staff collect it. Finish your drinks while seated and compare the restocked shelves on both screens.

At B2, [fit a gold goblet counter and wash basin](working-taverns.md#refit-a-bar-in-creative). Place a **Back Bar Cabinet** beside the basin and move the Wine Cask onto the cabinet. Have one player order wine and the other watch the shelf. Both players should see the server fill a goblet at the new tap, then rinse, wipe and return it after the guest finishes the wine while seated.

You can also check [tavern music](multiplayer-update.md#two-player-tavern-music-check), try [running a business together](business.md#two-players) and compare [two opinions of the same merchant](town-life.md#two-players). The older routes below still cover land, justice and commerce.

**Craft the Ages 0.4.0-beta.3.1-build.1.25** runs on Minecraft Java 26.3 with Fabric Loader 0.20.1 or later, Fabric API 0.165.2 or later and Java 25. Use the same JAR on the server and both clients. For LAN play, the host is the server. Match optional content mods on both computers. Macaw’s Furniture, Windows and Roofs are optional. Keep the same selection when reopening a save.

**Preview 2 world generation.** The fixed ordinary-terrain stops in this guide refer to earlier layouts. Existing settlements retain their surveys. For a new world use the [terrain field guide](terrain.md) and F7 → Travel → Locate. New town sizes, plots and addresses can differ.

**World selection** — The fixed coordinates here use ordinary terrain with ReTerraForged switched off. For Foxhill and Oakhill use the [ReTerraForged tour](terrain.md).

## Start here

1. Restart Minecraft and make a disposable default world with seed `777777`, structures on and commands allowed. The mod filters out every vanilla structure set in every dimension. Choose fresh terrain for new towns, mill animations, roads and roadside buildings. Existing preview surveys retain their old coordinates, plot counts and buildings.
2. Press **F7 → Beta tests**. Each player can record results and notes separately. **Show passed** reveals hidden checks. **Save report** exports locally. Use **Travel** for clickable stops when you have permission.
3. For the city tour, run `/gamemode spectator`, `/tp @s -6839 109 106 155 44` and `/time set noon`. Fly down beside the well before switching to Creative or Survival. The market board is at `-6860 68 75`. The first sign is at `-6846 65 30`. On other seeds use `/locate structure crafttheages:market_town`.
4. Open chat and type `/ages`. Click the highlighted options in chat or enter the commands below. Close other menus before spending money. Ordinary council commands work without operator privileges. Use **J** for discoveries, local notes and warrants.

For a fast multiplayer test an operator can run these in the disposable world. Only use `@a` if everyone online is participating. Each player gets 300 nickel in gold, plus wheat and bricks.

```mcfunction
/give @a crafttheages:gold_coin 30
/give @a minecraft:wheat 32
/give @a minecraft:brick 24
```

Start with the [two-computer update guide](multiplayer-update.md). Both clients need the same build. In a tavern, try declining a challenge in chat, then accept another from the opposite chair and compare the result after one of you resigns.

## First 20 minutes together

| Try together | Expected result |
| --- | --- |
| Open the same unclaimed deed and both confirm | One player pays 100 nickel. The other sees the updated claim and keeps their money. |
| Owner runs `/ages trust Alex`, then `/ages revoke Alex` | Alex can place and use a chest only while trusted. Rejoin and check again. Use actual account names throughout. |
| Choose baker, charter a workshop and grant a partner | The partner can supply and process wheat. The owner controls finished bread, staffing and money. |
| Race the last pledge on a project | Only one final payment clears. The second finished project can open another plot under **Land**. |
| Run `/time add 24000` with supplies and paid labor ready | One new batch appears. Collect twice and check that the second collection gives nothing. |
| In Survival, confirm bread theft at the bakery | A second player can claim the warrant at **Law** and interact empty-handed to capture the suspect. Verify a single reward, reconnect and cross dawn. |
| After three completed sentences, ask a friend to watch from the square | The ban applies to you alone. A sighting raises the alarm. Only a close capture counts. Compare **J** and the watch desk after leaving town and returning. |
| Build a log wall on an owned plot | Try horizontal beams and upright posts. Compare both clients after rejoining. Test a trusted guest, revoke access and repeat. |
| Visit a second town, then compare `/ages map` and `/ages town` | Known towns are shared. Deeds, warrants, employment, standing and supplies belong to individual towns. |
| Inspect the edge farms, house access and mills | Note the seed, town, coordinates and nearby obstacles. Check both the sails and waterwheel from the front and side. |

## Homesteads and public works

Use `/ages land` to list sign coordinates, dimensions and ownership. A player may own one plot per town, at 100 nickel per deed. Larger surveys search for wider and deeper ground. They step down in size when slopes, water, streets or existing buildings leave less room.

| Settlement | Initial target | With four projects | Preferred new lot |
| --- | ---: | ---: | ---: |
| Hamlet | 1 | 3 | 7 × 7 |
| Village | 2 | 4 | 9 × 9 |
| Market town | 3 | 5 | 11 × 11 |
| Borough | 5 | 7 | 13 × 13 |
| City | 7 | 9 | 15 × 15 |

Those are planning targets. Original central lots can have different proportions. A sign on reserved land explains when it can open. The planner groups the hen house, barn, farmhouse and butcher around an outer farm when the relevant trades and suitable terrain are present. Former farm buildings can leave a communal garden behind.

Open `/ages works`. Each of three pledges costs **20 nickel and four bricks**. The granary adds bread, the foundry adds iron stock, the guildhall improves wages and the wharf increases shipment capacity. Every two completions expand the smith’s catalogue and open another surveyed deed where space permits. Personal discovery requirements still apply.

Funded projects add a small pavilion on a free surveyed foundation. Stay nearby with the site loaded and empty. If the site is missing, occupied or built over, the economic benefit still applies. Prosperity and funded works support new settlers at dawn. These settlers use daytime schedules. A town keeps its original footprint and walls.

## Trades and workshops

Open `/ages guild`, pick a profession and use **Work shift**. Each shift consumes two inputs and pays once per town day. Skill increases wages after every five shifts, up to three extra nickel. A **60 nickel** charter permanently sets that workshop’s profession in this town. A charter runs alongside the existing shopkeeper. The original trade counter and personal market stall remain independent.

| Profession | Two inputs | One finished product |
| --- | --- | --- |
| Blacksmith | Coal | Iron ingot, after discovering iron |
| Farmer | Wheat seeds | Wheat |
| Butcher | Beef | Cooked beef |
| Baker | Wheat | Bread |
| Innkeeper | Potato | Baked potato |
| Merchant | Sugar cane | Paper |
| Carpenter | Oak log | Chest |
| Tanner | Cow hide | Leather |
| Guard | Coal | Torch |
| Hunter | Wild hide | Leather |

**Example** — Robin runs `/ages career baker`, then `/ages charter`. Robin uses `/ages partner Alex` while Alex is online. Alex runs `/ages supply Robin` with four wheat and `/ages make Robin` to produce one loaf. Robin runs `/ages hire` to buy three staffed shifts for six nickel. At dawn a worker uses the remaining two wheat to make another loaf. Robin takes both with `/ages collect`. A paid shift is spent only if a batch succeeds. Stores hold 64 raw materials and 32 finished goods. A player can sell the output at their own stall.

- Use `/ages access` to see local grants. Trust gives building and container access on your homestead. Partnership allows supplying and making goods with the named owner online. It does not give permission to collect, spend their money or edit their home.
- `/ages revoke Alex` removes both grants for that name here. `/ages access clear` removes all grants you issued here. Protect your items with cooperative house rules too. Indirect changes such as fluids, explosions and third-party mod interactions are outside the basic protection system.
- The guard and hunter professions cover supplies. For active bounty contracts, visit the watch. Paid staff use a production ledger. They do not become individual followers.

## Travel and survival

`/ages map` shows up to eight nearby settlements recorded in this world, with bearings, distances and a north-up chart. Hover the yellow markers for addresses. The blue marker is your position. New country trails follow suitable terrain beyond the starting region, with signposts and short plank crossings. Expect gaps in forests, deep water, cliffs and protected structure chunks. Roads do not guarantee a continuous gate-to-gate path.

Use `/locate structure crafttheages:wayside` for shelters, lodges, farm remnants, ruins and mine entrances. A traveling merchant sells bread for eight nickel. Sneak and interact for directions. The regional economy moves surplus between known towns at dawn. A caravan trader can appear on a shipment day. Interact for a quote, then sneak and interact to purchase one item from local stock. Travel between unloaded towns is simulated.

Hold wheat near deer. Feed two nearby adult deer wheat or two boars carrots within 30 seconds. Keep the pair close and leave room below the local herd cap. Young mature after 24,000 game ticks. Operators can run `/ages settings` to change the herd cap or natural Overworld monster rate for this world. **Quiet** keeps hunger active on Normal difficulty. Existing threats and defensive wildlife can still be present.

The journal adds recipe diagrams after tool steel discovery. These alternatives work independently of town commerce.

| Output | Crafting grid, top row first |
| --- | --- |
| Netherite upgrade template | Diamond, tool steel ingot, diamond / diamond, netherrack, diamond / three diamonds |
| Blaze rod | Empty, glowstone dust, magma block / empty, tool steel ingot, quartz / magma block, glowstone dust, empty |
| Nether wart | Crimson fungus, magma block, crimson fungus / empty, soul sand, empty |
| Ender pearl | Amethyst shard above and below quartz, gold ingot on each side |
| Echo shard | Four amethyst shards in a cross around sculk |

Strongholds remain disabled. There is no normal survival route to the End in this beta. A few alternative recipes do not restore every structure-exclusive reward.

## Scope and follow-up

Talk to a resident on successive days to build familiarity. The town records individual conversations, grudges and local news. Vacant resident posts can refill from the next dawn when their original home is loaded and clear. Household names and conversations are an early social model. Family trees, autonomous rivalries, full courtroom proceedings, continuous escorted caravans and a separate building designer remain outside this beta.

Automated tests exercise a simulated second player on one server. Two independent clients still need to check live timing, permission changes, reconnects and matching visuals. Keep a backup before moving a valued world between mod versions.
