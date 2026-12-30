# Beta 2 · Living trees and woodcutting

**Craft the Ages 0.4.0-beta.3.1-build.1.15 · Minecraft Java 26.3 · Fabric**

## Walk the woodland

Build 1.14 updates existing trees. Inspect a thin branch from the side and below. The bark grain should keep its scale across the joint and run toward the tip. Circle an oak, spruce and willow to compare the broad, pointed and hanging clusters. Each cluster uses two angled volumes inside its block to keep neighboring leaves from sharing a face. Look up through stacked leaves and pan slowly with shaders on and off to check for flicker.

Restart Minecraft. Try a fresh world with structures on and seed `777777`. On the **Medieval Realms** preset, enable commands, enter `/gamemode spectator` and choose **F7 → Travel → Woodland**. The same stop is `/tp @s -850 65 -242 -84 -15`. Face the birches, then walk toward Highgate to inspect branches near the eaves. On **Default** use **Travel → Foxhill**. See the [terrain guide](terrain.md) for the other stops.

![Birch trees near Highgate in Faithful 64×](preview/woodland.png)

Ordinary terrain works without ReTerraForged. Try the birch forest around X 0, Z 0 on the same seed. Open **F7 → Terrain → Woodland** for the eight growing-tree checks on ordinary terrain, or **F7 → Woodland** on a local ReTerraForged world. Open **Woodcutting** from the same menu for ten harvesting and woodworking checks. Use **Show passed** if you want to repeat an earlier test.

Wild trees appear at different ages in fresh chunks. A previously generated tree keeps its old shape. You can plant a new sapling in an old clearing. Back up valuable worlds before updating and keep matching builds on all clients and the server. Downgrading a save that contains new blocks can lose those blocks.

## Grow a tree

1. Plant a single sapling on soil in daylight. For an orchard, allow at least ten blocks between trees and 22 blocks of open height for the tallest redwoods. Each sapling grows independently, including dark oak.
2. Watch for a slender, three-block trunk. The medium stage gains branches. A mature tree has a thicker, tapered trunk and a full crown. Press **J** after discovering loose stone for woodland notes.
3. Speed things up with bone meal on the sapling and then the **lowest trunk block**. Natural growth uses random ticks while the area is loaded. Nearby water at soil level and rain can help. Warm, dry conditions slow conifers, and cold slows broadleaf trees.
4. If growth stalls, check daylight above the crown, nearby trees, roofs and paths. Keep the trunk and branches intact. A pruned tree can grow again once its limbs return. Keep the entire crown inside your homestead when planting on a town plot.

## Identify and harvest

| Tree | What to look for | Harvested log |
| --- | --- | --- |
| Birch | Narrow, pale trunk and upright green crown | Birch |
| Oak | Broad crown with spreading limbs | Oak |
| Dark oak | Stout trunk and extra-wide shade | Dark oak |
| Spruce | Low tiers of needles | Spruce |
| Pine | Longer bare trunk below the needles | Spruce |
| Redwood | Tallest conifer with a thick base | Spruce |
| Willow | Drooping fronds, often near water | Oak |
| Poplar | Narrow column of yellow, orange or red foliage | Poplar |
| Cherry | Low pink canopy | Cherry |
| Acacia | Wide, flat top | Acacia |
| Jungle | Tall trunk and high branches | Jungle |

Pine, redwood and willow saplings can drop from their foliage. Look under **Natural Blocks** in Creative or use these commands with cheats enabled.

```mcfunction
/give @s crafttheages:pine_sapling
/give @s crafttheages:redwood_sapling
/give @s crafttheages:willow_sapling
```

## Start a camp with five branches

Use Survival outside the town limits. Break leaves by hand for sticks, hold a stick to dig gravel for loose stones, then make a stone shovel. The shovel has a one-in-four chance of finding flint in gravel.

| Craft | Top row | Middle row | Bottom row |
| --- | --- | --- | --- |
| Stone shovel, inventory | Loose stone | Stick | |
| Flint hatchet, inventory | Flint · Stick | Empty · Stick | |
| Campfire, crafting table | Empty · Stick · Empty | Stick · Stick · Stick | Branch · Branch · Branch |

The mirrored hatchet pattern works too. The loose-stone and cobblestone axe recipes are retired. A flint hatchet has 60 uses. Breaking leaves with it has a 75% bonus-stick chance, up from 25% with bare hands. A thin branch or outer tip gives one **Cut Branch**. The hatchet leaves thick boughs and the trunk standing.

Combine one cut branch with the hatchet in any order for two oak planks. The hatchet takes one wear. Repeat to make a crafting table from four planks. Use three more branches for a campfire. The three-log version still works. Light and bury the campfire in sand to make charcoal for curing the clay furnace. Spend the first copper on an anvil and axe to get full logs, or keep splitting branches for fuel while working toward tin.

Pruned limbs try to grow back after five minutes of loaded game time. A shaded or obstructed tree retries later. The tree needs its trunk, enough light and a free space for each returning limb. Keep buildings, planted saplings and paths clear. Bone meal advances growth stages. It does not replace a cut branch on demand.

