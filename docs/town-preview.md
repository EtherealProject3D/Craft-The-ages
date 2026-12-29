# Craft the Ages · Market town preview

**0.3.0-preview.12 · Minecraft Java 26.3 · Fabric**

See the [settlement and city tour](settlements.md) for the five sizes and all 28 additions in Previews 6 through 8. Preview 10 adds connected rooms, public gardens and street furniture. Try the [seating and garden tour](settlements.md#preview-10-streets-and-gardens). This guide covers the original market streets and the Preview 5 buildings. In Preview 9 look for shop signs, bakery displays, cottage planters, cloth samples at the weaver and stone buttresses on the chapel. The earlier screenshots show the same sites before those additions.

![A town looking inland from the water](preview/shore.png)

The generator surveys the land and builds each town from blocks. It chooses a market square, bends streets toward gentler slopes, and tests house footprints alongside them. It saves the survey and seed so adjoining chunks agree on the layout. Roads and individual lots have their own elevations. The generator levels the square and each floor locally.

A town needs at least six plots. Look for a covered well, striped produce stalls, timber framing, chimneys, upper rooms, a cross-gabled inn and a forge. Larger layouts can include fenced wheat plots. Macaw’s Roofs, Doors, Windows, Lights and Furniture supply optional details. Missing pieces fall back to vanilla blocks. The screenshots use the copied Fabric profile with Macaw’s mods and resource packs enabled.

## Preview 5 building tour

Use **seed `777777`** in a new default world with commands and Generate Structures enabled. Enter `/gamemode spectator` and `/time set noon`. The eastern town has all ten prototypes. The western town has less dry land and stops at the guardhouse. Both keep the earlier street centers. Older saved towns keep their original layouts.

![Windmill near the tavern](preview/mill.png)

| Stop | What to try | Eastern viewpoint |
| --- | --- | --- |
| Bakery | Find the orange awning, cake counter and brick oven. | `/tp @s 1797 70 236 174 7` |
| Butcher shop | Look beneath the striped awning for the chopping block and smoker. | `/tp @s 1772 68 204 -96 10` |
| Windmill | Look for four cloth sails over a stone base and a grindstone inside. | `/tp @s 1784 72 209 101 8` |
| Farmhouse | Follow the plank walk through the wheat to the farmer’s cottage. | `/tp @s 1771 68 243 103 10` |
| Livestock barn | Check the cow and sheep in the two gated pens. | `/tp @s 1781 71 194 -75 10` |
| Stables | Inspect the two covered horse stalls and water trough. | `/tp @s 1806 70 240 13 10` |
| Town hall | Walk between the pillars and visit the clerk’s records desk. | `/tp @s 1777 68 198 96 10` |
| Guardhouse and jail | Find the lever beside the iron cell door. | `/tp @s 1747 64 218 61 12` |
| Chapel | Climb the ladder just inside the door. Switch to Creative to ring the bell. | `/tp @s 1741 72 229 12 8` |
| Tavern guest rooms | Take the existing stairs to the two rooms off the upstairs hall. | `/tp @s 1761 68 216 155 20` |

The sails are stationary. The [market guide](commerce.md) covers merchants, daily production, guest beds, orders, land and stalls. The town hall and jail remain prototypes.

<details>
<summary>Compare the new buildings in the eastern town</summary>

| Eastern town | Building prototypes |
| --- | --- |
| ![Bakery with an orange awning](preview/bakery.png) | ![Butcher shop with red stripes](preview/butcher.png) |
| Bakery | Butcher shop |
| ![Town hall entrance](preview/hall.png) | ![Chapel bell tower](preview/chapel.png) |
| Town hall | Chapel |
| ![Wheat in front of the farmhouse](preview/farm.png) | ![Livestock pens at the barn](preview/barn.png) |
| Farmhouse | Barn |
| ![Guardhouse cell](preview/cell.png) | ![Tavern bedroom](preview/guestbed.png) |
| Jail cell | Guest room |

</details>

![Horses in the covered stalls](preview/stables.png)

## Meet the residents

The central streets have six to fourteen named residents. Larger settlements also house workers and families along the outer streets. Right-click an awake resident in Creative or Survival to hear a greeting. Each has a dedicated straw bed and heads to work on foot. Work is visible through the items they hold and their gestures. It doesn't generate goods or open a trade screen yet.

| Resident | Look for | Workplace |
| --- | --- | --- |
| Innkeeper | Burgundy vest, cream sleeves | Behind the tavern bar |
| Blacksmith | Leather apron and gloves | Outdoor anvil |
| Weaver | Blue tunic and turquoise trim | Loom in the side wing |
| Greengrocer | Green vest and gold trim | Red market stall |
| Florist | Flower crown and green dress | Blue market stall |
| Baker | White cap and flour-coloured apron | Bakery oven |
| Butcher | Pale apron over a red shirt | Smoker |
| Town clerk | Navy coat with gold trim | Records desk |
| Sexton | Purple robe | Chapel |
| Miller | Cream work clothes | Grindstone |
| Farmer | Straw-coloured hat | Composter |
| Town guard | Blue tunic and steel-grey cap | Watch desk |
| Herder | Russet vest | Hay storage |
| Stable hand | Brown vest and green sleeves | Water trough |

On cramped sites without a full workshop, the resident uses the hearth in their house. A destroyed station or an obstructed route can interrupt the routine.

### Watch a day

The evening routine works with Preview 10 town layouts. For earlier layouts, visit newly generated towns. While the area is loaded, the routine follows the world clock, including the configured day length. Stay nearby and give people time to walk after each time change.

| Command | What to watch |
| --- | --- |
| `/time set noon` | Residents work from tick 500 until 10,000. |
| `/time set 10500` | The original six gather at the well. Others step outside their buildings. |
| `/time set 11200` | Watch residents walk to [tavern tables, garden seats and street benches](settlements.md#evenings-in-town). Seating runs from tick 11,000 until 12,500. |
| `/time set 11800` | After the guests sit, watch for a meal from the tavern stock. |
| `/time set midnight` | From tick 12,500 to 23,000 residents go home and sleep if their bed is available. |
| `/time set day` | Residents wake up and walk back to work. |

![The innkeeper behind the counter](preview/keeper.png)

![The florist at the blue stall](preview/flowers.png)

<details>
<summary>See the evening gathering and the innkeeper back home at night</summary>

![Residents by the covered well after work](preview/gathering.png)

![The innkeeper asleep on her straw bed](preview/bedtime.png)

</details>

## Buildings

The planner first reserves streets and entry paths, then checks the extra space around each lot. It favors larger plots close to the market. A tight or steep site can keep a smaller building.

### The tavern

A two-storey tavern can reach 11 blocks wide and 12 deep, excluding its projecting gallery and roof. Look for paired dormers on the longer roofs. Follow the red runner between the dining tables and the bar. Stairs lead to a reading nook and a hallway with guest bedrooms.

![Tavern overlooking the square](preview/front.png)

![Inside the tavern at midday](preview/tavern.png)

### The weaver’s house

A lower gabled wing wraps around one side of the house. Find the opening beside the downstairs furnace and follow it through to the loom. The wing can face either way, with the stairs on the other side of the house.

![An L-shaped house with a weaving room](preview/wing.png)

### The blacksmith

Walk around the corner or through the side opening in the shop. A slate canopy shelters a blast furnace, brick chimney, anvil, smithing table and water trough. The hearth above the furnace is a lit campfire. These are working blocks. The blacksmith uses the yard during the day.

![Blacksmith at the anvil](preview/smith.png)

## Earlier improvements

Furnaces and blast furnaces face the room with the chimney behind them. Two-storey houses have flat landings, three clear blocks over the steps and furniture on the opposite side of the room. The shallowest houses extend the upper floor over the entrance. Look for crosswise roof ridges on forges and cottages, offset cottage entries and mirrored interiors.

Town layouts now carry a version number. Earlier saved town starts keep their original footprints, including in chunks that finish generating later. Use a fresh test world to see the new buildings at the same coordinates.

## Visit the test sites

1. Duplicate your Fabric 26.3 profile. Replace the Craft the Ages alpha in the copy with `craft-the-ages-0.3.0-preview.12.jar`. Keep only one Craft the Ages JAR in that profile.
2. Create a **new disposable world** with the default world type, seed `777777`, commands allowed and **Generate Structures** on. Use `/gamemode spectator` before teleporting.
3. Try these viewpoints from the test world. Use F1 to hide the HUD.

| View | Command |
| --- | --- |
| Western shore | `/tp @s -2024 87 548 150 27` |
| Western tavern | `/tp @s -2055 71 531 180 7` |
| Western forge | `/tp @s -2040 68 512 -111 12` |
| Western weaver’s house | `/tp @s -2083 84 528 -135 45` |
| Eastern town | `/tp @s 1736 100 195 -40 34` |
| Eastern tavern | `/tp @s 1778 70 218 90 7` |
| Inside the eastern tavern | `/tp @s 1763 64 218 90 9` |
| Eastern weaver’s house | `/tp @s 1770 81 231 -45 45` |
| Eastern forge | `/tp @s 1772 66 210 -69 12` |
| Eastern tavern stairs | `/tp @s 1754 64 222 -90 0` |
| Innkeeper at the bar | `/tp @s 1761 64 219 180 8` |
| Blacksmith at work | `/tp @s 1776 64 211 -55 10` |
| Florist under the blue awning | `/tp @s 1764 64 231 180 7` |
| Eastern market | `/tp @s 1770 68 219 4 10` |
| Find another town | `/locate structure crafttheages:market_town` |

![Eastern market square](preview/market.png)

Town centers start at least 1,600 blocks from the generator’s spawn origin. The preview searches plains, sunflower plains, meadows, forests, birch forests, taiga, snowy plains and snowy taiga. Steep or flooded sites can fail the survey. A different world generation pack can change the coordinates.

## What to look for

- Enter the weaving room from inside the house. Walk from the market to the forge and through its side passage into the shop.
- Walk from each entrance to the well. Look for abrupt drops, blocked doors, and paths cut by terrain.
- Check the shoreline, tree edges, chimneys and roof joins for floating or clipped blocks.
- Compare the two streetscapes. Can you tell an inn, a workshop and a house apart from outside?
- Leave and return to check the seams where buildings span chunks. Record the seed and coordinates of any problem.

![Eastern town from above](preview/lakeside.png)

<details>
<summary>Compare the same town without Macaw’s mods or the resource packs</summary>

![Eastern town with fallback materials](preview/fallback.png)

</details>

## Scope and progression

The preview removes vanilla structure generation in the Overworld, Nether and End. It also removes monster rooms, desert wells, buried fossils and several End landmarks from biome feature placement. Existing chunks remain unchanged. Runtime events such as portal creation and the dragon fight are outside this generator.

**Normal End access is unavailable** because strongholds do not generate. Nether fortresses and bastions are also absent, so their normal progression and loot sources are missing. Keep your survival saves on the regular alpha. This preview tests town life. Courts, local law and bounties remain planned.

## Build and test

Use JDK 25. The regular `build` task still produces the Session 2 alpha. Add the preview flag to include town code and run the terrain checks.

```powershell
.\gradlew.bat -PtownPreview build
.\gradlew.bat -PtownPreview -PgameTest runClient
```

For the [commerce checks](commerce.md#automated-playtest), set `$env:CTA_TOWN_TEST = 'trade'` before running the client.

For a shorter run that checks only the walled city and its residents, set `$env:CTA_TOWN_TEST = 'city'` before running the client. Run `Remove-Item Env:CTA_TOWN_TEST` to restore the full tour.

The city checks include the eleven new doorways, fountain rim, garden, wash line and street furniture. With Macaw's Furniture the test uses two chairs and checks that the player can dismount. With vanilla materials it checks the orientation of the stair seats. Both test modes check seat height, one resident per place, seating inside and outdoors, and all 41 residents in bed at night. The full tour leaves the city during the break and checks the seated residents by ID on return. The shorter city run tries an occupied chair and removes it to check that its occupant gets up safely.

The client test creates an isolated world and checks the structure sets in each dimension. It visits all five sizes, checks the 30 outer plots, four gates and four watchtower entrances and ladders of the tour city, checks all four townhouse materials, loft furnishings and shop displays, inspects stair clearance, balcony doors and bedside access, and follows 27 city residents through a complete schedule. It also visits both market towns. It checks furnace orientation, access to the new work areas and the tavern aisle. The test player walks each staircase in both directions with auto-jump off. It checks the bell, ladder clearance, livestock, workstations, cell door, guest beds and bakery. It follows 14 eastern and 12 western residents through work, an afternoon break, sleep and the next shift. A return trip checks that the eastern residents retain their identities. Screenshots are saved under `build/clienttest/screenshots`.

### NPC movement and appearances in Beta 3.1 Build 1.14

The preview assembles 292 wide-arm skins across 43 roles. Each of the ten common street roles has 16 looks and each other role has four. Permanent residents keep a look based on their UUID. The server picks outfits for visiting crowds and dining staff, skipping looks already in use for their role when possible. Both LAN clients get the same choice.

The 41 original 64 × 64 skins live in the repository. Run `node tools/residents.mjs` with Node 24 from the repository root to regenerate those originals after editing their palettes. The Gradle `residentSkins` task creates the other 251 from `src/catalog/java/ResidentSkins.java` during resource processing. The skins ship inside the mod.

For just the NPC checks, set `$env:CTA_TOWN_TEST='traffic'` in PowerShell and run `.\gradlew.bat --offline -PtownPreview -PgameTest runServer` with the dependencies cached. Clear the selector with `Remove-Item Env:CTA_TOWN_TEST` afterward. The isolated fixtures check the skin files, outfit selection and two-way foot traffic through a single door, including both hinges, a player-opened door and six pedestrians at a carpeted entrance.