## Fell a tree

1. Pick a tree outside protected land, or plant one with room on your own plot. Start with a medium birch. Use **copper** for birch, spruce, poplar, pine and redwood. **Bronze** adds hardwoods. The widest trunks need **iron or better**, including thick conifers.
2. Face the direction of the fall. Leave a lane roughly as long as the tree is tall. Chop the lowest trunk block. A rejected landing leaves the tree standing. Move around to face a different direction if the ground is too steep or someone is in the way.
3. Wait about 1.4 seconds for the tree to settle. The trunk can lean across low obstacles. The game checks the landing lane, the stump and the canopy against town permissions. The animation itself deals no damage.
4. Chop individual sections with an appropriate axe. The stump and thin tips yield a branch. Other sections yield a regular log. A fresh, extra-wide section also gives a branch. Combine a full log and a suitable axe for four planks. Ordinary placed logs stay square and break individually.

![A cut birch resting on a stone block](preview/landed.png)

Fallen sections and stumps start fresh, grow moss, sprout mushrooms and finally disappear. Each stage takes 20–30 minutes in loaded chunks. Mushroom-covered timber yields only a stick. The moss and mushrooms are visual growth on the wood. Placed building logs never decay.

![Mushrooms on an aging stump and log in the orchard test](preview/decay.png)

**Landing limits.** Landing uses four horizontal directions and approximates the slope on the block grid. Each section stays where it settled when other sections are harvested. Old square trees keep their original one-block harvesting behavior.

## Build a log cabin

Craft a chopping block in your inventory. Fill the top row with two cut branches and the bottom row with two planks. Mixed planks work. Place the block outside town or on a plot where you can build. Hold the material in your main hand and equip the axe in your off hand. Right-click the block once per piece. Each successful use in Survival costs one durability before enchantments.

| Main hand | Axe | Standing | Sneaking |
| --- | --- | --- | --- |
| Cut branch | Flint hatchet or metal axe | Three oak planks | Three oak planks |
| Birch, spruce or poplar log | Copper or better | Six matching planks | Switch round and square |
| Oak, dark oak, pale oak, jungle, acacia, cherry or mangrove log | Bronze or better | Six matching planks | Switch round and square |

Use full, unstripped logs. Pine and redwood supply spruce logs. Willow supplies oak. Stripped logs, stems and bamboo keep their existing crafting routes. The chopping block works with a stack and processes one at a time. If your inventory fills, collect the overflow at your feet.

Place a round log against the side of another block for a horizontal beam, or on top for a post. Its end grain follows the placement axis. The shape uses the active pack’s bark and end textures. The building block occupies a full block for collision, drops itself with a suitable axe and never rots or triggers a tree fall. Sneak with the same tool to convert it back to one ordinary log.

## Compare textures

The tree models use the active pack’s standard log, end grain, sapling and leaf textures. Swap packs in the same clearing. Packs that replace whole block models or use custom shaders can give different results. The first pair shows the same test planting at different render distances. The second shows spruce beams between oak posts, with a round cherry log placed on the chopping block. The faceted profiles leave small visible seams between logs.

| Vanilla | Faithful 64× Release 15 |
| --- | --- |
| ![Vanilla birch](preview/birch-vanilla.png) | ![Faithful birch](preview/birch-faithful.png) |
| ![Cabin corner with vanilla textures](preview/cabin-vanilla.png) | ![Cabin corner with Faithful 64×](preview/cabin-faithful.png) |

Special trees such as mangroves and azaleas and unrecognized mod templates keep their own generation. The town survey reserves space over roads and buildings. Report stray foliage with the seed, preset, coordinates and a screenshot, especially where chunks from different releases meet.

## Beta 2 test results

The planner checks 171 obstacle positions as well as flat ground, slopes, walls and steep drops. The server suite checks the opening recipes, tool wear and the campfire. The client orchard grows eleven species, prunes a birch, tests an obstructed tip and a heavy bough, checks occupied and protected landings, fells trees and reopens the save with fallen timber. The workshop test checks all ten woods, tool restrictions, yields, drops and horizontal placement after reopening. Regrowth and decay tests advance the relevant ticks directly. Check the actual wait times, multiplayer behavior and visual alignment during play.

## Repeat the automated checks

With Java 25, run `./gradlew -PtownPreview build` for the release and planner checks, then `./gradlew -PtownPreview -PgameTest runServer` for the server suite. Use a disposable client directory for each mod combination. The `forest` route uses ordinary terrain without ReTerraForged.

```powershell
$env:CTA_TOWN_TEST = 'forest'
try {
    .\gradlew.bat -PtownPreview -PgameTest runClient
} finally {
    Remove-Item Env:CTA_TOWN_TEST -ErrorAction SilentlyContinue
}
```

The orchard checks growth, blocked roofs, log and branch drops, leaf collision, starter axes and save recovery. The [terrain routes](terrain.md#reproduce-the-checks) survey natural trees and check the space above town floors and roads. The Medieval Realms route also runs the orchard and the Woodland travel link. For release builds omit `-PgameTest` to keep the test harness out of the installed JAR.
